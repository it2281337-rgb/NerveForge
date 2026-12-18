package dev.sv;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.util.Mth;

/** GUI units. Negative coordinates anchor the panel to the opposite edge. */
final class Hud {
    private static final String[] STATES = {"ready", "active", "overheat", "cooldown"};
    private static final int WIDTH = 155, HEIGHT = 45;
    private static final int CYAN = 0xff55eff9, BLUE = 0xff80dfff;
    private static final int GOLD = 0xffffcf59, RED = 0xffff585b, WHITE = 0xffe6faff;
    private static long lastFrame;
    private static float shownHeat, shownCharge;
    private static int previousState = -1;

    // Chamfered glass panel. Keep clipped rows outside the text margins.
    static void panel(GuiGraphics g,int x,int y,int width,int height,int accent,boolean right){
        int end=x+width,base=y+height;
        int line=0xc9d74350;
        g.fillGradient(x,y+4,end,base-4,0xde361322,0xe4080c17);
        for(int i=0;i<4;i++){
            g.fill(x,y+i,end-4+i,y+i+1,i==0?line:0xde361322);
            g.fill(end-4+i,y+i,end-3+i,y+i+1,line);
            g.fill(x+4-i,base-1-i,end,base-i,i==0?line:0xe4080c17);
            g.fill(x+3-i,base-1-i,x+4-i,base-i,line);
        }
        g.fill(x,y,x+1,base-4,line);
        g.fill(end-1,y+4,end,base,line);
        int edge=right?end-2:x;
        g.fill(edge,y+4,edge+2,Math.min(base-4,y+14),accent);
        g.fill(x+1,y+1,x+width/3,y+2,0x68ff4449);
        g.fill(end-width/5,base-1,end,base,accent);
    }

    // One slanted meter shared by the heat and tendon gauges.
    static void gauge(GuiGraphics g,int x,int y,int width,int cells,float ratio,int color) {
        int lit=Math.round(Mth.clamp(ratio,0,1)*width);
        for(int j=0;j<2;j++){
            int left=x+1-j,top=y+j*2;
            g.fill(left,top,left+width,top+2,0xff603042);
            if(lit>0)g.fill(left,top,left+lit,top+2,j==0?color:mix(color,0xff171021,.2f));
            for(int i=1;i<cells;i++){
                int edge=left+i*width/cells;
                g.fill(edge,top,edge+1,top+2,0xff160d19);
            }
        }
    }

    static void render(GuiGraphics g, int state, float heat, int remainingTicks,
                       float cooldownProgress, int lockTicks, int x, int y, float fx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator()) return;
        long now = Util.getMillis();
        boolean cooling = state >= 2;
        boolean warning = state == 1 && heat >= .8f;
        float ease = previousState != state || now - lastFrame > 500
                ? 1f : 1f - (float)Math.exp(-(now - lastFrame) / 55.0);
        shownHeat = Mth.lerp(ease, shownHeat, heat);
        shownCharge = Mth.lerp(ease, shownCharge, cooldownProgress);
        previousState = state;
        lastFrame = now;
        float pulse = fx * (.5f + .5f * (float)Math.sin(now * .012));
        int thermal = shownHeat < .65f ? mix(CYAN, GOLD, shownHeat / .65f)
                                          : mix(GOLD, RED, (shownHeat - .65f) / .35f);
        int accent = warning || state == 2 ? mix(RED, 0xffffaaa0, pulse)
                : state == 3 ? BLUE : state == 1 ? thermal : CYAN;
        int left = Mth.clamp(x < 0 ? g.guiWidth() - WIDTH + x : x, 0, g.guiWidth() - WIDTH);
        int top = Mth.clamp(y < 0 ? g.guiHeight() - HEIGHT + y : y, 0, g.guiHeight() - HEIGHT);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        try {
            // Stepped cutouts and a short ECG trace form the implant emblem.
            panel(g,0,0,WIDTH,HEIGHT,accent,false);
            g.fill(7, 9, 10, 10, accent);
            g.fill(10, 5, 11, 10, accent);
            g.fill(11, 7, 12, 12, accent);
            g.fill(12, 9, 13, 14, accent);
            g.fill(13, 9, 17, 10, accent);
            Font font = mc.font;
            String title = warning ? tr("critical") : state == 2 ? tr("fault") : tr("title");
            String status = tr(STATES[state]);
            int jitter = state == 2 && fx > 0 && now % 433 < 86 ? Math.round(2 * fx) : 0;
            if (jitter > 0) text(g, font, title, 20 - jitter, 5, 59, CYAN, false);
            text(g, font, title, 20 + jitter, 5, 59, warning || state == 2 ? accent : RED, false);
            text(g, font, status, 147, 5, 64, accent, true);

            g.fill(7,15,148,16,0x78ed4853);
            gauge(g,7,19,140,20,shownHeat,thermal);
            if(warning || state==2)
                g.fill(120,17,148,25,((int)(24+42*pulse)<<24)|(RED&0xffffff));
            g.fill(119,17,122,19,RED);
            g.fill(118,23,121,25,RED);
            g.fill(79,27,80,36,0x99dc4857);

            text(g, font, tr("heat"), 8, 28, 41, 0xffff9592, false);
            text(g, font, Math.min(state == 1 ? 99 : 100, Math.round(100 * heat)) + "%",
                    75, 28, 24, thermal, true);
            int tenths = Math.max(0, (1 + (state == 2 ? lockTicks : remainingTicks)) / 2);
            String time = tenths / 10 + tr("decimal") + tenths % 10 + tr("seconds");
            text(g, font, tr(state == 2 ? "wait" : "run"), 84, 28, 27, 0xffff9592, false);
            text(g, font, time, 147, 28, 33, CYAN, true);
            g.fill(8, 39, 147, 41, 0xff502131);
            int charge = cooling ? Math.round(shownCharge * 139) : state == 0 ? 139 : 0;
            if (charge > 0) g.fill(8, 39, 8 + charge, 41, cooling ? BLUE : CYAN);
            if (state == 1 && fx > 0) {
                int scan = 8 + (int)(now % 1200 * 129 / 1200);
                g.fill(scan, 39, scan + 10, 41, mix(0xff502131, accent, fx));
            }
            if (jitter > 0) {
                int row = 3 + (int)(now / 29 % 36);
                g.fill(-jitter, row, 97, row + 1, 0x99ff244d);
                g.fill(89, row + 3, WIDTH + jitter, row + 4, 0x9463fff3);
            }
        } finally {
            g.pose().popPose();
        }
    }

    private static String tr(String key) {
        return I18n.get("hud.sandevistan." + key);
    }

    // Fit custom fonts and localized labels without moving the numerical columns.
    static void text(GuiGraphics g, Font font, String value, int x, int y,
                             int width, int color, boolean right) {
        int size = font.width(value);
        float scale = Math.min(1f, (float)width / Math.max(1, size));
        g.pose().pushPose();
        g.pose().translate(right ? x - Math.min(width, size) : x, y, 0);
        g.pose().scale(scale, 1, 1);
        g.drawString(font, value, 0, 0, color, false);
        g.pose().popPose();
    }

    private static int mix(int a, int b, float t) {
        int result = 0xff000000;
        for (int s = 0; s <= 16; s += 8)
            result |= Math.round(Mth.lerp(Mth.clamp(t, 0f, 1f), (a >> s) & 255, (b >> s) & 255)) << s;
        return result;
    }
}