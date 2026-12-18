package dev.sv;

import java.util.List;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("sandevistan")
@PrefixGameTestTemplate(false)
public class Checks {
    @GameTest(template="room")
    public static void field(GameTestHelper h) {
        Cycle c=new Cycle();
        Stats base=Stats.of(0);
        h.assertTrue(c.start(),"start");
        int count=0;
        for(int i=1;i<=200;i++){
            if(c.pulse(.05))count++;
            boolean critical=c.advance(base);
            h.assertTrue(critical==(i==200),"threshold");
        }
        h.assertTrue(count==10 && c.state()==2 && !c.start(),"pulse and lockout");
        for(int i=0;i<400;i++)c.advance(base);
        h.assertTrue(c.heat==0 && c.start(),"recharge");
        c.advance(base);
        c.stop(base);
        h.assertTrue(c.state()==3 && c.start() && c.heat>0,"warm restart");
        for(int i=1;i<100;i++)c.advance(base);
        h.assertTrue(c.heat==50 && c.remaining(base)==100,"half cycle");
        c.stop(base);
        for(int i=0;i<20;i++)c.advance(base);
        h.assertTrue(c.heat==45 && c.start() && c.remaining(base)==110,"partial cooling");
        var saved=new net.minecraft.nbt.CompoundTag();
        c.save(saved);
        c.load(saved);
        h.assertTrue(c.heat==45 && !c.running && c.start(),"restore without field");
        for(int i=0;i<110;i++)c.advance(base);
        c.save(saved);
        c.load(saved);
        h.assertTrue(!c.start() && c.lock==base.lock(),"persist lock");
        for(int i=0;i<base.lock();i++)c.advance(base);
        h.assertTrue(c.start() && c.heat>0 && c.heat<100,"warm restart after lock");
        h.assertTrue(!Skill.CAPACITY.canBuy(0,40,40) && !Skill.ENDURANCE.canBuy(1,40,40),"requirements");
        long all=(1L<<Skill.values().length)-1;
        long seen=0;
        var legacy=new net.minecraft.nbt.CompoundTag();
        legacy.putInt("skills",(1<<30)-1);
        h.assertTrue(legacy.getLong("skills")==0x3fffffffL,"legacy int mask");
        legacy.putLong("skills",all);
        h.assertTrue(legacy.getLong("skills")==all,"wide mask");
        for(var skill:Skill.values()){
            h.assertTrue(skill.bit()!=0 && !skill.owned(seen) && skill.canBuy(skill.requires(),100,100),"unique bit and prerequisites "+skill);
            h.assertTrue(!skill.canBuy(all,100,100) && skill.kind()<=skill.slot().size(),"unique valid slot "+skill);
            if(skill.requires()!=0)h.assertTrue(!skill.canBuy(0,100,100),"dependencies "+skill);
            seen|=skill.bit();
            if(skill.ordinal()<18) h.assertTrue(skill.optical()?!EyeStats.of(all).equals(EyeStats.of(all^skill.bit())):!Stats.of(all).equals(Stats.of(all^skill.bit())),"skill impact "+skill);
            h.assertTrue(!skill.canBuy(all^skill.bit(),0,40) && !skill.canBuy(all^skill.bit(),40,0),"cost and level");
        }
        long unlocked=0;
        int cost=0;
        for(int pass=0;pass<Skill.values().length;pass++)
            for(var skill:Skill.values())if(skill.canBuy(unlocked,100,100)){
                unlocked|=skill.bit();
                cost+=skill.cost();
            }
        h.assertTrue(unlocked==all && cost==89,"acyclic progression and point budget");
        var installed=Stats.of(all);
        h.assertTrue(installed.speed()<base.speed() && installed.duration()>base.duration() && installed.lock()<base.lock(),"branches");
        var l=h.getLevel();
        var owner=h.spawn(EntityType.PIG,1,1,1);
        var other=h.spawn(EntityType.COW,2,1,2);
        var shot=h.spawn(EntityType.SNOWBALL,1,2,2);
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(owner.position());
        var field=new Net.Field(owner.getId(),owner.position(),4,false,true);
        Sv.zones.put(l,List.of(field));
        try {
            h.assertTrue(!Sv.blocked(owner) && Sv.blocked(other),"immunity");
            h.assertTrue(Sv.blocked(player),"other player");
            var release=new Net.Field(owner.getId(),owner.position(),4,false,false);
            Sv.zones.put(l,List.of(release));
            h.assertTrue(!Sv.blocked(owner) && Sv.blocked(player),"release immunity");
            var second=new Net.Field(player.getId(),owner.position(),4,true,true);
            Sv.zones.put(l,List.of(release,second));
            h.assertTrue(!Sv.blocked(other) && !Sv.blocked(player),"overlap");
            Sv.zones.put(l,List.of(field));
            int t=other.tickCount, s=shot.tickCount;
            l.tickNonPassenger(other); l.tickNonPassenger(shot);
            h.assertTrue(other.tickCount==t && shot.tickCount==s,"entity freeze");
            h.assertTrue(!Sv.blocked(l,owner.blockPosition().above(8)),"radius");
            Sv.zones.remove(l);
            l.tickNonPassenger(other);
            h.assertTrue(other.tickCount==t+1,"release");
        } finally { Sv.zones.remove(l); }
        h.succeed();
    }
}