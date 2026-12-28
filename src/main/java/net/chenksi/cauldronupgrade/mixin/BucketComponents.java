package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neucauldron.Mixture;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.fluid.*;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BucketResourceHandler.class,remap=false)
public abstract class BucketComponents {
    @Inject(method="getResourceFrom(Lnet/neoforged/neoforge/transfer/item/ItemResource;I)Lnet/neoforged/neoforge/transfer/fluid/FluidResource;",at=@At("HEAD"),cancellable=true)
    private void kettle$content(ItemResource item,int index,CallbackInfoReturnable<FluidResource> ci){
        if(item.is(Items.WATER_BUCKET)){
            Mixture m=Mixture.read(item.toStack());
            if(m!=null)ci.setReturnValue(FluidResource.of(m.fluid()));
        }
    }
}
