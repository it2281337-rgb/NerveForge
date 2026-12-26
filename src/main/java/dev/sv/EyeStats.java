package dev.sv;

record EyeStats(int tier,int range,int delay,int zoom,boolean night,boolean track,boolean ore) {
    private static final java.util.Set<String> OPTICS=java.util.Set.of("range","focus","zoom","night","track","ore");
    static final int MARK_TICKS=600;
    static EyeStats installed(net.minecraft.server.level.ServerPlayer player){
        return of(Progress.mask(player),Corporations.fitted(player,BodySlot.EYES,4));
    }
    static EyeStats of(java.util.Set<String> mask){return of(mask,false);}
    static EyeStats of(java.util.Set<String> mask,boolean kiroshi){
        int count=(int)mask.stream().filter(OPTICS::contains).count();
        int tier=count>=5 ? 3 : count>=2 ? 2 : 1;
        return new EyeStats(tier, 16+(kiroshi?8:0)+4*(tier-1)+(Skill.RANGE.owned(mask)?16:0),
            (Skill.FOCUS.owned(mask)?8:14)-tier, Skill.ZOOM.owned(mask)?8:tier+1,
            Skill.NIGHT.owned(mask),Skill.TRACK.owned(mask),Skill.ORE.owned(mask));
    }
}