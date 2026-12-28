package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.BlockGetter;

@Mixin(BucketItem.class)
public abstract class LiquidBucket {
    // A vanilla waterlogged state has no place for the dye. Use the adjacent face instead.
    @WrapOperation(method="emptyContents(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/LiquidBlockContainer;canPlaceLiquid(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)Z"))
    private boolean kettle$waterlog(LiquidBlockContainer block,LivingEntity who,BlockGetter world,BlockPos p,BlockState state,net.minecraft.world.level.material.FluidState fluid,
                                    Operation<Boolean> original,LivingEntity player,Level level,BlockPos pos,BlockHitResult hit,ItemStack stack){
        if(stack!=null&&stack.is(Items.WATER_BUCKET)&&Mixture.read(stack)!=null)return false;
        return original.call(block,who,world,p,state,fluid);
    }
    @WrapOperation(method="emptyContents(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/item/ItemStack;)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean kettle$place(Level world,BlockPos p,BlockState vanilla,int flags,Operation<Boolean> original,LivingEntity player,Level level,
                                  BlockPos pos,BlockHitResult hit,ItemStack stack){
        if(stack!=null&&(stack.is(Items.WATER_BUCKET)||stack.is(Kettles.bucket))){
            Mixture liquid=Mixture.read(stack);
            if(liquid!=null)return Pools.place(world,p,liquid);
        }
        return original.call(world,p,vanilla,flags);
    }
}
