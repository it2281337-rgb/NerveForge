package dev.sv;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Local, server-confirmed start only. One texture, no video player or gameplay clock changes. */
final class ActivationClip {
    private static final ResourceLocation ID=Sv.id("dynamic/spinal_start");
    private static final int COUNT=32, W=768, H=432;
    private static long start=-1;
    private static int frame=-1;
    private static DynamicTexture texture;
    private static boolean warned;

    static boolean playing(){return start>=0 && frame>=0;}

    static void start(){
        if(Settings.intro.get() && Settings.fx.get()>0 && Minecraft.getInstance().screen==null)
            start=Util.getMillis();
    }

    static void stop(){
        start=-1;
        frame=-1;
        if(texture!=null){
            Minecraft.getInstance().getTextureManager().release(ID);
            texture=null;
        }
    }

    static void draw(GuiGraphics g){
        if(start<0)return;
        Minecraft mc=Minecraft.getInstance();
        // 24000/1001 fps. Skip late frames instead of queuing work on slow clients.
        float time=(Util.getMillis()-start)*24f/1001;
        int index=(int)time;
        if(index<0 || index>=COUNT || !Settings.intro.get() || Settings.fx.get()<=0 ||
                mc.player==null || !mc.player.isAlive() || mc.screen!=null || mc.level==null){
            stop();
            return;
        }
        if(index!=frame){
            try(var in=mc.getResourceManager().open(Sv.id("activation/"+index+".png"))){
                NativeImage pixels=NativeImage.read(in);
                if(pixels.getWidth()!=W || pixels.getHeight()!=H){
                    pixels.close();
                    throw new java.io.IOException("Incorrect activation frame dimensions");
                }
                if(texture==null){
                    texture=new DynamicTexture(pixels);
                    mc.getTextureManager().register(ID,texture);
                }else{
                    texture.setPixels(pixels);
                    texture.upload();
                }
                frame=index;
            }catch(Exception ex){
                stop();
                if(!warned)com.mojang.logging.LogUtils.getLogger().warn("Skipping Sandevistan intro",ex);
                warned=true;
                return;
            }
        }
        int width=g.guiWidth(),height=g.guiHeight();
        float fit=Math.min(width/(float)W,height/(float)H);
        int w=Math.round(W*fit),h=Math.round(H*fit);
        float fade=Math.min(1,Math.min(time/2,(COUNT-time)/4))*Math.min(1,Settings.fx.get().floatValue()*1.25f);
        if(w<width || h<height)g.fill(0,0,width,height,Math.round(255*fade)<<24);
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try{
            // Dampen the single white transition in the footage.
            float tone=index==26?.42f:1;
            g.setColor(tone,tone,tone,fade);
            g.blit(ID,(width-w)/2,(height-h)/2,w,h,0f,0f,W,H,W,H);
        }finally{
            g.setColor(1,1,1,1);
            RenderSystem.disableBlend();
        }
    }
}
