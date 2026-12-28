package net.chenksi.cauldronupgrade.neuresearch;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** All editor slots are templates. Nothing enters or leaves the player's inventory. */
final class BrewMenu extends AbstractContainerMenu {
    final EditorNetwork.Inbox inbox=new EditorNetwork.Inbox();
    BrewMenu(int id,Inventory inv){super(BrewEditor.menu,id);}
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public boolean stillValid(Player p){
        return p.isAlive()&&!p.isSpectator()&&(!(p instanceof ServerPlayer sp)||Studio.developer(sp))
            &&(BrewEditor.held(p.getMainHandItem())||BrewEditor.held(p.getOffhandItem()));
    }
}
