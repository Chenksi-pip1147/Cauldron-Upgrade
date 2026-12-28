package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.BlockGetter;

@Mixin(BucketItem.class)
public abstract class LiquidBucket {
    // This overload is added by Forge and has no SRG alias.
    @Inject(method="emptyContents(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
        at=@At("HEAD"),cancellable=true,remap=false)
    private void kettle$pour(Player player,Level level,BlockPos pos,BlockHitResult hit,ItemStack stack,
                              CallbackInfoReturnable<Boolean> ci){
        if(stack==null||(!stack.is(Items.WATER_BUCKET)&&!stack.is(Kettles.bucket)))return;
        var liquid=Mixture.read(stack);
        if(liquid==null)return;
        var fluid=liquid.fluid();
        BlockState state=level.getBlockState(pos);
        if(!state.isAir()&&!state.canBeReplaced(fluid.getFluid())&&hit!=null){
            pos=hit.getBlockPos().relative(hit.getDirection());
            state=level.getBlockState(pos);
        }
        if(!state.isAir()&&!state.canBeReplaced(fluid.getFluid())){
            ci.setReturnValue(false);return;
        }
        if(level.dimensionType().ultraWarm()||fluid.getFluid().getFluidType().isVaporizedOnPlacement(level,pos,fluid)){
            fluid.getFluid().getFluidType().onVaporize(player,level,pos,fluid);
            ci.setReturnValue(true);return;
        }
        if(!level.isClientSide&&!state.isAir()&&!state.liquid())level.destroyBlock(pos,true);
        boolean placed=Pools.place(level,pos,liquid);
        if(placed){
            level.playSound(player,pos,net.minecraft.sounds.SoundEvents.BUCKET_EMPTY,net.minecraft.sounds.SoundSource.BLOCKS,1,1);
            level.gameEvent(player,net.minecraft.world.level.gameevent.GameEvent.FLUID_PLACE,pos);
        }
        ci.setReturnValue(placed);
    }
}
