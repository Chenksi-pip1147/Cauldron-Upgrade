package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neucauldron.Rod;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Consumer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.block.CrafterBlock;

@Mixin(CrafterBlock.class)
public abstract class RodCrafter {
    @WrapOperation(method="dispenseFrom",at=@At(value="INVOKE",
        target="Lnet/minecraft/core/NonNullList;forEach(Ljava/util/function/Consumer;)V"))
    private void cu$refillRod(NonNullList<ItemStack> items,Consumer<ItemStack> shrink,
            Operation<Void> original,@Local RecipeHolder<?> recipe){
        if(recipe.value() instanceof Rod.Recharge){
            var plan=Rod.Recharge.plan(items);
            if(plan!=null){
                plan.consume((slot,n)->items.get(slot).shrink(n));
                return;
            }
        }
        original.call(items,shrink);
    }
}
