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

@Mixin(value=BucketPickupHandlerWrapper.class,remap=false)
public abstract class AutomationDrain {
    @Shadow @Final protected Level world;
    @Shadow @Final protected BlockPos blockPos;
    @Unique private FluidStack kettle$extract(int amount,FluidStack expected,FluidAction action){
        if(amount<1000||!world.getFluidState(blockPos).isSource()
            ||!(world.getBlockEntity(blockPos) instanceof PoolData data)||data.mix()==null||!data.full())return FluidStack.EMPTY;
        var actual=data.mix().fluid();
        if(expected!=null&&!FluidStack.isSameFluidSameComponents(actual,expected))return FluidStack.EMPTY;
        if(action.execute()&&!world.setBlock(blockPos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),11))
            return FluidStack.EMPTY;
        return actual;
    }
    @Inject(method="getFluidInTank",at=@At("HEAD"),cancellable=true)
    private void kettle$peek(int tank,CallbackInfoReturnable<FluidStack> ci){
        if(tank==0&&world.getBlockState(blockPos).getBlock() instanceof net.minecraft.world.level.block.LiquidBlock
            &&world.getBlockEntity(blockPos) instanceof PoolData)
            ci.setReturnValue(kettle$extract(1000,null,FluidAction.SIMULATE));
    }
    @Inject(method="drain(ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
        at=@At("HEAD"),cancellable=true)
    private void kettle$amount(int amount,FluidAction action,CallbackInfoReturnable<FluidStack> ci){
        if(world.getBlockEntity(blockPos) instanceof PoolData)ci.setReturnValue(kettle$extract(amount,null,action));
    }
    @Inject(method="drain(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;",
        at=@At("HEAD"),cancellable=true)
    private void kettle$stack(FluidStack req,FluidAction action,CallbackInfoReturnable<FluidStack> ci){
        if(world.getBlockEntity(blockPos) instanceof PoolData)ci.setReturnValue(kettle$extract(req.getAmount(),req,action));
    }
}
