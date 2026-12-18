package dev.sv;

/** A reversible playback position in milliseconds, sampled once per HUD frame. */
final class PanelMotion {
    private final long duration;
    private long position,last=-1;
    PanelMotion(long duration){this.duration=duration;}
    void reset(){position=0;last=-1;}
    long position(){return position;}
    long advance(long now,boolean visible){
        long dt=last<0?0:Math.max(0,now-last);
        last=now;
        if(Visual.strength<=0)position=visible?duration:0;
        else position=Math.clamp(position+(visible?dt:-dt),0L,duration);
        return position;
    }
}
