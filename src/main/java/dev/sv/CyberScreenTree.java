package dev.sv;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;
import static dev.sv.CyberScreenCanvas.*;

/** A column per specialty. Links are derived from the same dependencies as server checks. */
final class CyberScreenTree {
    private final Skill[] nodes;
    private final BodySlot slot;
    private final int width;
    private static final int[][] ICONS={
        {124,16,56,84,146,154,130,68,56}, {4,12,24,56,254,28,48,96,64}, {124,68,198,130,186,186,186,130,254},
        {16,84,56,146,511,146,56,84,16}, {56,68,130,128,142,132,72,48,0}, {16,56,16,130,146,146,130,68,56},
        {254,68,40,16,16,40,68,124,254}, {68,238,68,16,56,16,68,238,68}, {16,56,16,16,511,16,16,56,16},
        {16,124,198,130,146,146,68,40,16}, {0,16,16,24,310,80,80,64,0}, {56,56,56,511,511,511,56,56,56},
        {0,130,387,130,238,130,387,130,0}, {455,257,16,56,124,56,16,257,455}, {120,132,180,252,180,132,122,5,3},
        {48,96,194,71,194,224,112,62,28}, {124,198,130,146,56,146,130,198,124}, {124,170,325,511,170,84,40,16,0},
        {0,254,130,170,170,130,254,84,0}, {16,56,84,16,16,84,56,16,0}, {56,68,146,146,158,130,68,56,0},
        {2,6,14,28,56,120,56,64,128}, {16,8,4,510,4,8,16,0,0}, {130,198,108,56,16,56,108,198,130},
        {0,0,56,68,130,257,0,0,0}, {16,84,146,273,16,16,16,0,0}, {56,68,68,56,16,56,68,68,56},
        {16,56,84,16,56,0,124,0,254}, {136,68,34,17,34,68,136,0,0}, {16,16,84,56,16,0,124,0,254},
        {16,84,56,16,130,130,68,124,0}, {68,238,68,68,124,16,16,56,16}, {56,68,146,170,170,146,68,56,0},
        {4,12,24,312,144,72,48,72,128}, {16,56,124,56,16,130,68,56,0},
        {0,130,68,40,16,40,68,130,0}, {16,56,84,146,16,130,68,56,0},
        {16,56,84,146,16,84,146,0,511}, {130,68,40,16,0,124,68,124,0},
        {4,14,4,56,72,56,132,260,0}, {0,120,4,252,0,127,4,56,0}, {32,48,56,316,318,316,56,48,32}
    };
    private Skill chosen,previous,held;
    private static final int HOLD_MS=500;
    private long started,revision;
    private float charge;

    void cancel(){
        held=null;
        charge=0;
    }
    void pointer(double sx,double sy){
        if(held!=null && at(sx,sy)!=held)cancel();
    }
    void advance(long now){
        if(held==null)return;
        if(Client.profile==null || Client.profile.revision()!=revision || !reason(held).isEmpty()){
            cancel();
            return;
        }
        charge=Mth.clamp((now-started)/(float)HOLD_MS,0,1);
        if(charge>=1){
            int op=held.ordinal();
            cancel(); // Consume this press before sending, even on a delayed server.
            Client.action(op);
        }
    }
    private java.util.Set<String> known,newlyLearned=java.util.Set.of();
    private final float[] glow=new float[Skill.values().length];
    private long learnedAt,focusAt;

    CyberScreenTree(BodySlot slot){
        this.slot=slot;
        nodes=java.util.Arrays.stream(Skill.values()).filter(node -> node.slot()==slot).toArray(Skill[]::new);
        width=232/columns();
        chosen=nodes[0];
    }
    private int columns(){return slot==BodySlot.SPINE?4:(slot==BodySlot.ARMS || slot==BodySlot.EDGE)?3:slot==BodySlot.SKELETON?1:2;}
    private String title(int i){
        return switch(slot){
            case SPINE -> tr("branch"+i);
            case EDGE -> tr("edgeBranch"+i);
            case EYES -> tr("eyeBranch"+i);
            case ARMS -> tr("armsBranch"+i);
            case DECK -> tr(i==0?"deckBranch":"circuitBranch");
            case BERSERK -> tr(i==0?"rageBranch":"defenseBranch");
            default -> slot.item(i+1).getDescription().getString();
        };
    }
    void focus(int kind){
        if(slot.size()>1)
            for(var node:nodes)if(node.kind()==kind){chosen=node;return;}
    }
    int size(){return nodes.length;}
    int learned(java.util.Set<String> mask){
        int count=0;
        for(var skill:nodes)if(skill.owned(mask))count++;
        return count;
    }
    void listOwned(java.util.Set<String> mask,java.util.List<String> list){
        for(var skill:nodes)if(skill.owned(mask))list.add("+ "+name(skill));
    }
    private double panX,panY;
    private float scale=1;
    boolean dragging;

    private static final int[] CONDITION_ICON={16,56,84,16,471,16,84,56,16};
    private static final int[] LINK_ICON={0,198,297,297,124,297,297,198,0};
    private static final int[] SYMBIOSIS_ICON={68,238,273,273,341,170,68,40,16};
    private static final int[] JUMP_ICON={16,56,108,198,16,56,108,198,0};
    private static final int[] DASH_ICON={0,136,68,34,273,34,68,136,0};
    private static int[] icon(Skill skill){
        return switch(skill){
            case CONDITIONING -> CONDITION_ICON;
            case INTEGRATION -> LINK_ICON;
            case SYMBIOSIS -> SYMBIOSIS_ICON;
            case DOUBLE_JUMP -> JUMP_ICON;
            case AIR_DASH -> DASH_ICON;
            default -> ICONS[skill.ordinal()%ICONS.length];
        };
    }
    private int column(Skill node){
        return switch(slot){
            case BLOOD,SKIN,NERVES,SKELETON,LEGS,ARMS -> node.kind()-1;
            case EDGE -> switch(node){
                case HEADROOM,OVERCLOCK,SHIELDING -> 0;
                case COMPOSURE,DETOX,EDGERUNNER -> 1;
                default -> 2;
            };
            case DECK -> node==Skill.SALVAGE || node==Skill.SHUNT || node==Skill.ECHO ? 1:0;
            default -> (node.ordinal()-nodes[0].ordinal())/3;
        };
    }
    private int x(Skill node){
        int center=12+width/2+column(node)*width;
        if(slot==BodySlot.ARMS){
            return center+switch(node){
                case LUNGE,FLURRY,ARC,RELAY,PISTON,CAPACITOR,CONCUSSION -> -17;
                case RIPOSTE,SUTURE,SNARE,SIPHON,FELLER,FAULT,AFTERSHOCK -> 17;
                default -> 0;
            };
        }
        return center+switch(node){
            case SHOCKWAVE -> -40;
            case DOUBLE_JUMP -> -4;
            case CUSHION -> 29;
            case SPRING,AIR_DASH,LUNGE,FLURRY,ARC,RELAY,PARKOUR -> -26;
            case IMPACT,RIPOSTE,SUTURE,SNARE,SIPHON,SLIPSTREAM,MOMENTUM -> 26;
            default -> 0;
        };
    }
    private int y(Skill node){
        return switch(node){
            case HEADROOM,COMPOSURE,CONDITIONING ->169;
            case OVERCLOCK,DETOX,INTEGRATION ->130;
            case SHIELDING,EDGERUNNER,SYMBIOSIS ->91;
            case RAM -> 174;
            case SALVAGE,BANDWIDTH ->144;
            case SHUNT,COMPILE ->115;
            case ECHO ->86;
            case TALON,FIBER,STRIDE ->171;
            case SPRING,IMPACT,LUNGE,RIPOSTE,ARC,SNARE,PARKOUR,SLIPSTREAM ->131;
            case DOUBLE_JUMP,AIR_DASH,SHOCKWAVE,CUSHION,FLURRY,SUTURE,RELAY,SIPHON,MOMENTUM ->91;
            default ->169-node.ordinal()%3*39;
        };
    }
    private static String name(Skill node){return I18n.get(node.key());}
    private static String description(Skill node){return I18n.get(node.key()+".desc");}
    private static boolean owned(Skill node){return node.owned(Client.profile.mask());}
    private boolean fits(Skill node){
        int kind=CyberScreen.current(slot);
        return slot==BodySlot.EDGE || kind>0 && (slot==BodySlot.SPINE || slot==BodySlot.DECK || node.kind()==0 || kind==node.kind());
    }
    private boolean ready(Skill node){
        var p=Client.profile;
        return fits(node) && node.canBuy(p.mask(),p.level(),p.points());
    }
    private String reason(Skill skill){
        var p=Client.profile;
        if(owned(skill))return tr("own");
        if(!fits(skill))return tr("equipType",slot.item(Math.max(1,skill.kind())).getDescription().getString());
        if(!p.mask().containsAll(skill.requires()))return tr("prior");
        if(p.level()<skill.level())return tr("under");
        if(p.points()<skill.cost())return tr("low");
        return CyberScreen.limitation();
    }
    private int statusColor(Skill skill){return owned(skill)?AMBER:ready(skill)?AQUA:RED;}
    private String status(Skill skill){return tr(owned(skill)?"own":ready(skill)?"ready":"locked");}
    private Skill at(double sx,double sy){
        if(!inside(sx,sy,12,55,232,133))return null;
        double px=(sx-128-panX)/scale+128, py=(sy-121-panY)/scale+121;
        for(var skill:nodes){
            int r=skill.cost()>=3?16:13;
            if(inside(px,py,x(skill)-r,y(skill)-r,2*r,2*r))return skill;
        }
        return null;
    }
    void move(double dx,double dy){
        double maxX=116*scale-36,maxY=66*scale-18;
        panX=Mth.clamp(panX+dx,-maxX,maxX);
        panY=Mth.clamp(panY+dy,-maxY,maxY);
    }
    void zoom(double sx,double sy,double amount){
        float before=scale;
        scale=Mth.clamp((float)(scale*Math.pow(1.13,amount)),.72f,2.4f);
        move((sx-128-panX)*(1-scale/before),(sy-121-panY)*(1-scale/before));
    }
    boolean click(double sx,double sy){
        if(inside(sx,sy,12,55,232,133)){
            var node=at(sx,sy);
            if(node!=null){
                if(node!=chosen)Client.play("select");
                chosen=node;
                if(reason(node).isEmpty()){
                    held=node;
                    started=net.minecraft.Util.getMillis();
                    revision=Client.profile.revision();
                }
            }
            else dragging=true;
            return true;
        }
        if(inside(sx,sy,217,30,85,18)){
            if(sx<237)zoom(128,121,-1);
            else if(sx>282)zoom(128,121,1);
            else {scale=1;panX=panY=0;}
            return true;
        }
        return false;
    }
    void draw(CyberScreenCanvas c,long now,int pulse,float dt){
        java.util.Set<String> mask=Client.profile.mask();
        if(known!=null && !known.containsAll(mask)){
            learnedAt=now;
            newlyLearned=new java.util.HashSet<>(mask);newlyLearned.removeAll(known);
        }
        known=mask;
        if(previous!=chosen){previous=chosen;focusAt=now;}
        c.action("-",217,30,20,scale>.72f,SKY,false);
        c.action("+",282,30,20,scale<2.4f,SKY,false);
        c.center(Math.round(100*scale)+"%",260,35,38,c.hit(237,30,45,17)?AQUA:PAPER);
        c.g.fillGradient(12,55,244,188,0xc33c101e,0xe107111d);
        c.clip(12,55,232,133);
        // Horizontal strata behind the graph leave the root row in the cool shadow.
        c.box(12,148,232,40,0x420a2636);
        c.box(12,148,232,1,0x53ff5855);
        for(int i=56;i<188;i+=4){
            int w=i%16==0?4:2;
            c.box(12,i,w,1,EDGE);
            c.box(244-w,i,w,1,EDGE);
        }
        var hovered=at(c.x,c.y);
        c.g.pose().pushPose();
        try {
            c.g.pose().translate(128+panX,121+panY,0);
            c.g.pose().scale(scale,scale,1);
            c.g.pose().translate(-128,-121,0);
            for(int i=0;i<columns();i++){
                int left=15+i*width;
                boolean focus=i==column(chosen);
                int tone=focus?AQUA:RED;
                c.box(left,56,width-6,14,alpha(tone,focus?25:10));
                c.box(left,56,width-6,1,focus?tone:EDGE);
                int cx=12+width/2+i*width;
                boolean variant=slot==BodySlot.LEGS||slot==BodySlot.ARMS;
                c.center(title(i),cx,60,width-(variant?40:9),tone);
                if(variant){
                    c.g.renderItem(slot.item(i+1).getDefaultInstance(),cx-width/2+2,55);
                    if(CyberScreen.current(slot)==i+1)c.glyph(cx+width/2-9,63,AQUA,0,0,2,4,136,80,32,0,0);
                }
            }
            if(slot==BodySlot.DECK){
                for(Skill node:nodes){
                    int y=y(node);
                    c.right(name(node),x(node)-15,y-4,41,statusColor(node));
                    c.glyph(x(node)+21,y,AMBER,0,16,40,68,130,68,40,16,0);
                    c.text(Integer.toString(node.cost()),x(node)+29,y-4,18,AMBER);
                }
            }
            for(Skill child:nodes)for(Skill parent:nodes)
                if(child.requires().contains(parent.id()))link(c,parent,child,now);
            for(var skill:nodes){
                boolean over=skill==hovered;
                int accent=statusColor(skill),x=x(skill),y=y(skill);
                float h=glow[skill.ordinal()]=Mth.lerp(1-(float)Math.exp(-dt*21),glow[skill.ordinal()],over?1:0);
                boolean crown=skill.cost()>=3;
                int radius=crown?15:skill.requires().isEmpty()?12:10;
                int cut=crown?12:3;
                if(owned(skill)||over||skill==chosen){
                    for(int i=3;i>0;i--)
                        plate(c,x,y,radius+i,cut+i,alpha(accent,12+pulse/16+(int)(18*h)));
                }
                plate(c,x,y,radius,cut,over?PAPER:accent);
                plate(c,x,y,radius-1,cut-1,INK);
                plate(c,x,y,radius-2,cut-1,alpha(accent,(owned(skill)?63:32)+(int)(60*h)));
                if(crown){
                    c.g.pose().pushPose();
                    c.g.pose().translate(x,y,0);
                    c.g.pose().scale(1.45f,1.45f,1);
                    c.glyph(0,0,over?PAPER:accent,icon(skill));
                    c.g.pose().popPose();
                }else c.glyph(x,y,over?PAPER:accent,icon(skill));
                if(!crown){
                    c.box(x-5,y-radius,11,2,accent);
                    c.box(x-5,y+radius-1,11,2,accent);
                }
                if(owned(skill)){
                    c.box(x-6,y+radius-4,13,6,AMBER);
                    c.glyph(x,y+radius-1,INK,0,0,2,4,136,80,32,0,0);
                }else if(!ready(skill)){
                    int ox=x+8,oy=y+7;
                    c.box(ox-3,oy-3,7,8,INK);
                    c.stroke(ox-1,oy-2,3,4,RED);
                    c.box(ox-2,oy,5,4,RED);
                    c.box(ox,oy+1,1,2,INK);
                }
                if(skill==chosen && held==null){
                    int d=radius+2+Math.max(0,4-(int)((now-focusAt)/27));
                    c.frame(x-d,y-d,2*d+1,2*d+1,5,alpha(PAPER,pulse+125));
                }
                if(skill==held)chargeNode(c,x,y,radius,charge);
                if(now-learnedAt<690 && skill.owned(newlyLearned)){
                    float t=(now-learnedAt)/690f;
                    int d=radius+Math.round(20*(1-(1-t)*(1-t)*(1-t)));
                    c.frame(x-d,y-d,d*2+1,d*2+1,4,alpha(AMBER,Math.round((1-t)*255)));
                    for(int i=0;i<8;i++){
                        double angle=i*Math.PI/4+t*.6;
                        int px=x+(int)(Math.cos(angle)*d),py=y+(int)(Math.sin(angle)*d);
                        c.box(px-2,py-2,5,5,alpha(AMBER,(int)(96*(1-t))));
                        c.box(px,py,i%2==0?3:1,1,alpha(PAPER,(int)(255*(1-t))));
                    }
                    c.box(x-10,y-10,21,21,alpha(PAPER,(int)(155*(1-t)*(1-t))));
                }
            }
        }finally{
            c.g.pose().popPose();
            c.g.disableScissor();
        }
        if(c.hit(217,30,85,18))c.tooltip(tr(c.x<237?"less":c.x>282?"more":"reset"),tr("zoom"));
        if(hovered!=null && held==null && !(now-learnedAt<500 && hovered.owned(newlyLearned)))c.tooltip(name(hovered)+" · "+status(hovered),description(hovered),
                tr("levelreq",hovered.level())+"  /  "+tr("cost",hovered.cost()));
        info(c);
    }

    // Two synchronized traces start at the top and meet below the node.
    private static void chargeNode(CyberScreenCanvas c,int x,int y,int radius,float t){
        int r=radius+2;
        int n=Math.round(4*r*t);
        int scan=y+radius-Math.round(2*radius*t);
        int w=radius-Math.abs(scan-y)/2;
        c.box(x-w,scan-2,2*w+1,5,alpha(AQUA,46));
        c.box(x-w,scan,2*w+1,1,alpha(PAPER,200));
        for(int sign=-1;sign<=1;sign+=2){
            int top=Math.min(r,n),side=Mth.clamp(n-r,0,2*r),bottom=Math.max(0,n-3*r);
            int edge=x+sign*r;
            c.box(sign<0?x-top:x,y-r,top+1,1,AQUA);
            c.box(edge,y-r,1,side,AQUA);
            c.box(sign<0?edge:edge-bottom,y+r,bottom,1,AQUA);
            int tx=x+sign*(top-bottom),ty=y-r+side;
            c.box(tx-2,ty-2,5,5,alpha(AQUA,88));
            c.box(tx-1,ty-1,3,3,PAPER);
        }
    }

    /** Chamfers are rasterized in model coordinates to retain sharp joins when zooming. */
    private static void plate(CyberScreenCanvas c,int x,int y,int r,int cut,int color){
        c.box(x-r,y-r+cut,r*2+1,2*(r-cut)+1,color);
        for(int i=0;i<cut;i++){
            int w=r-cut+i;
            c.box(x-w,y-r+i,w*2+1,1,color);
            c.box(x-w,y+r-i,w*2+1,1,color);
        }
    }

    private void link(CyberScreenCanvas c,Skill parent,Skill child,long now){
        int from=x(parent),to=x(child),base=y(parent),tip=y(child);
        int color=owned(child)?AMBER:owned(parent)?AQUA:RED;
        int intensity=owned(child)?218:child==chosen?172:112;
        if(base==tip){
            int length=Math.abs(to-from);
            if(length==0)return;
            int left=Math.min(from,to);
            c.box(left,base-1,length,3,alpha(color,intensity/3));
            c.box(left,base,length,1,alpha(color,intensity));
            if(owned(parent)){
                int xx=from+Integer.signum(to-from)*(int)((now/29+parent.ordinal()*7)%length);
                c.box(xx-2,base-1,5,3,alpha(color,80));
                c.box(xx-1,base,3,1,PAPER);
            }
            return;
        }
        if(from==to){
            vertical(c,from,tip,base,color,intensity);
        }else if(slot==BodySlot.SPINE){
            // Two prerequisite paths share a gutter, each on a dedicated lane.
            int rail=(from+to)/2+Integer.signum(to-from)*5;
            elbow(c,from,base,rail,(base+tip)/2,color,intensity);
            elbow(c,to,tip,rail,(base+tip)/2,color,intensity);
        }else{
            int fork=(base+tip)/2;
            vertical(c,from,fork,base,color,intensity);
            elbow(c,from,fork,to,tip,color,intensity);
        }
        if(owned(parent)){
            int yy=base-(int)((now/29+parent.ordinal()*7)%(base-tip));
            int xx=slot==BodySlot.SPINE?(from+to)/2+Integer.signum(to-from)*5:yy>(base+tip)/2?from:to;
            if(from==to||slot==BodySlot.SPINE||Math.abs(yy-(base+tip)/2)>5){
                c.box(xx-1,yy-2,3,5,alpha(color,80));
                c.box(xx,yy-1,1,3,PAPER);
            }
        }
    }
    private static void vertical(CyberScreenCanvas c,int x,int a,int b,int color,int intensity){
        int start=Math.min(a,b),len=Math.abs(a-b)+1;
        c.box(x-1,start,3,len,alpha(color,intensity/3));
        c.box(x,start,1,len,alpha(color,intensity));
    }
    private static void elbow(CyberScreenCanvas c,int x,int y,int targetX,int targetY,int color,int intensity){
        int dx=Integer.signum(targetX-x),dy=Integer.signum(targetY-y);
        int bend=targetX-5*dx;
        int start=Math.min(x,bend),len=Math.abs(bend-x)+1;
        c.box(start,y-1,len,3,alpha(color,intensity/3));
        c.box(start,y,len,1,alpha(color,intensity));
        for(int i=1;i<5;i++){
            c.box(bend+dx*i,y+dy*i-1,1,3,alpha(color,intensity/3));
            c.box(bend+dx*i,y+dy*i,1,1,alpha(color,intensity));
        }
        vertical(c,targetX,y+dy*5,targetY,color,intensity);
    }

    private void info(CyberScreenCanvas c){
        Skill node=chosen;
        int tone=statusColor(node);
        c.g.fillGradient(250,55,408,185,0xe629111e,0xdc090a13);
        c.box(251,55,157,14,alpha(tone,28));
        c.box(251,55,1,14,tone);
        c.text(name(node),254,58,98,tone);
        c.right(status(node),407,58,52,statusColor(node));
        c.text(tr("level",node.level()),254,73,74,Client.profile.level()>=node.level()?SKY:MUTED);
        c.right(tr("cost",node.cost()),407,73,72,AMBER);
        c.box(252,84,156,55,alpha(tone,10));
        c.wrap(description(node),254,89,153,5,PAPER);
        c.box(254,141,153,1,EDGE);
        int age=(int)Math.min(160,net.minecraft.Util.getMillis()-focusAt);
        c.box(254,141,age*153/160,1,alpha(tone,150));
        if(age<160)c.box(252,84,156,55,alpha(INK,160-age));
        c.text(tr(node.requires().isEmpty()?"base":"req"),254,146,153,MUTED);
        int y=157;
        for(Skill parent:nodes)if(node.requires().contains(parent.id())){
            c.text((owned(parent)?"+ ":"- ")+name(parent),254,y,153,owned(parent)?AMBER:RED);
            y+=10;
        }
        String reason=reason(node);
        boolean usable=reason.isEmpty();
        if(!usable && !owned(node) && !reason.equals(CyberScreen.limitation()))c.text(reason,254,177,153,AMBER);
        if(owned(node)){
            c.box(254,188,153,17,alpha(AMBER,42));
            c.glyph(265,196,AMBER,0,0,2,4,136,80,32,0,0);
            c.text(tr("own"),275,193,128,AMBER);
        }else if(usable){
            c.box(254,202,153,2,alpha(AQUA,50));
            int fill=Math.round(153*charge);
            c.box(254,201,fill,4,alpha(AQUA,48));
            c.box(254,202,fill,2,AQUA);
            c.text(tr("buy"),254,190,held==null?153:120,AQUA);
            if(held!=null)c.right((int)(100*charge)+"%",407,190,31,PAPER);
        }else c.text(tr("locked"),254,192,153,RED);
        if(!usable && c.hit(254,188,153,17))c.tooltip(reason);
    }
}
