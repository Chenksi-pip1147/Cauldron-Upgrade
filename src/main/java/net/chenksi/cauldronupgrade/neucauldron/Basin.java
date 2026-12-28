package net.chenksi.cauldronupgrade.neucauldron;

import java.util.List;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.material.PushReaction;

/** Only the non-vanilla contents use a tile. Keep the original shape and comparator levels. */
public final class Basin extends AbstractCauldronBlock implements EntityBlock {
    static final IntegerProperty LEVEL=IntegerProperty.create("level",1,3);
    static final BooleanProperty BREWING=BooleanProperty.create("brewing");
    static final CauldronInteraction.InteractionMap INTERACTIONS=CauldronInteraction.newInteractionMap("cauldron_upgrade:infusion");
    private static final MapCodec<Basin> CODEC=simpleCodec(Basin::new);
    Basin(){this(Properties.ofFullCopy(Blocks.CAULDRON).setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK,net.chenksi.cauldronupgrade.CauldronUpgrade.id("infusion_cauldron"))).pushReaction(PushReaction.BLOCK));}
    private Basin(Properties props){super(props,INTERACTIONS);}
    @Override protected MapCodec<Basin> codec(){return CODEC;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(LEVEL,BREWING);}
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Vessel(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        return level.isClientSide?null:(world,pos,s,t)->((Vessel)t).tick();
    }
    @Override public void animateTick(BlockState s,Level level,BlockPos p,net.minecraft.util.RandomSource rng){
        if(level.getBlockEntity(p) instanceof Vessel v&&v.units()>0
            &&(v.brewing()||v.liquid()!=null&&!v.liquid().dyed())&&rng.nextInt(v.progress()>0?2:5)==0){
            var particle=net.minecraft.core.particles.ColorParticleOption.create(
                net.minecraft.core.particles.ParticleTypes.ENTITY_EFFECT,0xff000000|v.color());
            level.addParticle(particle,p.getX()+.2+.6*rng.nextDouble(),p.getY()+v.height(),p.getZ()+.2+.6*rng.nextDouble(),0,.04,0);
        }
    }
    @Override public Item asItem(){return Items.CAULDRON;}
    @Override public boolean isFull(BlockState state){return state.getValue(LEVEL)==3;}
    @Override protected double getContentHeight(BlockState s){return (6+3*s.getValue(LEVEL))/16.0;}
    @Override protected int getAnalogOutputSignal(BlockState s,Level w,BlockPos p){return s.getValue(LEVEL);}
    @Override protected List<ItemStack> getDrops(BlockState state,LootParams.Builder params){
        return state.getValue(BREWING)?List.of():List.of(new ItemStack(Items.CAULDRON));
    }
}
