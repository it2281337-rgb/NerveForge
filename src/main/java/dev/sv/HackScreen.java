package dev.sv;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

final class HackScreen extends Screen {
    private static final int RED=0xffff6564, CYAN=0xff46e5ec, GOLD=0xffffc45e;
    private final long opened=net.minecraft.Util.getMillis();
    private HackScreen(){super(Component.translatable("net.title"));}
    static void open(){
        Minecraft.getInstance().setScreen(new HackScreen());
        Client.play("link_open");
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){}
    @Override public void tick(){
        if(minecraft.player==null || Client.profile==null || !Client.profile.deck() || !minecraft.player.isAlive())onClose();
    }
    private float scale(){return Math.min(width/400f,height/221f);}
    private static String seconds(int ticks){return CyberScreen.number(ticks/20.0)+" s";}
    static List<Integer> chips(){
        List<Integer> list=new ArrayList<>();
        if(Client.profile==null)return list;
        int n=Rig.of(Client.profile.kind(BodySlot.DECK)).slots;
        for(int i=0;i<n;i++){
            int code=Client.profile.inventory().getOrDefault(Rig.key(i),-1);
            if(code>=0 && code<Deck.ALL.length)list.add(code);
        }
        return list;
    }
    static int reserved(Deck.Status status){
        return status.queue().stream().mapToInt(i->Deck.ALL[i].cost).sum();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        var profile=Client.profile;
        var state=DeckClient.status;
        if(profile==null || state==null)return;
        var rig=Rig.of(profile.kind(BodySlot.DECK));
        float scale=scale();
        double x=mx/scale,y=my/scale;
        int right=(int)(width/scale)-139;
        g.pose().pushPose();
        g.pose().scale(scale,scale,1);
        int reveal=(int)Math.clamp((net.minecraft.Util.getMillis()-opened)*2,0,400);
        g.fillGradient(4,4,162,218,0xe7380d1b,0xe5090b16);
        g.fill(4,4,4+Math.min(158,reveal),6,RED);
        g.drawString(font,title,9,10,RED);
        int available=state.charge()/10-reserved(state);
        g.drawString(font,"RAM "+available+"/"+rig.capacity(profile.mask()),97,10,CYAN);
        var chips=chips();
        if(chips.isEmpty())g.drawString(font,I18n.get("deck.msg10"),9,36,RED);
        g.fillGradient(right,4,right+135,205,0xf52c0e18,0xe90a0d19);
        g.fill(right,4,right+135,6,RED);
        g.fill(right+5,141,right+130,142,0x88fa5565);
        var scan=EyeClient.active?EyeClient.target:null;
        var entity=state.left()>0?minecraft.level.getEntity(state.lockedId()):
            scan!=null?minecraft.level.getEntity(scan.entity()):minecraft.crosshairPickEntity;
        if(state.queue().isEmpty()){
            g.drawWordWrap(font,Component.translatable("net.hint"),right+6,28,119,0xffddb4ba);
            if(entity!=null){
                g.drawString(font,font.plainSubstrByWidth(entity.getDisplayName().getString(),120),right+6,63,CYAN);
                int resist=scan!=null?scan.resist():Deck.resistance(entity);
                if(scan!=null || !(entity instanceof net.minecraft.world.entity.player.Player))
                    g.drawString(font,I18n.get("net.resist",resist),right+6,84,GOLD);
            }
        }
        int row=0;
        for(int id:chips){
            int top=23+row++*18;
            boolean over=x>=6 && x<160 && y>=top && y<top+18;
            var pr=Deck.ALL[id];
            int cooldown=state.cooldowns().get(id);
            int tone=cooldown>0 || available<pr.cost?RED:CYAN;
            g.fill(6,top,160,top+17,over?0x805acac9:0x5028152b);
            g.fill(6,top,8,top+17,tone);
            g.renderItem(Sv.CHIPS.get(id).get().getDefaultInstance(),9,top);
            g.drawString(font,font.plainSubstrByWidth(I18n.get("deck.name"+id),94),27,top+4,over?GOLD:tone);
            g.drawString(font,cooldown>0?seconds(cooldown):pr.cost+" R",124,top+4,tone);
            if(over){
                String stats=pr.cost+" RAM  /  "+seconds(rig.ticks(pr,profile.mask()))+"  /  "+
                    rig.range(pr,EyeClient.active,profile.mask())+" m";
                g.drawString(font,stats,9,206,GOLD);
                g.drawWordWrap(font,Component.translatable(Sv.CHIPS.get(id).get().getDescriptionId()+".about"),right+6,146,122,CYAN);
            }
        }

        g.fill(right,4,right+135,6,RED);
        g.drawString(font,I18n.get("net.queue")+"  "+reserved(state)+" RAM",right+6,11,GOLD);
        int line=27;
        for(int id:state.queue()){
            g.drawString(font,font.plainSubstrByWidth(I18n.get("deck.name"+id),123),right+6,line,CYAN);
            line+=12;
        }
        if(state.left()>0){
            g.fill(right+5,77,right+5+125*(state.total()-state.left())/state.total(),79,CYAN);
            g.drawString(font,seconds(state.left())+"  /  "+I18n.get("net.resist",state.resistance()),right+6,84,CYAN);
        }
        if(state.duration()>0)g.drawString(font,font.plainSubstrByWidth(I18n.get("deck.name"+state.effect()),78)+" "+seconds(state.duration()),right+6,98,GOLD);
        if(DeckClient.timeout>0)g.drawWordWrap(font,Component.translatable("deck.msg"+DeckClient.reason),right+6,112,120,RED);
        g.drawString(font,I18n.get("net.cancel"),right+6,190,x>=right && y>=185?GOLD:RED);
        g.pose().popPose();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        double x=mx/scale(),y=my/scale();
        if(button==1 || x>=width/scale()-139 && y>=185 && y<205){
            PacketDistributor.sendToServer(new Deck.Request(-2));
            return true;
        }
        int row=(int)((y-23)/18);
        var list=chips();
        if(button!=0 || x<6 || x>=160 || y<23 || row>=list.size())return false;
        PacketDistributor.sendToServer(new Deck.Request(32+list.get(row)));
        Client.play("select");
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(Client.toggle.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
}
