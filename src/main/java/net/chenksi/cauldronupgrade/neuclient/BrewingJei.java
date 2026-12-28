package net.chenksi.cauldronupgrade.neuclient;

import mezz.jei.api.*;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.*;
import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.world.item.Items;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class BrewingJei implements IModPlugin {
    private record Page(Brew brew,int first){}
    private static final int COUNT=18;
    private static final RecipeType<Page> TYPE=RecipeType.create("cauldron_upgrade","cauldron_brewing",Page.class);
    @Override public ResourceLocation getPluginUid(){return ResourceLocation.parse("cauldron_upgrade:brewing_plugin");}
    @Override public void registerCategories(IRecipeCategoryRegistration r){
        r.addRecipeCategories(new Category(r.getJeiHelpers().getGuiHelper().createDrawableItemStack(new ItemStack(Items.CAULDRON))));
    }
    // Reuse the instances JEI has indexed, including when an older version returns after /srlreload.
    private final java.util.Map<Page,Page> indexed=new java.util.HashMap<>();
    private java.util.List<Page> shown=java.util.List.of();
    private java.util.List<Page> pages(){
        var level=Minecraft.getInstance().level;
        if(level==null)return java.util.List.of();
        var pages=new java.util.LinkedHashSet<Page>();
        for(var h:level.getRecipeManager().getAllRecipesFor(Brew.TYPE))
            for(int i=0;i<h.value().inputs().size();i+=COUNT)pages.add(new Page(h.value(),i));
        return java.util.List.copyOf(pages);
    }
    @Override public void registerRecipes(IRecipeRegistration r){
        indexed.clear();shown=pages();
        shown.forEach(page->indexed.put(page,page));
        if(!shown.isEmpty())r.addRecipes(TYPE,shown);
        r.addItemStackInfo(new ItemStack(Kettles.rod),Component.translatable("cauldron_upgrade.kettle.instructions"));
    }
    @Override public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime){
        net.chenksi.cauldronupgrade.neuresearch.EditorClient.brewingChanged=()->{
            var next=pages();
            if(next.equals(shown))return;
            var manager=runtime.getRecipeManager();
            var hide=shown.stream().filter(p->!next.contains(p)).toList();
            var restore=next.stream().filter(p->!shown.contains(p)&&indexed.containsKey(p)).map(indexed::get).toList();
            var add=next.stream().filter(p->!indexed.containsKey(p)).toList();
            if(!hide.isEmpty())manager.hideRecipes(TYPE,hide);
            if(!restore.isEmpty())manager.unhideRecipes(TYPE,restore);
            if(!add.isEmpty())manager.addRecipes(TYPE,add);
            add.forEach(page->indexed.put(page,page));
            shown=next.stream().map(indexed::get).toList();
        };
    }
    @Override public void onRuntimeUnavailable(){
        net.chenksi.cauldronupgrade.neuresearch.EditorClient.brewingChanged=()->{};
        shown=java.util.List.of();indexed.clear();
    }
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration r){
        r.addRecipeCatalyst(new ItemStack(Items.CAULDRON),TYPE);
        r.addRecipeCatalyst(new ItemStack(Kettles.rod),TYPE);
    }
    private record Category(IDrawable icon) implements IRecipeCategory<Page>{
        public RecipeType<Page> getRecipeType(){return TYPE;}
        public Component getTitle(){return Component.translatable("cauldron_upgrade.kettle.title");}
        public IDrawable getIcon(){return icon;}
        public int getWidth(){return 168;}
        public int getHeight(){return 128;}
        public void setRecipe(IRecipeLayoutBuilder b,Page page,IFocusGroup focus){
            var recipe=page.brew;
            var items=recipe.inputs();
            for(int i=0;i<COUNT&&i+page.first<items.size();i++)
                b.addInputSlot(5+i%6*28,22+i/6*26).addItemStack(items.get(page.first+i).example()).setStandardSlotBackground();
            b.addInputSlot(4,107).addItemStack(new ItemStack(Items.WATER_BUCKET)).setStandardSlotBackground();
            b.addSlot(RecipeIngredientRole.CATALYST,34,107).addItemStack(new ItemStack(Kettles.rod)).setStandardSlotBackground();
            if(recipe.powder()>0)b.addInputSlot(57,107).addItemStack(new ItemStack(Items.BLAZE_POWDER,recipe.powder())).setStandardSlotBackground();
            b.addOutputSlot(123,107).addItemStack(Mixture.potion(recipe.result().potion())).setStandardSlotBackground();
            b.addOutputSlot(146,107).addItemStack(Mixture.brew(recipe.result().potion()).bucket()).setStandardSlotBackground();
        }
        public void draw(Page page,IRecipeSlotsView slots,GuiGraphics g,double x,double y){
            var font=Minecraft.getInstance().font;
            g.drawString(font,Component.translatable("cauldron_upgrade.kettle.order"),2,1,0x474047,false);
            for(int i=0;i<COUNT&&i+page.first<page.brew.inputs().size();i++)
                g.drawString(font,""+(i+1+page.first),6+i%6*28,12+i/6*26,0x74532b,false);
            g.drawString(font,"+",23,111,0x444444,false);
            g.drawString(font,"5 s →",82,111,0x444444,false);
            g.fill(2,96,166,97,0x88696059);
        }
    }
}
