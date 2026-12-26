package dev.sv;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;

/** Sensor errors are GUI primitives. They have no entity, hitbox, or network ID. */
final class NeuralHud {
    static void audio(){
        var mc=Minecraft.getInstance();
        if(mc.player==null || Client.profile==null)return;
        int stage=Client.profile.inventory().getOrDefault("severity",0);
        float volume=(float)(Settings.distortion.get()*Settings.volume.get());
        if(stage==0 || volume==0)return;
        int offset=(int)(mc.level.getGameTime()%(120-25*stage));
        if(offset==0 || offset==5)mc.getSoundManager().play(SimpleSoundInstance.forUI(
            Sv.sounds.get(stage==3?"warn":"scan").get(),offset==0?.58f:1.55f,volume*stage*.16f));
    }
    static void render(GuiGraphics g){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.screen!=null || mc.options.hideGui || Client.profile==null)return;
        var data=Client.profile.inventory();
        int stress=data.getOrDefault("stress",0),stage=data.getOrDefault("severity",0);
        if(stress==0 && !data.containsKey("burst"))return;
        int w=g.guiWidth(),h=g.guiHeight(),y=h-82;
        int color=stage>=2?0xffff484f:stage==1?0xffffbb45:0xff58e4e6;
        String label=I18n.get("edge.stage."+stage);
        if(stage<3)label+=" "+stress+"%";
        if(stage>=2 && data.containsKey("residue"))label+="  / "+data.get("residue");
        g.fill(5,y-3,13+mc.font.width(label),y+11,0xc1110b18);
        g.fill(6,y+9,6+stress*mc.font.width(label)/100,y+10,color);
        g.drawString(mc.font,label,8,y,color);
        if(data.containsKey("burst"))g.drawString(mc.font,"EDGERUNNER",8,y-13,0xffffba33);
        for(var slot:BodySlot.values())if(data.containsKey("offline."+slot.id()))
            g.drawString(mc.font,"ERR / "+slot.item(Math.max(1,Client.profile.kind(slot))).getDescription().getString(),8,y+13,0xffff484f);
        double intensity=Settings.noise.get()*Settings.fx.get();
        if(stage==0 || intensity==0)return;
        if(stage==3){
            int shade=((int)(intensity*175)<<24)|0x570013;
            g.fillGradient(0,0,w,h/4,shade,0);
            g.fillGradient(0,h*3/4,w,h,0,shade);
        }
        boolean calm=Settings.reduceFlash.get();
        long t=Util.getMillis(),step=calm?0:t/150;
        for(int i=0;i<stage*4;i++){
            int x=(int)((step*37+i*83)%w),row=(int)((step*13+i*19)%h);
            if(row>=y-17 && row<=y+25)continue;
            g.fill(x,row,x+15+i*3,row+1,((int)(intensity*(calm?32:100))<<24)|(i%2==0?0xff3146:0x45ebff));
        }
        if(stage<2)return;
        int period=stage==3?4000:6800;
        double phase=(t%period)/(calm?900.0:1450.0);
        if(phase>=1)return;
        int x=(t/period%2==0?w/5:w*4/5)+(int)(phase*12),top=h/2-18;
        int a=(int)(Math.sin(phase*Math.PI)*intensity*205),dark=a<<24|0x231428,red=a<<24|0xff364d;
        g.fill(x-6,top,x+6,top+12,dark);
        g.fill(x-4,top+6,x-2,top+8,red);
        g.fill(x+2,top+6,x+4,top+8,red);
        g.fill(x-5,top+12,x+5,top+28,dark);
        for(int side:new int[]{-1,1}){
            int foot=x+side*(4+(int)(2*Math.sin(phase*9)));
            g.fill(foot-2,top+28,foot+2,top+42,dark);
            g.fill(x+side*7-2,top+12,x+side*7+2,top+24,dark);
        }
        if(EyeClient.active && a>8){
            g.fill(x-12,top-4,x+12,top-3,red);
            g.drawCenteredString(mc.font,"[ ? / 14 m ]",x,top-15,red);
        }
    }
}
