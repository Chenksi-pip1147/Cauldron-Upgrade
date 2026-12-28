package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neucauldron.Brewing;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class KettleDrop {
    @Inject(method="tick",at=@At("TAIL"))
    private void kettle$queue(CallbackInfo ci){Brewing.item((ItemEntity)(Object)this);}
}
