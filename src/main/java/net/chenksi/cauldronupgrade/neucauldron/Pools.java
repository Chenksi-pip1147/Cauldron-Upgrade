package net.chenksi.cauldronupgrade.neucauldron;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.*;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.registries.*;
import static net.chenksi.cauldronupgrade.CauldronUpgrade.id;

public final class Pools {
    public static final Pools POTION=new Pools("potion"),DYE=new Pools("dyed_water");
    final String name;
    public FluidType type;
    public FlowingFluid still,flow;
    public LiquidBlock block;
    private Pools(String n){name=n;}
    void add(RegisterEvent e){
        e.register(NeoForgeRegistries.Keys.FLUID_TYPES,id(name),()->type=new FluidType(
            FluidType.Properties.create().descriptionId("block.cauldron_upgrade."+name)
                .canSwim(true).canDrown(true).supportsBoating(true).canHydrate(true).canExtinguish(true)
                .canConvertToSource(false).fallDistanceModifier(0)
                .sound(SoundActions.BUCKET_FILL,SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY,SoundEvents.BUCKET_EMPTY)
                .sound(SoundActions.FLUID_VAPORIZE,SoundEvents.FIRE_EXTINGUISH)){
            @Override public ItemStack getBucket(FluidStack s){return Mixture.from(s,Pools.this==DYE).bucket();}
        });
        e.register(Registries.FLUID,id(name),()->still=new Water(this));
        e.register(Registries.FLUID,id("flowing_"+name),()->flow=new Stream(this));
        e.register(Registries.BLOCK,id(name),()->block=new Pool(still,name));
    }
    public static Mixture get(BlockGetter w,BlockPos pos){
        return w.getBlockEntity(pos) instanceof PoolData d?d.mix():null;
    }
    static void store(LevelAccessor w,BlockPos pos,Mixture liquid){
        if(w.getBlockEntity(pos) instanceof PoolData d)d.set(liquid);
    }
    public static boolean place(Level w,BlockPos pos,Mixture liquid){
        var b=(liquid.dyed()?DYE:POTION).block;
        boolean changed=w.setBlock(pos,b.defaultBlockState(),11);
        if(w.getBlockState(pos).is(b)&&w.getBlockEntity(pos) instanceof PoolData d){
            d.refill(liquid);return true;
        }
        return changed;
    }
    private static class Water extends WaterFluid {
        final Pools kind;
        Water(Pools k){kind=k;}
        @Override public FluidType getFluidType(){return kind.type;}
        @Override public Fluid getSource(){return kind.still;}
        @Override public Fluid getFlowing(){return kind.flow;}
        @Override public boolean isSame(Fluid f){return f instanceof Water w&&w.kind==kind;}
        @Override public Item getBucket(){return kind==DYE?Items.WATER_BUCKET:Kettles.bucket;}
        @Override protected boolean canConvertToSource(net.minecraft.server.level.ServerLevel w){return false;}
        @Override public int getAmount(FluidState s){return 8;}
        @Override public boolean isSource(FluidState s){return true;}
        @Override public BlockState createLegacyBlock(FluidState s){
            return kind.block.defaultBlockState().setValue(LiquidBlock.LEVEL,getLegacyLevel(s));
        }
        @Override protected void spreadTo(LevelAccessor w,BlockPos pos,BlockState old,Direction dir,FluidState state){
            Mixture m=get(w,pos.relative(dir.getOpposite()));
            super.spreadTo(w,pos,old,dir,state);
            if(w.getBlockState(pos).is(kind.block))store(w,pos,m);
        }
        @Override public void animateTick(Level w,BlockPos p,FluidState state,RandomSource rng){
            super.animateTick(w,p,state,rng);
            if(kind!=POTION||rng.nextInt(3)!=0)return;
            Mixture m=get(w,p);
            if(m!=null)w.addParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT,0xff000000|m.rgb()),
                p.getX()+rng.nextDouble(),p.getY()+state.getHeight(w,p),p.getZ()+rng.nextDouble(),0,.04,0);
        }
    }
    private static final class Stream extends Water {
        Stream(Pools k){super(k);}
        @Override protected void createFluidStateDefinition(StateDefinition.Builder<Fluid,FluidState> b){
            super.createFluidStateDefinition(b);b.add(LEVEL);
        }
        @Override public int getAmount(FluidState s){return s.getValue(LEVEL);}
        @Override public boolean isSource(FluidState s){return false;}
    }
    private static final Map<LivingEntity,Map<Holder<MobEffect>,Long>> INSTANT_TIMERS=new WeakHashMap<>();
    static int contactTicks(int duration){return duration<0?200:Math.min(200,duration);}
    private static final class Pool extends LiquidBlock implements EntityBlock {
        Pool(FlowingFluid f,String name){super(f,Properties.ofFullCopy(Blocks.WATER).setId(net.minecraft.resources.ResourceKey.create(Registries.BLOCK,id(name))));}
        @Override public BlockEntity newBlockEntity(BlockPos p,BlockState state){return new PoolData(p,state);}
        @Override public ItemStack pickupBlock(LivingEntity player,LevelAccessor w,BlockPos p,BlockState s){
            Mixture liquid=get(w,p);
            if(liquid==null||s.getValue(LEVEL)!=0||w.getBlockEntity(p) instanceof PoolData d&&!d.full())return ItemStack.EMPTY;
            return w.setBlock(p,Blocks.AIR.defaultBlockState(),11)?liquid.bucket():ItemStack.EMPTY;
        }
        @Override protected void entityInside(BlockState state,Level w,BlockPos pos,Entity e,net.minecraft.world.entity.InsideBlockEffectApplier applier){
            if(w.isClientSide||!(e instanceof LivingEntity living)||!living.isAlive()||!living.isAffectedByPotions()
                ||living.getBoundingBox().minY>=pos.getY()+state.getFluidState().getHeight(w,pos))return;
            Mixture m=get(w,pos);
            if(m==null||m.dyed())return;
            for(var effect:m.contents().getAllEffects()){
                var type=effect.getEffect();
                if(type.value().isInstantenous()){
                    // Instant effects bypass addEffect, so run its immunity check explicitly.
                    var next=INSTANT_TIMERS.computeIfAbsent(living,x->new HashMap<>());
                    if(next.getOrDefault(type,0L)>w.getGameTime())continue;
                    if(!net.neoforged.neoforge.common.CommonHooks.canMobEffectBeApplied(living,effect,null))continue;
                    next.put(type,w.getGameTime()+20);
                    type.value().applyInstantenousEffect((net.minecraft.server.level.ServerLevel)w,null,null,living,effect.getAmplifier(),1);
                }else living.addEffect(new MobEffectInstance(type,contactTicks(effect.getDuration()),effect.getAmplifier(),
                    effect.isAmbient(),effect.isVisible(),effect.showIcon()));
            }
        }
    }
}
