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
        Client.play("deck_open");
    }
    @Override public void onClose(){CyberScreen.closeTrace();Client.play("deck_close");super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){}
    @Override public void tick(){
        if(minecraft.player==null || Client.profile==null || !Client.profile.deck() || !minecraft.player.isAlive())onClose();
    }
    private static String seconds(int ticks){return CyberScreen.number(ticks/20.0)+" s";}
    private static Net.Profile chipSource;
    private static List<Integer> cachedChips=List.of();
    private final Map<Integer,net.minecraft.world.item.ItemStack> icons=new HashMap<>();
    private final float[] focus=new float[Deck.ALL.length];
    private long lastFrame=opened;
    static void clearCache(){chipSource=null;cachedChips=List.of();}
    static List<Integer> chips(){
        if(chipSource==Client.profile)return cachedChips;
        chipSource=Client.profile;
        List<Integer> list=new ArrayList<>();
        if(Client.profile==null)return cachedChips=List.of();
        int n=Rig.of(Client.profile.kind(BodySlot.DECK)).slots;
        for(int i=0;i<n;i++){
            int code=Client.profile.inventory().getOrDefault(Rig.key(i),-1);
            if(code>=0 && code<Deck.ALL.length)list.add(code);
        }
        return cachedChips=List.copyOf(list);
    }
    static int reserved(Deck.Status status){
        int n=0;for(int i:status.queue())n+=Deck.ALL[i].cost;return n;
    }

    private static final int WIDTH=142, HEADER=20, ROW=13;
    private record Layout(int left,int top,float scale){
        double x(double mouse){return (mouse-left)/scale;}
        double y(double mouse){return (mouse-top)/scale;}
        int row(double mx,double my,int count){
            if(x(mx)<2 || x(mx)>=WIDTH-2 || y(my)<HEADER)return -1;
            int index=(int)((y(my)-HEADER)/ROW);
            return index<count?index:-1;
        }
    }
    private Layout layout(int count){
        int heightNeeded=HEADER+ROW*Math.max(count,1)+58;
        float scale=Math.min(1f,Math.min((width*.36f-6)/WIDTH,(height-16f)/heightNeeded));
        return new Layout(6,EyeHud.panelTop(height,Math.round(heightNeeded*scale)),scale);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        var profile=Client.profile;
        var state=DeckClient.status;
        if(profile==null || state==null || minecraft.level==null)return;
        Rig rig=Rig.of(profile.kind(BodySlot.DECK));
        var list=chips();
        var box=layout(list.size());
        int hover=box.row(mx,my,list.size());
        int foot=HEADER+ROW*Math.max(1,list.size());
        int cap=rig.capacity(profile.mask()), held=reserved(state);
        int free=Math.max(0,state.charge()/10-held);
        long now=net.minecraft.Util.getMillis();
        float ease=1-(float)Math.exp(-Math.max(0,now-lastFrame)*.024);
        lastFrame=now;
        int reveal=WIDTH-WIDTH*CyberScreen.transition(now-opened,190)/255;
        g.pose().pushPose();
        g.pose().translate(box.left,box.top,0);
        g.pose().scale(box.scale,box.scale,1);
        EyeHud.glass(g,0,0,WIDTH,HEADER,RED);
        g.fill(0,0,reveal,1,RED);
        DeckClient.line(g,title.getString(),5,4,62,RED);
        String memory="RAM "+free+"/"+cap;
        g.drawString(font,memory,WIDTH-5-font.width(memory),4,CYAN,false);
        for(int i=0;i<cap;i++){
            int x=5+i*(WIDTH-10)/cap, end=4+(i+1)*(WIDTH-10)/cap;
            g.fill(x,14,end,17,i<free?CYAN:i<free+held?GOLD:0xff683447);
        }
        if(list.isEmpty())DeckClient.line(g,I18n.get("deck.msg10"),4,HEADER+2,WIDTH-8,RED);
        for(int row=0;row<list.size();row++){
            int id=list.get(row), y=HEADER+row*ROW;
            int wait=state.cooldowns().get(id), order=state.queue().indexOf(id);
            var pr=Deck.ALL[id];
            int ink=order>=0?GOLD:wait>0 || free<pr.cost?RED:CYAN;
            focus[id]+=((row==hover?1:0)-focus[id])*ease;
            g.fill(1,y,WIDTH,y+ROW-1,net.minecraft.util.FastColor.ARGB32.lerp(focus[id],0xea1c1020,0xf1413440));
            int sweep=(WIDTH-2)*(255-CyberScreen.transition(now-opened-row*10,150))/255;
            if(sweep>0)g.fill(2,y+ROW-2,2+sweep,y+ROW-1,CyberScreenCanvas.alpha(ink,38+(int)(124*focus[id])));
            g.fill(0,y,2,y+ROW-1,row==hover?0xffffffff:ink);
            g.pose().pushPose();
            g.pose().translate(4,y,0);
            g.pose().scale(.75f,.75f,1);
            g.renderItem(icons.computeIfAbsent(id,k->Sv.CHIPS.get(k).get().getDefaultInstance()),0,0);
            g.pose().popPose();
            DeckClient.line(g,I18n.get("deck.name"+id),18,y+2,91,row==hover?0xffffffff:ink);
            String value=order>=0?"#"+(order+1):wait>0?seconds(wait):pr.cost+" R";
            DeckClient.line(g,value,WIDTH-4-Math.min(27,font.width(value)),y+2,27,ink);
            if(order==0 && state.left()>0)
                g.fill(2,y+ROW-2,2+(WIDTH-2)*(state.total()-state.left())/Math.max(1,state.total()),y+ROW-1,GOLD);
        }
        EyeHud.glass(g,0,foot,WIDTH,56,RED);
        String feedback=state.left()>0?I18n.get("net.queue")+" "+state.queue().size()+" / "+seconds(state.left())+" / "+I18n.get("net.resist",state.resistance()):
            state.duration()>0?I18n.get("deck.name"+state.effect())+"  "+seconds(state.duration()):I18n.get("net.queue")+"  "+held+" RAM";
        boolean error=DeckClient.timeout>0 && DeckClient.reason!=1 && DeckClient.reason!=6;
        DeckClient.line(g,error?I18n.get("deck.msg"+DeckClient.reason):feedback,5,foot+4,WIDTH-10,error?RED:GOLD);
        if(hover>=0){
            int id=list.get(hover);
            var pr=Deck.ALL[id];
            DeckClient.line(g,pr.cost+" RAM / "+seconds(rig.ticks(pr,profile.mask()))+" / "+
                rig.range(pr,EyeClient.active,profile.mask())+" m",5,foot+15,WIDTH-10,CYAN);
            var lines=font.split(Component.translatable(Sv.CHIPS.get(id).get().getDescriptionId()+".about"),WIDTH-10);
            for(int i=0;i<Math.min(3,lines.size());i++)g.drawString(font,lines.get(i),5,foot+25+i*9,0xffffded9,false);
        }else{
            if(!EyeClient.active){
                var host=state.left()>0?minecraft.level.getEntity(state.lockedId()):minecraft.crosshairPickEntity;
                if(host!=null && !host.isInvisibleTo(minecraft.player)){
                    DeckClient.line(g,host.getDisplayName().getString(),5,foot+16,WIDTH-10,CYAN);
                    if(!(host instanceof net.minecraft.world.entity.player.Player))
                        DeckClient.line(g,I18n.get("net.resist",Deck.resistance(host)),5,foot+27,WIDTH-10,GOLD);
                }
            }
            if(state.queue().isEmpty() && (EyeClient.active || minecraft.crosshairPickEntity==null)){
                g.drawWordWrap(font,Component.translatable("net.hint"),5,foot+16,WIDTH-10,CYAN);
            }
            if(!state.queue().isEmpty())DeckClient.line(g,I18n.get("net.cancel"),5,foot+42,WIDTH-10,RED);
        }
        g.pose().popPose();
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        var list=chips();
        var box=layout(list.size());
        int cancel=HEADER+ROW*Math.max(1,list.size())+40;
        if(button==1 || button==0 && DeckClient.status!=null && !DeckClient.status.queue().isEmpty() && box.x(mx)>=0 && box.x(mx)<WIDTH && box.y(my)>=cancel && box.y(my)<cancel+14){
            PacketDistributor.sendToServer(new Deck.Request(-2));
            return true;
        }
        int row=box.row(mx,my,list.size());
        if(button!=0 || row<0)return false;
        PacketDistributor.sendToServer(new Deck.Request(32+list.get(row)));
        if(DeckClient.status!=null && DeckClient.status.left()>0)Client.play("select");
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(Client.toggle.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
}
