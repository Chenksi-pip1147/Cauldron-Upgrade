package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neuclient.StirView;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.chenksi.cauldronupgrade.neucauldron.*;

@Mixin(ItemInHandLayer.class)
public abstract class StirringHand {
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void cu$stirringHand(LivingEntity actor,ItemStack item,ItemDisplayContext display,HumanoidArm side,
            PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
        if(actor instanceof Player p&&item.is(Kettles.rod)&&StirView.arm(p)==side&&Vessel.stirring(p)!=null)
            ci.cancel();
    }
}
