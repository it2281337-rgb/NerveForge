package dev.sv;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** Design coordinates are local to the panel. Scissor and tooltips require GUI coordinates. */
final class CyberScreenCanvas {
    static final int W=420, H=232;
    static final int INK=0xff0a0a13, PAPER=0xffffeeee, MUTED=0xffccaeb7, EDGE=0xff702933,
                     AQUA=0xff57f6ff, SKY=0xff85def1, AMBER=0xffffd354, RED=0xffff605f;
    final GuiGraphics g;
    private final Font font;
    private final int mx, my, originX, originY;
    final float scale;
    private final float[] hover;
    private final float blend;
    double x,y;
    final List<FormattedCharSequence> tip=new ArrayList<>();

    CyberScreenCanvas(GuiGraphics g,Font font,int mx,int my,int ox,int oy,float scale,float[] hover,float dt) {
        this.hover=hover; blend=1-(float)Math.exp(-dt*21);
        this.g=g; this.font=font; this.mx=mx; this.my=my;
        originX=ox; originY=oy; this.scale=scale;
        x=(mx-ox)/scale; y=(my-oy)/scale;
        g.pose().pushPose();
        g.pose().translate(ox,oy,0);
        g.pose().scale(scale,scale,1);
    }
    void end(){
        g.pose().popPose();
        if(!tip.isEmpty())g.renderTooltip(font,tip,mx,my);
    }
    static String tr(String key,Object... values){return I18n.get("cyber.sandevistan."+key,values);}
    static int alpha(int c,int a){return (c&0xffffff)|(Mth.clamp(a,0,255)<<24);}
    void tooltip(String... lines){
        tip.clear();
        for(String line:lines)tip.addAll(font.split(Component.literal(line),Math.min(190,g.guiWidth()-34)));
    }
    void clip(int left,int top,int width,int height){
        g.enableScissor(originX+Math.round(scale*left),originY+Math.round(scale*top),
            originX+Math.round(scale*(left+width)),originY+Math.round(scale*(top+height)));
    }
    static boolean inside(double x,double y,int left,int top,int width,int height){
        return x>=left && x<left+width && y>=top && y<top+height;
    }
    boolean hit(int left,int top,int width,int height){return inside(x,y,left,top,width,height);}
    void box(int left,int top,int w,int h,int color){if(w>0 && h>0)g.fill(left,top,left+w,top+h,color);}
    void stroke(int left,int top,int w,int h,int color){
        box(left,top,w,1,color); box(left,top+h-1,w,1,color);
        box(left,top+1,1,h-2,color); box(left+w-1,top+1,1,h-2,color);
    }
    void frame(int left,int top,int w,int h,int length,int color){
        for(int i=0;i<2;++i)for(int j=0;j<2;++j){
            box(left+i*(w-length),top+j*(h-1),length,1,color);
            box(left+i*(w-1),top+j*(h-length),1,length,color);
        }
    }
    void text(String value,int x,int y,int w,int color){label(value,x,y,w,color,0);}
    void right(String value,int x,int y,int w,int color){label(value,x-w,y,w,color,1);}
    void center(String value,int x,int y,int w,int color){label(value,x-w/2,y,w,color,.5f);}
    private void label(String value,int x,int y,int w,int color,float anchor){
        int n=font.width(value);
        g.pose().pushPose();
        g.pose().translate(x+Math.round(anchor*Math.max(0,w-n)),y,0);
        if(n>w)g.pose().scale(w/(float)n,1,1);
        g.drawString(font,value,0,0,color,false);
        g.pose().popPose();
    }
    void wrap(String text,int x,int y,int w,int lines,int color){
        var message=Component.literal(text);
        var rows=font.split(message,w);
        float squeeze=1;
        while(rows.size()>lines && squeeze>.81f){
            squeeze-=.05f;
            rows=font.split(message,(int)(w/squeeze));
        }
        float zoom=Math.min(1f,lines/(float)Math.max(1,rows.size()));
        g.pose().pushPose(); g.pose().translate(x,y,0); g.pose().scale(squeeze,zoom,1);
        for(int i=0;i<rows.size();i++)g.drawString(font,rows.get(i),0,10*i,color,false);
        g.pose().popPose();
    }
    private static final int[][] PORTS={
        {56,254,56,124,56,254,56,124,16},
        {0,56,68,186,297,186,68,56,0},
        {84,254,130,186,170,186,130,254,84},
        {1,3,7,14,28,184,80,40,64},
        {68,238,68,238,68,68,102,51,0}
    };
    void port(int cx,int cy,int index,int color){
        glyph(cx,cy,color,PORTS[index]);
    }
    void rail(int x,int y,int count,int color) {
        for(int i=0;i<count;i++){
            int left=x+i*5;
            box(left+2,y,2,2,color);
            box(left+1,y+2,2,2,color);
            box(left,y+4,2,2,color);
        }
    }
    float approach(int id,boolean target){
        return hover[id]=Mth.lerp(blend,hover[id],target?1:0);
    }
    void action(String value,int x,int y,int w,boolean enabled,int accent,boolean solid){
        boolean over=enabled && hit(x,y,w,17);
        float h=approach(x==217?0:x==282?1:x==205?2:x==309?3:4,over);
        int color=enabled?accent:0xffbb818c;
        int fill=solid && enabled?color:alpha(color,30+(int)(74*h));
        box(x,y,w,17,fill);
        stroke(x,y,w,17,over?PAPER:alpha(color,enabled?190:95));
        if(h>.01f){
            int span=Math.round(h*(w-2));
            box(x+1,y+14,span,2,alpha(PAPER,(int)(210*h)));
            if(solid && enabled)box(x+1,y+1,span,13,alpha(PAPER,(int)(185*h)));
        }
        if(w>=80){
            int ink=solid && enabled?INK:over?PAPER:color;
            if(enabled)rail(x+4,y+5,2,alpha(ink,165));
            else lock(x+10,y+8,color);
            text(value,x+19+Math.round(h*2),y+5,w-24,ink);

        } else center(value,x+w/2,y+5,w-7,solid && enabled?INK:over?PAPER:color);
    }
    // Monochrome matrix symbols stay crisp at the native GUI scale.
    void glyph(int cx,int cy,int color,int... bitmap){
        for(int row=0;row<bitmap.length;row++){
            int bits=bitmap[row], start=-1;
            for(int col=0;col<=9;col++){
                if(col<9 && (bits&(256>>col))!=0){if(start<0)start=col;}
                else if(start>=0){box(cx-4+start,cy-4+row,col-start,1,color);start=-1;}
            }
        }
    }
    void lock(int cx,int cy,int color){
        glyph(cx,cy,color,56,68,68,254,254,238,238,254,254);
    }
}
