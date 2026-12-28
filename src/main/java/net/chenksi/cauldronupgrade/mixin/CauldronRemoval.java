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
    @Inject(method="setBlockState",at=@At("HEAD"))
    private void kettle$removed(BlockPos p,BlockState next,int flags,CallbackInfoReturnable<BlockState> ci){
        if(!next.isAir())return;
        var chunk=(LevelChunk)(Object)this;
        Brewing.removed(chunk.getLevel(),p,chunk.getBlockState(p),next,(flags & net.minecraft.world.level.block.Block.UPDATE_MOVE_BY_PISTON)!=0);
    }
}
