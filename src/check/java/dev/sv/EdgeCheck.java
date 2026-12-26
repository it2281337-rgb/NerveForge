package dev.sv;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

final class EdgeCheck {
    static void test(boolean ok,String name){
        if(!ok)throw new AssertionError(name);
        System.out.println("SV PASS "+name);
    }
    static void run(ServerPlayer p){
        var old=Sv.data(p).copy();
        try{
            var d=new CompoundTag();
            p.getPersistentData().put(Sv.DATA,d);
            for(var slot:BodySlot.values())for(int k=1;k<=slot.size();k++)
                test(Chrome.cost(slot,k)>0,"capacity cost "+slot.id()+" "+k);
            test(Chrome.capacity(p)==24 && Chrome.limit(p)==48,"base capacity");
            d.putInt("level",60);
            test(Chrome.capacity(p)==48,"level 60");
            d.putInt("level",125);
            test(Chrome.capacity(p)==48,"level 125");
            d.putInt("level",0);
            d.put("slot_blood",Sv.SECOND_HEART.get().getDefaultInstance().save(p.registryAccess()));
            test(!Chrome.accepts(p,BodySlot.SPINE,6) && Chrome.accepts(p,BodySlot.SPINE,3),"capacity refusal");
            d.put("slot_spine",Sv.APOGEE.get().getDefaultInstance().save(p.registryAccess()));
            test(Chrome.load(p)==63 && Chrome.accepts(p,BodySlot.SPINE,2) && !Chrome.accepts(p,BodySlot.EYES,1),"legacy overload kept");
            var cycle=new Cycle();
            var stats=Chrome.stats(p);
            test(stats.speed()<Stats.of(java.util.Set.of()).speed(),"apogee speed");
            cycle.start();
            int t=0;
            while(cycle.running && t<500){cycle.advance(stats);cycle.extend(stats);t++;}
            test(t==stats.duration()+60 && !cycle.running,"apogee hostile farm capped");
            Neural.use(p,BodySlot.SPINE,10);
            double once=Neural.stress(p);
            Neural.use(p,BodySlot.SPINE,10);
            test(Neural.stress(p)>2*once,"burst penalty");
            test(Neural.stage(1.2,40)==1 && Neural.stage(1.2,65)==2 && Neural.stage(1.2,90)==3,"three crisis stages");
            d.putInt(Neural.FAULT,10);
            d.putString("fault_slot","spine");
            test(Neural.offline(p,BodySlot.SPINE) && !Neural.offline(p,BodySlot.BLOOD),"isolated fault");
            d.putInt(Neural.WINDOW,0);
            d.putDouble(Neural.STRESS,67);
            d.remove("slot_blood");
            d.putInt("level",60);

            Neural.tick(p,cycle,100);
            test(Neural.stress(p)<67,"idle recovery");
            Progress.write(d,java.util.Set.of("headroom","endurance"));
            test(Chrome.capacity(p)==60 && Chrome.stats(p).duration()>stats.duration(),"shared spine skills and capacity");
            d.putInt("level",60);
            d.putInt("points",30);
            Progress.write(d,java.util.Set.of());
            for(var skill:new Skill[]{Skill.HEADROOM,Skill.OVERCLOCK,Skill.SHIELDING,Skill.COMPOSURE,Skill.DETOX,Skill.EDGERUNNER,Skill.CONDITIONING,Skill.INTEGRATION,Skill.SYMBIOSIS}){
                test(Progress.buy(p,skill) && !Progress.buy(p,skill),"unique purchase "+skill.id());
            }
            test(Progress.points(p)==0 && Chrome.capacity(p)==88,"branch point budget");
            d.putInt("shards",10);
            for(var slot:new BodySlot[]{BodySlot.SPINE,BodySlot.EYES,BodySlot.ARMS,BodySlot.LEGS,
                    BodySlot.BLOOD,BodySlot.SKIN,BodySlot.SKELETON,BodySlot.NERVES}){
                int best=1;
                for(int k=2;k<=slot.size();k++)if(Chrome.cost(slot,k)>Chrome.cost(slot,best))best=k;
                d.put("slot_"+slot.id(),slot.item(best).getDefaultInstance().save(p.registryAccess()));
            }
            test(Chrome.load(p)==135 && Chrome.capacity(p)==94,"fully trained maximum build");
            d.remove("nf36_safety");
            d.putInt(Neural.CRISIS,20);d.putInt(Neural.FAULT,30);d.putString("fault_slot","spine");
            Neural.welcome(p);
            test(!d.contains(Neural.CRISIS) && !Neural.offline(p,BodySlot.SPINE),"legacy episode ends on migration");
            int grace=d.getInt("nf36_safety");
            Neural.tick(p,cycle,10);
            Neural.welcome(p);
            test(grace==12000 && d.getInt("nf36_safety")==grace-1 && Chrome.load(p)==135,"legacy safety survives login");
            d.putInt("nf36_safety",0);
            Progress.write(d,java.util.Set.of());
            d.putInt("level",999);
            test(Chrome.capacity(p)==68 && Chrome.limit(p)>=135,"level and shards cannot bypass training");
            test(!Skill.SYMBIOSIS.canBuy(java.util.Set.of("integration","detox"),19,100) &&
                !Skill.SYMBIOSIS.canBuy(java.util.Set.of("integration","detox"),20,4),"symbiosis gates");
            d.putDouble(Neural.STRESS,0);
            for(int i=1;i<=32;i++)Neural.tick(p,cycle,i*10);
            test(Neural.stage(Chrome.load(p)/(double)Chrome.capacity(p),Neural.stress(p))==3,"idle overload forces psychosis");
            test(Neural.stressFloor(.25)==60 && Neural.stressFloor(.5)==95,"progressive overload floor");
            test(Neural.overloadTier(1)==0 && Neural.overloadTier(1.3)==3 && Neural.overloadTier(1.5)==5,"damage tiers");
        }finally{p.getPersistentData().put(Sv.DATA,old);}
    }
}
