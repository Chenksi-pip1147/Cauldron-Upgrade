package net.chenksi.cauldronupgrade.neuclient;

import java.util.*;
import net.chenksi.cauldronupgrade.neucauldron.CauldronRules;
import net.chenksi.cauldronupgrade.config.CauldronConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;

public final class CauldronOptions extends Screen {
    private static final String KEY=CauldronConfig.EXT;
    private static final String[] FIELDS={"trigger","minimum","maximum","batch"};
    private final Screen parent;
    private boolean all=CauldronConfig.requestedSpill();
    private boolean iron;
    private List<String> blocked=CauldronConfig.requestedBlocked();
    private final String[] draft=new String[4];
    private final EditBox[] fields=new EditBox[4];
    private int x,y,w;
    private Button done;
    public CauldronOptions(Screen parent){
        super(Component.translatable(KEY));
        this.parent=parent;
        fill(CauldronConfig.requestedRules());
    }
    private void fill(CauldronRules rules){
        draft[0]=String.valueOf(rules.trigger());
        draft[1]=String.valueOf(rules.minimum());
        draft[2]=rules.maximum()==null?"":String.valueOf(rules.maximum());
        draft[3]=String.valueOf(rules.batch());
        iron=rules.dropIron();
    }
    static MutableComponent text(String key,Object... args){
        return Component.translatable(KEY+"."+key,args);
    }
    private Component toggle(String key,boolean on){
        return text(key).append("  ").append(Component.translatable(on?"options.on":"options.off"));
    }
    private CauldronRules values(){
        if(draft[0].isEmpty()||draft[1].isEmpty()||draft[3].isEmpty())return null;
        int min=Integer.parseInt(draft[1]);
        Integer max=draft[2].isEmpty()?null:Integer.valueOf(draft[2]);
        if(max!=null&&max<min)return null;
        return new CauldronRules(Integer.parseInt(draft[0]),min,max,Integer.parseInt(draft[3]),iron);
    }
    private void validateDraft(){
        boolean inverted=!draft[1].isEmpty()&&!draft[2].isEmpty()
            &&Integer.parseInt(draft[1])>Integer.parseInt(draft[2]);
        for(int i=0;i<fields.length;i++){
            boolean error=i!=2&&draft[i].isEmpty()||inverted&&(i==1||i==2);
            fields[i].setTextColor(error?0xff7777:0xffffff);
        }
        done.active=values()!=null;
    }
    private void changeAll(){
        if(all){all=false;rebuildWidgets();return;}
        minecraft.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(yes->{
            all=yes;minecraft.setScreen(this);
        },text("warning"),text("warningText")));
    }
    @Override protected void init(){
        w=Math.min(354,width-24);x=(width-w)/2;y=Math.max(19,(height-175)/2);
        addRenderableWidget(Button.builder(toggle("all",all),b->changeAll())
            .bounds(x+8,y,w-36,20).tooltip(Tooltip.create(text("all.tooltip"))).build());
        // Vanilla fluids can be excluded even when the optional third-party spills are off.
        addRenderableWidget(Button.builder(Component.literal("…"),b->
            minecraft.setScreen(new SpillFilterScreen(this,blocked,ids->blocked=ids)))
            .bounds(x+w-24,y,24,20).tooltip(Tooltip.create(text("manage",blocked.size()))).build());
        for(int i=0;i<FIELDS.length;i++){
            int index=i;
            var box=new EditBox(font,x+w-60,y+25+i*22,44,18,text(FIELDS[i]));
            // Use a filter rather than truncating pasted numbers such as 1000 to 100.
            box.setFilter(CauldronRules::editable);
            box.setValue(draft[i]);
            if(i==2)box.setHint(text("fixed").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x91a6b5)));
            box.setTooltip(Tooltip.create(text(FIELDS[i]+".tooltip")));
            box.setResponder(value->{draft[index]=value;validateDraft();});
            fields[i]=addRenderableWidget(box);
        }
        addRenderableWidget(Button.builder(toggle("iron",iron),b->{
            iron=!iron;b.setMessage(toggle("iron",iron));
        }).bounds(x+8,y+114,w-8,20).tooltip(Tooltip.create(text("iron.tooltip"))).build());
        int part=(w-8)/3;
        done=addRenderableWidget(Button.builder(CommonComponents.GUI_DONE,b->{
            var rules=values();
            if(rules==null)return;
            CauldronConfig.save(all,rules,blocked);
            onClose();
        }).bounds(x,y+156,part,20).build());
        addRenderableWidget(Button.builder(Component.translatable("controls.reset"),b->{
            fill(CauldronRules.DEFAULTS);all=false;blocked=List.of();rebuildWidgets();
        }).bounds(x+part+4,y+156,part,20).tooltip(Tooltip.create(text("reset"))).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL,b->onClose())
            .bounds(x+w-part,y+156,part,20).build());
        validateDraft();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);super.render(g,mx,my,partial);
        g.drawCenteredString(font,title,width/2,y-17,0xffffff);
        int color=0xffffff;
        for(int i=0;i<FIELDS.length;i++){
            int top=y+25+i*22;
            g.drawString(font,text(FIELDS[i]),x+10,top+5,color);
            g.drawString(font,"%",x+w-12,top+5,color);
            if(mx>=x+8&&mx<x+w-62&&my>=top&&my<top+18)
                setTooltipForNextRenderPass(text(FIELDS[i]+".tooltip"));
        }
        boolean invalid=!done.active;
        g.drawCenteredString(font,text(invalid?"range":"restart"),width/2,y+141,invalid?0xff7777:0xffcc76);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
}
