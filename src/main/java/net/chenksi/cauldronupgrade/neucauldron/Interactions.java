package net.chenksi.cauldronupgrade.neucauldron;

import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static net.chenksi.cauldronupgrade.neucauldron.Vessel.*;

public final class Interactions {
    private static final int[] DYE_RGB={0xf9fffe,0xf9801d,0xc74ebd,0x3ab3da,0xfed83d,0x80c71f,0xf38baa,0x474f52,
        0x9d9d97,0x169c9c,0x8932b8,0x3c44aa,0x835432,0x5e7c16,0xb02e26,0x1d1d21};
    private static void give(Player p,InteractionHand h,ItemStack out){
        p.setItemInHand(h,ItemUtils.createFilledResult(p.getItemInHand(h),p,out));
    }
    private static void sound(Level w,BlockPos p,SoundEvent s){
        w.playSound(null,p,s,SoundSource.BLOCKS,1,1);
    }
    static boolean plain(BlockState s){return s.is(Blocks.WATER_CAULDRON);}
    public static boolean interact(BlockState s,Level w,BlockPos pos,Player p,InteractionHand hand){
        boolean empty=s.is(Blocks.CAULDRON),water=plain(s),special=s.is(Kettles.basin);
        if(!empty&&!water&&!special)return false;
        ItemStack held=p.getItemInHand(hand);
        if(held.isEmpty()||held.is(Kettles.rod))return false;
        Vessel v=special&&w.getBlockEntity(pos) instanceof Vessel tile?tile:null;
        if(special&&(v==null||v.brewing()||v.liquid==null)){
            return held.getItem() instanceof BucketItem||held.is(Items.GLASS_BOTTLE)||held.is(Items.POTION)||held.getItem() instanceof DyeItem;
        }
        Mixture old=v==null?null:v.liquid;
        int amount=v!=null?v.units:water?s.getValue(LayeredCauldronBlock.LEVEL)*BOTTLE:0;
        if(held.has(DataComponents.DYE)&&(water||old!=null&&old.dyed())){
            if(!w.isClientSide()){
                int rgb=DYE_RGB[held.get(DataComponents.DYE).getId()]&0xffffff;
                put(w,pos,Mixture.dyed(old==null?rgb:Mixture.mix(old.dye(),rgb)),amount);
                held.consume(1,p);
                sound(w,pos,SoundEvents.DYE_USE);
            }
            return true;
        }
        if(held.is(Items.SPLASH_POTION)||held.is(Items.LINGERING_POTION))return true;
        Mixture next=Mixture.read(held);
        if(next!=null){
            boolean bottle=held.is(Items.POTION);
            if(w.isClientSide())return true;
            boolean bad=water&&!next.dyed()||old!=null&&(old.dyed()!=next.dyed()
                ||!old.dyed()&&!Mixture.same(old.contents(),next.contents()));
            if(bad){
                Brewing.burst((ServerLevel)w,pos,false);
            }else{
                int plus=bottle?BOTTLE:FULL;
                if(amount+plus>FULL)return true;
                if(next.dyed()&&old!=null)next=Mixture.dyed(Mixture.mix(old.dye(),next.dye()));
                put(w,pos,next,amount+plus);
                sound(w,pos,bottle?SoundEvents.BOTTLE_EMPTY:SoundEvents.BUCKET_EMPTY);
            }
            give(p,hand,new ItemStack(bottle?Items.GLASS_BOTTLE:Items.BUCKET));
            return true;
        }
        if(old==null)return false;
        if(held.is(Items.GLASS_BOTTLE)||held.is(Items.BUCKET)){
            boolean bottle=held.is(Items.GLASS_BOTTLE);
            int needed=bottle?BOTTLE:FULL;
            if(!w.isClientSide()&&amount>=needed){
                give(p,hand,bottle?old.bottle():old.bucket());
                put(w,pos,old,amount-needed);
                sound(w,pos,bottle?SoundEvents.BOTTLE_FILL:SoundEvents.BUCKET_FILL);
            }
            return true;
        }
        if(held.is(Items.POTION)){
            if(!w.isClientSide()){
                if(!old.dyed())Brewing.burst((ServerLevel)w,pos,false);
                else if(amount+BOTTLE<=FULL)put(w,pos,old,amount+BOTTLE);
                else return true;
                give(p,hand,new ItemStack(Items.GLASS_BOTTLE));
            }
            return true;
        }
        if(!old.dyed()&&held.is(Items.ARROW)){
            int n=Math.min(amount/ARROW,held.getCount());
            if(!w.isClientSide()&&n>0){
                ItemStack arrows=new ItemStack(Items.TIPPED_ARROW,n);
                arrows.set(DataComponents.POTION_CONTENTS,old.contents());
                if(old.contents().potion().isEmpty())arrows.set(DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.translatable("cauldron_upgrade.kettle.arrow",old.name()));
                held.consume(n,p);
                if(held.isEmpty())p.setItemInHand(hand,arrows);
                else if(!p.addItem(arrows))p.drop(arrows,false,net.minecraft.util.Prediction.SERVER_ONLY);
                put(w,pos,old,amount-ARROW*n);
                sound(w,pos,SoundEvents.BOTTLE_FILL);
            }
            return true;
        }
        if(old.dyed()&&held.is(ItemTags.CAULDRON_CAN_REMOVE_DYE)){
            if(!w.isClientSide()&&amount>=LEATHER&&!held.has(DataComponents.DYED_COLOR)){
                held.set(DataComponents.DYED_COLOR,new DyedItemColor(old.dye()));
                put(w,pos,old,amount-LEATHER);
                sound(w,pos,SoundEvents.DYE_USE);
            }
            return true;
        }
        return held.getItem() instanceof BucketItem;
    }
}
