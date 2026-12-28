package net.chenksi.cauldronupgrade.neuclient;

import com.mojang.blaze3d.vertex.*;
import net.chenksi.cauldronupgrade.neucauldron.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.extensions.common.*;
import net.minecraftforge.client.model.DynamicFluidContainerModel;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fluids.FluidStack;

@EventBusSubscriber(bus=EventBusSubscriber.Bus.MOD,modid="cauldron_upgrade",value=Dist.CLIENT)
public final class KettleClient implements BlockEntityRenderer<Vessel> {
    private final StirView stirring=new StirView();
    public net.minecraft.world.phys.AABB getRenderBoundingBox(Vessel v){
        return new net.minecraft.world.phys.AABB(v.getBlockPos()).inflate(v.brewing()?6:0);
    }
    public static void hand(RenderHandEvent event){
        var p=Minecraft.getInstance().player;
        if(p!=null&&p.getUsedItemHand()==event.getHand()&&Vessel.stirring(p)!=null)event.setCanceled(true);
    }
    static final ResourceLocation STILL=new ResourceLocation("minecraft:block/water_still");
    static final ResourceLocation FLOW=new ResourceLocation("minecraft:block/water_flow");
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerBlockEntityRenderer(Kettles.tile,c->new KettleClient());
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->{
            for(Pools f:new Pools[]{Pools.POTION,Pools.DYE}){
                ItemBlockRenderTypes.setRenderLayer(f.still,RenderType.translucent());
                ItemBlockRenderTypes.setRenderLayer(f.flow,RenderType.translucent());
            }
        });
    }
    public static void fluid(Pools f,java.util.function.Consumer<IClientFluidTypeExtensions> consumer){
        consumer.accept(new IClientFluidTypeExtensions(){
            @Override public ResourceLocation getStillTexture(){return STILL;}
            @Override public ResourceLocation getFlowingTexture(){return FLOW;}
            @Override public int getTintColor(FluidStack s){return 0xff000000|Mixture.from(s,f==Pools.DYE).rgb();}
            @Override public int getTintColor(FluidState state,BlockAndTintGetter view,BlockPos pos){
                var m=Pools.get(view,pos);
                return 0xff000000|(m==null?0x3f76e4:m.rgb());
            }
        });
    }
    @SubscribeEvent public static void colors(RegisterColorHandlersEvent.Item event){
        event.register(new DynamicFluidContainerModel.Colors(),Kettles.bucket);
    }
    public static void tooltip(ItemTooltipEvent event){
        var s=event.getItemStack();
        if(!s.is(Items.POTION)&&!s.is(Items.WATER_BUCKET)&&!s.is(Kettles.bucket))return;
        var m=Mixture.read(s);
        if(m==null)return;
        if(m.dyed())event.getToolTip().add(m.hex());
        else if(s.is(Kettles.bucket)){
            event.getToolTip().add(m.name().copy().withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(m.rgb())));
            net.minecraft.world.item.alchemy.PotionUtils.addPotionTooltip(m.contents().getAllEffects(),event.getToolTip(),1);
        }
    }
    private static void point(VertexConsumer buf,PoseStack.Pose pose,float x,float y,float z,float u,float v,int color,int light){
        buf.vertex(pose.pose(),x,y,z).color(color).uv(u,v).overlayCoords(OverlayTexture.NO_OVERLAY)
            .uv2(light).normal(pose.normal(),0,1,0).endVertex();
    }
    private static void rect(VertexConsumer b,PoseStack p,float l,float t,float r,float bottom,float z,int color){
        var mat=p.last().pose();
        b.vertex(mat,l,t,z).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
        b.vertex(mat,l,bottom,z).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
        b.vertex(mat,r,bottom,z).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
        b.vertex(mat,r,t,z).color(color).uv2(LightTexture.FULL_BRIGHT).endVertex();
    }
    @Override public void render(Vessel v,float partial,PoseStack pose,MultiBufferSource source,int light,int overlay){
        if(v.units()==0)return;
        var mc=Minecraft.getInstance();
        TextureAtlasSprite t=mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(STILL);
        var buf=source.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        float h=v.height();
        float lo=.125f,hi=.875f,u=t.getU(16*lo),u1=t.getU(16*hi),a=t.getV(16*lo),a1=t.getV(16*hi);
        int rgb=0xf0000000|v.color();
        point(buf,pose.last(),lo,h,lo,u,a,rgb,light);
        point(buf,pose.last(),lo,h,hi,u,a1,rgb,light);
        point(buf,pose.last(),hi,h,hi,u1,a1,rgb,light);
        point(buf,pose.last(),hi,h,lo,u1,a,rgb,light);
        if(!v.brewing())return;
        var path=stirring.render(v,partial,pose,source,light);
        if(path!=null&&path.immersion()>.5){
            buf=source.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
            for(int n=0;n<2;n++)for(int i=0;i<16;i++){
                double angle=path.turn()+Math.PI*n+i*.12;
                float radius=n==0?.234f:.295f;
                int tint=((int)(Math.sin(i*Math.PI/16)*115*path.immersion())<<24)|0xfff5c8;
                for(int corner=0;corner<4;corner++){
                    double a2=angle+(corner==1||corner==2?.12:0);
                    double r=radius+(corner>1?.013:0);
                    float x=.5f+(float)(Math.cos(a2)*r),z=.5f+(float)(Math.sin(a2)*r);
                    point(buf,pose.last(),x,h+.003f,z,t.getU(16*x),t.getV(16*z),tint,light);
                }
            }
        }
        if(v.progress()<=0)return;
        pose.pushPose();
        pose.translate(.5,1.49,.5);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(.0115f,-.0115f,.0115f);
        var backdrop=source.getBuffer(RenderType.textBackground());
        rect(backdrop,pose,-36,-5,36,5,0,0xed1c1422);
        rect(backdrop,pose,-34,-3,34,3,.1f,0xff584453);
        float right=-34+68*v.progress()/100f;
        rect(backdrop,pose,-34,-3,right,3,.2f,0xffffa126);
        rect(backdrop,pose,-34,-3,right,-1,.3f,0xffffe18a);
        var label=Component.literal(v.progress()+"%");
        mc.font.drawInBatch(label,-mc.font.width(label)*.5f,-15,0xffffffff,true,pose.last().pose(),source,
            Font.DisplayMode.NORMAL,0x90201722,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
