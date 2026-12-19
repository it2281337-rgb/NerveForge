package dev.sv;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
public final class LegClient {
    static final KeyMapping key=new KeyMapping("key.sandevistan.spring",GLFW.GLFW_KEY_UNKNOWN,"key.categories.sandevistan");
    private static boolean automatic;
    static void spring(){automatic=!automatic;}
    static int held,cooldown;
    private static boolean waitRelease;
    @EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){event.register(key);}
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null || Client.profile==null){automatic=false;held=cooldown=0; waitRelease=false;return;}
        if(mc.isPaused())return;
        if(cooldown>0)cooldown--;
        while(key.consumeClick()){} // Hold time, not key repeat events, drives the charge.
        if(automatic && held>=LegStats.of(Client.profile.mask()).charge()+1)automatic=false;
        boolean down=automatic || key.isDown() && !Wheel.conflict(key);
        if(!down)waitRelease=false;
        if(mc.screen!=null || Client.profile.legs()!=1 || Client.profile.jam()>0 || !p.isAlive()
                || !p.onGround() || p.getAbilities().flying || p.isPassenger() || p.isInWaterOrBubble()){
            if(held>0)PacketDistributor.sendToServer(new Legs.Input(2));
            automatic=false;held=0; waitRelease=key.isDown();return;
        }
        if(down && !waitRelease && cooldown==0){
            if(held++==0)PacketDistributor.sendToServer(new Legs.Input(1));
            if(held>=95){held=0;waitRelease=true;PacketDistributor.sendToServer(new Legs.Input(2));}
        }else if(held>0){
            PacketDistributor.sendToServer(new Legs.Input(0));
            if(held>=3)cooldown=LegStats.of(Client.profile.mask()).cooldown();
            held=0;
        }
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(Client.profile==null || mc.screen!=null || mc.options.hideGui || mc.player==null)return;
        int jam=Client.profile.jam();
        var stats=LegStats.of(Client.profile.mask());
        float pulse=Client.landing(mc.player);
        if(pulse>0 && Client.profile.legs()==1){
            var screen=event.getGuiGraphics();
            int x=screen.guiWidth()/2,y=screen.guiHeight()-53;
            for(int sign:new int[]{-1,1})for(int i=0;i<3;i++){
                int edge=x+sign*(int)(32+45*(1-pulse)+i*6);
                screen.fill(edge,y+i,edge+4,y+i+2,((int)(220*pulse)<<24)|0x55eff9);
            }
        }
        if(jam==0 && held==0 && (cooldown==0 || Client.profile.legs()!=1))return;
        var g=event.getGuiGraphics();
        int x=g.guiWidth()/2,y=g.guiHeight()-82;
        boolean primed=held>=stats.charge() && Skill.SHOCKWAVE.owned(Client.profile.mask());
        int color=jam>0?0xffff585b:primed?0xffffcf59:held>0?0xff55eff9:0xffff9189;
        Component text=jam>0?Component.translatable("sv.jammed",(jam+19)/20):
            Component.translatable(held>0?"sv.spring":"sv.charge",held>0?Math.min(100,held*100/stats.charge()):100-cooldown*100/stats.cooldown());
        int half=Math.max(46,mc.font.width(text)/2+6);
        Hud.panel(g,x-half,y-4,half*2,21,color,false);
        float ratio=jam>0?1:held>0?Math.min(1,held/(float)stats.charge()):1-cooldown/(float)stats.cooldown();
        Hud.gauge(g,x-half+5,y+10,half*2-11,16,ratio,color);
        for(int i=0;i<3;i++){
            int d=half+4+i*3;
            g.fill(x-d,y+4+i*2,x-d+3,y+6+i*2,color);
            g.fill(x+d-3,y+4+i*2,x+d,y+6+i*2,color);
        }
        if(primed && jam==0){
            int d=(int)(net.minecraft.Util.getMillis()%600/60);
            int glow=((230-d*20)<<24)|0xffcf59;
            for(int side:new int[]{-1,1}){
                int edge=x+side*(half+15+d);
                g.fill(edge,y+2,edge+1,y+13,glow);
            }
        }
        g.drawCenteredString(mc.font,text,x,y,color);
    }
}