package net.chenksi.cauldronupgrade.neuclient;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.CompositeModel;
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

    public static void pose(PlayerModel<?> model,Player p,float dt){
        Vessel v=Vessel.stirring(p);
        if(v==null)return;
        dt=Mth.clamp(dt,0,1);
        var r=reach(p,v,dt,path(p,v,dt));
        Vec3 d=r.grip().subtract(r.shoulder()).normalize();
        double angle=yaw(p,dt),c=Math.cos(angle),s=Math.sin(angle);
        boolean right=arm(p)==HumanoidArm.RIGHT;
        var part=right?model.rightArm:model.leftArm;
        part.xRot=-(float)Math.acos(Math.clamp(-d.y,-1,1));
        part.yRot=(float)Math.atan2(-d.x*c-d.z*s,d.z*c-d.x*s);
        part.zRot=0;
        (right?model.rightSleeve:model.leftSleeve).copyFrom(part);
    }

    private Vec3 localHand(Player p,Vessel v,StirMotion.Path path,PoseStack pose,MultiBufferSource out,int light){
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera();
        boolean left=arm(p)==HumanoidArm.LEFT;
        Vec3 side=new Vec3(camera.getLeftVector()).scale(left?1:-1);
        Vec3 ahead=new Vec3(camera.getLookVector()),up=new Vec3(camera.getUpVector());
        Vec3 grip=camera.getPosition().subtract(Vec3.atLowerCornerOf(v.getBlockPos()))
            .add(ahead.scale(.59)).add(side.scale(.33)).add(up.scale(-.19+.12*(1-path.immersion())))
            .add(path.offset().scale(.32));
        if(p instanceof AbstractClientPlayer player&&!p.isInvisible()){
            var skin=player.getSkin();
            ModelPart arm=arms[(left?1:0)+(skin.model()==PlayerSkin.Model.SLIM?2:0)];
            arm.getChild("sleeve").visible=p.isModelPartShown(left?PlayerModelPart.LEFT_SLEEVE:PlayerModelPart.RIGHT_SLEEVE);
            Vec3 back=ahead.scale(-.65).add(side.scale(.25)).add(up.scale(-.4)).subtract(path.offset().scale(.32)).normalize();
            pose.pushPose();
            pose.translate(grip.x,grip.y,grip.z);
            pose.mulPose(new Quaternionf().rotationTo(0,-1,0,(float)back.x,(float)back.y,(float)back.z));
            pose.scale(.72f,.82f,.72f);
            arm.render(pose,out.getBuffer(RenderType.entityCutoutNoCull(skin.texture())),light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        return grip;
    }

    // The handle and paddle are rigid. Only the uninterrupted middle shaft spans variable reach.
    private static void piece(PoseStack pose,VertexConsumer buf,BakedModel model,ItemStack stack,
                              int light,float anchor,float y,float size,float length){
        pose.pushPose();
        pose.translate(0,y,0);
        pose.scale(size,length,size);
        pose.translate(-.5,-anchor/16,-.5);
        Minecraft.getInstance().getItemRenderer().renderQuadList(pose,buf,model.getQuads(null,null,RandomSource.create(42)),
            stack,light,OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
    StirMotion.Path render(Vessel v,float dt,PoseStack pose,MultiBufferSource out,int light){
        var mc=Minecraft.getInstance();
        Player p=v.stirrer()!=null?v.getLevel().getPlayerByUUID(v.stirrer()):mc.player;
        if(p==null||!v.brewing()||Vessel.stirring(p)!=v)return null;
        var camera=mc.gameRenderer.getMainCamera();
        boolean local=camera.getEntity()==p&&!camera.isDetached();
        var path=path(p,v,dt);
        var grip=local?localHand(p,v,path,pose,out,light):reach(p,v,dt,path).grip();
        var tip=StirMotion.tip(path,grip,v.height());
        Vec3 delta=grip.subtract(tip),d=delta.normalize();
        float length=(float)delta.length();
        if(length<.01)return path;
        float size=Math.min(local?.74f:.96f,length*1.9f);
        pose.pushPose();
        pose.translate(tip.x,tip.y,tip.z);
        pose.mulPose(new Quaternionf().rotationTo(0,1,0,(float)d.x,(float)d.y,(float)d.z));
        pose.mulPose(Axis.YP.rotation((float)(-yaw(p,dt)+.24*Math.sin(path.turn()))));
        var stack=p.getUseItem();
        var renderer=mc.getItemRenderer();
        var model=renderer.getModel(stack,p.level(),p,0);
        if(model instanceof CompositeModel.Baked parts&&parts.getPart("tip")!=null
                &&parts.getPart("shaft")!=null&&parts.getPart("handle")!=null){
            var buf=ItemRenderer.getFoilBufferDirect(out,RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS),true,stack.hasFoil());
            piece(pose,buf,parts.getPart("tip"),stack,light,0,0,size,size);
            piece(pose,buf,parts.getPart("shaft"),stack,light,3,3*size/16,size,(16*length-6*size)/7);
            piece(pose,buf,parts.getPart("handle"),stack,light,13,length,size,size);
        }else{
            pose.scale(size,length*16/13,size);
            pose.translate(0,.5,0);
            renderer.renderStatic(stack,ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,out,p.level(),0);
        }
        pose.popPose();
        return path;
    }
}
