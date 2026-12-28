package net.chenksi.cauldronupgrade.neuclient;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;

import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.PlayerSkin;

import net.minecraft.util.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;

public final class StirView {
    private final ModelPart[] arms=new ModelPart[4];
    StirView(){
        for(int i=0;i<4;i++){
            boolean left=(i&1)!=0;
            int width=i>=2?3:4;
            var mesh=new MeshDefinition();
            var root=mesh.getRoot();
            root.addOrReplaceChild("skin",CubeListBuilder.create().texOffs(left?32:40,left?48:16)
                .addBox(-width*.5f,-10,-2,width,12,4),PartPose.ZERO);
            root.addOrReplaceChild("sleeve",CubeListBuilder.create().texOffs(left?48:40,left?48:32)
                .addBox(-width*.5f,-10,-2,width,12,4,new CubeDeformation(.24f)),PartPose.ZERO);
            arms[i]=LayerDefinition.create(mesh,64,64).bakeRoot();
        }
    }
    public static HumanoidArm arm(Player p){
        return p.getUsedItemHand()==InteractionHand.MAIN_HAND?p.getMainArm():p.getMainArm().getOpposite();
    }
    private static double yaw(Player p,float dt){return Math.toRadians(Mth.rotLerp(dt,p.yBodyRotO,p.yBodyRot));}
    private static StirMotion.Path path(Player p,Vessel v,float dt){
        float time=p.getTicksUsingItem()+dt;
        if(p!=Minecraft.getInstance().player&&Math.abs(time-v.progress())>3)time=v.progress()+dt;
        return StirMotion.at(time,arm(p)==HumanoidArm.RIGHT);
    }
    private static StirMotion.Reach reach(Player p,Vessel v,float dt,StirMotion.Path path){
        Vec3 feet=p.getPosition(dt).subtract(Vec3.atLowerCornerOf(v.getBlockPos()));
        return StirMotion.reach(path,feet,yaw(p,dt),arm(p)==HumanoidArm.RIGHT,p.getScale(),p.isCrouching(),v.height());
    }

    public static void pose(PlayerModel model,Player p,float dt){
        Vessel v=Vessel.stirring(p);
        if(v==null)return;
        dt=Math.clamp(dt,0,1);
        var r=reach(p,v,dt,path(p,v,dt));
        Vec3 d=r.grip().subtract(r.shoulder()).normalize();
        double angle=yaw(p,dt),c=Math.cos(angle),s=Math.sin(angle);
        boolean right=arm(p)==HumanoidArm.RIGHT;
        var part=right?model.rightArm:model.leftArm;
        part.xRot=-(float)Math.acos(Math.clamp(-d.y,-1,1));
        part.yRot=(float)Math.atan2(-d.x*c-d.z*s,d.z*c-d.x*s);
        part.zRot=0;
        (right?model.rightSleeve:model.leftSleeve).loadPose(part.storePose());
    }

    static final class Snapshot {
        Vec3 grip,tip;
        int arm=-1;
        Identifier skin;
        boolean sleeve;
        Quaternionf armPose,rodPose;
        float size,length;
        ItemStackRenderState model=new ItemStackRenderState();
        StirMotion.Path path;
    }
    private Vec3 localHand(Player p,Vessel v,StirMotion.Path path,Snapshot snap){
        var camera=Minecraft.getInstance().gameRenderer.mainCamera();
        boolean left=arm(p)==HumanoidArm.LEFT;
        Vec3 side=new Vec3(camera.leftVector()).scale(left?1:-1);
        Vec3 ahead=new Vec3(camera.forwardVector()),up=new Vec3(camera.upVector());
        Vec3 grip=camera.position().subtract(Vec3.atLowerCornerOf(v.getBlockPos()))
            .add(ahead.scale(.59)).add(side.scale(.33)).add(up.scale(-.19+.12*(1-path.immersion())))
            .add(path.offset().scale(.32));
        if(p instanceof AbstractClientPlayer player&&!p.isInvisible()){
            var skin=player.getSkin();
            snap.arm=(left?1:0)+(skin.model()==net.minecraft.world.entity.player.PlayerModelType.SLIM?2:0);
            snap.skin=skin.body().texturePath();
            snap.sleeve=p.isModelPartShown(left?PlayerModelPart.LEFT_SLEEVE:PlayerModelPart.RIGHT_SLEEVE);
            Vec3 back=ahead.scale(-.65).add(side.scale(.25)).add(up.scale(-.4)).subtract(path.offset().scale(.32)).normalize();
            snap.armPose=new Quaternionf().rotationTo(0,-1,0,(float)back.x,(float)back.y,(float)back.z);
        }
        return grip;
    }

    Snapshot extract(Vessel v,float dt){
        var snap=new Snapshot();
        var mc=Minecraft.getInstance();
        Player p=v.stirrer()!=null?v.getLevel().getPlayerByUUID(v.stirrer()):mc.player;
        if(p==null||!v.brewing()||Vessel.stirring(p)!=v)return null;
        var camera=mc.gameRenderer.mainCamera();
        boolean local=camera.entity()==p&&!camera.isDetached();
        var path=path(p,v,dt);
        var grip=local?localHand(p,v,path,snap):reach(p,v,dt,path).grip();
        var tip=StirMotion.tip(path,grip,v.height());
        Vec3 delta=grip.subtract(tip),d=delta.normalize();
        float length=(float)delta.length();
        if(length<.01)return null;
        snap.grip=grip;snap.tip=tip;snap.path=path;
        snap.size=Math.min(local?.74f:.96f,length*1.9f);
        snap.length=length;
        snap.rodPose=new Quaternionf().rotationTo(0,1,0,(float)d.x,(float)d.y,(float)d.z)
            .rotateY((float)(-yaw(p,dt)+.24*Math.sin(path.turn())));
        mc.getItemModelResolver().updateForLiving(snap.model,p.getUseItem(),ItemDisplayContext.NONE,p);
        return snap;
    }
    void submit(Snapshot snap,PoseStack pose,SubmitNodeCollector out,int light){
        if(snap.arm>=0){
            var arm=arms[snap.arm];
            arm.getChild("sleeve").visible=snap.sleeve;
            pose.pushPose();
            pose.translate(snap.grip.x,snap.grip.y,snap.grip.z);
            pose.rotate(snap.armPose);
            pose.scale(.72f,.82f,.72f);
            out.submitModelPart(arm,pose,RenderTypes.entityCutout(snap.skin),light,OverlayTexture.NO_OVERLAY,null);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(snap.tip.x,snap.tip.y,snap.tip.z);
        pose.rotate(snap.rodPose);
        pose.scale(snap.size,snap.length*16/13,snap.size);
        pose.translate(0,.5,0);
        snap.model.submit(pose,out,light,OverlayTexture.NO_OVERLAY,0);
        pose.popPose();
    }
}
