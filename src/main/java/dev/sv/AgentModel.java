package dev.sv;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import com.mojang.blaze3d.vertex.*;
import com.google.gson.*;

@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class AgentModel extends EntityModel<Agent> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        for(int i=0;i<Agent.IDS.length;i++){
            String id=Agent.IDS[i];
            e.registerEntityRenderer(Agent.TYPES.get(i).get(),ctx->new MobRenderer<Agent,AgentModel>(ctx,new AgentModel(id),.42f){
                final ResourceLocation texture=Sv.id("textures/entity/"+id+".png");
                @Override public ResourceLocation getTextureLocation(Agent mob){return texture;}
            });
        }
    }
    private final ModelPart root;
    AgentModel(String id){
        var mesh=new MeshDefinition();
        try(var in=net.minecraft.client.Minecraft.getInstance().getResourceManager().openAsReader(Sv.id("rig/"+id+".json"))){
            for(var entry:JsonParser.parseReader(in).getAsJsonObject().entrySet()){
                var group=entry.getValue().getAsJsonObject();
                var pivot=group.getAsJsonArray("pivot");
                var cubes=CubeListBuilder.create();
                for(var el:group.getAsJsonArray("boxes")){
                    var b=el.getAsJsonArray();
                    cubes.texOffs(b.get(6).getAsInt(),b.get(7).getAsInt()).addBox(f(b,0),f(b,1),f(b,2),f(b,3),f(b,4),f(b,5));
                }
                mesh.getRoot().addOrReplaceChild(entry.getKey(),cubes,PartPose.offset(f(pivot,0),f(pivot,1),f(pivot,2)));
            }
        }catch(java.io.IOException ex){throw new IllegalStateException(id,ex);}
        root=LayerDefinition.create(mesh,256,256).bakeRoot();
    }
    private static float f(JsonArray a,int i){return a.get(i).getAsFloat();}
    @Override public void setupAnim(Agent mob,float stride,float amount,float time,float yaw,float pitch){
        var l=root.getChild("left");var r=root.getChild("right");var body=root.getChild("body");
        if(mob.kind()==2){
            root.y=Mth.sin(time*.19f)*1.1f;
            l.yRot=time*.38f;r.yRot=-l.yRot;
            body.xRot=pitch*.01f;body.zRot=Mth.sin(time*.13f)*.07f;
        }else{
            var head=root.getChild("head");
            head.yRot=yaw*Mth.DEG_TO_RAD;head.xRot=pitch*Mth.DEG_TO_RAD;
            float walk=Mth.cos(stride*.6662f)*amount*1.35f;
            root.getChild("legL").xRot=walk;root.getChild("legR").xRot=-walk;
            float stance=mob.isAggressive()?(mob.kind()==3?-1.35f:-.68f):-.12f;
            l.xRot=stance-walk*.65f;
            r.xRot=stance+walk*.65f-1.6f*Mth.sin(attackTime*Mth.PI);
            l.zRot=.06f+Mth.sin(time*.12f)*.04f;r.zRot=-l.zRot;
            body.yRot=.16f*Mth.sin(stride*.6662f)*amount;
        }
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer sink,int light,int overlay,int tint){
        root.render(pose,sink,light,overlay,tint);
    }
}
