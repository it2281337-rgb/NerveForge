package dev.sv;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.nbt.CompoundTag;

final class CombatCheck {
    private static void test(boolean condition,String name) {
        if(!condition)throw new AssertionError(name);
        System.out.println("SV PASS "+name);
    }
    private static void waitFor(Arms arms,ServerPlayer p,int n){
        for(int i=0;i<n;i++)arms.tick(p);
    }
    static void techniques(ServerPlayer p){
        var level=p.serverLevel();
        var tag=Sv.data(p);
        p.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        p.teleportTo(level,.5,180,.5,0,0);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setShiftKeyDown(false);
        var arms=Sv.user(p).arms;
        var guard=Agent.TYPES.get(1).get().create(level);
        guard.setNoAi(true);guard.moveTo(.5,180,2.6,180,0);
        guard.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        guard.setHealth(200);
        level.addFreshEntity(guard);
        tag.put("slot_arms",Sv.BLADES.get().getDefaultInstance().save(p.registryAccess()));
        Progress.write(tag,java.util.Set.of());
        arms.handle(p,Arms.TOGGLE);waitFor(arms,p,9);
        float first=0;
        for(int i=0;i<5;i++){
            guard.invulnerableTime=0;
            if(i==3){
                p.setShiftKeyDown(true);
                arms.handle(p,Arms.CHARGE);
                waitFor(arms,p,CombatConfig.windup.get());
            }
            if(i==4){
                p.setShiftKeyDown(false);
                p.setOnGround(false);p.fallDistance=2;p.setDeltaMovement(0,-.4,0);
            }
            float hp=guard.getHealth();
            arms.handle(p,Arms.HIT);
            float dealt=hp-guard.getHealth();
            if(i==0)first=dealt;
            System.out.println("BLADE "+i+" "+dealt);
            test(dealt>0 && (i<2?Math.abs(dealt-first)<.01:dealt>first*1.2),"blade technique "+i);
            waitFor(arms,p,19);
        }
        p.fallDistance=0;p.setDeltaMovement(0,0,0);
        tag.put("slot_arms",Sv.WIRE.get().getDefaultInstance().save(p.registryAccess()));
        tag.put("slot_deck",Sv.DECK.get().getDefaultInstance().save(p.registryAccess()));
        waitFor(arms,p,9);arms.handle(p,Arms.TOGGLE);waitFor(arms,p,9);
        arms.handle(p,Arms.ROUTE+1);
        test(!tag.contains(Rig.ROUTE),"relay skill required");
        Progress.write(tag,java.util.Set.of("relay"));
        arms.handle(p,Arms.ROUTE);arms.handle(p,Arms.ROUTE+14);
        test(!tag.contains(Rig.ROUTE),"cannot route device chip");
        arms.handle(p,Arms.ROUTE+1);
        test(Rig.route(p)==1,"wire chip selected");
        var deck=Sv.user(p).deck;
        int ram=deck.ram(p);
        guard.invulnerableTime=0;
        p.setShiftKeyDown(true);arms.handle(p,Arms.CHARGE);waitFor(arms,p,13);
        arms.handle(p,Arms.HIT);
        test(deck.busy() && guard.getPersistentData().contains("nf_control_ready"),"charged wire holds and uploads");
        test(!GorillaStun.apply(guard,20),"cannot chain stun");
        for(int i=0;i<60 && deck.busy();i++)deck.tick(p);
        test(!deck.busy(),"upload completed");
        test(deck.ram(p)==ram-30,"single relay debit");
        p.setShiftKeyDown(false);
        int remaining=tag.getIntArray("deck_timers")[1];
        tag.remove("slot_deck");
        deck.tick(p);
        test(remaining>0 && tag.getIntArray("deck_timers")[1]==remaining,"no deck pauses cooldown");
        tag.put("slot_deck",Sv.RAVEN.get().getDefaultInstance().save(p.registryAccess()));
        var restored=new Deck();
        restored.tick(p);
        test(tag.getIntArray("deck_timers")[1]==remaining-1,"new OS resumes saved cooldown");
        tag.remove("slot_deck");
        var gloves=Sv.GORILLA_ARMS.get().getDefaultInstance();
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
            gloves,t->t.putInt("nf_series",2));
        tag.put("slot_arms",gloves.save(p.registryAccess()));
        tag.put("slot_berserk",Sv.BERSERK.get().getDefaultInstance().save(p.registryAccess()));
        Progress.write(tag,java.util.Set.of("piston","onslaught"));
        waitFor(arms,p,27);arms.handle(p,Arms.TOGGLE);waitFor(arms,p,9);
        Berserk.activate(p);
        for(int armor:new int[]{0,7}){
            guard.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(armor);
            guard.setHealth(200);guard.invulnerableTime=0;
            guard.hurt(p.damageSources().playerAttack(p),20);
            float old=200-guard.getHealth();
            guard.setHealth(200);guard.invulnerableTime=0;
            arms.handle(p,Arms.CHARGE);waitFor(arms,p,20);
            arms.handle(p,Arms.HIT);
            float damage=200-guard.getHealth();
            System.out.println("GORILLA armor="+armor+" old="+old+" new="+damage);
            test(damage>29 && damage<old && old<39,"stacked gorilla "+armor);
            waitFor(arms,p,11);
        }
        guard.discard();
        tag.putDouble(Neural.STRESS,0);
        arms.handle(p,Arms.CHARGE);waitFor(arms,p,20);arms.handle(p,Arms.HIT);
        test(Neural.stress(p)>0 && p.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),"miss exposes player and costs stress");
    }
    static void run(ServerPlayer p){
        var old=Sv.data(p).copy();
        var original=p.getMainHandItem();
        var level=p.serverLevel();
        var mob=new Husk(EntityType.HUSK,level);
        float pitch=p.getXRot();
        try{
            p.setXRot(0);
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            p.getPersistentData().put(Sv.DATA,new CompoundTag());
            var tag=Sv.data(p);
            tag.put("slot_arms",Sv.GORILLA_ARMS.get().getDefaultInstance().save(p.registryAccess()));
            tag.put("slot_berserk",Sv.BERSERK.get().getDefaultInstance().save(p.registryAccess()));
            var a=new Arms();
            a.handle(p,Arms.TOGGLE);
            test(a.kind==3,"gorilla deployed");
            for(int i=0;i<8;i++)a.tick(p);
            var position=p.position().add(p.getLookAngle().scale(1.7));
            mob.moveTo(position.x,position.y,position.z,0,0);
            mob.setNoAi(true);
            level.addFreshEntity(mob);
            a.handle(p,Arms.HIT);
            test(mob.getHealth()==mob.getMaxHealth(),"reject release without charging");
            a.handle(p,Arms.CHARGE);
            for(int i=0;i<Arms.required(p);i++)a.tick(p);
            a.handle(p,Arms.HIT);
            test(mob.getHealth()<mob.getMaxHealth()-8 && mob.getDeltaMovement().horizontalDistance()>.3,"charged punch damage and knockback");
            tag.put("slot_deck",Sv.DECK.get().getDefaultInstance().save(p.registryAccess()));
            Berserk.activate(p);
            test(!Berserk.active(p),"conflicting OS rejected");
            tag.remove("slot_deck");
            Sv.toggle(p);
            test(Berserk.active(p),"Berserk activated via G");
            tag.putInt(Berserk.ACTIVE,1);
            a.tick(p);
            Sv.toggle(p);
            test(tag.getInt(Berserk.REST)==CombatConfig.rest.get() && !Berserk.active(p),"Berserk recovery cannot be skipped");
        }finally{
            mob.discard();
            p.setXRot(pitch);
            p.setItemInHand(InteractionHand.MAIN_HAND,original);
            p.getPersistentData().put(Sv.DATA,old);
            Sv.user(p).arms.update(p);
        }
    }
}
