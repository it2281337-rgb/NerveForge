package dev.sv;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Vector3f;

/** Wrist geometry is anchored in the animated skin's arm coordinate space in both cameras. */
final class ArmMesh {
    private static Vector3f cuff(PoseStack stack,VertexConsumer b,int side,ArmsClient.Animation a,float t,AbstractClientPlayer p,boolean first){
        float slide=a.length(t),cut=a.cut(t);
        stack.scale(-side*.0625f,.0625f,.0625f);
        Wear.mount(stack,p,a.kind!=1,first);
        if(a.kind==3){RigData.gorilla(stack,b,slide,Math.max(cut,a.power()*.6f),true);return null;}
        if(a.kind==2)return RigData.filament(stack,b,slide,cut,true);
        return RigData.mantis(stack,b,slide,(first?0:34)*slide+12*cut-7*a.wind(t),true);
    }

    // An interpolated arc between the two actual wrist emitters, rendered as crossed ribbons.
    private static void filament(VertexConsumer b,Vector3f left,Vector3f right,Vector3f forward,Vector3f up,
                                 ArmsClient.Animation a,float t,int clock,boolean first){
        if(left==null || right==null)return;
        float amount=a.length(t),phase=a.phase(t),age=clock+t;
        if(amount<.015f)return;
        float turn=a.previousSwing%2==0?1:-1;
        float x=left.x,y=left.y,z=left.z;
        var across=forward.cross(up,new Vector3f()).normalize();
        float loose=1-a.cut(t);
        // Emitters stay fixed. A travelling wave delays the tip, then runs back down the other arm.
        int segments=first?40:32;
        for(int i=1;i<=segments;i++){
            float u=(float)i/segments,arc=Mth.sin(Mth.PI*u),bell=4*u*(1-u)*amount;
            float delay=.19f*arc+.10f*(turn>0?u:1-u);
            float local=Mth.clamp((phase-delay)/(1-delay),0,1);
            float snap=ArmsClient.Animation.pulse(local,.27f);
            float follow=ArmsClient.Animation.pulse((local-.31f)/.69f,.35f);
            float ripple=Mth.sin(age*.24f-u*8+5*local);
            float sag=(first?.185f:.36f)*loose*(1+.1f*ripple);
            float sling=turn*(local-.27f)*snap;
            float reach=bell*((first?.25f:.31f)+(first?1.95f:4.63f)*snap+.16f*follow);
            float lift=bell*(-sag+(first?.035f:.71f)*snap+.025f*ripple+
                      (first?.34f:1.55f)*sling+(u-.5f)*turn*(first?.26f:.71f)*snap);
            float drift=bell*((first?1.9f:6.7f)*sling+turn*follow*(first?.07f:.26f)
                      +loose*((u-.5f)*(first?.46f:.72f)+.03f*ripple));
            float nx=Mth.lerp(u,left.x,right.x)+reach*forward.x+lift*up.x+drift*across.x;
            float ny=Mth.lerp(u,left.y,right.y)+reach*forward.y+lift*up.y+drift*across.y;
            float nz=Mth.lerp(u,left.z,right.z)+reach*forward.z+lift*up.z+drift*across.z;
            float spark=Math.max(0,1-Math.abs(u*2-1+Mth.sin(age*.23f))*11);
            float core=(first?.0032f:.0055f)*amount*(1+.33f*snap);
            // View-space dual ribbons stay visible when the loop turns edge-on.
            for(int j=0;j<6;j++){
                float r=j<2?core*(4+snap):j<4?core*1.93f:core;
                int col=j<2?0x39ff6405:j<4?0xf9ff790e:spark>.24f?0xfffffde2:0xffffd773;
                float dx=j%2==0?r:0,dy=j%2==0?0:r;
                b.addVertex(x-dx,y-dy,z).setColor(col);b.addVertex(x+dx,y+dy,z).setColor(col);
                b.addVertex(nx+dx,ny+dy,nz).setColor(col);b.addVertex(nx-dx,ny-dy,nz).setColor(col);
            }
            x=nx;y=ny;z=nz;
        }
    }

    static void first(RenderHandEvent e,ArmsClient.Animation a,AbstractClientPlayer p,int clock){
        if(!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer))return;
        var stack=e.getPoseStack();
        var buffers=e.getMultiBufferSource();
        float t=e.getPartialTick(),s=a.length(t),cut=a.cut(t);
        Vector3f left=null,right=null;
        for(int side=-1;side<=1;side+=2){
            boolean main=(side==1)==(p.getMainArm()==HumanoidArm.RIGHT);
            if(!main && !p.getOffhandItem().isEmpty())continue;
            boolean wire=a.kind==2,lead=a.lead(main)||!p.getOffhandItem().isEmpty();
            float swing=cut*(wire?(lead?.64f:.25f):(lead?1:.11f));
            float draw=a.wind(t)*(lead?1:.23f),dash=a.dash(t);
            float settle=ArmsClient.Animation.pulse((a.phase(t)-.38f)/.62f,.35f)*(lead?1:.21f);
            if(a.kind==3){draw+=a.power()*(lead?.1f:.9f);swing*=1.35f;}
            float breath=.007f*Mth.sin((clock+t)*.19f+side*.4f)*s;
            stack.pushPose();
            stack.translate(side*(.49f-.13f*swing+.06f*draw-.035f*settle),
                -.66f+.255f*s+.08f*swing+.05f*draw-.04f*settle+breath,
                -.285f-.15f*swing+.055f*draw-.12f*dash);
            stack.mulPose(Axis.YP.rotationDegrees(side*(10+27*swing-9*draw+8*settle)));
            stack.mulPose(Axis.XP.rotationDegrees(104+6*swing+7*draw-5*settle+6*dash));
            stack.mulPose(Axis.ZP.rotationDegrees(side*(8*draw-9*swing+6*dash)));
            stack.scale(-.88f,-.88f,.88f);
            stack.translate(side*.3125f,-.125f,0);
            if(side>0)renderer.renderRightHand(stack,buffers,e.getPackedLight(),p);
            else renderer.renderLeftHand(stack,buffers,e.getPackedLight(),p);
            var part=side>0?renderer.getModel().rightArm:renderer.getModel().leftArm;
            part.translateAndRotate(stack);
            var emitter=cuff(stack,buffers.getBuffer(RenderType.debugQuads()),side,a,t,p,true);
            if(side>0)right=emitter;else left=emitter;
            stack.popPose();
        }
        if(a.kind==2){
            // An occupied offhand is rendered by Minecraft. Loop the filament back to the main cuff.
            if(left==null)left=right;
            if(right==null)right=left;
            var basis=stack.last().pose();
            var forward=basis.transformDirection(0,0,-1,new Vector3f());
            var up=basis.transformDirection(0,1,0,new Vector3f());
            filament(buffers.getBuffer(RenderType.debugQuads()),left,right,forward,up,a,t,clock,true);
        }
    }

    static void third(RenderPlayerEvent.Post e,ArmsClient.Animation a,int clock){
        if(!(e.getEntity() instanceof AbstractClientPlayer p))return;
        var stack=e.getPoseStack();
        var b=e.getMultiBufferSource().getBuffer(RenderType.debugQuads());
        float t=e.getPartialTick();
        stack.pushPose();
        Wear.root(e,p);
        var m=stack.last().pose();
        var forward=m.transformDirection(0,0,-1,new Vector3f());
        var up=m.transformDirection(0,-1,0,new Vector3f());
        stack.pushPose();
        e.getRenderer().getModel().leftArm.translateAndRotate(stack);
        var left=cuff(stack,b,-1,a,t,p,false);
        stack.popPose();
        e.getRenderer().getModel().rightArm.translateAndRotate(stack);
        var right=cuff(stack,b,1,a,t,p,false);
        if(!p.getOffhandItem().isEmpty()){
            if(p.getMainArm()==HumanoidArm.RIGHT)left=right;
            else right=left;
        }
        filament(b,left,right,forward,up,a,t,clock,false);
        stack.popPose();
    }
}