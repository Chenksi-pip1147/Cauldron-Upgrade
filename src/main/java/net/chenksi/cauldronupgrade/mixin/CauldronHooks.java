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

@Mixin(net.minecraft.world.level.block.AbstractCauldronBlock.class)
public abstract class CauldronHooks {
    @Inject(method="use",at=@At("HEAD"),cancellable=true)
    private void kettle$use(BlockState state,Level w,BlockPos pos,Player player,InteractionHand hand,
                             BlockHitResult hit,CallbackInfoReturnable<InteractionResult> ci){
        if(Interactions.interact(state,w,pos,player,hand))ci.setReturnValue(InteractionResult.sidedSuccess(w.isClientSide));
    }
}
