package dev.sv;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import java.util.Map;

/** Factory grades belong to item IDs, so pre-3.2 stacks require no component rewrite. */
enum Chrome {
    IMPLANT(16,0,1,1,1,1,1),
    DYNALAR(21,1,1.10,.91,.95,1.06,.65),
    ZETATECH(24,2,.86,1.10,.52,.9,.75),
    QIANT(26,2,.52,1.95,.32,.72,.35),
    FALCON(32,3,1.08,.94,1.2,1.2,.25),
    APOGEE(39,4,.8,1.25,1.4,1.12,.10),
    EYES(7,1), DECK(18,2), DECK_RAVEN(24,3), DECK_TETRATRONIC(26,3), DECK_NETWATCH(28,4), DECK_ARASAKA(25,3), BLADES(14,2), WIRE(13,2), GORILLA_ARMS(15,2),
    SPRINGS(9,1), RUNNERS(8,1), BERSERK(22,3), BIOMONITOR(11,1), SECOND_HEART(24,3),
    SUBDERMAL_ARMOR(12,1), OPTICAL_CAMO(17,2), TITANIUM_BONES(10,1), SELF_ICE(12,2),
    KERENZIKOV(14,2), CAPACITY_SHARD(0,4);

    final int load,grade;
    final double duration,heat,cooling,radius,speed;
    private static final int[] COLORS={0xffeeeeee,0xff69f298,0xff63c5ff,0xffdc86ff,0xffffbf49};
    private static final Map<String,Chrome> LOOKUP=new java.util.HashMap<>();
    static {
        for(var c:values())LOOKUP.put("sandevistan:"+c.name().toLowerCase(java.util.Locale.ROOT),c);
        LOOKUP.put("sandevistan:dampers",SPRINGS);
    }
    Chrome(int load,int grade){this(load,grade,1,1,1,1,1);}
    Chrome(int load,int grade,double duration,double heat,double cooling,double radius,double speed){
        this.load=load;this.grade=grade;this.duration=duration;this.heat=heat;
        this.cooling=cooling;this.radius=radius;this.speed=speed;
    }
    int color(){return COLORS[grade];}
    String key(){return "edge.grade."+grade;}
    static Chrome of(Item item){return LOOKUP.get(BuiltInRegistries.ITEM.getKey(item).toString());}
    static Chrome installed(Player player,BodySlot slot){
        return LOOKUP.get(Sv.data(player).getCompound("slot_"+slot.id()).getString("id"));
    }
    static int cost(BodySlot slot,int kind){return kind==0?0:of(slot.item(kind)).load;}
    static int load(Player p){
        int sum=0;
        for(var slot:BodySlot.values()){
            Chrome c=installed(p,slot);
            if(c!=null)sum+=c.load;
        }
        return sum;
    }
    private static int shards(Player p){
        return Math.clamp(Sv.data(p).getInt("shards"),0,10)*2;
    }
    record Capacity(int base,int level,int shards,int training,int modules){
        int raw(){return level+shards+training+modules;}
        int safe(){return base+effective(raw(),Settings.fullBonus.get(),Settings.bonusRate.get());}
        static int effective(int sum,int full,double rate){
            return Math.min(full,sum)+(int)Math.floor(Math.max(0,sum-full)*rate+1e-8);
        }
    }
    static Capacity breakdown(Player p){
        var ids=Progress.mask(p);
        int training=(Skill.HEADROOM.owned(ids)?12:0)+(Skill.CONDITIONING.owned(ids)?16:0)
            +(Skill.INTEGRATION.owned(ids)?20:0)+(Skill.SYMBIOSIS.owned(ids)?24:0);
        return new Capacity(Math.max(1,Settings.baseLoad.get()*3/4),Math.min(60,Progress.level(p))*2/5,
            shards(p),training,Practice.reserve(p));
    }
    static int capacity(Player p){return breakdown(p).safe();}
    static int limit(Player p){
        // Keep the old surgery budget independent of physiological tolerance.
        int budget=Settings.baseLoad.get()+Math.min(60,Progress.level(p))*2+shards(p)
            +(Skill.HEADROOM.owned(Progress.mask(p))?12:0);
        return (int)Math.floor(Math.max(budget,capacity(p))*Settings.maxLoad.get());
    }
    static boolean accepts(ServerPlayer p,BodySlot slot,int kind){
        int before=load(p);
        int after=before-cost(slot,slot.kind(p))+cost(slot,kind);
        return after<=limit(p) || after<=before;
    }
    static Stats stats(Player p){
        var c=installed(p,BodySlot.SPINE);
        return (c==null?IMPLANT:c).tune(Stats.of(Progress.mask(p)));
    }
    Stats tune(Stats b){
        return new Stats(Math.max(1,(int)Math.round(b.duration()*duration)),b.gain()*heat,
            Math.max(1,(int)Math.round(b.cooldown()*cooling)),Math.max(2,(int)Math.round(b.radius()*radius)),
            Math.min(1,b.speed()*speed),b.fade(),b.penalty(),b.weak(),b.nausea(),b.slow(),
            Math.max(1,(int)Math.round(b.lock()*(this==QIANT?.4:this==ZETATECH?.7:1))));
    }
}
