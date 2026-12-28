package net.chenksi.cauldronupgrade.neuresearch;

import java.util.*;
import net.chenksi.cauldronupgrade.neurecipe.StackRule;
import java.util.function.*;
import net.chenksi.cauldronupgrade.client.gui.TitleScroll;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.network.PacketDistributor;
import com.mojang.blaze3d.platform.InputConstants;
import static java.lang.Math.*;
import static net.chenksi.cauldronupgrade.neuresearch.BrewStore.*;

final class BrewScreen extends Screen implements MenuAccess<BrewMenu> {
    private static final int INK=0xff101b25,PANEL=0xff192c39,LINE=0xff365262,WHITE=0xffedf2ec,
        DIM=0xffa1b9c8,GOLD=0xffffd588,AQUA=0xff83ecdc,RED=0xffff9c89;
    private final BrewMenu menu;
    private final TitleScroll scroll=new TitleScroll();
    private record Hit(int x,int y,int w,int h,IntConsumer action){}
    private final List<Hit> hits=new ArrayList<>();
    private final List<Part> items=new ArrayList<>();
    private final List<String> filtered=new ArrayList<>();
    private final List<Effect> effects=new ArrayList<>();
    private final Map<String,String> names=new HashMap<>();
    private Snapshot snap;
    private boolean draft,effectTab,picker,waiting;
    private String existing="",name="",fuel="1",search="",filter="",notice="",selection="",duration="",level="";
    private String question="",detail="";
    private Runnable confirmed;
    private int x,y,w,h,bottom,top,mx,my,offset,listOffset,draftOffset,editing;
    private GuiGraphicsExtractor g;

    BrewScreen(BrewMenu menu,Inventory inv,Component title){super(title);this.menu=menu;}
    @Override public BrewMenu getMenu(){return menu;}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){if(minecraft.player!=null)menu.removed(minecraft.player);}
    private void closeMenu(){
        if(minecraft.player!=null&&minecraft.player.containerMenu==menu)minecraft.player.closeContainer();
        else super.onClose();
    }
    @Override public void onClose(){
        if(waiting){closeMenu();return;}
        if(confirmed!=null){confirmed=null;layout();}
        else if(picker){picker=false;offset=draftOffset;notice="";layout();}
        else if(draft){
            if(dirty())ask("discard",name,this::library);
            else library();
        }else closeMenu();
    }
    @Override protected void init(){
        w=min(550,width-20);h=min(368,height-14);x=(width-w)/2;y=(height-h)/2;
        bottom=y+h-25;layout();
    }
    private static String t(String key,Object...args){return BrewEditor.msg(key,args).getString();}
    private static int num(String v){try{return Integer.parseInt(v);}catch(NumberFormatException e){return -1;}}
    private Entry entry(){return new Entry(List.copyOf(items),num(fuel),List.copyOf(effects));}
    private boolean dirty(){
        return existing.isEmpty()?(!items.isEmpty()||!effects.isEmpty()||!name.isEmpty()||!fuel.equals("1")):
            !entry().equals(snap.rows().get(existing));
    }
    private void library(){
        draft=picker=false;confirmed=null;offset=listOffset;notice="";layout();
    }
    void accept(Reply reply){
        waiting=false;confirmed=null;
        if(reply.snapshot()!=null){
            Snapshot previous=snap;
            snap=reply.snapshot();
            // A teammate's save or a resource reload must not discard the local draft.
            if(draft&&previous!=null&&("open".equals(reply.status())||"stale".equals(reply.status()))){
                if(!existing.isEmpty()&&!Objects.equals(previous.rows().get(existing),snap.rows().get(existing))){
                    existing=name="";notice=t("conflict");
                }else notice=t("retry");
                layout();return;
            }
            if(!draft)listOffset=offset;
            if("saved".equals(reply.status())){search="";listOffset=0;}
            library();
        }
        notice=reply.status().equals("open")?"":t(reply.status());
        layout();
    }
    private void send(String op,String id,Entry value){
        waiting=true;confirmed=null;layout();
        EditorNetwork.send(menu.containerId,new Request(snap.version(),op,id,value),f->net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(f));
    }
    private void save(){
        if(items.isEmpty()||effects.isEmpty()||num(fuel)<0||num(fuel)>9){notice=t("required");return;}
        if(existing.isEmpty()){
            try{send("add",qualify(name),entry());}catch(IllegalArgumentException|net.minecraft.IdentifierException e){notice=t("bad_id");}
        }else send("edit",existing,entry());
    }
    private void edit(String id){
        existing=name=id;previews.clear();items.clear();effects.clear();fuel="1";
        if(!id.isEmpty()){
            Entry r=snap.rows().get(id);items.addAll(r.ingredients());effects.addAll(r.effects());fuel=""+r.powder();
        }
        draft=true;effectTab=false;notice="";listOffset=offset;offset=0;layout();
    }
    private void ask(String key,String desc,Runnable action){confirmed=action;question=t(key);detail=desc;layout();}
    private final Map<Part,StackRule> previews=new HashMap<>();
    private StackRule rule(Part part){
        return previews.computeIfAbsent(part,k->StackRule.read(k.id(),k.components(),minecraft.player.registryAccess()));
    }
    private void pick(int index){
        if(!effectTab){
            var initial=index<0?null:rule(items.get(index));
            StackPicker.open(initial==null?ItemStack.EMPTY:initial.example(),
                initial==null?net.minecraft.core.component.DataComponentPatch.EMPTY:initial.patch(),
                false,"",slot->true,(selected,slot)->{
                    var part=new Part(selected.id(),StackRule.json(selected.patch(),minecraft.player.registryAccess()));
                    if(index<0){items.add(part);offset=Integer.MAX_VALUE;}else items.set(index,part);
                    notice="";layout();
                });
            return;
        }
        draftOffset=offset;editing=index;picker=true;selection=filter=notice="";offset=0;
        duration="1";level="1";
        if(index>=0){
            var e=effects.get(index);selection=e.id();duration=""+e.duration();level=""+(e.amplifier()+1);
        }
        layout();
    }
    private void insert(){
        if(selection.isEmpty()){notice=t("choose");return;}
        int tick=duration.isEmpty()?1:num(duration),lvl=num(level);
        if(effectTab){
            if(tick<=0||lvl<=0||lvl>256){notice=t("numbers");return;}
            var e=new Effect(selection,tick,lvl-1);
            if(editing<0)effects.add(e);else effects.set(editing,e);
        }
        picker=false;notice="";offset=editing<0?Integer.MAX_VALUE:draftOffset;layout();
    }
    private EditBox field(int xx,int yy,int ww,String label,String value,int length,Consumer<String> change){
        var box=new EditBox(font,xx,yy,ww,17,Component.literal(label));
        box.setHint(Component.literal(label).withColor(0x829aa8));box.setMaxLength(length);

        box.setValue(value);
        var accepted=new String[]{value};
        box.setResponder(v->{
            if(length<=10&&!v.matches("[0-9]*")){box.setValue(accepted[0]);return;}
            accepted[0]=v;notice="";change.accept(v);
        });
        addRenderableWidget(box);return box;
    }
    private String display(String id,boolean effect){
        return names.computeIfAbsent((effect?"e":"i")+id,key->{
            var loc=Identifier.parse(id);
            if(effect)return BuiltInRegistries.MOB_EFFECT.getOptional(loc).map(v->v.getDisplayName().getString()).orElse(id);
            return BuiltInRegistries.ITEM.getOptional(loc).map(v->new ItemStack(v).getHoverName().getString()).orElse(id);
        });
    }
    private boolean match(String id,boolean effect,String query){
        return id.contains(query)||display(id,effect).toLowerCase(Locale.ROOT).contains(query);
    }
    private void results(){
        filtered.clear();
        String q=(picker?filter:search).strip().toLowerCase(Locale.ROOT);
        if(picker){
            var keys=effectTab?BuiltInRegistries.MOB_EFFECT.keySet():BuiltInRegistries.ITEM.keySet();
            for(var k:keys){
                String id=k.toString();
                if(!id.equals("minecraft:air")&&match(id,effectTab,q))filtered.add(id);
            }
            Collections.sort(filtered);
        }else{
            var keys=new TreeSet<>(snap.rows().keySet());keys.addAll(snap.pending().keySet());
            for(String id:keys){
                var r=snap.rows().get(id);
                if(id.contains(q)||r!=null&&(r.effects().stream().anyMatch(e->match(e.id(),true,q))
                    ||r.ingredients().stream().anyMatch(i->match(i.id(),false,q))))filtered.add(id);
            }
        }
    }
    private void layout(){
        hits.clear();setFocused(null);clearWidgets();
        if(confirmed!=null||snap==null||waiting)return;
        top=y+46;
        if(!draft||picker){
            var searchBox=field(x,y+23,picker?w:w-74,t(picker?"filter":"search"),picker?filter:search,220,v->{
                if(picker)filter=v;else search=v;
                offset=0;results();
            });
            if(picker){
                setInitialFocus(searchBox);
                if(effectTab){
                    field(x+w-173,top,83,t("duration"),duration,10,v->duration=v);
                    field(x+w-36,top,36,t("level"),level,3,v->level=v);
                    top+=22;
                }
            }
            results();
        }else{
            if(existing.isEmpty())setInitialFocus(field(x+18,y+23,w-112,t("id"),name,210,v->name=v));
            field(x+w-26,y+23,26,t("fuel"),fuel,1,v->fuel=v);
            top+=24;
        }
    }
    private void text(String s,int xx,int yy,int width,int color){scroll.draw(g,font,s,xx,yy,width,color);}
    private void center(String s,int xx,int yy,int width,int color){
        int shift=max(0,(width-font.width(s))/2);
        text(s,xx+shift,yy,width-shift,color);
    }
    private void panel(int xx,int yy,int width,int height,int color,int border){
        g.fill(xx,yy,xx+width,yy+height,border);
        g.fill(xx+1,yy+1,xx+width-1,yy+height-1,color);
    }
    private void hit(int xx,int yy,int ww,int hh,boolean active,IntConsumer press){
        boolean over=mx>=xx&&mx<xx+ww&&my>=yy&&my<yy+hh;
        panel(xx,yy,ww,hh,active?0xff214946:over?0xff2b4151:PANEL,over?GOLD:active?AQUA:LINE);
        hits.add(new Hit(xx,yy,ww,hh,press));
    }
    private void button(int xx,int yy,int ww,String label,int color,Runnable click){
        hit(xx,yy,ww,19,color==AQUA,b->{if(b==0)click.run();});
        center(label,xx+3,yy+5,ww-6,color);
    }
    private void icon(String id,boolean effect,int xx,int yy){
        var loc=Identifier.parse(id);
        if(!effect)g.item(new ItemStack(BuiltInRegistries.ITEM.getValue(loc)),xx,yy);
        else BuiltInRegistries.MOB_EFFECT.get(loc).ifPresent(holder->
            g.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED,loc.withPrefix("mob_effect/"),xx,yy,16,16));
    }
    private String describe(Effect e){
        int seconds=e.duration()/20;
        String d=seconds/60+":"+String.format(Locale.ROOT,"%02d",seconds%60);
        return display(e.id(),true)+"  "+(e.amplifier()+1)+"   ·   "+e.duration()+" t  ("+d+")";
    }
    private void drawLibrary(int i,int yy){
        String id=filtered.get(i),state=snap.pending().get(id);
        Entry r=snap.rows().get(id);
        int size=w-(state!=null?52:0)-(r==null?0:49);
        hit(x,yy,size,27,false,b->{if(r!=null){if(b==0)edit(id);else if(b==1)delete(id);}});
        if(r!=null){
            Effect e=r.effects().getFirst();
            icon(e.id(),true,x+5,yy+5);
            text(describe(e)+(r.effects().size()>1?"  +"+(r.effects().size()-1):""),x+26,yy+4,size-59,WHITE);
            g.item(new ItemStack(Items.BLAZE_POWDER),x+size-32,yy+5);
            text(""+r.powder(),x+size-13,yy+9,10,GOLD);
        }else text(t("deleted"),x+7,yy+4,size-12,RED);
        text((state!=null&&r!=null?t(state)+" · ":"")+id,x+(r==null?7:26),yy+15,size-33,state==null?DIM:GOLD);
        if(state!=null)button(x+size+3,yy+4,49,t("undo"),GOLD,()->ask("revert",id,()->send("undo",id,null)));
        if(r!=null)button(x+w-46,yy+4,46,t("delete"),RED,()->delete(id));
    }
    private void delete(String id){ask("confirm_delete",id,()->send("remove",id,null));}
    private void drawPicker(int i,int yy){
        String id=filtered.get(i);
        hit(x,yy,w,23,selection.equals(id),b->{if(b==0){selection=id;notice="";}});
        icon(id,effectTab,x+5,yy+3);
        text(display(id,effectTab),x+26,yy+7,w/2-30,selection.equals(id)?AQUA:WHITE);
        text(id,x+w/2,yy+7,w-w/2-5,DIM);
    }
    private List<?> active(){return effectTab?effects:items;}
    private void move(int from,int to){
        if(to<0||to>=active().size())return;
        Collections.swap(active(),from,to);
        offset=Math.clamp(offset,max(0,to-capacity()+1),to);notice="";
    }
    private void drawDraft(int i,int yy){
        String id=effectTab?effects.get(i).id():items.get(i).id();
        int size=w-76;
        hit(x,yy,size,24,false,b->{if(b==0)pick(i);});
        text(""+(i+1),x+5,yy+8,19,GOLD);
        String label;
        if(effectTab){icon(id,true,x+26,yy+4);label=describe(effects.get(i));}
        else{
            var ingredient=items.get(i);
            ItemStack sample=rule(ingredient).example();
            label=(ingredient.components().isEmpty()?"":"◆ ")+sample.getHoverName().getString();
            g.item(sample,x+26,yy+4);
            if(!ingredient.components().isEmpty()&&mx>=x&&mx<x+size&&my>=yy&&my<yy+24)
                g.setTooltipForNextFrame(Component.literal(ingredient.components().toString()),mx,my);
        }
        text(label,x+47,yy+3,size-50,WHITE);
        text(id,x+47,yy+13,size-50,DIM);
        button(x+w-73,yy+2,22,"↑",i==0?LINE:GOLD,()->move(i,i-1));
        button(x+w-48,yy+2,22,"↓",i+1==active().size()?LINE:GOLD,()->move(i,i+1));
        button(x+w-23,yy+2,23,"−",RED,()->{active().remove(i);notice="";});
    }
    private int stride(){return picker?25:draft?26:29;}
    private int count(){return draft&&!picker?active().size():filtered.size();}
    private int capacity(){return max(1,(bottom-40-top)/stride());}
    private void tab(boolean effect){effectTab=effect;offset=0;notice="";hits.clear();}
    @Override public void extractBackground(GuiGraphicsExtractor gui){
        int xx=gui.mouseX(),yy=gui.mouseY();
        g=gui;mx=xx;my=yy;hits.clear();scroll.begin();
        g.fill(0,0,width,height,0xad07111b);
        panel(x-5,y-4,w+10,h+8,INK,0xffbc985b);
        g.fill(x-2,y-1,x+w+2,y+18,0xff233847);
        text(title.getString(),x+3,y+5,w-122,GOLD);
        if(snap!=null)center(t(snap.project()?"project":"world")+" · "+t("pending",snap.pending().size()),x+w-120,y+5,118,AQUA);
        if(snap==null||waiting){
            center(notice.isEmpty()||waiting?t("busy"):notice,x,y+h/2,w,WHITE);
            if(!waiting)button(x+w/2-40,bottom,80,t("close"),WHITE,this::closeMenu);
            return;
        }
        if(confirmed!=null){
            center(question,x,y+h/2-25,w,GOLD);center(detail,x,y+h/2-5,w,WHITE);
            button(x+w/2-100,y+h/2+20,95,t("back"),WHITE,this::onClose);
            button(x+w/2+5,y+h/2+20,95,t("confirm"),RED,()->confirmed.run());
            return;
        }
        String hint;
        if(!draft){
            button(x+w-70,y+22,70,t("add"),AQUA,()->edit(""));
            button(x,bottom,70,t("close"),WHITE,this::closeMenu);
            button(x+w-123,bottom,123,"/srlreload",AQUA,()->{
                closeMenu();if(minecraft.player!=null)minecraft.player.connection.sendCommand("srlreload");
            });
            hint=t("browse");
        }else if(picker){
            if(effectTab){
                text(t("duration"),x,y+50,w-177,GOLD);
                center(t("level"),x+w-88,y+50,50,GOLD);
            }
            button(x,bottom,63,t("back"),WHITE,this::onClose);
            button(x+w-70,bottom,70,t("apply"),AQUA,this::insert);
            hint=selection.isEmpty()?t("choose"):display(selection,effectTab)+" · "+selection;
        }else{
            text("ID",x,y+28,17,GOLD);
            if(!existing.isEmpty())text(existing,x+18,y+28,w-112,WHITE);
            g.item(new ItemStack(Items.BLAZE_POWDER),x+w-89,y+24);
            center(t("fuel"),x+w-72,y+28,44,GOLD);
            int half=(w-5)/2;
            button(x,y+45,half,t("items",items.size()),effectTab?WHITE:AQUA,()->tab(false));
            button(x+half+5,y+45,half,t("effects",effects.size()),effectTab?AQUA:WHITE,()->tab(true));
            button(x,bottom,57,t("back"),WHITE,this::onClose);
            if(!existing.isEmpty())button(x+61,bottom,72,t("copy"),GOLD,()->{existing=name="";notice="";layout();});
            button(x+w-63,bottom,63,t("save"),AQUA,this::save);
            button(x+w-82,bottom-39,82,t(effectTab?"add_effect":"add_item"),AQUA,()->pick(-1));
            hint=effectTab?t("effect_hint"):t("item_hint");
        }
        int n=count(),page=capacity();
        offset=Math.clamp(offset,0,max(0,n-page));
        for(int j=0;j<page&&j+offset<n;j++){
            int row=top+j*stride(),index=offset+j;
            if(!draft)drawLibrary(index,row);
            else if(picker)drawPicker(index,row);
            else drawDraft(index,row);
        }
        if(n==0)center(t("empty"),x,top+8,w,DIM);
        int bar=bottom-39;
        button(x,bar,24,"‹",offset>0?WHITE:LINE,()->offset=max(0,offset-page));
        center(n==0?"0":(offset+1)+"–"+min(offset+page,n)+" / "+n,x+26,bar+5,87,DIM);
        button(x+115,bar,24,"›",offset+page<n?WHITE:LINE,()->offset+=page);
        text(notice.isEmpty()?hint:notice,x,bottom-15,w,notice.isEmpty()?DIM:GOLD);
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice){
        double xx=event.x(),yy=event.y();int b=event.button();
        for(var hit:hits)if(xx>=hit.x&&xx<hit.x+hit.w&&yy>=hit.y&&yy<hit.y+hit.h){
            hit.action.accept(b);return true;
        }
        return super.mouseClicked(event,twice);
    }
    @Override public boolean mouseScrolled(double xx,double yy,double dx,double dy){
        if(confirmed==null&&!waiting&&snap!=null&&dy!=0){
            offset+=dy<0?1:-1;return true;
        }
        return super.mouseScrolled(xx,yy,dx,dy);
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event){
        int key=event.key(),mods=event.modifiers();
        if(confirmed==null&&draft&&!waiting){
            if(!picker&&event.hasControlDown()&&key==InputConstants.KEY_S){save();return true;}
            if(picker&&key==InputConstants.KEY_RETURN){insert();return true;}
        }
        return super.keyPressed(event);
    }
}
