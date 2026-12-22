package dev.sv;

import java.util.HashMap;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
public final class PhysiologyClient {
    private static final HashMap<UUID,Long> camo=new HashMap<>();
    private static Physiology.Signal status;
    private static long received;
    private static Object world;
    static int skinLeft(boolean active){
        var level=Minecraft.getInstance().level;
        if(status==null || level==null || level!=world)return 0;
        return Math.max(0,(active?status.veil():status.skin())-(int)(level.getGameTime()-received));
    }
    static void receive(Physiology.Signal s){
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null)return;
        if(world!=mc.level){world=mc.level;camo.clear();status=null;}
        long now=mc.level.getGameTime();
        if(s.veil()>0)camo.put(s.owner(),now+Math.min(s.veil(),20));else camo.remove(s.owner());
        if(s.owner().equals(mc.player.getUUID())){status=s;received=now;}
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var level=Minecraft.getInstance().level;
        if(world!=level){world=level;camo.clear();status=null;}
        else if(level!=null && !camo.isEmpty())camo.values().removeIf(t->t<=level.getGameTime());
    }

    // Distort the whole posed model, including attached clothing and arm rigs.
    private static boolean pushed;
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void pre(RenderPlayerEvent.Pre e){
        var player=e.getEntity();
        if(!player.isAlive() || !camo.containsKey(player.getUUID()) || Visual.strength<=0)return;
        float age=player.tickCount+e.getPartialTick();
        float wave=(float)Math.sin(age*1.7)*Visual.strength;
        var pose=e.getPoseStack();
        pose.pushPose();pushed=true;
        pose.translate(wave*.045f,0,0);
        pose.scale(1+.12f*wave,1-.045f*wave,1-.1f*wave);
        pose.last().pose().m10(pose.last().pose().m10()+.11f*wave);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void post(RenderPlayerEvent.Post e){
        if(pushed){e.getPoseStack().popPose();pushed=false;}
    }

    static int hintTop(long gameTime){
        long elapsed=Math.max(0,gameTime-received);
        boolean chips=status!=null && (status.blood()>elapsed || status.skin()>elapsed || status.nerves()>elapsed);
        boolean rage=ArmsClient.berserkRemaining()>0;
        return chips?(rage?46:22):(rage?30:10);
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(status==null || mc.level==null || mc.player==null || !mc.player.isAlive() ||
            mc.options.hideGui || mc.screen!=null || mc.player.isSpectator())return;
        var g=event.getGuiGraphics();
        int elapsed=(int)Math.max(0,mc.level.getGameTime()-received);
        int n=(status.blood()>elapsed?1:0)+(status.skin()>elapsed?1:0)+(status.nerves()>elapsed?1:0);
        if(n==0)return;
        boolean hidden=status.veil()>elapsed,flash=status.pulse()>elapsed;
        if((hidden || flash) && Visual.strength>0){
            int color=(Math.round(Visual.strength*70)<<24)|(flash?0xffab33:0x2eefef);
            g.fillGradient(0,0,g.guiWidth(),22,color,color&0xffffff);
            g.fillGradient(0,g.guiHeight()-22,g.guiWidth(),g.guiHeight(),color&0xffffff,color);
        }
        int x=(g.guiWidth()-n*41)/2;
        g.pose().pushPose();
        if(ArmsClient.berserkRemaining()>0)g.pose().translate(0,24,0);
        if(status.blood()>elapsed){chip(g,x,status.blood()-elapsed,0xffff6d6d,0);x+=41;}
        if(status.skin()>elapsed){chip(g,x,(hidden?status.veil():status.skin())-elapsed,hidden?0xff51f4f4:0xffced7ea,1);x+=41;}
        if(status.nerves()>elapsed)chip(g,x,(flash?status.pulse():status.nerves())-elapsed,flash?0xffffcb60:0xffced7ea,2);
        g.pose().popPose();
    }
    private static void chip(GuiGraphics g,int x,int ticks,int color,int type){
        Hud.panel(g,x,4,39,14,color,false);
        if(type==0){
            g.fill(x+6,7,x+9,15,color);g.fill(x+4,10,x+11,12,color);
        }else if(type==1){
            for(int j=0;j<3;j++)g.fill(x+4+j,8+j*2,x+11-j,9+j*2,color);
        }else{
            for(int j=0;j<4;j++)g.fill(x+7-j,7+j*2,x+10-j,9+j*2,color);
        }
        g.drawString(Minecraft.getInstance().font,""+((ticks+19)/20),x+14,7,color,false);
    }
}
