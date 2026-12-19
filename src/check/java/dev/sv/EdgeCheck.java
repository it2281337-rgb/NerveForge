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
            test(Chrome.capacity(p)==32 && Chrome.limit(p)==48,"base capacity");
            d.putInt("level",60);
            test(Chrome.capacity(p)==152,"level 60");
            d.putInt("level",125);
            test(Chrome.capacity(p)==152,"level 125");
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
            int ticks=p.tickCount;
            try{p.tickCount=100;Neural.tick(p,cycle);}finally{p.tickCount=ticks;}
            test(Neural.stress(p)<67,"idle recovery");
            Progress.write(d,java.util.Set.of("headroom","endurance"));
            test(Chrome.capacity(p)==44 && Chrome.stats(p).duration()>stats.duration(),"shared spine skills and capacity");
            d.putInt("level",15);
            d.putInt("points",19);
            Progress.write(d,java.util.Set.of());
            for(var skill:new Skill[]{Skill.HEADROOM,Skill.OVERCLOCK,Skill.SHIELDING,Skill.COMPOSURE,Skill.DETOX,Skill.EDGERUNNER}){
                test(Progress.buy(p,skill) && !Progress.buy(p,skill),"unique purchase "+skill.id());
            }
            test(Progress.points(p)==0,"branch point budget");
            test(Neural.stressFloor(.25)==45 && Neural.stressFloor(.5)==90,"progressive overload floor");
            test(Neural.overloadTier(1)==0 && Neural.overloadTier(1.3)==3 && Neural.overloadTier(1.5)==5,"damage tiers");
        }finally{p.getPersistentData().put(Sv.DATA,old);}
    }
}
