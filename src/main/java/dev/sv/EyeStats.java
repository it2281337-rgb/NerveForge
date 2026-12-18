package dev.sv;

record EyeStats(int tier,int range,int delay,int zoom,boolean night,boolean track,boolean ore) {
    static final int MARK_TICKS=600;
    static EyeStats of(long mask){
        int count=Long.bitCount(mask & 0x3f000);
        int tier=count>=5 ? 3 : count>=2 ? 2 : 1;
        return new EyeStats(tier, 16+4*(tier-1)+(Skill.RANGE.owned(mask)?16:0),
            (Skill.FOCUS.owned(mask)?8:14)-tier, Skill.ZOOM.owned(mask)?8:tier+1,
            Skill.NIGHT.owned(mask),Skill.TRACK.owned(mask),Skill.ORE.owned(mask));
    }
}