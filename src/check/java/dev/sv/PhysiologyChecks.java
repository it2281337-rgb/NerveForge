package dev.sv;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("sandevistan")
@PrefixGameTestTemplate(false)
public class PhysiologyChecks {
    private static void slot(ServerPlayer p,BodySlot slot,int kind){
        Sv.data(p).put("slot_"+slot.id(),slot.item(kind).getDefaultInstance().save(p.registryAccess()));
    }
    private static boolean lethal(ServerPlayer p,DamageSource source){
        p.setHealth(0);
        return NeoForge.EVENT_BUS.post(new LivingDeathEvent(p,source)).isCanceled();
    }
    @GameTest(template="room")
    public static void physiology(GameTestHelper h){
        exercise(h.getLevel());
        h.succeed();
    }
    static void run(ServerPlayer participant){exercise(participant.serverLevel());}
    private static void verify(boolean condition,String name){
        if(!condition)throw new AssertionError("physiology "+name);
        System.out.println("SV PASS physiology "+name);
    }
    private static void exercise(net.minecraft.server.level.ServerLevel level){
        var p=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"NF_test"));
        var q=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"NF_other"));
        try{
            slot(p,BodySlot.BLOOD,1);
            slot(p,BodySlot.SKIN,1);
            slot(p,BodySlot.SKELETON,1);
            p.setHealth(4);
            var phys=Sv.user(p).phys;
            phys.tick(p);
            verify(p.getHealth()==8,"monitor");
            p.setHealth(3);
            phys.tick(p);
            verify(p.getHealth()==3,"monitor cooldown");
            verify(p.getArmorValue()==6 && p.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)>.19,"stacked protection");
            slot(p,BodySlot.BLOOD,2);
            verify(!lethal(p,p.damageSources().genericKill()),"admin kill");
            verify(!lethal(p,p.damageSources().fellOutOfWorld()),"void");
            verify(lethal(p,p.damageSources().generic()) && p.getHealth()==8,"revive");
            var copy=Sv.data(p).copy();
            q.getPersistentData().put(Sv.DATA,copy);
            verify(BodySlot.BLOOD.kind(q)==2 && !lethal(q,q.damageSources().generic()),"cooldown survives data copy");
            q.setHealth(20);
            slot(p,BodySlot.NERVES,1);
            verify(Physiology.intercept(p,q) && !Physiology.intercept(p,q),"one-shot ICE");
            slot(p,BodySlot.SKIN,2);
            p.setOnGround(true);
            p.setShiftKeyDown(true);
            for(int i=0;i<21;i++)phys.tick(p);
            verify(p.getArmorValue()==2 && Sv.data(p).getInt("cd_optical_camo")>0,"camo replaces plating");
            slot(p,BodySlot.NERVES,2);
            p.setShiftKeyDown(false);p.setSprinting(true);p.setDeltaMovement(.22,0,0);
            for(int i=0;i<5;i++)phys.tick(p);
            p.setShiftKeyDown(true);phys.tick(p);
            verify(phys.pulse>0 && Sv.data(p).getInt("cd_kerenzikov")>0,"slide pulse");

        }finally{
            Sv.remove(p);Sv.remove(q);
        }
    }
}
