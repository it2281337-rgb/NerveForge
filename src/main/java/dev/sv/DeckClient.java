package dev.sv;

import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="sandevistan", value=Dist.CLIENT)
public final class DeckClient {
    static final KeyMapping next=new KeyMapping("key.deck.next",GLFW.GLFW_KEY_UNKNOWN,"key.categories.sandevistan");
    static final KeyMapping upload=new KeyMapping("key.deck.start",GLFW.GLFW_KEY_UNKNOWN,"key.categories.sandevistan");
    @EventBusSubscriber(modid="sandevistan", value=Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){
            event.register(next);event.register(upload);
        }
    }
    static Deck.Status status;
    static final int PANEL_HEIGHT=85;
    private static int selected,show;
    static int reason,timeout;
    private static final int CYAN=0xff51f4f4,GOLD=0xffffcd57,WHITE=0xffffe7de,PINK=0xffff625c;
    private static long lastFrame,lastUpdate;
    static final PanelMotion motion=new PanelMotion(247);
    private static float focus,ram;
    private static final int[][] GLYPHS={
        {8,42,73,73,65,34,28}, {28,34,34,127,119,119,127},
        {2,29,38,73,50,92,32}, {6,12,24,62,12,24,16},
        {8,40,42,107,42,10,8}, {28,34,65,127,65,34,28},
        {28,34,1,73,69,34,120}
    };
    private static void icon(GuiGraphics g,int x,int y,int index,int color){
        int[] rows=GLYPHS[index%GLYPHS.length];
        for(int j=0;j<7;j++){
            for(int i=0;i<7;i++){
                if((rows[j]&(64>>i))==0)continue;
                int start=i;
                while(i<6 && (rows[j]&(32>>i))!=0)i++;
                g.fill(x+start,y+j,x+i+1,y+j+1,color);
            }
        }
    }
    static void receive(Deck.Status data){
        if(status!=null && selected!=data.index())show=60;
        if(status!=null && data.reason()==0 && data.left()==0 &&
            data.index()==status.index() && status.waiting()>0 && data.waiting()==0)
            Client.play("rearmed");
        status=data;selected=data.index();lastUpdate=net.minecraft.Util.getMillis();
        if(data.reason()!=0){
            reason=data.reason();timeout=24;show=44;
            Client.play(reason==1?"hack":reason==6?"hack_done":"hack_fail");
        }
    }
    private static void send(int op){
        if(Client.profile==null || !Client.profile.deck()){
            Minecraft.getInstance().player.displayClientMessage(Component.translatable("deck.msg7"),true);
            return;
        }
        show=65;timeout=0;
        PacketDistributor.sendToServer(new Deck.Request(op));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.player==null || Client.profile==null || !Client.profile.deck()){
            status=null;timeout=show=selected=0;motion.reset();
        }
        if(mc.player==null || mc.isPaused())return;
        if(show>0)show--;
        if(timeout>0)timeout--;
        while(next.consumeClick())if(!Wheel.conflict(next) && mc.screen==null && (status==null || status.left()==0)){
            var chips=HackScreen.chips();
            if(chips.isEmpty())continue;
            selected=chips.get(Math.floorMod(chips.indexOf(selected)+(Screen.hasShiftDown()?-1:1),chips.size()));
            send(selected);
        }
        while(upload.consumeClick())if(!Wheel.conflict(upload) && mc.screen==null)send(-1);
    }
    private static String time(int ticks){
        return Integer.toString(ticks/20)+"."+(ticks%20)/2+(ticks%2==0?"":"5");
    }
    static void line(GuiGraphics g,String text,int x,int y,int limit,int color){
        var font=Minecraft.getInstance().font;
        if(font.width(text)>limit*1.35f)text=font.plainSubstrByWidth(text,(int)(limit*1.35f)-8)+"…";
        g.pose().pushPose();g.pose().translate(x,y,0);
        g.pose().scale(Math.min(1,limit/(float)Math.max(1,font.width(text))),1,1);
        g.drawString(font,text,0,0,color,false);g.pose().popPose();
    }
    // Stagger the cards on a single clock, independent of server status packets.
    private static int entranceOffset(long elapsed,int delay,int width){
        float remaining=1-Math.clamp((elapsed-delay)/145f,0f,1f);
        return Math.round((width+13)*remaining*remaining*remaining);
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        var profile=Client.profile;
        var s=status;
        if(mc.screen instanceof HackScreen)return;
        if(mc.player==null || mc.screen!=null || mc.options.hideGui || profile==null || !profile.deck() ||
            profile.jam()>0 || s==null || mc.player.isSpectator() || !mc.player.isAlive()){
            motion.reset();
            return;
        }
        var g=event.getGuiGraphics();
        var prog=Deck.ALL[selected];
        var rig=Rig.of(profile.kind(BodySlot.DECK));
        int cap=rig.capacity(profile.mask()), w=Math.min(126,g.guiWidth()*34/100);
        int x=6,y=EyeHud.panelTop(g.guiHeight(),PANEL_HEIGHT);
        long now=net.minecraft.Util.getMillis();
        boolean visible=show>0 || EyeClient.active || s.left()>0;
        boolean opening=motion.position()==0;
        long elapsed=motion.advance(now,visible);
        if(elapsed==0)return;
        float f=opening || now-lastFrame>300 || Visual.strength<=0?1:1-(float)Math.exp(-(now-lastFrame)/49.);
        lastFrame=now;
        var chips=HackScreen.chips();
        int slot=Math.max(0,chips.indexOf(selected));
        int offset=Math.max(0,slot-2);
        focus+=(slot-offset-focus)*f;

        int free=Math.max(0,s.charge()-10*HackScreen.reserved(s));
        ram+=(free-ram)*f;
        int c=free<prog.cost*10?PINK:s.waiting()>0?GOLD:CYAN;
        int base=x;
        x=base-entranceOffset(elapsed,0,w);
        EyeHud.glass(g,x,y,w,20,PINK);
        line(g,"RAM",x+6,y+4,20,PINK);
        line(g,free/10+"."+free%10+" / "+cap,x+30,y+4,w-36,c);
        for(int i=0;i<cap;i++){
            int l=x+6+i*(w-12)/cap,r=x+5+(i+1)*(w-12)/cap;
            g.fill(l,y+14,r,y+17,0xff643040);
            int tenth=Math.clamp(Math.round(ram)-i*10,0,10);
            if(tenth>0)g.fill(l,y+14,l+(r-l)*tenth/10,y+17,i<prog.cost?c:0xff438e9d);
        }
        if(elapsed<215){
            int beam=x+2+Math.round((w-5)*elapsed/215f);
            g.fill(beam-3,y+1,beam,y+18,0x4051f4f4);
            g.fill(beam,y+1,beam+1,y+18,CYAN);
        }
        // The selected card steps out of the stack as the focus rail catches up.
        int slide=y+21+Math.round(focus*11);
        int rail=base-entranceOffset(elapsed,18+Math.round(focus*12),w);
        g.fill(rail-3,slide,rail-1,slide+10,c);
        for(int j=0;j<3 && j+offset<chips.size();j++){
            int i=chips.get(j+offset);
            int row=y+22+j*11;
            boolean low=free<10*Deck.ALL[i].cost,chosen=i==selected;
            int start=base-entranceOffset(elapsed,18+j*12,w)+Math.round(5*Math.max(0,1-Math.abs(focus-j)));
            int end=start+w,ink=0xff230d1b;
            int bg=chosen?PINK:0xe51e101e;
            g.fill(start,row-1,end-2,row+9,bg);
            g.fill(end-2,row-1,end,row+7,bg);
            g.fill(start,row-1,start+15,row+9,chosen?0xff541624:0x89431b2a);
            g.fill(start,row-1,start+1,row+9,chosen?CYAN:0xffa4434e);
            g.fill(end-15,row,end-14,row+8,chosen?0xff8d252b:0xff5b2335);
            icon(g,start+4,row+1,i,chosen?WHITE:low?0xffb66265:0xffff7772);
            line(g,I18n.get("deck.name"+i),start+18,row+1,w-35,chosen?ink:low?0xffca8b8d:WHITE);
            line(g,Integer.toString(Deck.ALL[i].cost),end-11,row+1,9,chosen?ink:low?PINK:CYAN);
        }
        x=base-entranceOffset(elapsed,102,w);
        EyeHud.glass(g,x,y+55,w,30,PINK);
        int range=rig.range(prog,EyeClient.active,profile.mask());
        line(g,I18n.get("deck.range",range,time(rig.ticks(prog,profile.mask())),time(s.waiting()>0?s.waiting():prog.cool)),x+6,y+58,w-12,s.waiting()>0?GOLD:WHITE);
        g.fill(x+5,y+67,x+w-5,y+69,0xff743543);
        if(s.left()>0 || s.waiting()>0){
            // Animate between server updates but never report completion before confirmation.
            float advance=mc.isPaused() || Visual.strength<=0?0:Math.clamp((now-lastUpdate)/50f,0f,4f);
            float progress=s.left()>0?1-Math.max(.5f,s.left()-advance)/Math.max(1,s.total()):
                1-Math.max(.5f,s.waiting()-advance)/Math.max(1,prog.cool);
            int end=x+5+Math.round((w-10)*Math.clamp(progress,0,1));
            g.fill(x+5,y+67,end,y+69,s.left()>0?CYAN:GOLD);
            g.fill(end-1,y+110,end,y+114,WHITE);
        }
        boolean feedback=timeout>0 || s.left()>0;
        String text=feedback?I18n.get("deck.msg"+(s.left()>0?1:reason)):
            I18n.get("net.open",Client.toggle.getTranslatedKeyMessage().getString());
        if(s.left()>0 && s.lockedId()>=0 && mc.level!=null){
            var host=mc.level.getEntity(s.lockedId());
            if(host!=null && host.isAlive() && !host.isInvisibleTo(mc.player)){
                icon(g,x+6,y+72,5,CYAN);
                line(g,host.getName().getString(),x+17,y+72,w-48,WHITE);
                line(g,(100-100*s.left()/Math.max(1,s.total()))+"%",x+w-28,y+72,24,CYAN);
                return;
            }
        }
        line(g,text,x+6,y+72,w-12,feedback && reason>1 && reason<6?PINK:CYAN);
    }
}
