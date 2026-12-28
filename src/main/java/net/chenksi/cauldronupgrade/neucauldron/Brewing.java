package net.chenksi.cauldronupgrade.neucauldron;

import java.util.*;
import net.chenksi.cauldronupgrade.config.CauldronConfig;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.fluids.CauldronFluidContent;

@EventBusSubscriber(modid="cauldron_upgrade")
public final class Brewing {
    private record Spill(BlockPos pos,Fluid fluid,Mixture payload){}
    private static final Map<ServerLevel,Set<BlockPos>> QUEUE=new IdentityHashMap<>();
    private static final Map<ServerLevel,List<Spill>> SPILLS=new IdentityHashMap<>();
    private static final String IGNORED="cu_kettle_ignored";
    private static boolean ready(BlockState s){
        return s.is(Blocks.WATER_CAULDRON)&&s.getValue(LayeredCauldronBlock.LEVEL)==3
            ||s.is(Kettles.basin)&&s.getValue(Basin.BREWING);
    }
    private static boolean inside(ItemEntity e,BlockPos pos){
        double dx=e.getX()-pos.getX(),dz=e.getZ()-pos.getZ(),dy=e.getY()-pos.getY();
        return dx>=.125&&dx<=.875&&dz>=.125&&dz<=.875&&dy>=.20&&dy<=.96;
    }
    // Collect at the end of the level tick, after every falling stack has moved.
    @SubscribeEvent public static void item(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof ItemEntity it)
            ||!(it.level() instanceof ServerLevel world)||!it.isAlive())return;
        var pos=it.blockPosition();
        if(!inside(it,pos)||!ready(world.getBlockState(pos))){
            if(it.getPersistentData().contains(IGNORED))it.getPersistentData().remove(IGNORED);
            return;
        }
        if(it.getItem().getCount()>1)it.getPersistentData().remove(IGNORED);
        if(!it.getPersistentData().contains(IGNORED))
            QUEUE.computeIfAbsent(world,x->new HashSet<>()).add(pos.immutable());
    }
    @SubscribeEvent public static void end(LevelTickEvent.Post e){
        if(!(e.getLevel() instanceof ServerLevel w))return;
        var set=QUEUE.remove(w);
        if(set!=null)for(var p:set)if(w.hasChunkAt(p)&&ready(w.getBlockState(p)))process(w,p);
        var list=SPILLS.remove(w);
        if(list!=null)for(var spill:list){
            var p=spill.pos;
            if(!w.hasChunkAt(p)||!w.isEmptyBlock(p))continue;
            if(spill.payload!=null)Pools.place(w,p,spill.payload);
            else{
                FluidState source=spill.fluid instanceof FlowingFluid flow?flow.getSource():spill.fluid.defaultFluidState();
                BlockState state=source.createLegacyBlock();
                if(source.isSource()&&!state.isAir())w.setBlockAndUpdate(p,state);
            }
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){
        QUEUE.remove(e.getLevel());SPILLS.remove(e.getLevel());
    }
    public static void removed(Level level,BlockPos pos,BlockState s,BlockState next,boolean moving){
        if(moving||!next.isAir()||!(level instanceof ServerLevel w))return;
        Spill out;
        if(s.is(Kettles.basin)){
            if(s.getValue(Basin.BREWING)||!(w.getBlockEntity(pos) instanceof Vessel v)
                ||v.liquid==null||v.units!=Vessel.FULL)return;
            out=new Spill(pos.immutable(),(v.liquid.dyed()?Pools.DYE:Pools.POTION).still,v.liquid);
        }else{
            if(!s.is(Blocks.WATER_CAULDRON)&&!s.is(Blocks.LAVA_CAULDRON)&&!CauldronConfig.allFluids())return;
            var c=CauldronFluidContent.getForBlock(s.getBlock());
            if(c!=null){
                if(c.fluid==Fluids.EMPTY||c.currentLevel(s)!=c.maxLevel)return;
                out=new Spill(pos.immutable(),c.fluid,null);
            }else{
                if(!CauldronConfig.allFluids()||!(s.getBlock() instanceof AbstractCauldronBlock)
                    &&!s.is(net.minecraft.tags.BlockTags.CAULDRONS))return;
                var tank=w.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    pos,s,s.hasBlockEntity()?w.getBlockEntity(pos):null,null);
                if(tank==null||tank.size()!=1)return;
                var f=tank.getResource(0).toStack(tank.getAmountAsInt(0));
                if(f.isEmpty()||f.getAmount()!=tank.getCapacityAsLong(0,tank.getResource(0)))return;
                var payload=f.is(Pools.DYE.still)||f.is(Pools.POTION.still)?Mixture.from(f,f.is(Pools.DYE.still)):null;
                out=new Spill(pos.immutable(),f.getFluid(),payload);
            }
        }
        // Keep buckets, bottles and normal fluid flow untouched. This is the only spill queue.
        if(!CauldronConfig.blocksSpill(out.fluid))
            SPILLS.computeIfAbsent(w,x->new ArrayList<>()).add(out);
    }
    static void burst(ServerLevel w,BlockPos pos,boolean risk){
        w.playSound(null,pos,SoundEvents.GENERIC_EXPLODE.value(),SoundSource.BLOCKS,.85f,1.1f);
        w.sendParticles(ParticleTypes.LARGE_SMOKE,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,23,.25,.25,.25,.04);
        // Empty first: a failure must never trigger the break-and-spill path.
        w.setBlockAndUpdate(pos,Blocks.CAULDRON.defaultBlockState());
        if(!risk||!w.getBlockState(pos).is(Blocks.CAULDRON))return;
        var rules=CauldronConfig.failures();
        if(rules.breaksCauldron(w.getRandom()::nextInt)&&w.removeBlock(pos,false)&&rules.dropIron()){
            Block.popResource(w,pos,new ItemStack(Items.IRON_INGOT,1+w.getRandom().nextInt(3)));
        }
    }
    static int[] survivors(int[] sizes,RandomSource random){
        return CauldronConfig.failures().survivors(sizes,random::nextInt);
    }
    private static void process(ServerLevel w,BlockPos p){
        var items=w.getEntitiesOfClass(ItemEntity.class,new AABB(p),e->e.isAlive()&&inside(e,p)
            &&!e.getPersistentData().contains(IGNORED));
        if(items.isEmpty())return;
        ItemEntity first=items.getFirst();
        if(items.size()>1||first.getItem().getCount()>1){
            int[] left=survivors(items.stream().mapToInt(it->it.getItem().getCount()).toArray(),w.getRandom());
            for(int i=0;i<left.length;i++){
                ItemEntity it=items.get(i);
                if(left[i]==0){it.discard();continue;}
                it.setItem(it.getItem().copyWithCount(left[i]));
                double a=w.getRandom().nextDouble()*2*Math.PI;
                it.setPos(p.getX()+.5,p.getY()+1.12,p.getZ()+.5);
                it.setDeltaMovement(.36*Math.cos(a),.33,.36*Math.sin(a));
                it.syncVelocity=true;
                it.setDefaultPickUpDelay();
            }
            burst(w,p,true);
            return;
        }
        List<ItemStack> order=new ArrayList<>();
        if(w.getBlockEntity(p) instanceof Vessel v){order.addAll(v.steps);}
        order.add(first.getItem().copyWithCount(1));
        if(Brew.all(w).stream().noneMatch(h->h.value().prefix(order))){
            if(CauldronConfig.failures().destroysIngredient(w.getRandom()::nextInt)){
                first.discard();
                burst(w,p,true);
            }else first.getPersistentData().putBoolean(IGNORED,true);
            return;
        }
        w.setBlockAndUpdate(p,Vessel.state(Vessel.FULL,true));
        if(w.getBlockEntity(p) instanceof Vessel v){
            v.reset();v.steps.clear();v.steps.addAll(order);
            v.units=Vessel.FULL;
            v.color=w.getRandom().nextInt(0x1000000);
            v.liquid=null;
            first.discard();
            v.sync();
            w.playSound(null,p,SoundEvents.BOTTLE_EMPTY,SoundSource.BLOCKS,.8f,1.25f);
        }
    }
}
