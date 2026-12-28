package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neuclient.StirView;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.model.PlayerModel;

@Mixin(value=PlayerModel.class,priority=750)
public abstract class StirringArm {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void cu$stirringArm(LivingEntity actor,float walk,float speed,float age,float yaw,float pitch,CallbackInfo ci){
        if(age>0&&actor instanceof Player player)
            StirView.pose((PlayerModel<?>)(Object)this,player,age-player.tickCount);
    }
}
