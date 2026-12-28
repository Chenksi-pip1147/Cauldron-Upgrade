package net.chenksi.cauldronupgrade.neuresearch;

import com.google.gson.*;
import java.util.*;
import java.util.function.*;
import net.chenksi.cauldronupgrade.neurecipe.StackRule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import com.mojang.blaze3d.platform.InputConstants;
import static java.lang.Math.*;

/** A GUI layer preserves the menu, draft, scroll position. */
final class StackPicker extends Screen {
    private static final int GOLD=0xffffcf81,INK=0xff101c24,PANEL=0xff1d303c,AQUA=0xff83ecdc,
        LINE=0xff3e5663,WHITE=0xffeef5f1,DIM=0xffa5c1cf;
    private record Hit(int x,int y,int w,int h,Runnable click){}
    private record Row(Item item,String id,String name){}
    private final List<Hit> hits=new ArrayList<>();
    private final List<Row> all=new ArrayList<>(),found=new ArrayList<>();
    private final boolean output;
    private final String fixed;
    private final BiConsumer<StackRule,Integer> apply;
    private final IntPredicate available;
    private int x,y,w,h,mx,my,top,end,offset,source=-1;
    private boolean bag,enabled;
    private String query="",selected="",patch="{}",error="";
    private ItemStack preview=ItemStack.EMPTY;
    private GuiGraphicsExtractor g;

    static String t(String key){return Component.translatable("cauldron_upgrade.stack_picker."+key).getString();}
    static void open(ItemStack sample,DataComponentPatch rule,boolean output,String fixed,IntPredicate available,
                     BiConsumer<StackRule,Integer> apply){
        var mc=Minecraft.getInstance();
        var layer=new StackPicker(output,fixed,available,apply);
        if(!sample.isEmpty()){
            layer.selected=BuiltInRegistries.ITEM.getKey(sample.getItem()).toString();
            layer.preview=sample.copyWithCount(1);
            layer.enabled=!rule.isEmpty();
            layer.patch=StackRule.json(rule,mc.player.registryAccess()).toString();
        }
        mc.gui.pushScreenLayer(layer);
    }
    private StackPicker(boolean output,String fixed,IntPredicate available,BiConsumer<StackRule,Integer> apply){
        super(Component.translatable("cauldron_upgrade.stack_picker.title"));
        this.output=output;this.fixed=fixed;this.apply=apply;this.available=available;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        if(all.isEmpty()){
            for(var id:BuiltInRegistries.ITEM.keySet()){
                var item=BuiltInRegistries.ITEM.getValue(id);
                if(item!=Items.AIR&&(fixed.isEmpty()||fixed.equals(id.toString())))
                    all.add(new Row(item,id.toString(),new ItemStack(item).getHoverName().getString()));
            }
            all.sort(Comparator.comparing(Row::id));
        }
        w=min(524,width-20);h=min(355,height-14);
        x=(width-w)/2;y=(height-h)/2;
        layout();
    }
    private void filter(){
        String q=query.strip().toLowerCase(Locale.ROOT);
        found.clear();
        for(var row:all)if(row.id.contains(q)||row.name.toLowerCase(Locale.ROOT).contains(q))found.add(row);
    }
    private void layout(){
        hits.clear();setFocused(null);clearWidgets();
        top=y+50;
        end=y+h-51;
        if(enabled){
            int height=min(max(30,min(90,(h-121)/2)),h-(bag?156:130));
            end-=height+6;
            var json=MultiLineEditBox.builder().setX(x+2).setY(end+4).setPlaceholder(Component.literal("{}")).build(font,w-4,height,Component.literal(t("components")));
            json.setCharacterLimit(StackRule.LIMIT);
            json.setValue(patch);json.setValueListener(v->{patch=v;error="";});
            addRenderableWidget(json);
        }
        if(!bag){
            var box=new EditBox(font,x+2,y+26,w-4,18,Component.literal(t("filter")));
            box.setHint(Component.literal(t("filter")).withColor(0x859fab));box.setMaxLength(256);box.setValue(query);
            box.setResponder(v->{query=v;offset=0;filter();});addRenderableWidget(box);setInitialFocus(box);
            filter();
        }else top=y+26;
    }
    private void choose(ItemStack value,int slot){
        try{
            var ops=minecraft.player.registryAccess();
            String text=slot>=0?StackRule.json(value.getComponentsPatch(),ops).toString():"{}";
            selected=BuiltInRegistries.ITEM.getKey(value.getItem()).toString();
            source=slot;preview=value.copyWithCount(1);enabled=slot>=0;patch=text;error="";layout();
        }catch(RuntimeException ex){error=t("bad");}
    }
    private void confirm(){
        if(selected.isEmpty()){error=t("choose");return;}
        StackRule rule;
        try{
            if(!fixed.isEmpty()&&!fixed.equals(selected))throw new IllegalArgumentException();
            if(source>=0){
                var now=minecraft.player.getInventory().getItem(source);
                if(!available.test(source)||!ItemStack.isSameItemSameComponents(preview,now)){
                    error=t("changed");return;
                }
            }
            var obj=enabled?JsonParser.parseString(patch).getAsJsonObject():new JsonObject();
            rule=StackRule.read(selected,obj,minecraft.player.registryAccess());
            StackRule.json(rule.patch(),minecraft.player.registryAccess());
        }catch(RuntimeException ex){error=t("bad");return;}
        onClose();apply.accept(rule,source);
    }
    private void switchTo(boolean inventory){bag=inventory;error="";layout();}
    private boolean hover(int a,int b,int width,int height){
        return mx>=a&&mx<a+width&&my>=b&&my<b+height;
    }
    private void panel(int a,int b,int width,int height,int color,int edge){
        g.fill(a,b,a+width,b+height,edge);g.fill(a+1,b+1,a+width-1,b+height-1,color);
    }
    private void line(String s,int a,int b,int width,int color){
        g.text(font,font.plainSubstrByWidth(s,max(0,width)),a,b,color,false);
        if(font.width(s)>width&&hover(a,b,width,10))g.setTooltipForNextFrame(Component.literal(s),mx,my);
    }
    private boolean hit(int a,int b,int width,int height,boolean selected,Runnable click){
        boolean over=hover(a,b,width,height);
        panel(a,b,width,height,selected?0xff22514c:over?0xff2c4453:PANEL,over?GOLD:selected?AQUA:LINE);
        hits.add(new Hit(a,b,width,height,click));return over;
    }
    private void button(int a,int b,int width,String caption,boolean active,Runnable click){
        hit(a,b,width,19,active,click);
        line(caption,a+max(3,(width-font.width(caption))/2),b+5,width-6,active?AQUA:WHITE);
    }
    private int rows(){return max(1,(end-top)/22);}
    private void list(){
        offset=Math.clamp(offset,0,max(0,found.size()-rows()));
        for(int n=0;n<rows()&&n+offset<found.size();n++){
            var row=found.get(offset+n);
            int b=top+n*22;
            hit(x,b,w-9,21,row.id.equals(selected),()->choose(new ItemStack(row.item),-1));
            g.item(new ItemStack(row.item),x+4,b+2);
            line(row.name,x+26,b+6,w/2-29,WHITE);
            line(row.id,x+w/2,b+6,w/2-14,DIM);
        }
        if(found.isEmpty())line(t("empty"),x+8,top+6,w-16,DIM);
        if(found.size()>rows()){
            int span=end-top,bar=max(7,span*rows()/found.size());
            int start=top+(span-bar)*offset/(found.size()-rows());
            g.fill(x+w-5,top,x+w-1,end,LINE);g.fill(x+w-5,start,x+w-1,start+bar,AQUA);
        }
    }
    private void inventory(){
        int step=max(18,min(27,min((end-top)/4,(w-7)/10)));
        int start=x+(w-10*step-4)/2;
        for(int i=0;i<37;i++){
            int slot=i==36?40:(i+9)%36;
            var item=minecraft.player.getInventory().getItem(slot);
            int a=start+(i==36?9*step+4:i%9*step),b=top+(i==36?3:i/9)*step;
            boolean ok=!item.isEmpty()&&available.test(slot)
                &&(fixed.isEmpty()||fixed.equals(BuiltInRegistries.ITEM.getKey(item.getItem()).toString()));
            boolean over=hit(a,b,step-1,step-1,source==slot,()->{if(ok)choose(item,slot);});
            if(!item.isEmpty()){
                int lx=a+(step-16)/2,ly=b+(step-16)/2;
                g.item(item,lx,ly);g.itemDecorations(font,item,lx,ly);
                if(!ok)g.fill(a,b,a+step-1,b+step-1,0x9f0b1119);
                if(over)g.setTooltipForNextFrame(item.getHoverName().copy().append(ok?"":" · "+t("blocked")),mx,my);
            }
        }
    }
    @Override public void extractBackground(GuiGraphicsExtractor gui){
        int mouseX=gui.mouseX(),mouseY=gui.mouseY();
        g=gui;mx=mouseX;my=mouseY;hits.clear();
        g.fill(0,0,width,height,0xc5060c10);panel(x-5,y-4,w+10,h+8,INK,0xffb69b67);
        button(x,y,67,t("search"),!bag,()->switchTo(false));
        button(x+71,y,67,t("bag"),bag,()->switchTo(true));
        if(!bag){
            int n=rows();
            button(x+w-49,y,23,"‹",false,()->offset=max(0,offset-n));
            button(x+w-24,y,23,"›",false,()->offset+=n);
            line((found.isEmpty()?0:offset+1)+"–"+min(found.size(),offset+n)+" / "+found.size(),x+145,y+6,w-196,DIM);
            list();
        }else{
            line(t("bag_hint"),x+145,y+6,w-149,DIM);inventory();
        }
        int below=y+h-48,space=min(178,w/2);
        button(x,below,space,(enabled?"[×] ":"[ ] ")+t(output?"write":"components"),enabled,()->{
            enabled=!enabled;error="";layout();
        });
        if(!preview.isEmpty())g.item(enabled?preview:new ItemStack(preview.getItem()),x+space+5,below+1);
        line(selected.isBlank()?t("choose"):selected,x+space+25,below+6,w-space-26,GOLD);
        button(x,y+h-22,55,Component.translatable("gui.cancel").getString(),false,this::onClose);
        button(x+w-56,y+h-22,56,Component.translatable("gui.done").getString(),true,this::confirm);
        line(error.isEmpty()?t(enabled?(output?"output":"hint"):"id"):error,x+61,y+h-16,w-122,error.isEmpty()?DIM:0xffff9586);
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice){
        double xx=event.x(),yy=event.y();int b=event.button();
        if(b==0)for(var hit:hits)if(xx>=hit.x&&xx<hit.x+hit.w&&yy>=hit.y&&yy<hit.y+hit.h){
            hit.click.run();return true;
        }
        return super.mouseClicked(event,twice);
    }
    @Override public boolean mouseScrolled(double xx,double yy,double dx,double dy){
        if(!bag&&yy>=top&&yy<end&&dy!=0){offset+=dy<0?1:-1;return true;}
        return super.mouseScrolled(xx,yy,dx,dy);
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event){
        int key=event.key(),mods=event.modifiers();
        if((key==InputConstants.KEY_RETURN||key==InputConstants.KEY_NUMPADENTER)&&!(getFocused() instanceof MultiLineEditBox)){
            if(!bag&&found.size()==1&&selected.isEmpty())choose(new ItemStack(found.getFirst().item),-1);
            else confirm();
            return true;
        }
        return super.keyPressed(event);
    }
}
