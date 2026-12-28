package net.chenksi.cauldronupgrade.mixin;

import net.chenksi.cauldronupgrade.neucauldron.Rod;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ResultSlot.class)
public abstract class RodResultSlot {
    @Shadow @Final private CraftingContainer craftSlots;

    // After achievements, before vanilla subtracts one from every occupied slot.
    // Quick-move may already have emptied the output stack.
    @Inject(method="onTake",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/inventory/CraftingContainer;asPositionedCraftInput()Lnet/minecraft/world/item/crafting/CraftingInput$Positioned;"),
        cancellable=true)
    private void cu$refillRod(Player player,ItemStack output,CallbackInfo ci){
        var plan=Rod.Recharge.plan(craftSlots.getItems());
        if(plan==null)return;
        if(!(player.level() instanceof net.minecraft.server.level.ServerLevel level))return;
        var match=level.recipeAccess().getRecipeFor(RecipeType.CRAFTING,craftSlots.asCraftInput(),level);
        if(match.isPresent()&&match.get().value() instanceof Rod.Recharge){
            plan.consume(craftSlots::removeItem);
            ci.cancel();
        }
    }
}
