package dev.sv;

import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid="sandevistan")
final class Neural {
    static final String STRESS="neural_stress", WINDOW="neural_window", FAULT="neural_fault",
        CRISIS="crisis_ticks", COOLDOWN="neural_guard", BURST="edge_burst", REST="edge_rest";
    static final String EPISODES="nf36_episodes", RESIDUE="nf36_residue";
    static final int MAX_STACKS=3, RELIEF=45;
    static int residue(ServerPlayer p){
        return Math.clamp(Sv.data(p).getInt(RESIDUE),0,MAX_STACKS*Settings.episodeRecovery.get());
    }
    static int stacks(ServerPlayer p){
        return Math.ceilDiv(residue(p),Settings.episodeRecovery.get());
    }
    static void treat(ServerPlayer p){
        var d=Sv.data(p);
        d.putDouble(STRESS,Math.max(0,stress(p)-RELIEF));
        d.remove(RESIDUE);
        d.remove(CRISIS);
    }
    static double stress(ServerPlayer p){
        double v=Sv.data(p).getDouble(STRESS);
        return Double.isFinite(v)?Math.clamp(v,0,100):0;
    }
    static int severity(ServerPlayer p,int load,int capacity){
        return Sv.data(p).getInt(GRACE)>0?0:stage(load/(double)capacity,stress(p));
    }

    static int stage(double ratio,double stress){
        double strain=stress*Math.min(1.25,ratio);
        return strain>=95 && stress>=80?3:strain>=70?2:strain>=45?1:0;
    }
    static boolean offline(ServerPlayer p,BodySlot slot){
        var d=Sv.data(p);
        return d.getInt(FAULT)>0 && slot.id().equals(d.getString("fault_slot"));
    }
    static void use(ServerPlayer p,BodySlot slot,double amount){
        var d=Sv.data(p);
        double ratio=Chrome.load(p)/(double)Chrome.capacity(p);
        var item=Chrome.installed(p,slot);
        // Higher factory grades use better signal filtering, balanced by greater load.
        double gain=Practice.stimulus(p,slot)*amount*(.6+.55*ratio)*(d.getInt(WINDOW)>0?1.55:1)
            *(Skill.COMPOSURE.owned(Progress.mask(p))?.78:1)*(item==null?1:1-.04*item.grade);
        d.putDouble(STRESS,Math.min(100,stress(p)+gain*Settings.stressGain.get()));
        d.putInt(WINDOW,60);
    }
    private static void decrement(ServerPlayer p,String key){
        var d=Sv.data(p);
        if(d.getInt(key)>0)d.putInt(key,d.getInt(key)-1);
    }
    // Each full 10% above capacity raises the danger by one step.
    static int overloadTier(double ratio){
        return Math.clamp((int)Math.floor((ratio-1)*10+1e-6),0,5);
    }
    static double stressFloor(double excess){
        return Math.min(95,excess*240);
    }
    static void consequences(ServerPlayer p,int severity,int tier){
        var data=Sv.data(p);
        if(severity<3){
            if(data.contains(CRISIS))data.remove(CRISIS);
            if(severity==2 && tier>=2)Sv.effect(p,MobEffects.DIG_SLOWDOWN,1,25);
            return;
        }
        int elapsed=data.getInt(CRISIS)+10;
        int interval=Math.max(20,Settings.blindnessInterval.get()-tier*5);
        // CRISIS is present even when the blindness interval wraps to zero.
        if(!data.contains(CRISIS)){
            int count=data.getInt(EPISODES);
            data.putInt(EPISODES,count==Integer.MAX_VALUE?count:Math.max(0,count)+1);
            int step=Settings.episodeRecovery.get();
            data.putInt(RESIDUE,Math.min(MAX_STACKS*step,residue(p)+step));
            data.putInt(CRISIS,0);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("edge.stage.3")
                .withColor(0xff4146),true);
            Sv.user(p).menu.sync(p,false,false);
        }
        Sv.effect(p,MobEffects.WEAKNESS,1+tier/3,25);
        Sv.effect(p,MobEffects.MOVEMENT_SLOWDOWN,1+tier/3,25);
        if(elapsed>=interval && data.contains(CRISIS)){
            elapsed=0;
            if(tier>=2 && p.isAlive())Sv.effect(p,MobEffects.BLINDNESS,1,16+tier*2);
        }
        data.putInt(CRISIS,elapsed);
    }
    private static final String GRACE="nf36_safety";
    static void welcome(ServerPlayer p){
        var d=Sv.data(p);
        if(!d.contains(GRACE)){
            int grace=Chrome.load(p)>Chrome.capacity(p)?Settings.migrationTicks.get():0;
            d.putInt(GRACE,grace);
            if(grace>0){
                // Old saves can arrive mid-episode. End that episode before the protected interval.
                d.remove(CRISIS);
                d.remove(FAULT);
                d.remove("fault_slot");
            }
        }
        if(d.getInt(GRACE)>0)p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("edge.legacy",
            Chrome.load(p),Chrome.capacity(p),(d.getInt(GRACE)+19)/20).withColor(0xffbf55));
    }
    static double excess(double ratio,java.util.Set<String> skills){
        return Math.max(0,ratio-1)*(Skill.OVERCLOCK.owned(skills)?.6:1);
    }
    static double faultChance(int severity,int tier,double excess,boolean shield,double base){
        return severity<2?0:Math.min(1,base*(severity==3?1:.4)*(1+excess+tier*.15)*(shield?.45:1));
    }
    static void tick(ServerPlayer p,Cycle cycle){
        tick(p,cycle,p.serverLevel().getGameTime());
    }
    static void tick(ServerPlayer p,Cycle cycle,long now){
        if(!p.isAlive() || p.isSpectator())return;
        var d=Sv.data(p);
        for(String timer:TIMERS)decrement(p,timer);
        if(d.getInt(FAULT)==0 && d.contains("fault_slot")){
            d.remove("fault_slot");
            Sv.user(p).menu.sync(p,false,false);
        }
        if(d.getInt(BURST)==1)Sv.effect(p,MobEffects.WEAKNESS,1,80);
        // Residual load only increases fault odds. It never feeds the stress floor.
        if(d.getInt(RESIDUE)>0){
            int remaining=residue(p)-1;
            if(remaining>0)d.putInt(RESIDUE,remaining);else d.remove(RESIDUE);
        }
        if(d.getInt(GRACE)>0){
            int remaining=d.getInt(GRACE)-1;
            d.putInt(GRACE,remaining);
            if(remaining==1200 || remaining==200)welcome(p);
            if(remaining==0)p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("edge.resume"));
            if(now%10==0 && !cycle.running && !Berserk.active(p))
                d.putDouble(STRESS,Math.max(0,stress(p)-Settings.relief.get()));
            return;
        }
        if(now%10!=0)return;
        var skills=Progress.mask(p);
        double ratio=Chrome.load(p)/(double)Chrome.capacity(p);
        double excess=excess(ratio,skills);
        boolean busy=cycle.running || Berserk.active(p);
        double value=stress(p);
        if(busy)value+=Practice.stimulus(p,cycle.running?BodySlot.SPINE:BodySlot.BERSERK)*Settings.stressGain.get()*(.65+ratio)*(Skill.COMPOSURE.owned(skills)?.78:1);
        // Extreme builds can reach crisis even at rest.
        double floor=stressFloor(excess);
        if(value<floor)value=Math.min(floor,value+Math.min(6,3*excess)*Settings.stressGain.get());
        else if(!busy && d.getInt(WINDOW)==0)value=Math.max(floor,value-Settings.relief.get()*Practice.recovery(p)*(Skill.DETOX.owned(skills)?1.5:1));
        value=Math.clamp(value,0,100);
        if(value!=stress(p))d.putDouble(STRESS,value);
        int severity=stage(ratio,value);
        int tier=overloadTier(ratio);
        consequences(p,severity,tier);
        if(severity<2 || !p.isAlive())return;
        if(severity==3 && Skill.EDGERUNNER.owned(skills) && d.getInt(REST)==0){
            d.putInt(BURST,100);d.putInt(REST,1200);
            Sv.effect(p,MobEffects.MOVEMENT_SPEED,1,100);
            Sv.effect(p,MobEffects.DAMAGE_BOOST,1,100);
        }
        double chance=faultChance(severity,tier,excess,Skill.SHIELDING.owned(skills),Settings.failureChance.get()*(1+stacks(p)*Settings.episodePenalty.get()));
        if(d.getInt(COOLDOWN)==0 && p.getRandom().nextDouble()<chance){
            var choices=new java.util.ArrayList<BodySlot>();
            for(var slot:ACTIVE)if(slot.occupied(p) && (slot!=BodySlot.NERVES || slot.kind(p)==2))choices.add(slot);
            if(!choices.isEmpty()){
                var slot=choices.get(p.getRandom().nextInt(choices.size()));
                d.putString("fault_slot",slot.id());d.putInt(FAULT,30+6*tier);d.putInt(COOLDOWN,160-14*tier);
                Sv.user(p).menu.sync(p,false,false);
                if(slot==BodySlot.SPINE && cycle.running)cycle.stop(Chrome.stats(p));
                if(slot==BodySlot.BERSERK && Berserk.active(p))d.putInt(Berserk.ACTIVE,1);
            }
        }
    }
    private static final String[] TIMERS={WINDOW,FAULT,COOLDOWN,BURST,REST,"net_silence","net_guard"};
    private static final BodySlot[] ACTIVE={BodySlot.SPINE,BodySlot.DECK,BodySlot.ARMS,BodySlot.LEGS,BodySlot.BERSERK,BodySlot.EYES,BodySlot.NERVES};
    static void snapshot(ServerPlayer p,Map<String,Integer> out){
        var d=Sv.data(p);
        int load=Chrome.load(p),capacity=Chrome.capacity(p);
        out.put("load",load);out.put("capacity",capacity);out.put("limit",Chrome.limit(p));
        out.put("stress",(int)Math.round(stress(p)));
        if(stacks(p)>0)out.put("residue",stacks(p));
        out.put("severity",severity(p,load,capacity));
        if(d.getInt(FAULT)>0)out.put("offline."+d.getString("fault_slot"),1);
        if(d.getInt(BURST)>0)out.put("burst",1);
    }

    @SubscribeEvent public static void falcon(LivingIncomingDamageEvent event){
        if(event.getSource().getEntity() instanceof ServerPlayer p && Sv.user(p).cycle.running &&
            Chrome.installed(p,BodySlot.SPINE)==Chrome.FALCON && Berserk.meleeHit(event.getSource()))
            event.setAmount(event.getAmount()*Settings.falconDamage.get().floatValue());
    }
    @SubscribeEvent public static void apogee(LivingDeathEvent event){
        if(event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer p &&
            Chrome.installed(p,BodySlot.SPINE)==Chrome.APOGEE)Sv.user(p).cycle.extend(Chrome.stats(p));
    }
}
