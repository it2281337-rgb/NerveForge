package dev.sv;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.sv.mixin.EchoRendererAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix4f;

/** Articulated implant shells. Dimensions in skin pixels, origins on vanilla model bones. */
final class Wear {
    private static final java.util.Map<AbstractClientPlayer,Activation> starts=new java.util.WeakHashMap<>();
    private static final class Activation {
        float from,start;
        boolean on;
        float level(float time,boolean active){
            float v=Mth.lerp((float)Mth.smoothstep(Mth.clamp((time-start)/7f,0,1)),from,on?1:0);
            if(on!=active){start=time;from=v;on=active;}
            return v;
        }
    }
    static int lamp(int i,float power,float time,int idle){
        float pulse=.5f+.5f*Mth.cos(.66f*time-i*1.25f);
        float lit=Mth.clamp(power*1.8f-.18f*i,0,1);
        return net.minecraft.util.FastColor.ARGB32.lerp(lit*(.48f+.46f*pulse),idle,0xffffffff);
    }
    static int indicator(int i,float extension,float force,int idle){
        float lit=Mth.clamp(extension*5-i,0,1);
        int hot=net.minecraft.util.FastColor.ARGB32.lerp(Mth.clamp(force,0,1),0xffff9936,0xfffff6ca);
        return net.minecraft.util.FastColor.ARGB32.lerp(lit,idle,hot);
    }
    private static int tint(int c,int brightness){
        return (c&0xff000000)|(((c&0xff00ff)*brightness>>>8)&0xff00ff)|(((c&0xff00)*brightness>>>8)&0xff00);
    }
    static void box(VertexConsumer b,Matrix4f m,int color,float x,float y,float z,float w,float h,float d){
        // A small fixed light ramp keeps the chamfered panels readable even in the preview.
        int side=tint(color,197),bottom=tint(color,150);
        float X=x+w,Y=y+h,Z=z+d;
        b.addVertex(m,x,y,z).setColor(color);b.addVertex(m,x,Y,z).setColor(color);
        b.addVertex(m,X,Y,z).setColor(color);b.addVertex(m,X,y,z).setColor(color);
        b.addVertex(m,x,y,Z).setColor(color);b.addVertex(m,X,y,Z).setColor(color);
        b.addVertex(m,X,Y,Z).setColor(color);b.addVertex(m,x,Y,Z).setColor(color);
        b.addVertex(m,x,y,z).setColor(side);b.addVertex(m,x,y,Z).setColor(side);
        b.addVertex(m,x,Y,Z).setColor(side);b.addVertex(m,x,Y,z).setColor(side);
        b.addVertex(m,X,y,z).setColor(side);b.addVertex(m,X,Y,z).setColor(side);
        b.addVertex(m,X,Y,Z).setColor(side);b.addVertex(m,X,y,Z).setColor(side);
        b.addVertex(m,x,y,z).setColor(color);b.addVertex(m,X,y,z).setColor(color);
        b.addVertex(m,X,y,Z).setColor(color);b.addVertex(m,x,y,Z).setColor(color);
        b.addVertex(m,x,Y,z).setColor(bottom);b.addVertex(m,x,Y,Z).setColor(bottom);
        b.addVertex(m,X,Y,Z).setColor(bottom);b.addVertex(m,X,Y,z).setColor(bottom);
    }

    static void root(RenderPlayerEvent.Post event,AbstractClientPlayer p){
        var pose=event.getPoseStack();
        float t=event.getPartialTick(),s=p.getScale();
        pose.scale(s,s,s);
        var vanilla=(EchoRendererAccess)event.getRenderer();
        vanilla.sv$rotate(p,pose,p.tickCount+t,Mth.rotLerp(t,p.yBodyRotO,p.yBodyRot),t,s);
        pose.scale(-1,-1,1);
        vanilla.sv$scale(p,pose,t);
        pose.translate(0,-1.501,0);
    }

    // Wrist parts use the same local mount while stowed, extending or swinging.
    static void mount(PoseStack pose, AbstractClientPlayer p,boolean wire,boolean first){
        boolean slim=p.getSkin().model()==net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        var stack=p.getItemBySlot(EquipmentSlot.CHEST);
        boolean dressed=!first && !stack.isEmpty(), jacket=dressed && stack.getItem() instanceof Streetwear;
        if(wire){
            // Fit the band to the cross-section of the wrist, including slim skins and sleeves.
            float halfWidth=jacket?(slim?1.99f:2.31f):dressed?3f:slim?1.6f:2.1f;
            float depth=jacket?2.54f:dressed?3f:2.1f;
            pose.translate(jacket?(slim?.91f:1.37f):slim&&!dressed?.5f:1,0,0);
            pose.scale(halfWidth*.5f,1,depth*.5f);
        }else{
            float outside=jacket?(slim?2.86f:3.64f):dressed?4:slim?2:3;
            pose.translate(outside-3.07f,0,0);
        }
    }

    static void render(RenderPlayerEvent.Post e){
        if(!(e.getEntity() instanceof AbstractClientPlayer p) || p.isInvisible() || p.isSpectator() || p.isSleeping())return;
        int gear=Client.gear(p)&~6; // Optics and the installed deck are internal.
        if(gear==0)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null || p.distanceToSqr(mc.player)>4096)return;
        boolean close=p.distanceToSqr(mc.player)<576;
        var model=e.getRenderer().getModel();
        var pose=e.getPoseStack();
        var b=e.getMultiBufferSource().getBuffer(RenderType.debugQuads());
        float t=e.getPartialTick(),age=p.tickCount+t;
        pose.pushPose();
        root(e,p);
        if((gear&1)!=0){
            int modelId=gear>>>8;
            pose.pushPose();
            model.body.translateAndRotate(pose);
            pose.scale(.0625f,.0625f,.0625f);
            var chest=p.getItemBySlot(EquipmentSlot.CHEST);
            float power=starts.computeIfAbsent(p,key->new Activation()).level(age,Sv.active(p));
            if(chest.getItem() instanceof Streetwear){
                // Only the nape jack emerges from the jacket. Keep the embroidery clear.
                pose.translate(0,-.7,4.7);
                box(b,pose.last().pose(),0xff171924,-1.15f,-.5f,0,2.3f,.6f,.37f);
                box(b,pose.last().pose(),lamp(0,power,age,switch(modelId){case 2->0xff5097c7;case 3->0xffffb433;case 4->0xff40ffc0;case 5->0xffef4433;case 6->0xfffff3b2;default->0xff95e96c;}),-.51f,-.39f,.37f,1.02f,.27f,.12f);
            }else{
                pose.translate(0,0,chest.isEmpty()?2.28:3.26);
                switch(modelId){
                    default -> RigData.spine(pose,b,power,age,close);
                    case 2 -> RigData.dynalar(pose,b,power,age,close);
                    case 3 -> RigData.zetatech(pose,b,power,age,close);
                    case 4 -> RigData.qiant(pose,b,power,age,close);
                    case 5 -> RigData.falcon(pose,b,power,age,close);
                    case 6 -> RigData.apogee(pose,b,power,age,close);
                }
            }
            pose.popPose();
        }
        boolean ankle=(gear&32)!=0;
        float charge=ankle?(float)Mth.smoothstep(Client.charge(p)):0,landing=ankle?(float)Mth.smoothstep(Client.landing(p)):0;
        boolean boots=!p.getItemBySlot(EquipmentSlot.FEET).isEmpty();
        boolean pants=!p.getItemBySlot(EquipmentSlot.LEGS).isEmpty();
        for(int s=-1;s<=1;s+=2){
            if((gear&96)!=0){
                pose.pushPose();
                var leg=s<0?model.rightLeg:model.leftLeg;
                leg.translateAndRotate(pose);
                pose.scale(.0625f*s,.0625f,.0625f);
                pose.translate(boots?1.05f:pants?.54f:.23f,0,0);
                if(boots)pose.translate(0,0,-.36f);
                if(ankle)RigData.tendons(pose,b,Math.min(1,charge+landing*.93f),age,close);
                else RigData.sprint(pose,b,Mth.clamp(Math.abs(leg.xRot)*.91f,0,1),age,close);
                pose.popPose();
            }
            if((gear&152)!=0 && !ArmsClient.rendering(p)){
                pose.pushPose();
                (s<0?model.rightArm:model.leftArm).translateAndRotate(pose);
                pose.scale(.0625f*s,.0625f,.0625f);
                mount(pose,p,(gear&144)!=0,false);
                if((gear&16)!=0)RigData.filament(pose,b,0,0,close);
                else if((gear&128)!=0)RigData.gorilla(pose,b,0,0,close);
                else RigData.mantis(pose,b,0,0,close);
                pose.popPose();
            }
        }
        pose.popPose();
    }

}
