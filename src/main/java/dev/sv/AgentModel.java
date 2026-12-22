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

@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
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
    private final ModelPart[] lamps;
    AgentModel(String id){
        var mesh=new MeshDefinition();
        try(var in=net.minecraft.client.Minecraft.getInstance().getResourceManager().openAsReader(Sv.id("rig/"+id+".json"))){
            for(var entry:JsonParser.parseReader(in).getAsJsonObject().entrySet()){
                var group=entry.getValue().getAsJsonObject();
                var pivot=group.getAsJsonArray("pivot");
                var cubes=CubeListBuilder.create();
                var lights=CubeListBuilder.create();
                boolean lit=false;
                for(var el:group.getAsJsonArray("boxes")){
                    var b=el.getAsJsonArray();
                    boolean diode=b.size()>8 && b.get(8).getAsInt()==1;
                    lit|=diode;
                    (diode?lights:cubes).texOffs(b.get(6).getAsInt(),b.get(7).getAsInt()).addBox(f(b,0),f(b,1),f(b,2),f(b,3),f(b,4),f(b,5));
                }
                var part=mesh.getRoot().addOrReplaceChild(entry.getKey(),cubes,PartPose.offset(f(pivot,0),f(pivot,1),f(pivot,2)));
                if(lit)part.addOrReplaceChild("lights",lights,PartPose.ZERO);
            }
        }catch(java.io.IOException ex){throw new IllegalStateException(id,ex);}
        root=LayerDefinition.create(mesh,256,256).bakeRoot();
        lamps=root.getAllParts().filter(p->p.hasChild("lights")).toArray(ModelPart[]::new);
    }
    private static float f(JsonArray a,int i){return a.get(i).getAsFloat();}

    // The exported parts are siblings. Rotate each knee pivot around its own hip
    // so the shin never detaches during swing, contact or recovery.
    private void step(String leg,String lower,float phase,float amount,float crouch){
        ModelPart thigh=root.getChild(leg),shin=root.getChild(lower);
        float lift=Math.max(0,-Mth.sin(phase))*amount;
        float hip=Mth.cos(phase)*amount*.84f-.39f*lift-crouch;
        thigh.xRot=hip;
        shin.y=thigh.y+6*Mth.cos(hip);
        shin.z=thigh.z+6*Mth.sin(hip);
        shin.xRot=hip+.99f*lift+2*crouch;
    }
    private static final class PoseBlend {
        float last=-1,ready;
        float sample(float time,boolean target){
            float dt=last<0?1:Mth.clamp(time-last,0,8);
            last=time;
            ready+=((target?1:0)-ready)*(1-(float)Math.exp(-dt*.36));
            return ready;
        }
    }
    private final java.util.Map<Agent,PoseBlend> poses=new java.util.WeakHashMap<>();
    @Override public void setupAnim(Agent mob,float stride,float amount,float time,float yaw,float pitch){
        var l=root.getChild("left");var r=root.getChild("right");var body=root.getChild("body");
        float ready=poses.computeIfAbsent(mob,key->new PoseBlend()).sample(time,mob.isAggressive());
        float phase=time*.14f+mob.getId();
        float strike=Mth.sin(Mth.sqrt(attackTime)*Mth.PI);
        float recoil=Mth.sin(attackTime*Mth.PI);
        if(mob.kind()==2){
            // Apply bank to the entire airframe, including the rotor shafts.
            root.y=Mth.sin(phase)*(1.08f-.7f*ready)-recoil*.35f;
            root.z=.84f*strike;
            root.xRot=amount*.19f-.17f*strike;
            root.zRot=Mth.sin(phase*.68f)*(.065f-.04f*ready);
            l.yRot=time*.83f;r.yRot=-l.yRot;
            body.xRot=Mth.clamp(pitch*.01f,-.41f,.41f);
            return;
        }
        var head=root.getChild("head");
        boolean brute=mob.kind()==0,hacker=mob.kind()==3;
        float breath=Mth.sin(phase)*.045f;
        float gait=stride*.6662f;
        float walk=Mth.cos(gait)*amount;
        float crouch=(brute?.12f:.045f)+ready*.12f+recoil*.11f;
        step("legL","shinL",gait,amount,crouch);
        step("legR","shinR",gait+Mth.PI,amount,crouch);
        root.y=6*crouch*crouch+.86f*walk*walk;
        head.yRot=Mth.clamp(yaw*Mth.DEG_TO_RAD,-1.23f,1.23f);
        head.xRot=pitch*Mth.DEG_TO_RAD+breath*.38f;
        head.zRot=hacker?breath:-strike*.06f;
        float stance=Mth.lerp(ready,brute?-.33f:-.11f,brute?-.83f:hacker?-1.49f:-1.3f);
        float counter=walk*.71f*(1-.8f*ready);
        l.xRot=stance-counter+breath+.31f*recoil+(brute?.13f:hacker?-.23f:.08f)*(1-ready);
        r.xRot=stance+counter-breath-(brute?.17f:hacker?0:.26f)*(1-ready)-(brute?1.9f:1.04f)*strike+.42f*recoil;
        l.zRot=(brute?.27f:.095f)+breath+.16f*recoil;
        r.zRot=-l.zRot-.27f*strike;
        l.yRot=hacker?ready*(.34f+breath):0;
        r.yRot=-l.yRot+.49f*strike-.36f*recoil;
        body.yRot=.11f*walk+.26f*strike-.22f*recoil;
        // Shoulders follow torso twist while preserving the original socket spacing.
        l.z=6*Mth.sin(body.yRot);r.z=-l.z;
        l.x=-6*Mth.cos(body.yRot);r.x=-l.x;
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer sink,int light,int overlay,int tint){
        for(var part:lamps)part.getChild("lights").visible=false;
        root.render(pose,sink,light,overlay,tint);
        pose.pushPose();
        root.translateAndRotate(pose);
        for(var part:lamps){
            pose.pushPose();
            part.translateAndRotate(pose);
            var leds=part.getChild("lights");
            leds.visible=true;
            leds.render(pose,sink,net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,overlay,tint);
            pose.popPose();
        }
        pose.popPose();
    }
}
