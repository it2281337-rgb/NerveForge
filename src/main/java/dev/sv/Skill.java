package dev.sv;

import java.util.*;

enum Skill {
    ENDURANCE("endurance", BodySlot.SPINE, 1, 1, 1),
    ECONOMY("economy", BodySlot.SPINE, 1, 2, 4, "endurance"),
    CAPACITY("capacity", BodySlot.SPINE, 1, 3, 8, "economy", "coolant"),
    COOLANT("coolant", BodySlot.SPINE, 1, 1, 1),
    RESTART("restart", BodySlot.SPINE, 1, 2, 4, "coolant"),
    RECOVERY("recovery", BodySlot.SPINE, 1, 3, 8, "restart", "endurance"),
    DILATION("dilation", BodySlot.SPINE, 1, 1, 2),
    REACH("reach", BodySlot.SPINE, 1, 2, 5, "dilation"),
    STABILITY("stability", BodySlot.SPINE, 1, 3, 9, "reach", "damper"),
    DAMPER("damper", BodySlot.SPINE, 1, 1, 1),
    ADAPTATION("adaptation", BodySlot.SPINE, 1, 2, 4, "damper"),
    RESILIENCE("resilience", BodySlot.SPINE, 1, 3, 8, "adaptation", "dilation"),
    RANGE("range", BodySlot.EYES, 1, 1, 1),
    FOCUS("focus", BodySlot.EYES, 1, 2, 3, "range"),
    ZOOM("zoom", BodySlot.EYES, 1, 3, 6, "focus"),
    NIGHT("night", BodySlot.EYES, 1, 1, 2),
    TRACK("track", BodySlot.EYES, 1, 2, 5, "night"),
    ORE("ore", BodySlot.EYES, 1, 3, 9, "track", "focus"),
    RAM("ram", BodySlot.DECK, 1, 1, 2),
    BANDWIDTH("bandwidth", BodySlot.DECK, 1, 2, 5, "ram"),
    COMPILE("compile", BodySlot.DECK, 1, 3, 9, "bandwidth"),
    TALON("talon", BodySlot.ARMS, 1, 1, 2),
    LUNGE("lunge", BodySlot.ARMS, 1, 2, 5, "talon"),
    FLURRY("flurry", BodySlot.ARMS, 1, 3, 9, "lunge"),
    FIBER("fiber", BodySlot.ARMS, 2, 1, 2),
    ARC("arc", BodySlot.ARMS, 2, 2, 5, "fiber"),
    RELAY("relay", BodySlot.ARMS, 2, 3, 9, "arc"),
    SPRING("spring", BodySlot.LEGS, 1, 2, 4),
    STRIDE("stride", BodySlot.LEGS, 2, 2, 4),
    IMPACT("impact", BodySlot.LEGS, 1, 2, 4),
    SALVAGE("salvage", BodySlot.DECK, 1, 2, 4, "ram"),
    SHUNT("shunt", BodySlot.DECK, 1, 2, 7, "salvage"),
    ECHO("echo", BodySlot.DECK, 1, 3, 11, "shunt"),
    RIPOSTE("riposte", BodySlot.ARMS, 1, 2, 5, "talon"),
    SUTURE("suture", BodySlot.ARMS, 1, 3, 9, "riposte"),
    SNARE("snare", BodySlot.ARMS, 2, 2, 5, "fiber"),
    SIPHON("siphon", BodySlot.ARMS, 2, 3, 9, "snare"),
    SHOCKWAVE("shockwave", BodySlot.LEGS, 1, 3, 8, "spring"),
    CUSHION("cushion", BodySlot.LEGS, 1, 2, 7, "impact"),
    PARKOUR("parkour", BodySlot.LEGS, 2, 2, 6, "stride"),
    SLIPSTREAM("slipstream", BodySlot.LEGS, 2, 2, 6, "stride"),
    MOMENTUM("momentum", BodySlot.LEGS, 2, 3, 10, "slipstream"),
    PISTON("piston", BodySlot.ARMS, 3, 1, 2),
    CAPACITOR("capacitor", BodySlot.ARMS, 3, 2, 5, "piston"),
    CONCUSSION("concussion", BodySlot.ARMS, 3, 3, 9, "capacitor"),
    FELLER("feller", BodySlot.ARMS, 3, 1, 3),
    FAULT("fault", BodySlot.ARMS, 3, 2, 6, "feller"),
    AFTERSHOCK("aftershock", BodySlot.ARMS, 3, 3, 10, "fault"),
    FURY("fury", BodySlot.BERSERK, 1, 1, 2),
    ONSLAUGHT("onslaught", BodySlot.BERSERK, 1, 2, 5, "fury"),
    FRENZY("frenzy", BodySlot.BERSERK, 1, 3, 10, "onslaught"),
    BULWARK("bulwark", BodySlot.BERSERK, 1, 1, 2),
    REBOUND("rebound", BodySlot.BERSERK, 1, 2, 6, "bulwark"),
    BLOODLUST("bloodlust", BodySlot.BERSERK, 1, 3, 10, "rebound"),
    TRIAGE("triage", BodySlot.BLOOD, 1, 1, 2),
    INFUSION("infusion", BodySlot.BLOOD, 1, 2, 5, "triage"),
    DIALYSIS("dialysis", BodySlot.BLOOD, 1, 3, 9, "infusion"),
    REBOOT("reboot", BodySlot.BLOOD, 2, 1, 2),
    DEFIB("defib", BodySlot.BLOOD, 2, 2, 5, "reboot"),
    LIFELINE("lifeline", BodySlot.BLOOD, 2, 3, 9, "defib"),
    PLATING("plating", BodySlot.SKIN, 1, 1, 2),
    LAMINATE("laminate", BodySlot.SKIN, 1, 2, 5, "plating"),
    REFRACT("refract", BodySlot.SKIN, 1, 3, 9, "laminate"),
    MIRAGE("mirage", BodySlot.SKIN, 2, 1, 2),
    GHOST("ghost", BodySlot.SKIN, 2, 2, 5, "mirage"),
    REFRACTION("refraction", BodySlot.SKIN, 2, 3, 9, "ghost"),
    ALLOY("alloy", BodySlot.SKELETON, 1, 1, 2),
    BRACE("brace", BodySlot.SKELETON, 1, 2, 5, "alloy"),
    ANCHOR("anchor", BodySlot.SKELETON, 1, 3, 9, "brace"),
    FIREWALL("firewall", BodySlot.NERVES, 1, 1, 2),
    TRACEBACK("traceback", BodySlot.NERVES, 1, 2, 5, "firewall"),
    BACKLASH("backlash", BodySlot.NERVES, 1, 3, 9, "traceback"),
    FOOTWORK("footwork", BodySlot.NERVES, 2, 1, 2),
    PERIMETER("perimeter", BodySlot.NERVES, 2, 2, 5, "footwork"),
    FASTTRACK("fasttrack", BodySlot.NERVES, 2, 3, 9, "perimeter"),
    HEADROOM("headroom",BodySlot.EDGE,0,2,3),
    OVERCLOCK("overclock",BodySlot.EDGE,0,3,8,"headroom"),
    SHIELDING("shielding",BodySlot.EDGE,0,4,14,"overclock"),
    COMPOSURE("composure",BodySlot.EDGE,0,2,3),
    DETOX("detox",BodySlot.EDGE,0,3,8,"composure"),
    EDGERUNNER("edgerunner",BodySlot.EDGE,0,5,18,"detox","overclock"),
    DOUBLE_JUMP("double_jump",BodySlot.LEGS,1,3,8,"spring"),
    AIR_DASH("air_dash",BodySlot.LEGS,2,3,8,"parkour"),
    CONDITIONING("conditioning",BodySlot.EDGE,0,3,6,"composure"),
    INTEGRATION("integration",BodySlot.EDGE,0,3,12,"conditioning"),
    SYMBIOSIS("symbiosis",BodySlot.EDGE,0,5,20,"integration","detox");

    private final String id;
    private final BodySlot slot;
    private final int kind,cost,level;
    private final Set<String> requires;
    Skill(String id,BodySlot slot,int kind,int cost,int level,String... parents){
        this.id=id;
        this.slot=slot;
        this.kind=kind;
        this.cost=cost;
        this.level=level;
        this.requires=Set.of(parents);
    }
    String id(){return id;}
    boolean optical(){return slot==BodySlot.EYES;}
    BodySlot slot(){return slot;}
    int kind(){return kind;}
    int cost(){return cost;}
    int level(){return level;}
    String key(){return "skill.sandevistan."+id;}
    Set<String> requires(){return requires;}
    boolean owned(Set<String> learned){return learned.contains(id);}
    boolean canBuy(Set<String> learned,int rank,int available){
        return !owned(learned) && rank>=level && available>=cost && learned.containsAll(requires);
    }

    // Fixed 3.0.7 bit order. Never derive this table from the current enum order.
    private static final String[] LEGACY={
        "endurance","economy","capacity","coolant","restart","recovery","dilation","reach","stability","damper","adaptation","resilience","range","focus","zoom","night","track","ore","ram","bandwidth","compile","talon","lunge","flurry","fiber","arc","relay","spring","stride","impact","salvage","shunt","echo","riposte","suture","snare","siphon","shockwave","cushion","parkour","slipstream","momentum"
    };
    static Set<String> legacy(long bits){
        var ids=new HashSet<String>();
        for(int i=0;i<LEGACY.length;i++)if((bits&(1L<<i))!=0)ids.add(LEGACY[i]);
        return Set.copyOf(ids);
    }
}
