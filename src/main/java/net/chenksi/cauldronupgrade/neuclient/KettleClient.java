package net.chenksi.cauldronupgrade.neuclient;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.renderer.block.FluidModel;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.minecraft.client.renderer.state.level.CameraRenderState;

import com.mojang.blaze3d.vertex.*;
import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Items;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.extensions.common.*;

import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.fluids.FluidStack;

@EventBusSubscriber(modid="cauldron_upgrade",value=Dist.CLIENT)
public final class KettleClient implements BlockEntityRenderer<Vessel,KettleClient.State> {
    private final StirView stirring=new StirView();
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(Vessel v){
        return new net.minecraft.world.phys.AABB(v.getBlockPos()).inflate(v.brewing()?6:0);
    }
    @SubscribeEvent public static void hand(RenderHandEvent event){
        var p=Minecraft.getInstance().player;
        if(p!=null&&p.getUsedItemHand()==event.getHand()&&Vessel.stirring(p)!=null)event.setCanceled(true);
    }
    static final Identifier STILL=Identifier.parse("minecraft:block/water_still");
    static final Identifier FLOW=Identifier.parse("minecraft:block/water_flow");
    @SubscribeEvent public static void register(net.neoforged.neoforge.registries.RegisterEvent e){
        e.register(net.minecraft.client.core.registries.ClientRegistries.BLOCK_ENTITY_RENDERER,
            net.chenksi.cauldronupgrade.CauldronUpgrade.id("infusion_cauldron"),
            ()->(net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider<Vessel,State>)ctx->new KettleClient());
    }
    @SubscribeEvent public static void fluids(RegisterFluidModelsEvent event){
        for(Pools f:new Pools[]{Pools.POTION,Pools.DYE})event.register(f.still,new FluidModel.Unbaked(
            new Material(STILL,true),new Material(FLOW,true),null,new FluidTintSource(){
                public int color(FluidState state){return 0xff3f76e4;}
                @Override public int colorInWorld(FluidState state,net.minecraft.world.level.block.state.BlockState block,BlockAndTintGetter view,BlockPos pos){
                    var m=Pools.get(view,pos);
                    return m==null?color(state):0xff000000|m.rgb();
                }
                @Override public <T extends net.minecraft.core.TypedInstance<net.minecraft.world.level.material.Fluid> & net.minecraft.core.component.DataComponentGetter> int colorAsStack(T stack){
                    var dy=stack.get(net.minecraft.core.component.DataComponents.DYED_COLOR);
                    var potion=stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                    return 0xff000000|(dy!=null?dy.rgb():potion==null?0x3f76e4:potion.getColor());
                }
            }));
    }
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event){
        var s=event.getItemStack();
        if(!s.is(Items.POTION)&&!s.is(Items.WATER_BUCKET)&&!s.is(Kettles.bucket))return;
        var m=Mixture.read(s);
        if(m==null)return;
        if(m.dyed())event.getToolTip().add(m.hex());
        else if(s.is(Kettles.bucket)){
            event.getToolTip().add(m.name().copy().withColor(m.rgb()));
            net.minecraft.world.item.alchemy.PotionContents.addPotionTooltip(m.contents().getAllEffects(),event.getToolTip()::add,1,20);
        }
    }
    private static void point(VertexConsumer buf,PoseStack.Pose pose,float x,float y,float z,float u,float v,int color,int light){
        buf.addVertex(pose.pose(),x,y,z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light).setNormal(pose,0,1,0);
    }
    public static final class State extends BlockEntityRenderState {
        int rgb,progress;
        float height;
        StirView.Snapshot stir;
        TextureAtlasSprite sprite;
    }
    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(Vessel v,State s,float partial,net.minecraft.world.phys.Vec3 camera,
            net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay overlay){
        BlockEntityRenderer.super.extractRenderState(v,s,partial,camera,overlay);
        s.height=v.units()==0?0:v.height();s.rgb=0xf0000000|v.color();s.progress=v.progress();
        s.sprite=Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(TextureAtlas.LOCATION_BLOCKS).getSprite(STILL);
        s.stir=v.brewing()?stirring.extract(v,partial):null;
    }
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector source,CameraRenderState camera){
        if(s.height==0)return;
        source.submitCustomGeometry(pose,RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS),
            (matrix,buf)->surface(s,matrix,buf));
        if(s.stir!=null)stirring.submit(s.stir,pose,source,s.lightCoords);
        if(s.progress<=0)return;
        pose.pushPose();
        pose.translate(.5,1.49,.5);
        pose.rotate(camera.orientation);
        pose.scale(.0115f,-.0115f,.0115f);
        var display=Font.DisplayMode.NORMAL;
        source.submitTextBackground(pose,-36,-5,36,5,0xed1c1422,display,0xf000f0);
        pose.translate(0,0,.1);
        source.submitTextBackground(pose,-34,-3,34,3,0xff584453,display,0xf000f0);
        pose.translate(0,0,.1);
        source.submitTextBackground(pose,-34,-3,-34+68*s.progress/100f,3,0xffffa126,display,0xf000f0);
        var label=Component.literal(s.progress+"%");
        source.submitText(pose,-Minecraft.getInstance().font.width(label)*.5f,-15,label.getVisualOrderText(),true,display,0xf000f0,0xffffffff,0x90201722,0);
        pose.popPose();
    }
    private static void surface(State s,PoseStack.Pose matrix,VertexConsumer buf){
        var t=s.sprite;
        float h=s.height;
        int light=s.lightCoords;
        float lo=.125f,hi=.875f,u=t.getU(lo),u1=t.getU(hi),a=t.getV(lo),a1=t.getV(hi);
        int rgb=s.rgb;
        point(buf,matrix,lo,h,lo,u,a,rgb,light);
        point(buf,matrix,lo,h,hi,u,a1,rgb,light);
        point(buf,matrix,hi,h,hi,u1,a1,rgb,light);
        point(buf,matrix,hi,h,lo,u1,a,rgb,light);
        if(s.stir==null)return;
        var path=s.stir.path;
        if(path!=null&&path.immersion()>.5){
            for(int n=0;n<2;n++)for(int i=0;i<16;i++){
                double angle=path.turn()+Math.PI*n+i*.12;
                float radius=n==0?.234f:.295f;
                int tint=((int)(Math.sin(i*Math.PI/16)*115*path.immersion())<<24)|0xfff5c8;
                for(int corner=0;corner<4;corner++){
                    double a2=angle+(corner==1||corner==2?.12:0);
                    double r=radius+(corner>1?.013:0);
                    float x=.5f+(float)(Math.cos(a2)*r),z=.5f+(float)(Math.sin(a2)*r);
                    point(buf,matrix,x,h+.003f,z,t.getU(x),t.getV(z),tint,light);
                }
            }
        }

    }
}
