package net.chenksi.cauldronupgrade.client.gui;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.joml.Vector3f;

/** Each visible title has its own clock. Keep only rows from the last frame. */
public final class TitleScroll {
    private record Row(String text,int width,long since) {}
    private Map<Long,Row> previous=new HashMap<>(), current=new HashMap<>();
    private long now;
    public void begin(){
        now=Util.getMillis();
        var spare=previous; previous=current; current=spare; current.clear();
    }
    static float offset(long elapsed,int extra){
        if(extra<=0)return 0;
        long travel=50L*extra; // 20 GUI pixels per second
        long time=Math.floorMod(elapsed,650+travel+1500);
        return net.minecraft.util.Mth.clamp(time-650,0L,travel)/50f;
    }
    public void draw(GuiGraphics g,Font font,String text,int x,int y,int width,int color){
        if(width<=0)return;
        int extra=font.width(text)-width;
        if(extra<=0){g.drawString(font,text,x,y,color,false);return;}
        long key=((long)x<<32)|(y&0xffffffffL);
        Row row=previous.get(key);
        if(row==null||row.width!=width||!row.text.equals(text))row=new Row(text,width,now);
        current.put(key,row);
        // In 1.21.1 the scissor uses screen coordinates, while book labels are container-relative.
        var transform=g.pose().last().pose();
        var start=transform.transformPosition(x,y-1,0,new Vector3f());
        var end=transform.transformPosition(x+width,y+font.lineHeight+2,0,new Vector3f());
        g.enableScissor(Math.round(start.x),Math.round(start.y),Math.round(end.x),Math.round(end.y));
        g.pose().pushPose();
        try{
            g.pose().translate(-offset(now-row.since,extra),0,0);
            g.drawString(font,text,x,y,color,false);
        }finally{g.pose().popPose();g.disableScissor();}
    }
}
