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

@Mixin(BottleItem.class)
public abstract class InfusionBottle extends Item {
    protected InfusionBottle(Properties props){super(props);}
    @Inject(method="use",at=@At("HEAD"),cancellable=true)
    private void kettle$fill(Level level,Player player,InteractionHand h,CallbackInfoReturnable<InteractionResultHolder<ItemStack>> ci){
        var hit=getPlayerPOVHitResult(level,player,net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY);
        BlockPos pos=hit.getBlockPos();
        if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK||!level.mayInteract(player,pos)
            ||!level.getFluidState(pos).isSource()||!(level.getBlockEntity(pos) instanceof PoolData data)||data.mix()==null)return;
        ItemStack held=player.getItemInHand(h);
        ItemStack out=data.mix().bottle();
        if(!level.isClientSide){
            data.bottle();
            level.playSound(null,pos,net.minecraft.sounds.SoundEvents.BOTTLE_FILL,net.minecraft.sounds.SoundSource.PLAYERS,1,1);
            player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(held.getItem()));
        }
        ci.setReturnValue(InteractionResultHolder.sidedSuccess(ItemUtils.createFilledResult(held,player,out),level.isClientSide));
    }
}
