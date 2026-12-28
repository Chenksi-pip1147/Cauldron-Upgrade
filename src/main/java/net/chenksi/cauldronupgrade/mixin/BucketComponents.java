package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=FluidBucketWrapper.class,remap=false)
public abstract class BucketComponents {
    @Shadow protected ItemStack container;
    @Inject(method="getFluid",at=@At("HEAD"),cancellable=true)
    private void kettle$content(CallbackInfoReturnable<FluidStack> ci){
        if(container.is(Items.WATER_BUCKET)||container.is(Kettles.bucket)){
            Mixture m=Mixture.read(container);
            if(m!=null)ci.setReturnValue(m.fluid());
        }
    }
}
