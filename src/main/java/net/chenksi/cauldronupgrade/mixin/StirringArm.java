package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neuclient.StirView;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.model.player.PlayerModel;

@Mixin(value=PlayerModel.class,priority=750)
public abstract class StirringArm {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",at=@At("TAIL"))
    private void cu$stirringArm(net.minecraft.client.renderer.entity.state.AvatarRenderState state,CallbackInfo ci){
        var world=net.minecraft.client.Minecraft.getInstance().level;
        if(world!=null&&world.getEntity(state.id) instanceof Player player)
            StirView.pose((PlayerModel)(Object)this,player,state.ageInTicks-player.tickCount);
    }
}
