package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.wrappers.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BlockWrapper.class,remap=false)
public abstract class AutomationFill {
    @Shadow @Final protected Level world;
    @Shadow @Final protected BlockPos blockPos;
    @Inject(method="fill",at=@At("RETURN"))
    private void kettle$after(FluidStack liquid,FluidAction action,CallbackInfoReturnable<Integer> ci){
        if(action.execute()&&ci.getReturnValueI()==1000&&(liquid.is(Pools.POTION.still)||liquid.is(Pools.DYE.still))
            &&world.getBlockEntity(blockPos) instanceof PoolData data){
            data.refill(Mixture.from(liquid,liquid.is(Pools.DYE.still)));
        }
    }
}
