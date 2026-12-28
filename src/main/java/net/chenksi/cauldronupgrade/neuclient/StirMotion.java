package net.chenksi.cauldronupgrade.neuclient;

import net.chenksi.cauldronupgrade.neucauldron.Rod;
import net.minecraft.world.phys.Vec3;

/** Continuous coordinates relative to the block, with the tip keyed to the actual liquid level. */
public final class StirMotion {
    private StirMotion(){}
    public record Path(Vec3 offset,double turn,double immersion){}
    public record Reach(Vec3 shoulder,Vec3 grip){}

    private static double ease(double value){
        double x=net.minecraft.util.Mth.clamp(value,0,1);
        return x*x*(3-2*x);
    }

    public static Path at(double ticks,boolean right){
        double dip=ease(ticks/10)*ease((Rod.TIME-ticks)/8);
        // Ease into and out of four complete circles. The paddle enters near the centre.
        double t=net.minecraft.util.Mth.clamp((ticks-8)/(Rod.TIME-14),0,1);
        double phase=(right?1:-1)*Math.PI*8*(t-.45*Math.sin(t*2*Math.PI)/(2*Math.PI));
        double radius=dip*(.045+.138*ease((ticks-8)/9)*ease((Rod.TIME-6-ticks)/9));
        return new Path(new Vec3(radius*Math.cos(phase),.018*dip*Math.sin(phase*2),radius*Math.sin(phase)),phase,dip);
    }

    public static Reach reach(Path path,Vec3 feet,double yaw,boolean right,double scale,boolean crouch,double height){
        double size=.9375*scale;
        double side=(right?-1:1)*5*size/16;
        Vec3 shoulder=feet.add(side*Math.cos(yaw),(1.501-(crouch?5.2:2)/16)*size-(crouch?.125*scale:0),side*Math.sin(yaw));
        Vec3 toward=new Vec3(.5-shoulder.x,0,.5-shoulder.z);
        double y=net.minecraft.util.Mth.clamp((height+.39-shoulder.y)*1.15+.085*toward.length(),-.8,.95);
        y+=.53*(1-path.immersion)+path.offset.y*2;
        Vec3 direction=toward.normalize().add(0,y,0).add(path.offset.scale(.87)).normalize();
        return new Reach(shoulder,shoulder.add(direction.scale(.54*size)));
    }

    public static Vec3 tip(Path path,Vec3 grip,double height){
        Vec3 point=new Vec3(.5+path.offset.x,height,.5+path.offset.z);
        Vec3 delta=grip.subtract(point);
        // Keep the lower end in the opening even for a nearly horizontal reach.
        double slope=Math.max(0,delta.y)/Math.max(.01,delta.horizontalDistance());
        double depth=net.minecraft.util.Mth.clamp(.18*slope,.025,.19)-path.offset.y;
        return point.add(0,.42*(1-path.immersion)-depth*path.immersion,0);
    }
}
