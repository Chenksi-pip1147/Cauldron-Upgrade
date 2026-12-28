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
import net.minecraft.world.level.chunk.LevelChunk;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(LevelChunk.class)
public abstract class CauldronRemoval {
    // Covers registered cauldrons that do not subclass AbstractCauldronBlock as well.
    @WrapOperation(method="setBlockState",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/block/state/BlockState;onRemove(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"))
    private void kettle$removed(BlockState state,Level w,BlockPos p,BlockState next,boolean moving,Operation<Void> original){
        if(next.isAir())Brewing.removed(w,p,state,next,moving);
        original.call(state,w,p,next,moving);
    }
}
