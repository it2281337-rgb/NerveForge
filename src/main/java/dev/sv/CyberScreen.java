package dev.sv;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static dev.sv.CyberScreenCanvas.*;

/** A view of the current server profile. No inventory or skill changes are predicted here. */
@net.neoforged.fml.common.EventBusSubscriber(modid="sandevistan",value=net.neoforged.api.distmarker.Dist.CLIENT)
public final class CyberScreen extends Screen {
    private static long closedAt;
    private final long openedAt=Util.getMillis();
    private final float[] hover=new float[10],buttons=new float[13+Rig.values().length];
    private long selectionAt;
    private int previous=-1,previousKind;
    private boolean previousSkills;
    private float xp=-1;
    static int transition(long elapsed,int length){
        float t=1-Mth.clamp(elapsed/(float)length,0f,1f);
        return (int)(t*t*255);
    }

    static void closeTrace(){closedAt=Util.getMillis();}
    // Collapse the HUD trace after releasing focus so movement is never delayed.
    @net.neoforged.bus.api.SubscribeEvent
    public static void afterClose(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event){
        int a=transition(Util.getMillis()-closedAt,190);
        if(a==0 || net.minecraft.client.Minecraft.getInstance().screen!=null)return;
        var g=event.getGuiGraphics();
        int w=g.guiWidth()/2,h=g.guiHeight()/2,r=Math.min(w,w*a/135),b=h*a*a/65025;
        if(b>0){
            g.fill(w-r,h-b,w+r,h+b,alpha(INK,a/2));
            g.fill(w-r,h-b,w+r,h-b+1,alpha(SKY,a));
            g.fill(w-r,h+b,w+r,h+b+1,alpha(AQUA,a));
        }
        g.fill(w-r,h-2,w+r,h+2,alpha(AQUA,a/4));
        g.fill(w-r,h,w+r,h+1,alpha(AQUA,a));
    }
    private static final BodySlot[] SLOTS={BodySlot.SPINE,BodySlot.EYES,BodySlot.DECK,BodySlot.ARMS,BodySlot.LEGS,
        BodySlot.BLOOD,BodySlot.SKIN,BodySlot.BERSERK,BodySlot.SKELETON,BodySlot.NERVES};
    private static final String[] LABELS={"spine","eyes","deck","arms","legs","blood","skin","berserk","skeleton","nerves"};
    private int page(){return selected/5*5;}
    private static final int[] CX={185,84,191,77,185}, CY={113,78,72,131,165};
    private final CyberScreenTree[] trees=java.util.Arrays.stream(SLOTS).map(CyberScreenTree::new).toArray(CyberScreenTree[]::new);
    private final CyberScreenTree edgeTree=new CyberScreenTree(BodySlot.EDGE);
    private CyberScreenTree tree=trees[0];
    private int selected,kind=1;
    private BodySlot slot(){return SLOTS[selected];}
    private int variants(){return slot().size();}
    static int current(BodySlot slot){
        return Client.profile.kind(slot);
    }
    private boolean skills, rotating, moved, sockets;
    private int socket;
    private void chipPanel(CyberScreenCanvas c){
        var profile=Client.profile;
        var bag=profile.inventory();
        int powered=Rig.of(profile.kind(BodySlot.DECK)).slots;
        c.box(10,52,400,156,0xff180f19);
        c.text(I18n.get("net.rack"),17,57,310,AQUA);
        c.right("< "+tr("deck"),403,57,70,RED);
        for(int i=0;i<=Rig.WIRE;i++){
            int x=16+i*35;
            int id=bag.getOrDefault(Rig.key(i),-1);
            boolean live=i<powered || i==Rig.WIRE;
            int color=i==socket?AMBER:live?AQUA:MUTED;
            c.frame(x,71,32,33,4,color);
            if(id>=0)c.g.renderItem(Sv.CHIPS.get(id).get().getDefaultInstance(),x+8,73);
            c.center(i==Rig.WIRE?tr("arms"):live?Integer.toString(i+1):"X",x+16,92,29,color);
            if(c.hit(x,71,32,33))c.tooltip(id<0?tr("empty"):I18n.get("deck.name"+id),
                I18n.get(i==Rig.WIRE?"net.wire":"net.move"));
        }
        for(var pr:Deck.ALL){
            int id=pr.ordinal(),x=16+(id%6)*65,y=110+(id/6)*24;
            boolean have=bag.containsKey(pr.chip);
            c.box(x,y,62,21,alpha(have?AQUA:RED,c.hit(x,y,62,21)?87:27));
            c.g.renderItem(Sv.CHIPS.get(id).get().getDefaultInstance(),x+1,y+2);
            c.text(I18n.get("deck.name"+id).split(" •")[0],x+19,y+6,41,have?AQUA:MUTED);
            if(c.hit(x,y,62,21))c.tooltip(I18n.get("deck.name"+id),I18n.get(Sv.CHIPS.get(id).get().getDescriptionId()+".about"),
                have?tr("install"):tr("moduleBag"));
        }
        c.action(tr("remove"),342,160,60,profile.clinic(),RED,false);
        c.text(profile.clinic()?I18n.get("net.move"):tr("lock"),16,190,383,AMBER);
    }
    private boolean socketClick(double x,double y){
        if(inside(x,y,324,52,85,17)){sockets=false;return true;}
        if(inside(x,y,16,71,385,33)){
            int next=(int)((x-16)/35);
            if(Screen.hasShiftDown() && Client.profile.clinic())Client.action(Rig.BASE+32*socket+18+next);
            else socket=next;
        }else if(Client.profile.clinic() && inside(x,y,16,110,390,72)){
            int id=(int)((x-16)/65)+6*(int)((y-110)/24);
            if(id<17 || inside(x,y,342,160,60,17))Client.action(Rig.BASE+socket*32+id);
        }
        return true;
    }
    private int startX=Integer.MIN_VALUE,startY;
    private float yaw=-18, target=-18, progress;
    private long last, lastOperation;
    private static final String[] STATE={"ready","active","overheat","cooldown"};

    public CyberScreen(){
        super(Component.translatable("cyber.sandevistan.title"));
        if(Client.profile!=null)kind=Math.max(1,current(slot()));
        Client.play("link_open");
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){
        tree.cancel();
        closedAt=Util.getMillis();
        if(minecraft!=null && minecraft.getConnection()!=null){
            Client.play("link_close");
            Client.action(Surgery.CLOSE);
        }
    }
    private float scale(){return Math.min(width/(float)W,height/(float)H);}
    private int ox(){return Math.round((width-W*scale())*.5f);}
    private int oy(){return Math.round((height-H*scale())*.5f);}
    double screenX(double x){return ox()+x*scale();}
    double screenY(double y){return oy()+y*scale();}
    static String number(double n){
        String result=String.format(Locale.ROOT,"%.1f",n);
        return (result.endsWith(".0")?result.substring(0,result.length()-2):result).replace(".",I18n.get("hud.sandevistan.decimal"));
    }
    static String seconds(int ticks){return number(Math.ceil(ticks*.5)/10)+I18n.get("hud.sandevistan.seconds");}
    static String limitation(){
        if(Client.profile.jam()>0)return tr("jam",seconds(Client.profile.jam()));
        if(!Client.profile.clinic())return tr("lock");
        if(Client.frame.state()==1)return tr("active");
        if(Client.frame.state()==2)return tr("wait",seconds(Client.frame.lock()));
        return "";
    }
    @Override protected void init(){
        tree.cancel();
    }
    void advanceHold(long now,boolean focused){
        if(skills && focused)tree.advance(now);
        else tree.cancel();
    }
    @Override public void mouseMoved(double mx,double my){
        if(skills)tree.pointer((mx-ox())/scale(),(my-oy())/scale());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        if(minecraft.player==null || Client.profile==null)return;
        if(startX==Integer.MIN_VALUE){startX=mx;startY=my;}
        moved|=Math.abs(mx-startX)+Math.abs(my-startY)>2;
        long now=Util.getMillis();
        advanceHold(now,minecraft.isWindowActive());
        float dt=Mth.clamp((now-last)/1000f,.001f,.1f);
        last=now;
        if(Client.surgeryAt!=lastOperation){
            lastOperation=Client.surgeryAt;
            if(now-lastOperation<1000 && !skills)faceSlot();
        }
        yaw+=(target-yaw)*(1-(float)Math.exp(-dt*13));
        progress+=((skills?1:0)-progress)*(1-(float)Math.exp(-dt*16));
        if(previous!=selected || previousKind!=kind || previousSkills!=skills){
            if(previous>=0)Client.play("select");
            selectionAt=now;
            previous=selected;
            previousKind=kind;
            previousSkills=skills;
        }
        var p=Client.profile;
        float value=(float)Mth.clamp(p.xp()/Math.max(1,p.need()),0,1);
        xp=xp<0?value:Mth.lerp(1-(float)Math.exp(-dt*12),xp,value);
        int pulse=(int)(120+80*Math.sin(now*.005));
        g.fillGradient(0,0,width,height,0xff37131e,0xff080c16);
        g.fillGradient(0,height/3,width,height,0x0005050c,0xcf03070b);
        var c=new CyberScreenCanvas(g,font,mx,my,ox(),oy(),scale(),buttons,dt);
        try {
            for(int i=0;i<hover.length;i++){
                float targetHover=!skills && slotHit(i,c.x,c.y)?1f:0f;
                hover[i]=Mth.lerp(1-(float)Math.exp(-dt*20),hover[i],targetHover);
            }
            // The glow fades into the full-screen backdrop at both edges.
            for(int i=0;i<32;i++){
                int inset=i*6;
                c.g.fillGradient(inset,-(int)Math.ceil(oy()/scale()),W-inset,94-i,0x06ff3539,0x00ff3539);
            }
            for(int i=0;i<2;i++){
                int x=i==0?4:415;
                c.box(x,5,1,222,alpha(RED,36));
                for(int j=0;j<20;j++)c.box(x,48+j*8,1,j%4==0?5:2,alpha(RED,j%4==0?120:48));
            }
            header(c,pulse);
            if(sockets)chipPanel(c);
            else if(skills){
                tree.draw(c,now,pulse,dt);
                for(int i=page();i<page()+5;i++)branchTab(c,i);
            }
            else {
                body(c,now,pulse);
                grade(c);
                double px=c.x,py=c.y;
                g.pose().pushPose();
                g.pose().translate(DETAIL_X,DETAIL_Y,0);
                g.pose().scale(DETAIL_SCALE,DETAIL_SCALE,1);
                c.x=(px-DETAIL_X)/DETAIL_SCALE;
                c.y=(py-DETAIL_Y)/DETAIL_SCALE;
                details(c);
                c.x=px;c.y=py;
                g.pose().popPose();
            }
            footer(c,now);
            // Overlay at a foreground depth also covers the player model and item layers.
            g.pose().pushPose();
            g.pose().translate(0,0,500);
            int reveal=transition(now-selectionAt,190);
            int boot=transition(now-openedAt,175);
            if(boot>0){
                int y=H*boot/510;
                c.box(0,0,W,y,alpha(INK,boot));
                c.box(0,H-y,W,y,alpha(INK,boot));
                c.box(0,y,W,1,alpha(AQUA,boot));
                c.box(0,H-y,W,1,alpha(SKY,boot));
            }
            if(reveal>0){
                int left=skills?251:263;
                int scan=left+(408-left)*(255-reveal)/255;
                c.g.fillGradient(scan,54,408,184,alpha(AQUA,reveal/4),0);
                c.box(scan,54,1,130,alpha(AQUA,reveal));
                c.box(12,54,396,151,alpha(INK,reveal*2/5));
                for(int line=0;line<6;line++){
                    int x=12+(255-reveal)*(396-line*9)/255;
                    c.box(x,55+line*25,1+line,3,alpha(AQUA,reveal/2));
                }
            }
            g.pose().popPose();
        } finally { if(!moved)c.tip.clear(); c.end(); }
    }
    private void branchTab(CyberScreenCanvas c,int i){
        int x=12+i%5*46;
        boolean active=tree!=edgeTree && selected==i;
        int accent=AQUA;
        boolean over=c.hit(x,190,45,15);
        float h=c.approach(5+i%5,over);
        c.box(x,190,45,15,alpha(accent,(active?44:12)+Math.round(30*h)));
        if(h>.01f)c.box(x,190,Math.round(h*45),1,accent);
        c.center(tr(i==0?"backSlot":LABELS[i]),x+22,193,41,active?accent:over?PAPER:MUTED);
        if(active)c.box(x,204,45,1,accent);
        if(over)c.tooltip(tr(LABELS[i]),tr("zoom"));
    }
    private void header(CyberScreenCanvas c,int pulse){
        var p=Client.profile;
        c.text(tr("level",p.level()).toUpperCase(Locale.ROOT),12,9,83,AQUA);
        c.right(tr("points",p.points()).toUpperCase(Locale.ROOT),382,9,68,AMBER);
        c.box(12,21,84,2,EDGE);
        c.box(12,21,Math.round(84*xp),2,AQUA);
        for(int i=1;i<12;i++)c.box(12+i*7,21,1,2,INK);
        if(skills){
            c.frame(12,29,92,17,3,tree==edgeTree?AMBER:RED);
            c.center("EDGERUNNER",58,34,86,tree==edgeTree || c.hit(12,29,92,17)?AMBER:AQUA);
        }else{
            int cap=metric("capacity"),load=metric("load");
            c.text(tr("load",load,cap,projected()),12,34,138,tooHeavy()?RED:projected()>cap?AMBER:AQUA);
            c.box(12,44,138,1,EDGE);
            c.box(12,44,Math.min(138,138*load/Math.max(1,cap)),1,load>cap?RED:AQUA);
        }
        if(c.hit(10,4,94,20)||c.hit(310,5,75,18))c.tooltip(tr("profile",number(p.xp()),number(p.need())),tr("gainxp"));
        c.box(12,25,396,1,alpha(RED,170));
        c.frame(390,4,20,18,4,alpha(RED,80+Math.round(c.approach(10,c.hit(390,4,20,21))*160)));
        c.glyph(400,13,c.hit(390,4,20,21)?PAPER:RED,0,130,68,40,16,40,68,130,0);
        if(c.hit(390,4,20,21))c.tooltip(tr("close"));
        for(int i=0;i<2;i++){
            int x=111+101*i;
            boolean selected=skills==(i==1);
            float h=c.approach(11+i,c.hit(x,4,96,22));
            int tint=selected?AQUA:h>.3?PAPER:RED;
            c.g.fillGradient(x,2,x+96,25,alpha(tint,0),alpha(tint,(selected?65:0)+Math.round(h*30)));
            if(i==1)c.glyph(x+10,13,tint,56,40,56,16,254,130,455,325,455);
            else c.glyph(x+10,13,tint,56,68,68,56,0,124,130,257,257);
            c.center(tr(i==1?"tree":"implant").toUpperCase(Locale.ROOT),x+56,9,75,tint);
        }
        c.box(111+Math.round(progress*101),24,96,2,AQUA);
        int color=p.clinic()?AQUA:RED;
        if(p.clinic())c.glyph(320,38,color,56,56,56,511,511,511,56,56,56);
        else c.lock(320,38,color);
        c.text(tr(p.clinic()?"clinic":"view").toUpperCase(Locale.ROOT),331,34,77,color);
        if(c.hit(314,29,95,19))c.tooltip(tr(p.clinic()?"allow":"lock"));
        int px=skills?109:154;
        c.box(px,29,106,17,alpha(RED,c.hit(px,29,106,17)?78:28));
        c.frame(px,29,106,17,3,RED);
        c.center(tr(page()==0?"moreSystems":"baseSystems"),px+53,34,98,AQUA);
        if(c.hit(px,29,106,17))c.tooltip(tr("systemsHint"));
        c.box(12,48,396,1,alpha(RED,68));
    }
    private static final float DETAIL_SCALE=.70f,DETAIL_X=122,DETAIL_Y=38;
    private static boolean conflicts(BodySlot slot){
        if(slot.os())for(var other:SLOTS)if(other!=slot && other.os() && current(other)>0)return true;
        return false;
    }
    private String installReason(){
        String base=limitation();
        if(!base.isEmpty() || installed())return base;
        if(conflicts(slot()))return tr("osConflict");
        return "";
    }
    private void footer(CyberScreenCanvas c,long now){
        String message=skills?limitation():installReason();
        if(message.isEmpty() && !skills && tooHeavy())message=tr("limit",metric("limit"));
        int color=message.isEmpty()?AQUA:AMBER;
        if(message.isEmpty())message=tr("allow");
        if(Client.surgeryAt>0 && now-Client.surgeryAt<1350 && color==AQUA)message=tr("done");
        if(Client.noticeAt>0 && Client.noticeAt>Client.surgeryAt && now-Client.noticeAt<2000){
            message=I18n.get(Client.notice);color=RED;
        }
        c.box(12,211,396,1,EDGE);
        c.box(12,214,396,14,alpha(color,12));
        c.rail(14,218,2,color);
        if(!skills && Client.surgeryAt>0 && now-Client.surgeryAt<1350)
            c.box(12,211,(int)((now-Client.surgeryAt)*396/1350),1,AQUA);
        c.text(message,27,217,378,color);
        if(c.hit(12,214,396,14))c.tooltip(message);
    }

    private void body(CyberScreenCanvas c,long now,int pulse){
        c.clip(9,51,252,139);
        c.g.pose().pushPose();
        c.g.pose().translate(42,0,0);
        try {
            for(int i=0;i<96;i++){
                double angle=i*Math.PI/48;
                c.box(91+(int)(Math.cos(angle)*44),122+(int)(Math.sin(angle)*44),2,1,alpha(RED,i%4==0?103:45));
            }
            for(int j=0;j<21;j++)c.box(91,58+j*6,1,3,alpha(RED,68));
            for(int i=0;i<40;i++){
                double angle=i*Math.PI/20+now*.0004;
                c.box(90+(int)(Math.cos(angle)*39),182+(int)(Math.sin(angle)*5),4,1,alpha(AQUA,i%4==0?200:72));
            }
            // The local preview reclines on the two actual block models. No world teleport.
            float t=!Settings.operationAnimation.get() || lastOperation==0 ? 1f : Mth.clamp((now-lastOperation)/1350f,0f,1f);
            float bed=Mth.clamp(Math.min(t,1-t)*4,0f,1f);
            bed=bed*bed*(3-2*bed);
            if(bed>.01f){
                drawCouch(c.g,bed);
                int tone=AQUA;
                c.box(42,82,120,2,alpha(tone,96));
                c.box(42,82,(int)(120*t),2,tone);
                for(int k=0;k<8;k++)c.box(42+15*k,82,1,2,INK);
                c.port(102,72,selected%5,tone);
            }
            var pose=c.g.pose();
            pose.pushPose();
            pose.translate(91+11*bed,122+2*bed,0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90*bed));
            pose.scale(1-.12f*bed,1-.12f*bed,1-.12f*bed);
            pose.translate(-91,-122,0);
            renderSkin(c.g);
            pose.popPose();
            c.g.pose().pushPose(); c.g.pose().translate(0,0,145);
            if(bed>.01f){
                int dx=(int)(14*Math.sin(t*12));
                for(int sign:new int[]{-1,1}){
                    int mount=102+sign*56;
                    int tool=102+sign*27+dx;
                    int tip=88+(int)(bed*(24+5*Math.sin(t*21+sign)));
                    c.box(mount-3,88,7,18,0xff556576);
                    c.box(Math.min(tool,mount),91,Math.abs(mount-tool)+2,5,0xff9aaabd);
                    c.box(tool-2,91,5,tip-89,0xff535865);
                    c.box(tool-3,tip,7,3,AQUA);
                    c.box(tool,tip+3,1,8,0x9935fff5);
                }
                c.text("SYS  "+metric("load")+" / "+metric("capacity")+"    "+metric("stress")+"%",46,164,113,AQUA);
            }
            // Fade the sweep at both edges instead of flashing across the preview on wrap.
            long elapsed=now-lastOperation;
            boolean surgery=Settings.operationAnimation.get() && lastOperation!=0 && elapsed>=0 && elapsed<1350;
            int y=60+(int)(surgery?123*elapsed/1350:now%4300*123/4300);
            c.g.fillGradient(40,y-19,142,y,0x0038ece8,surgery?0x8856ffe9:0x1838ece8);
            int edge=Mth.clamp(Math.min(y-60,183-y),0,12);
            c.box(40,y,102,surgery?2:1,alpha(AQUA,(surgery?245:77)*edge/12));
            if(bed<.25f){
                c.g.pose().pushPose();
                c.g.pose().translate(-42,0,0);
                for(int i=page();i<page()+5;i++)drawSlot(c,i,pulse);
                c.g.pose().popPose();
            } else {
                c.frame(42,99,120,48,8,alpha(AQUA,pulse));
                int probe=42+Math.round(120*Mth.clamp((t-.1f)/.8f,0f,1f));
                c.box(probe,98,2,49,AQUA);
                c.box(probe-5,98,12,49,alpha(AQUA,56));
                c.box(probe-2,95,6,3,PAPER);
                c.box(probe-2,147,6,3,PAPER);
            }
            c.g.pose().popPose();
        } finally {c.g.pose().popPose(); c.g.disableScissor();}
        c.center(tr("rotate"),133,193,163,MUTED);
        for(int i=page();i<page()+5;i++)if(slotHit(i,c.x,c.y)){
            var part=SLOTS[i];
            int worn=current(part);
            if(conflicts(part))c.tooltip(tr(LABELS[i]),tr("osConflict"));
            else c.tooltip(tr(LABELS[i]),worn==0?tr("empty"):part.item(worn).getDescription().getString());
        }
    }
    private boolean slotHit(int i,double x,double y){
        if(i/5!=selected/5)return false;
        i%=5;
        if(inside(x,y,CX[i%5]-(CX[i%5]<133?67:12),CY[i%5]-13,80,27))return true;
        return switch(i){
            case 0 -> inside(x,y,124,102,19,33);
            case 1 -> inside(x,y,118,71,31,15);
            case 2 -> inside(x,y,150,76,12,16);
            case 3 -> inside(x,y,108,119,14,17);
            case 4 -> inside(x,y,122,150,26,22);
            default -> false;
        };
    }
    private void drawSlot(CyberScreenCanvas c,int i,int pulse){
        int cx=CX[i%5],cy=CY[i%5],worn=current(SLOTS[i]);
        boolean active=selected==i,over=slotHit(i,c.x,c.y),left=cx<133;
        boolean conflict=conflicts(SLOTS[i]);
        int ink=active?AQUA:over?PAPER:RED;
        int line=alpha(ink,active?pulse+54:110);
        int end=switch(i%5){case 0 ->141;case 1->118;case 2->152;case 3->112;default->142;};
        int start=cx+(left?12:-12);
        int delta=switch(i%5){case 2->11;case 4->-8;case 3->-6;default->0;};
        int bend=end+(left?-1:1)*Math.abs(delta);
        c.box(Math.min(start,bend),cy,Math.abs(start-bend)+1,1,line);
        for(int j=1;j<=Math.abs(delta);j++)c.box(bend+(left?j:-j),cy+j*Integer.signum(delta),1,1,line);
        c.frame(end-2,cy+delta-2,5,5,2,ink);
        if(active || over)c.box(start+(int)(last%980)*(bend-start)/980,cy-1,2,3,PAPER);
        int x=left?cx-67:cx-12;
        c.box(x,cy-13,80,27,alpha(active?AQUA:RED,(active?29:7)+Math.round(26*hover[i])));
        c.box(x,cy+13,80,1,line);
        c.box(cx-12,cy-12,25,25,active?0xff113039:0xff2e101c);
        c.frame(cx-12,cy-12,25,25,active?8:4,ink);
        if(active)c.box(left?cx+11:cx-12,cy-11,2,23,AQUA);
        if(worn>0)c.g.renderItem(SLOTS[i].item(worn).getDefaultInstance(),cx-8,cy-8);
        else if(conflict)c.lock(cx,cy,RED);
        else {
            c.box(cx-4,cy,9,1,AQUA);
            c.box(cx,cy-4,1,9,AQUA);
        }
        String title=tr(LABELS[i]).toUpperCase(Locale.ROOT);
        String status=tr(worn>0?"installed":"empty");
        int tone=worn>0?AQUA:MUTED;
        if(left){
            c.right(title,cx-16,cy-9,50,ink);
            c.right(status,cx-16,cy+2,50,tone);
        }else{
            c.text(title,cx+17,cy-9,50,ink);
            c.text(status,cx+17,cy+2,50,tone);
        }
    }
    private void drawCouch(GuiGraphics g,float amount){
        var pose=g.pose();
        pose.pushPose();
        try {
            pose.translate(102,181+58*(1-amount),8);
            pose.scale(57,-57,57);
            var state=Clinic.COUCH.get().defaultBlockState()
                .setValue(Clinic.Couch.FACING,net.minecraft.core.Direction.WEST);
            pose.translate(0,0,-.8);
            for(var part:net.minecraft.world.level.block.state.properties.BedPart.values()){
                pose.pushPose();
                if(part==net.minecraft.world.level.block.state.properties.BedPart.HEAD)pose.translate(-1,0,0);
                minecraft.getBlockRenderer().renderSingleBlock(state.setValue(Clinic.Couch.PART,part),
                    pose,g.bufferSource(),0xf000f0,net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
            g.flush();
        } finally {pose.popPose();}
    }
    private void renderSkin(GuiGraphics g){
        var p=minecraft.player;
        float oldBody=p.yBodyRot,oldHead=p.yHeadRot,oldYaw=p.getYRot(),oldPitch=p.getXRot(),
              prevBody=p.yBodyRotO,prevHead=p.yHeadRotO,prevYaw=p.yRotO,prevPitch=p.xRotO;
        try {
            p.yBodyRot=p.yHeadRot=p.yHeadRotO=p.yBodyRotO=p.yRotO=180+yaw;
            p.setYRot(180+yaw);p.setXRot(0);p.xRotO=0;
            InventoryScreen.renderEntityInInventory(g,91,122,63f/p.getScale(),
                new Vector3f(0,p.getBbHeight()/2,0),new Quaternionf().rotateZ((float)Math.PI),new Quaternionf(),p);
        } finally {
            p.yBodyRot=oldBody;p.yBodyRotO=prevBody;p.yHeadRot=oldHead;p.yHeadRotO=prevHead;
            p.setYRot(oldYaw);p.setXRot(oldPitch);p.yRotO=prevYaw;p.xRotO=prevPitch;
        }
    }

    private int metric(String id){return Client.profile.inventory().getOrDefault(id,0);}
    private int projected(){return metric("load")-Chrome.cost(slot(),current(slot()))+Chrome.cost(slot(),kind);}
    private boolean tooHeavy(){return projected()>Math.max(metric("load"),metric("limit"));}
    private void forecast(CyberScreenCanvas c){
        int modules=metric("modules");
        String variant=slot().variant(kind);
        if(metric(variant)>0)modules+=metric("buffer."+variant)-metric("buffer."+slot().id());
        int raw=metric("levelBonus")+metric("shards")+metric("training")+modules;
        int gain=metric("bonus."+(modules-metric("modules")));
        int safe=metric("base")+gain;
        double ratio=projected()/(double)Math.max(1,safe);
        var skills=Client.profile.mask();
        double extra=Neural.excess(ratio,skills),floor=Neural.stressFloor(extra);
        int severity=Neural.stage(ratio,Math.max(floor,metric("stress")));
        double chance=Neural.faultChance(severity,Neural.overloadTier(ratio),extra,Skill.SHIELDING.owned(skills),metric("faultRate")/1000000d);
        c.tooltip(tr("forecast",projected(),safe),tr("limit",metric("limit")),
            tr("origin",metric("base"),metric("levelBonus"),metric("shards")),
            tr("training",metric("training"),modules,raw-gain),
            tr("risk",number(floor),number(chance*100)));
    }
    private void grade(CyberScreenCanvas c){
        var model=Chrome.of(slot().item(kind));
        c.text(I18n.get(model.key()).toUpperCase(Locale.ROOT)+" / "+model.load,263,52,79,model.color());
        c.right(tr("stress",metric("stress")),408,52,60,metric("severity")>0?RED:AQUA);
        if(c.hit(12,28,140,19)||c.hit(263,50,145,11))forecast(c);
        if(selected==2 && installed()){
            c.center(I18n.get("net.rack")+" >",335,64,140,c.hit(263,62,145,12)?AMBER:AQUA);
        }
        if(selected!=0)return;
        for(int i=1;i<=variants();i++){
            int x=264+(i-1)*24;
            var item=slot().item(i);
            var spec=Chrome.of(item);
            boolean over=c.hit(x,62,23,12);
            c.box(x,62,23,12,alpha(spec.color(),kind==i?78:over?55:18));
            c.center("0"+i,x+11,64,21,current(slot())==i?AQUA:spec.color());
            if(kind==i)c.box(x,73,23,1,PAPER);
            if(over)c.tooltip(item.getDescription().getString(),I18n.get(item.getDescriptionId()+".desc"),
                I18n.get(spec.key())+" / "+spec.load+"  "+tr("stock32",Client.profile.stock(slot(),i)));
        }
    }

    private void spineDetails(CyberScreenCanvas c,int n){
        var p=Client.profile;
        var s=p.forSpine(kind);
        var f=Client.frame;
        int heat=Math.round(f.heat()*100);
        int color=heat>=80 || f.state()==2?RED:f.state()==3?SKY:AQUA;
        c.g.renderItem(slot().item(kind).getDefaultInstance(),204,54);
        c.text(slot().item(kind).getDescription().getString(),226,59,126,PAPER);
        c.right(tr("rank",n+1),407,59,54,AQUA);
        c.wrap(kind==1?tr("description"):I18n.get(slot().item(kind).getDescriptionId()+".desc"),205,75,202,2,MUTED);
        if(c.hit(201,54,208,42))c.tooltip(tr("details",Client.toggle.getTranslatedKeyMessage().getString()));
        c.text(!p.installed()?tr("empty"):f.state()==3?tr("cooling"):I18n.get("hud.sandevistan."+STATE[f.state()]),205,100,109,color);
        c.right(tr("heat")+" "+heat+"%",407,100,90,PAPER);
        c.box(205,112,202,4,EDGE);
        c.box(205,112,Math.round(f.heat()*202),4,color);
        for(int i=1;i<20;i++)c.box(205+i*10,112,1,4,INK);
        int available=current(slot())==kind?f.remaining():(int)Math.ceil((1-f.heat())*Math.min(s.duration(),2000/s.gain()));
        String[] titles={"worldspeed","range","remaining","cool"};
        String[] values={number(s.speed()*100)+"%",tr("rangeval",s.radius()),seconds(available),seconds(s.cooldown())};
        tiles(c,titles,values);
        if(c.hit(205,99,202,68))c.tooltip(tr("gain")+" · "+number(s.gain())+"%",tr("wait",seconds(f.lock()>0 ? f.lock() : s.lock())),
            tr("cool")+" · "+seconds(f.cooldown()));
    }

    private static void tiles(CyberScreenCanvas c,String[] titles,String[] values){
        for(int i=0;i<titles.length;i++){
            int x=205+104*(i%2),y=122+23*(i/2);
            c.box(x,y,98,21,c.hit(x,y,98,21)?0xff502233:0xff26131d);
            c.box(x,y+3,1,15,SKY);
            c.text(tr(titles[i]),x+5,y+2,88,MUTED);
            c.text(values[i],x+5,y+12,88,PAPER);
        }
    }

    private void eyeDetails(CyberScreenCanvas c){
        var p=Client.profile;
        var s=p.optics();
        int accent=p.eyes()?SKY:MUTED;
        String delay=String.format(Locale.ROOT,"%.2f",s.delay()/20d).replace(".",I18n.get("hud.sandevistan.decimal"))+I18n.get("hud.sandevistan.seconds");
        c.g.renderItem(Sv.EYES.get().getDefaultInstance(),204,54);
        c.text(I18n.get("item.sandevistan.eyes"),226,59,126,PAPER);
        c.right(tr("rank",s.tier()),407,59,54,SKY);
        c.wrap(tr("eyeDesc",EyeClient.toggle.getTranslatedKeyMessage().getString()),205,75,202,2,MUTED);
        String status=!p.eyes()?"empty":EyeClient.active?"eyeActive":"eyeStandby";
        c.text(tr(status),205,100,103,accent);
        c.right(tr("eyeMode",s.tier()),407,100,95,PAPER);
        for(int i=0;i<3;i++)c.box(205+i*68,112,66,4,i<s.tier()?accent:EDGE);
        tiles(c,new String[]{"eyeRange","eyeSpeed","eyeZoom","eyeModules"},
                new String[]{tr("rangeval",s.range()),delay,"×"+s.zoom(),
                    ((s.night()?1:0)+(s.track()?1:0)+(s.ore()?1:0))+" / 3"});
        if(c.hit(201,54,208,113))c.tooltip(tr("eyeWheel",EyeClient.zoomKey.getTranslatedKeyMessage().getString()),tr("eyeMark",EyeClient.mark.getTranslatedKeyMessage().getString()),
            (s.night()?"+ ":"- ")+tr("eyeNight",EyeClient.night.getTranslatedKeyMessage().getString()),
            (s.track()?"+ ":"- ")+tr("eyeTrack"),
            (s.ore()?"+ ":"- ")+tr("eyeOre"),tr("eyeTier"));
    }

    private void moduleDetails(CyberScreenCanvas c){
        var slot=slot();
        int equipped=current(slot),accent=AQUA,count=variants();
        var preview=slot.item(kind);
        c.g.renderItem(preview.getDefaultInstance(),204,54);
        c.text(preview.getDescription().getString(),226,59,135,PAPER);
        c.right(tr(LABELS[selected]),407,59,42,accent);
        String description=I18n.get(preview.getDescriptionId()+".desc");
        c.wrap(Tips.summary(preview),205,74,201,3,MUTED);
        if(c.hit(205,54,202,48)){
            var use=preview.getDescriptionId()+".use";
            c.tooltip(preview.getDescription().getString(),description,I18n.exists(use)?
                I18n.get(use,Client.toggle.getTranslatedKeyMessage().getString(),ArmsClient.toggle.getTranslatedKeyMessage().getString(),
                    ArmsClient.dash.getTranslatedKeyMessage().getString()):Tips.summary(preview));
        }
        c.text(tr("fitted"),205,106,65,MUTED);
        c.right(equipped==0?tr("empty"):slot.item(equipped).getDescription().getString(),407,106,132,equipped==0?MUTED:accent);
        int width=204/count;
        for(int variant=1;variant<=count;variant++){
            int left=205+(variant-1)*width;
            var item=slot.item(variant);
            boolean over=c.hit(left,119,width-2,46);
            int amount=Client.profile.stock(slot,variant);
            float h=c.approach(12+variant,over);
            c.box(left,119,width-2,46,alpha(accent,(variant==kind?39:11)+Math.round(h*24)));
            if(variant==equipped)c.box(left,120,2,44,AQUA);
            c.stroke(left,119,width-2,46,variant==kind?accent:EDGE);
            if(variant==kind)c.frame(left,119,width-2,46,6,PAPER);
            var matrix=c.g.pose();
            matrix.pushPose();
            matrix.translate(left+width/2-1,132,0);
            float zoom=variant==kind?1.38f+.1f*transition(last-selectionAt,200)/255f:1.16f+h*.15f;
            matrix.scale(zoom,zoom,1);
            c.g.renderItem(item.getDefaultInstance(),-8,-8);
            matrix.popPose();
            if(variant==equipped)c.glyph(left+9,128,AQUA,0,0,2,4,136,80,32,0,0);
            c.right("×"+amount,left+width-6,124,17,amount==0?MUTED:accent);
            c.center(item.getDescription().getString(),left+width/2-1,145,width-9,variant==kind || over?PAPER:MUTED);
            if(variant==kind)c.box(left+5,160,(width-12)*(255-transition(last-selectionAt,210))/255,2,accent);
            if(over)c.tooltip(item.getDescription().getString(),I18n.get(item.getDescriptionId()+".desc"),
                    Tips.summary(item),tr("inbag",amount),tr(variant==equipped?"installed":"preview"));
        }
    }
    private boolean installed(){return current(slot())>0;}
    private int inBag(){
        return switch(slot()){
            case SPINE -> Client.profile.stock(slot(),kind);
            case EYES -> Client.profile.lenses();
            default -> Client.profile.stock(slot(),kind);
        };
    }
    private void details(CyberScreenCanvas c){
        var p=Client.profile;
        int n=tree.learned(p.mask());
        c.g.fillGradient(201,54,408,166,0xff30141f,0xff100c15);
        c.box(201,54,207,17,alpha(AQUA,24));
        c.frame(201,54,207,17,4,alpha(AQUA,115));
        c.box(201,54,2,17,RED);
        c.box(201,169,207,16,alpha(AQUA,c.hit(204,168,103,16)?28:10));
        if(selected==0)spineDetails(c,n);
        else if(selected==1)eyeDetails(c);
        else moduleDetails(c);
        c.text(tr("skills",n,tree.size())+"  >",205,173,100,c.hit(204,168,103,16)?PAPER:AQUA);
        c.right(tr("inbag",inBag()),407,173,97,MUTED);
        if(c.hit(204,168,103,16)){
            List<String> list=new ArrayList<>();
            list.add(tr("study"));
            tree.listOwned(p.mask(),list);
            c.tooltip(list.toArray(String[]::new));
        }
        String reason=installReason();
        c.action(tr(installed()?"replace":"install"),205,188,98,reason.isEmpty()&&!tooHeavy()&&inBag()>0,AQUA,true);
        c.action(tr("remove"),309,188,98,reason.isEmpty()&&installed(),RED,false);
        if(c.hit(205,188,202,17)){
            if(!reason.isEmpty())c.tooltip(reason);
            else if(c.x<305 && tooHeavy())c.tooltip(tr("limit",metric("limit")));
            else if(c.x<305 && inBag()==0)c.tooltip(tr(selected==0?"bag":selected==1?"eyeBag":"moduleBag"));
            else if(c.x>=309 && !installed())c.tooltip(tr("equipType",slot().item(kind).getDescription().getString()));
        }
    }

    private void selectSlot(int index){
        tree.dragging=false;
        selected=index;
        tree=trees[selected];
        kind=Math.max(1,current(slot()));
        if(!installed() && variants()>1){
            for(int i=1;i<=variants();i++)if(Client.profile.stock(slot(),i)>0){kind=i;break;}
        }
        tree.focus(kind);
        faceSlot();
    }
    private void faceSlot(){
        int angle=switch(slot()){case SPINE ->180;case DECK ->-52;case ARMS ->26;default ->0;};
        target=yaw+Mth.wrapDegrees(angle-yaw);
    }
    private void operate(int action){
        faceSlot();
        if(selected==0 && (kind==1 || action==Surgery.REMOVE))Client.action(action);
        else if(selected==1)Client.action(action==Surgery.INSTALL ? Surgery.EYE_INSTALL:
            action==Surgery.REMOVE?Surgery.EYE_REMOVE:Surgery.EYE_SWAP);
        else Client.action(Surgery.operation(slot(),action==Surgery.REMOVE?current(slot()):kind,action));
    }
    @Override public boolean keyPressed(int key,int scancode,int modifiers){
        if(Client.menu.matches(key,scancode) || minecraft.options.keyInventory.matches(key,scancode)){onClose();return true;}
        if(key==258){tree.cancel();skills=!skills;return true;}
        return super.keyPressed(key,scancode,modifiers);
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button!=0 || Client.profile==null)return false;
        tree.cancel();
        double x=(mx-ox())/scale(),y=(my-oy())/scale();
        if(inside(x,y,390,4,20,21)){onClose();return true;}
        if(sockets)return socketClick(x,y);
        if(!skills && selected==2 && installed() && inside(x,y,263,62,145,12)){sockets=true;return true;}
        if(inside(x,y,111,4,96,22)){skills=false;tree=trees[selected];return true;}
        if(inside(x,y,212,4,96,22)){skills=true;return true;}
        if(skills && inside(x,y,12,29,92,17)){
            tree=tree==edgeTree?trees[selected]:edgeTree;
            return true;
        }
        if(!skills && selected==0 && inside(x,y,264,62,144,12)){
            kind=Math.min(variants(),1+(int)((x-264)/24));
            return true;
        }
        if(inside(x,y,skills?109:154,29,106,17)){
            selectSlot(page()==0?5:0);
            return true;
        }
        if(skills){
            for(int i=page();i<page()+5;i++)if(inside(x,y,12+i%5*46,190,45,15)){selectSlot(i);return true;}
            return tree.click(x,y);
        }
        for(int i=page();i<page()+5;i++)if(slotHit(i,x,y)){selectSlot(i);return true;}
        if(inside(x,y,96,55,74,150)){rotating=true;return true;}
        x=(x-DETAIL_X)/DETAIL_SCALE;y=(y-DETAIL_Y)/DETAIL_SCALE;
        if(selected>=2 && inside(x,y,205,119,204,46)){
            kind=Math.min(variants(),1+(int)((x-205)/(204/variants())));
            tree.focus(kind);
            return true;
        }
        if(inside(x,y,204,168,103,16)){skills=true;return true;}

        if(installReason().isEmpty()){
            if(inside(x,y,205,188,98,17) && !tooHeavy() && inBag()>0){
                operate(installed()?Surgery.SWAP:Surgery.INSTALL);
                return true;
            }
            if(inside(x,y,309,188,98,17) && installed()){
                operate(Surgery.REMOVE);return true;
            }
        }
        return false;
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(button==0){
            mouseMoved(x,y);
            advanceHold(Util.getMillis(),minecraft.isWindowActive());
            tree.cancel();
            rotating=false;
            tree.dragging=false;
        }
        return true;
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button!=0)return false;
        mouseMoved(x,y);
        if(skills && tree.dragging){tree.move(dx/scale(),dy/scale());return true;}
        if(!skills && rotating){yaw=target=(float)(yaw+dx/scale()*2.2);return true;}
        return false;
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        double x=(mx-ox())/scale(),y=(my-oy())/scale();
        if(!skills || !inside(x,y,12,54,232,151))return false;
        tree.cancel();
        tree.zoom(x,y,dy);return true;
    }
}