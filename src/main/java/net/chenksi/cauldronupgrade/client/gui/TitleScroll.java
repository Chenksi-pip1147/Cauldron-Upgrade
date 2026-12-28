package net.chenksi.cauldronupgrade.client.gui;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.util.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
        return Math.clamp(time-650,0L,travel)/50f;
    }
    public void draw(GuiGraphicsExtractor g,Font font,String text,int x,int y,int width,int color){
        if(width<=0)return;
        int extra=font.width(text)-width;
        if(extra<=0){g.text(font,text,x,y,color,false);return;}
        long key=((long)x<<32)|(y&0xffffffffL);
        Row row=previous.get(key);
        if(row==null||row.width!=width||!row.text.equals(text))row=new Row(text,width,now);
        current.put(key,row);
        g.enableScissor(x,y-1,x+width,y+font.lineHeight+2);
        g.pose().pushMatrix();
        try{
            g.pose().translate(-offset(now-row.since,extra),0);
            g.text(font,text,x,y,color,false);
        }finally{g.pose().popMatrix();g.disableScissor();}
    }
}
