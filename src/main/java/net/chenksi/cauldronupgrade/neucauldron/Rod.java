package net.chenksi.cauldronupgrade.neucauldron;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class Rod extends Item {
    static final String KEY="cu_blaze_powder";
    public static final int TIME=100;
    Rod(){super(new Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM,net.chenksi.cauldronupgrade.CauldronUpgrade.id("brewing_rod"))).stacksTo(1));}
    public static int fuel(ItemStack stack){
        return Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getIntOr(KEY,0),0,9);
    }
    static void set(ItemStack stack,int n){CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putInt(KEY,n));}
    @Override public boolean isBarVisible(ItemStack s){return true;}
    @Override public int getBarWidth(ItemStack s){return Math.round(13f*fuel(s)/9);}
    @Override public int getBarColor(ItemStack s){return 0xffaa23;}
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,net.minecraft.world.item.component.TooltipDisplay display,java.util.function.Consumer<Component> tip,TooltipFlag flag){
        tip.accept(Component.translatable("cauldron_upgrade.kettle.fuel",fuel(s)).withColor(0xffbd60));
    }
    @Override public int getUseDuration(ItemStack stack,LivingEntity entity){return TIME;}
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack){return ItemUseAnimation.NONE;}
    public static Vessel target(Player p){
        if(p.pick(p.blockInteractionRange(),1,false) instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK
            &&p.level().getBlockEntity(hit.getBlockPos()) instanceof Vessel v)return v;
        return null;
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        Level level=ctx.getLevel();
        Player p=ctx.getPlayer();
        if(p==null||!(level.getBlockEntity(ctx.getClickedPos()) instanceof Vessel v)
            ||!v.brewing())return InteractionResult.PASS;
        if(level.isClientSide()){
            var recipe=v.find();
            if(recipe==null||fuel(ctx.getItemInHand())<recipe.powder()||v.progress()>0)
                return InteractionResult.SUCCESS;
        }else{
            var recipe=v.find();
            if(recipe==null||fuel(ctx.getItemInHand())<recipe.powder()||v.owner!=null){
                String key=recipe==null?"incomplete":v.owner!=null?"busy":"low";
                p.sendOverlayMessage(Component.translatable("cauldron_upgrade.kettle."+key,recipe==null?0:recipe.powder()));
                return InteractionResult.FAIL;
            }
            v.active=recipe;
            v.owner=p.getUUID();
            v.lastStir=level.getGameTime();
            v.sync();
        }
        p.startUsingItem(ctx.getHand());
        return InteractionResult.SUCCESS;
    }
    @Override public void onUseTick(Level level,LivingEntity user,ItemStack stack,int remaining){
        if(level.isClientSide()||!(user instanceof Player p))return;
        Vessel v=target(p);
        if(v==null||!p.getUUID().equals(v.owner)||v.active==null||v.find()!=v.active
            ||v.progress!=TIME-remaining||fuel(stack)<v.active.powder()){
            p.stopUsingItem();return;
        }
        v.lastStir=level.getGameTime();
        if(++v.progress%10==0){
            level.playSound(null,v.getBlockPos(),SoundEvents.BREWING_STAND_BREW,SoundSource.BLOCKS,.4f,1+v.progress*.005f);
        }
        if(v.progress%2==0)v.sync();
    }
    @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity user){
        if(!level.isClientSide()&&user instanceof Player p){
            Vessel v=target(p);
            if(v!=null&&p.getUUID().equals(v.owner)&&v.progress==TIME&&v.active!=null
                &&v.find()==v.active&&fuel(stack)>=v.active.powder()){
                set(stack,fuel(stack)-v.active.powder());
                Vessel.put(level,v.getBlockPos(),Mixture.brew(v.active.result().potion()),Vessel.FULL);
                level.playSound(null,v.getBlockPos(),SoundEvents.BOTTLE_FILL,SoundSource.BLOCKS,1,1.2f);
            }
        }
        return stack;
    }
    @Override public boolean releaseUsing(ItemStack stack,Level level,LivingEntity user,int remaining){
        if(!level.isClientSide()&&user instanceof Player p){
            var v=target(p);
            if(v!=null&&p.getUUID().equals(v.owner))v.stop();
        }
        return false;
    }
    public static final class Recharge extends CustomRecipe {
        static final RecipeSerializer<Recharge> SERIALIZER=new RecipeSerializer<>(
            com.mojang.serialization.MapCodec.unit(Recharge::new),net.minecraft.network.codec.StreamCodec.unit(new Recharge()));
        Recharge(){}

        // Untrimmed menus and trimmed recipe inputs have the same row-major order.
        // Never mutate an input during a recipe lookup or a result preview.
        public record Plan(int rodSlot,int charge,int[] costs) {
            public void consume(java.util.function.BiConsumer<Integer,Integer> remove) {
                remove.accept(rodSlot,1);
                for(int i=0;i<costs.length;i++)
                    if(i!=rodSlot&&costs[i]>0)remove.accept(i,costs[i]);
            }
        }

        public static Plan plan(List<ItemStack> slots){
            int index=-1;
            for(int i=0;i<slots.size();i++){
                ItemStack stack=slots.get(i);
                if(stack.isEmpty())continue;
                if(!stack.is(Items.BLAZE_POWDER)){
                    if(index!=-1||!stack.is(Kettles.rod)||stack.getCount()!=1)return null;
                    index=i;
                }
            }
            if(index<0)return null;
            int start=fuel(slots.get(index));
            if(start==9)return null;
            int total=start;
            int[] costs=new int[slots.size()];
            costs[index]=1;
            for(int i=0;i<slots.size()&&total<9;i++){
                if(i==index)continue;
                costs[i]=Math.min(9-total,slots.get(i).getCount());
                total+=costs[i];
            }
            return total>start?new Plan(index,total,costs):null;
        }

        @Override public boolean matches(CraftingInput grid,Level level){
            return plan(grid.items())!=null;
        }
        @Override public ItemStack assemble(CraftingInput grid){
            Plan p=plan(grid.items());
            if(p==null)return ItemStack.EMPTY;
            ItemStack rod=grid.getItem(p.rodSlot()).copyWithCount(1);
            set(rod,p.charge());
            return rod;
        }
        @Override public RecipeSerializer<Recharge> getSerializer(){return SERIALIZER;}
    }
}
