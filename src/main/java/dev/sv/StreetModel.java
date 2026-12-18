package dev.sv;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.*;

@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
public final class StreetModel extends Model implements IClientItemExtensions {
    private final float[][] panels;
    private HumanoidModel<?> rig;
    private boolean narrow;
    private StreetModel(float[][] panels){super(RenderType::armorCutoutNoCull);this.panels=panels;}
    @SubscribeEvent public static void register(RegisterClientExtensionsEvent e){
        e.registerItem(new StreetModel(StreetData.SIGNAL_JACKET),Sv.SIGNAL_JACKET.get());
        e.registerItem(new StreetModel(StreetData.RIOT_JACKET),Sv.RIOT_JACKET.get());
        e.registerItem(new StreetModel(StreetData.SMOKE_SHADES),Sv.SMOKE_SHADES.get());
    }
    @Override public Model getGenericArmorModel(LivingEntity who, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original){
        rig=original;
        narrow=who instanceof AbstractClientPlayer p && p.getSkin().model()==PlayerSkin.Model.SLIM;
        return this;
    }
    // Armor is alpha-tested. Draw the glass only in a translucent pass on the same head bone.
    @SubscribeEvent public static void layers(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers e){
        for(var skin:e.getSkins())addGlass(e.getSkin(skin));
        for(var type:e.getEntityTypes())if(type!=EntityType.PLAYER)addGlass(e.getRenderer(type));
    }
    private static void addGlass(net.minecraft.client.renderer.entity.EntityRenderer<?> renderer){
        if(renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?,?> living &&
           living.getModel() instanceof HumanoidModel<?>)attach(living);
    }
    private static <T extends LivingEntity,M extends EntityModel<T>> void attach(
        net.minecraft.client.renderer.entity.LivingEntityRenderer<T,M> renderer){
        renderer.addLayer(new net.minecraft.client.renderer.entity.layers.RenderLayer<T,M>(renderer){
            @Override public void render(PoseStack pose,net.minecraft.client.renderer.MultiBufferSource buffers,
                  int light,T who,float walk,float amount,float partial,float age,float yaw,float pitch){
                if(!who.getItemBySlot(EquipmentSlot.HEAD).is(Sv.SMOKE_SHADES.get()) || who.isSpectator())return;
                if(!(getParentModel() instanceof HumanoidModel<?> rig) || !rig.head.visible)return;
                var sink=buffers.getBuffer(RenderType.entityTranslucent(Sv.id("textures/item/smoke_shades.png")));
                pose.pushPose();
                if(rig.young){pose.scale(.75f,.75f,.75f);pose.translate(0,.5,0);}
                rig.head.translateAndRotate(pose);
                pose.scale(1/16f,1/16f,1/16f);
                for(var b:StreetData.SMOKE_SHADES)if(b[1]==2){
                    // Two-sided front plane. Avoid double attenuation through the back of the same pane.
                    for(int i=0;i<4;i++){
                        int k=SIDES[0][i];
                        sink.addVertex(pose.last(),b[(k&1)==0?2:5],b[(k&2)==0?3:6],b[4])
                            .setColor(0xffffffff).setUv(b[8],b[9])
                            .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                            .setLight(light).setNormal(pose.last(),0,0,-1);
                    }
                }
                pose.popPose();
            }
        });
    }
    // Corner indices use bit 0 for X, bit 1 for Y, bit 2 for Z. The Y axis was inverted on export.
    private static final int[][] SIDES={
        {3,2,0,1,0,0,-1},{6,7,5,4,0,0,1},{2,6,4,0,-1,0,0},
        {7,3,1,5,1,0,0},{6,2,3,7,0,-1,0},{0,4,5,1,0,1,0}
    };
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer sink,int light,int overlay,int tint){
        if(rig==null)return;
        for(int bone=0;bone<4;bone++){
            if((int)panels[0][0]==0 ? bone!=0 : bone==0)continue;
            var part=switch(bone){case 0->rig.head;case 1->rig.body;case 2->rig.rightArm;default->rig.leftArm;};
            pose.pushPose();
            part.translateAndRotate(pose);
            pose.scale(1/16f,1/16f,1/16f);
            if(narrow && bone>=2){
                pose.translate(bone==2?.27f:-.27f,.32f,0);
                pose.scale(.86f,1,1);
            }
            var matrix=pose.last();
            for(var b:panels){
                if(b[0]!=bone || b[1]==2)continue;
                int packed=b[1]==1?LightTexture.FULL_BRIGHT:light;
                for(var face:SIDES)for(int j=0;j<4;j++){
                    int k=face[j];
                    sink.addVertex(matrix,b[(k&1)==0?2:5],b[(k&2)==0?3:6],b[(k&4)==0?4:7])
                        .setColor(tint).setUv(b[((j==0||j==3) != (face[6]!=0))?8:10],b[j<2?9:11])
                        .setOverlay(overlay).setLight(packed).setNormal(matrix,face[4],face[5],face[6]);
                }
            }
            pose.popPose();
        }
    }
}