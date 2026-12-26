package dev.sv;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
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
    private static LivingIncomingDamageEvent hit(ServerPlayer p,DamageSource source){
        return NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(p,new DamageContainer(source,8)));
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
            Sv.user(p).cycle.setHeat(50,Chrome.stats(p));
            p.setShiftKeyDown(false);p.setSprinting(true);p.setDeltaMovement(.22,0,0);
            for(int i=0;i<5;i++)phys.tick(p);
            p.setShiftKeyDown(true);phys.tick(p);
            verify(phys.pulse>0 && Sv.data(p).getInt("cd_kerenzikov")>0,"slide pulse");
            verify(!hit(p,p.damageSources().magic()).isCanceled(),"no magic dodge");
            verify(hit(p,p.damageSources().playerAttack(q)).isCanceled(),"manual parry");
            verify(!hit(p,p.damageSources().playerAttack(q)).isCanceled(),"single dodge");
            verify(hit(q,p.damageSources().playerAttack(p)).getAmount()==12,"counterattack");
            verify(hit(q,p.damageSources().playerAttack(p)).getAmount()==8,"no second counter");
            phys.pulse=0;
            p.setShiftKeyDown(false);
            p.setSprinting(true);
            for(int i=0;i<5;i++)phys.tick(p);
            var shot=p.damageSources().arrow(new net.minecraft.world.entity.projectile.Arrow(
                net.minecraft.world.entity.EntityType.ARROW,level),q);
            verify(!hit(p,shot).isCanceled(),"cooldown enforced");
            Sv.data(p).remove("cd_kerenzikov");
            verify(hit(p,shot).isCanceled() && phys.pulse>0,"automatic sprint dodge");
            verify(!hit(p,shot).isCanceled(),"no sustained projectile immunity");
            float beforeCrisis=p.getHealth();
            Neural.consequences(p,3,5);
            verify(Sv.data(p).getInt(Neural.CRISIS)==10 && p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),"crisis warning");
            for(int step=1;step<24;step++)Neural.consequences(p,3,5);
            verify(beforeCrisis>1 && p.getHealth()==beforeCrisis,"sustained crisis preserves health");
            verify(p.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS),"crisis retains vision loss");
            var history=Sv.data(p);
            verify(history.getInt(Neural.EPISODES)==1 && Neural.stacks(p)==1,"one continuous episode");
            Neural.consequences(p,2,2);
            verify(!Sv.data(p).contains(Neural.CRISIS),"crisis clears");
            for(int i=0;i<4;i++){
                Neural.consequences(p,3,1);
                Neural.consequences(p,1,1);
            }
            int step=Settings.episodeRecovery.get();
            verify(history.getInt(Neural.EPISODES)==5 && Neural.residue(p)==3*step,"repeat episodes bounded");
            history.putInt(Neural.RESIDUE,step+1);
            Neural.tick(p,Sv.user(p).cycle,1);
            verify(Neural.stacks(p)==1,"natural step down");
            history.putInt(Neural.RESIDUE,1);
            Neural.tick(p,Sv.user(p).cycle,2);
            verify(Neural.stacks(p)==0 && history.getInt(Neural.EPISODES)==5,"history survives natural recovery");

        }finally{
            Sv.remove(p);Sv.remove(q);
        }
    }
}
