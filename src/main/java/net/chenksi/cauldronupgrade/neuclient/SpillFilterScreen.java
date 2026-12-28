package net.chenksi.cauldronupgrade.neuclient;

import java.util.*;
import java.util.function.Consumer;
import net.chenksi.cauldronupgrade.config.CauldronConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import static net.chenksi.cauldronupgrade.neuclient.CauldronOptions.text;

/** Only edits the parent screen's draft. Escape or Cancel discards this visit's changes. */
final class SpillFilterScreen extends Screen {
    private static final int TOP=41,STEP=23;
    private final Screen parent;
    private final Consumer<List<String>> commit;
    private final List<String> rows;
    private final Map<Integer,EditBox> visibleFields=new HashMap<>();
    private final Set<Integer> errors=new HashSet<>();
    private int first,visible,focus=-1;
    private Button done;
    private boolean duplicate;

    SpillFilterScreen(Screen parent,List<String> ids,Consumer<List<String>> commit){
        super(text("blocked"));
        this.parent=parent;
        this.commit=commit;
        rows=new ArrayList<>(ids);
    }
    private int rowY(int row){return TOP+(row-first)*STEP;}
    private void validateRows(){
        errors.clear();duplicate=false;
        Set<String> seen=new HashSet<>();
        for(int i=0;i<rows.size();i++){
            String value=rows.get(i);
            if(CauldronConfig.resolveFluid(value)==null)errors.add(i);
            else if(!seen.add(value)){errors.add(i);duplicate=true;}
        }
        visibleFields.forEach((index,field)->field.setTextColor(errors.contains(index)?0xff7777:0xe0e0e0));
        done.active=errors.isEmpty();
    }
    private void scroll(int to){
        int next=net.minecraft.util.Mth.clamp(to,0,Math.max(0,rows.size()+1-visible));
        if(first!=next){first=next;rebuildWidgets();}
    }
    @Override public boolean mouseScrolled(double x,double y,double dy){
        if(dy==0)return false;
        scroll(first+(dy<0?1:-1));return true;
    }
    private void addRow(int index){
        rows.add(index,"");focus=index;
        rebuildWidgets();
    }
    private void field(int index,int x,int y,int w){
        var box=new EditBox(font,x,y,w,20,text("fluid_id"));
        box.setMaxLength(512);
        // Allow partial resource names while typing. Require a registry match before committing.
        box.setFilter(s->s.matches("[a-z0-9_.-]*(?::[a-z0-9_./-]*)?"));
        box.setHint(Component.literal("minecraft:water").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x8596a8)));
        box.setValue(rows.get(index));
        box.moveCursorToStart();
        box.setResponder(value->{rows.set(index,value);validateRows();});
        visibleFields.put(index,box);
        addRenderableWidget(box);
        if(focus==index)setInitialFocus(box);
    }
    @Override protected void init(){
        visibleFields.clear();
        int w=Math.min(368,width-48),x=(width-w)/2;
        visible=Math.max(1,(height-TOP-48)/STEP);
        first=net.minecraft.util.Mth.clamp(first,0,Math.max(0,rows.size()+1-visible));
        for(int row=first;row<first+visible&&row<=rows.size();row++){
            int index=row,y=rowY(row);
            boolean last=row==rows.size();
            addRenderableWidget(Button.builder(last?text("add_fluid"):Component.literal("+"),b->addRow(index))
                .bounds(x,y,last?w:20,20).tooltip(Tooltip.create(text("add_fluid"))).build());
            if(last)break;
            field(index,x+25,y,w-50);
            addRenderableWidget(Button.builder(Component.literal("-"),b->{rows.remove(index);rebuildWidgets();})
                .bounds(x+w-20,y,20,20).tooltip(Tooltip.create(text("remove_fluid"))).build());
        }
        focus=-1;
        if(rows.size()+1>visible){
            addRenderableWidget(Button.builder(Component.literal("▲"),b->scroll(first-1))
                .bounds(x+w+3,TOP,18,20).build()).active=first>0;
            addRenderableWidget(Button.builder(Component.literal("▼"),b->scroll(first+1))
                .bounds(x+w+3,rowY(first+visible-1),18,20).build()).active=first+visible<=rows.size();
        }
        int bw=(w-8)/3;
        done=addRenderableWidget(Button.builder(CommonComponents.GUI_DONE,b->{
            validateRows();
            if(errors.isEmpty()){commit.accept(List.copyOf(rows));onClose();}
        }).bounds(x,height-26,bw,20).build());
        addRenderableWidget(Button.builder(Component.translatable("controls.reset"),b->{
            rows.clear();first=0;rebuildWidgets();
        }).bounds(x+bw+4,height-26,bw,20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL,b->onClose())
            .bounds(x+w-bw,height-26,bw,20).build());
        validateRows();
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        renderBackground(g);super.render(g,mx,my,partial);
        g.drawCenteredString(font,title,width/2,8,0xffffff);
        g.drawCenteredString(font,text("scope"),width/2,23,0xffdd91);
        if(errors.isEmpty())g.drawCenteredString(font,text("help"),width/2,height-41,0xbbbbbb);
        else{
            int firstError=Collections.min(errors);
            String key=duplicate&&CauldronConfig.resolveFluid(rows.get(firstError))!=null?"repeat":"invalid";
            g.drawCenteredString(font,text(key,firstError+1),width/2,height-41,0xff7777);
        }
    }
}
