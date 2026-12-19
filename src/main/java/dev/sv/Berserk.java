package dev.sv;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import static dev.sv.CombatConfig.*;

@EventBusSubscriber(modid="sandevistan")
public final class Berserk {
    static final String ACTIVE="berserk_time",REST="berserk_recovery",BONUS="berserk_bonus",MAX="berserk_max";
    private static boolean equipped(ServerPlayer p){
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Sv.jammed(p) &&
            BodySlot.BERSERK.occupied(p) && !BodySlot.SPINE.occupied(p) && !BodySlot.DECK.occupied(p);
    }
    static boolean active(ServerPlayer p){return Sv.data(p).getInt(ACTIVE)>0 && equipped(p);}
    static void activate(ServerPlayer p){
        var tag=Sv.data(p);
        if(active(p)){recover(p);Sv.user(p).arms.update(p);return;}
        if(Neural.offline(p,BodySlot.BERSERK)||!equipped(p)||Sv.blocked(p)||p.isSleeping()||tag.getInt(ACTIVE)>0||tag.getInt(REST)>0)return;
        int n=duration.get()+(Skill.FURY.owned(Progress.mask(p))?40:0);
        Neural.use(p,BodySlot.BERSERK,18);
        tag.putInt(ACTIVE,n);
        tag.putInt(MAX,n);
        tag.putInt(BONUS,0);
        Arms.sound(p,"berserk");
        Sv.user(p).arms.update(p);
    }
    private static void recover(ServerPlayer p){
        var tag=Sv.data(p);
        tag.remove(ACTIVE);
        int n=rest.get()*(Skill.REBOUND.owned(Progress.mask(p))?4:5)/5;
        tag.putInt(REST,n);
        tag.putInt(MAX,n);
    }
    static boolean tick(ServerPlayer p){
        var tag=Sv.data(p);
        int left=tag.getInt(ACTIVE),cd=tag.getInt(REST);
        if(left>0){
            if(left==1 || !equipped(p)){
                recover(p);
                Arms.sound(p,"rage_end");
                return true;
            }
            tag.putInt(ACTIVE,left-1);
        }else if(cd>0){
            tag.putInt(REST,cd-1);
            if(cd==1 && equipped(p))Arms.readyTone(p);
        }
        return (left>0 || cd>0) && (left+cd-1)%10==0;
    }
    static boolean meleeHit(DamageSource s){
        return s.is(DamageTypes.PLAYER_ATTACK);
    }
    @SubscribeEvent public static void hurt(LivingIncomingDamageEvent e){
        var s=e.getSource();
        if(s.is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        if(s.getEntity() instanceof ServerPlayer p && active(p)){
            if(s.is(DamageTypeTags.IS_PROJECTILE))e.setAmount(e.getAmount()*projectile.get().floatValue());
            else if(meleeHit(s)){
                boolean cyber=Sv.user(p).arms.kind!=0 && p.getMainHandItem().isEmpty();
                e.setAmount((float)(e.getAmount()*melee.get()*(cyber?arms.get():1)));
            }
        }
        if(e.getEntity() instanceof ServerPlayer p && active(p) && !s.is(DamageTypeTags.BYPASSES_RESISTANCE))
            e.setAmount((float)(e.getAmount()*(1-Math.min(.65,absorb.get()+(Skill.BULWARK.owned(Progress.mask(p))?.1:0)))));
    }
    @SubscribeEvent public static void push(LivingKnockBackEvent e){
        if(e.getEntity() instanceof ServerPlayer p && active(p))e.setStrength(e.getStrength()*knockback.get().floatValue());
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST) public static void death(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer victim && Sv.data(victim).getInt(ACTIVE)>0)recover(victim);
        if(!(e.getEntity() instanceof Enemy) || !(e.getSource().getEntity() instanceof ServerPlayer p)
            || !active(p) || !meleeHit(e.getSource()))return;
        var mask=Progress.mask(p);
        if(Skill.BLOODLUST.owned(mask))p.heal(2);
        var tag=Sv.data(p);
        if(Skill.FRENZY.owned(mask) && tag.getInt(BONUS)<80){
            tag.putInt(BONUS,tag.getInt(BONUS)+20);
            tag.putInt(ACTIVE,tag.getInt(ACTIVE)+20);
            Sv.user(p).arms.update(p);
        }
    }
    @SubscribeEvent public static void chop(PlayerEvent.BreakSpeed e){
        var p=e.getEntity();
        if(!p.getMainHandItem().isEmpty() || e.getState().requiresCorrectToolForDrops() ||
           !e.getState().is(net.minecraft.tags.BlockTags.LOGS))return;
        boolean feller;
        if(p instanceof ServerPlayer sp){
            if(Sv.user(sp).arms.kind!=3 || BodySlot.ARMS.kind(sp)!=3 || Sv.jammed(sp) || Sv.blocked(sp))return;
            feller=Skill.FELLER.owned(Progress.mask(p));
        }else{
            if(!ArmsClient.deployed(3)||Client.profile==null)return;
            feller=Skill.FELLER.owned(Client.profile.mask());
        }
        e.setNewSpeed(e.getNewSpeed()*wood.get().floatValue()*(feller?1.5f:1));
    }
}
