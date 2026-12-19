package dev.sv;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

final class Legs {
    private static final ResourceLocation MOTOR=Sv.id("locomotion");
    private static final String JUMP="leg_jump_recovery";
    private static final String DASH="leg_dash_recovery", SPENT="leg_air_spent";
    static final int SECOND=3, DASH_BASE=4;
    private boolean initial=true;
    private int charge=-1,impact,runTicks,shockTicks,boostDelay;
    private static final ResourceLocation STEP=Sv.id("step_assist"),BRACE=Sv.id("brace"),DRIVE=Sv.id("drive");
    private static void modifier(net.minecraft.world.entity.ai.attributes.AttributeInstance attr,
                                 ResourceLocation id,boolean enabled,double amount){
        if(attr==null)return;
        if(!enabled){
            if(attr.getModifier(id)!=null)attr.removeModifier(id);
        }else if(attr.getModifier(id)==null)
            attr.addTransientModifier(new AttributeModifier(id,amount,AttributeModifier.Operation.ADD_VALUE));
    }
    int motion(ServerPlayer p){
        int percent=charge<=0?0:Math.min(100,charge*100/LegStats.of(Progress.mask(p)).charge());
        return percent | (impact>0?128:0);
    }
    record Input(int event) implements CustomPacketPayload {
        static final Type<Input> ID=new Type<>(Sv.id("spring"));
        public Type<Input> type(){return ID;}
    }
    record Recovery(int left,int total) implements CustomPacketPayload {
        static final Type<Recovery> ID=new Type<>(Sv.id("leg_recovery"));
        public Type<Recovery> type(){return ID;}
    }
    private static void syncDash(ServerPlayer p,int ticks){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new Recovery(ticks,Settings.legDashTicks.get()));
    }
    static void register(PayloadRegistrar r){
        r.playToClient(Recovery.ID,StreamCodec.of((buf,v)->{buf.writeVarInt(v.left());buf.writeVarInt(v.total());},
            b->new Recovery(b.readVarInt(),b.readVarInt())),(v,c)->LegClient.recover(v));
        r.playToServer(Input.ID,StreamCodec.of((buf,i)->buf.writeByte(i.event),b->new Input(b.readByte())),
            (m,c)->{var p=(ServerPlayer)c.player();var legs=Sv.user(p).legs;
                if(m.event()==2)legs.charge=-1;
                else if(m.event()==0 || m.event()==1)legs.handle(p,m.event()==1);
                else legs.move(p,m.event());});
    }
    private static int active(ServerPlayer p){
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !Sv.jammed(p) && !Neural.offline(p,BodySlot.LEGS) ? BodySlot.LEGS.kind(p):0;
    }
    private static boolean grounded(ServerPlayer p){
        return p.onGround() && !p.getAbilities().flying && !p.isPassenger() && !p.isInWaterOrBubble() &&
            !p.isFallFlying() && !p.isSleeping() && !p.isInLava() && !p.onClimbable() &&
            !p.level().noCollision(p,p.getBoundingBox().move(0,-.055,0));
    }
    // Only the input sector crosses the network. The server owns speed, direction basis and recovery.
    boolean move(ServerPlayer p,int action){
        if(action<SECOND || action>=DASH_BASE+8 || p.getAbilities().flying || p.isPassenger() ||
            p.isInWaterOrBubble() || p.isFallFlying() || p.isSleeping() || p.isInLava() ||
            p.onClimbable() || Sv.blocked(p))return false;
        int kind=active(p);
        boolean jump=action==SECOND;
        if(kind!=(jump?1:2) || !(jump?Skill.DOUBLE_JUMP:Skill.AIR_DASH).owned(Progress.mask(p)))return false;
        var data=Sv.data(p);
        var movement=p.getKnownMovement();
        if(jump){
            if(p.onGround() || data.getBoolean(SPENT) ||
                !p.level().noCollision(p,p.getBoundingBox().move(0,-.055,0)))return false;
            data.putBoolean(SPENT,true);
            charge=-1;
            var horizontal=new net.minecraft.world.phys.Vec3(movement.x,0,movement.z);
            if(horizontal.lengthSqr()>1)horizontal=horizontal.normalize();
            p.setDeltaMovement(horizontal.x,Settings.secondJump.get(),horizontal.z);
            p.resetFallDistance();
        }else{
            if(data.getInt(DASH)>0)return false;
            var dir=net.minecraft.world.phys.Vec3.directionFromRotation(0,p.getYRot()+45*(action-DASH_BASE));
            boolean ground=grounded(p);
            double speed=Settings.legDashSpeed.get()*(ground?1:.52);
            p.setDeltaMovement(dir.x*speed,ground?0:Math.clamp(movement.y,-3.8,.85),dir.z*speed);
            int delay=Settings.legDashTicks.get();
            data.putInt(DASH,delay);
            syncDash(p,delay);
            for(int i=1;i<=5;i++)p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,
                p.getX()-dir.x*i*.26,p.getY()+.34,p.getZ()-dir.z*i*.26,2,.15,.23,.15,.025);
        }
        p.hurtMarked=true;
        p.causeFoodExhaustion(.25f);
        Neural.use(p,BodySlot.LEGS,3);
        fx(p,jump?"double_jump":"air_dash");
        return true;
    }
    void handle(ServerPlayer p,boolean held){
        if(active(p)!=1 || !grounded(p) || Sv.data(p).getInt(JUMP)>0 || Sv.blocked(p)){charge=-1;return;}
        if(held){if(charge<0)charge=0;return;}
        int elapsed=charge;
        charge=-1;
        if(elapsed<3)return;
        var stats=LegStats.of(Progress.mask(p));
        double power=Math.min(1,(double)elapsed/stats.charge());
        double velocity=.42+power*(stats.velocity()-.42);
        var v=p.getDeltaMovement();
        p.setDeltaMovement(v.x,velocity,v.z);
        p.hurtMarked=true;
        p.setOnGround(false);
        p.causeFoodExhaustion(.35f);
        Neural.use(p,BodySlot.LEGS,4);
        Sv.data(p).putInt(JUMP,stats.cooldown());
        if(power>=1 && Skill.SHOCKWAVE.owned(Progress.mask(p)))shockTicks=60;
        fx(p,"spring");
    }
    void tick(ServerPlayer p){
        int kind=active(p);
        java.util.Set<String> skills=Progress.mask(p);
        if(shockTicks>0){
            if(kind!=1 || p.isInWaterOrBubble() || p.getAbilities().flying || p.isPassenger())shockTicks=0;
            else if(p.onGround() && shockTicks<58){shock(p);shockTicks=0;}
            else shockTicks--;
        }
        boolean running=kind==2 && !p.getAbilities().flying && !p.isPassenger() && !p.isInWaterOrBubble()
            && p.isSprinting() && p.onGround();
        runTicks=running?Math.min(40,runTicks+1):0;
        var data=Sv.data(p);
        if(data.getBoolean(SPENT) && grounded(p))data.remove(SPENT);
        int dash=data.getInt(DASH);
        if(initial){initial=false;if(dash>0)syncDash(p,dash);}
        if(dash>0){
            if(dash==1){
                data.remove(DASH);
                syncDash(p,0);
                if(kind==2)Arms.readyTone(p);
            }else data.putInt(DASH,dash-1);
        }
        if(boostDelay>0)boostDelay--;
        if(runTicks==6 && boostDelay==0){
            p.playNotifySound(Sv.sounds.get("boost").get(),SoundSource.PLAYERS,.65f,1);
            boostDelay=50;
        }
        modifier(p.getAttribute(Attributes.STEP_HEIGHT),STEP,running && Skill.PARKOUR.owned(skills),.5);
        modifier(p.getAttribute(Attributes.KNOCKBACK_RESISTANCE),BRACE,runTicks>=20 && Skill.SLIPSTREAM.owned(skills),.6);
        modifier(p.getAttribute(Attributes.ATTACK_DAMAGE),DRIVE,runTicks>=40 && Skill.MOMENTUM.owned(skills),2);
        if(runTicks==40 && Skill.MOMENTUM.owned(skills) && p.tickCount%5==0)
            p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,p.getX(),p.getY()+.1,p.getZ(),2,.12,.02,.12,.02);
        int cooldown=Sv.data(p).getInt(JUMP);
        if(cooldown==1 && kind==1)Arms.readyTone(p);
        if(cooldown>0)Sv.data(p).putInt(JUMP,cooldown-1);
        if(impact>0)impact--;
        if(charge>=0){
            if(kind!=1 || !grounded(p) || ++charge>100)charge=-1;
            else if(charge%5==0)p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,p.getX(),p.getY()+.1,p.getZ(),2,.2,.04,.2,.02);
        }
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed==null)return;
        double goal=kind==2 && !p.getAbilities().flying && !p.isPassenger() ?
            LegStats.of(Progress.mask(p)).speed()/100.0:0;
        var old=speed.getModifier(MOTOR);
        double current=old==null?0:old.amount();
        if(current==goal)return;
        if(goal==0)speed.removeModifier(MOTOR);
        else speed.addOrUpdateTransientModifier(new AttributeModifier(MOTOR,Math.min(goal,current+.05),
            AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }
    private static void fx(ServerPlayer p,String name){
        var level=p.serverLevel();
        level.playSound(null,p.getX(),p.getY(),p.getZ(),Sv.sounds.get(name).get(),SoundSource.PLAYERS,.65f,1);
        level.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.05,p.getZ(),8,.24,.03,.24,.04);
    }
    static final float SHOCK_DAMAGE=4f;
    private static void shock(ServerPlayer p){
        var level=p.serverLevel();
        var hit=new java.util.HashSet<Integer>();
        level.playSound(null,p.getX(),p.getY(),p.getZ(),Sv.sounds.get("shockwave").get(),SoundSource.PLAYERS,.8f,1f);
        level.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.08,p.getZ(),15,.52,.06,.52,.04);
        for(var mob:level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(3),
            m->m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive() && p.canAttack(m) &&
                !p.isAlliedTo(m) && p.distanceToSqr(m)<=9 && p.hasLineOfSight(m))){
            if(!hit.add(mob.getId()))continue;
            mob.hurt(p.damageSources().playerAttack(p),SHOCK_DAMAGE);
            if(!mob.isAlive())continue;
            mob.knockback(.9,p.getX()-mob.getX(),p.getZ()-mob.getZ());
            mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,30,1));
        }
        for(int i=0;i<24;i++){
            double a=i*Math.PI/12;
            // Zero-count packets carry a directional velocity, producing one expanding ring.
            double dx=Math.sin(a),dz=Math.cos(a);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.getX()+1.8*dx,p.getY()+.14,p.getZ()+1.8*dz,0,dx,.15,dz,.19);
        }
    }
    static void fall(LivingFallEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        int kind=active(p);
        if(kind==1){
            if(e.getDistance()>LegStats.SAFE){
                Sv.user(p).legs.impact=2;
                if(Sv.user(p).legs.shockTicks==0)fx(p,"land");
                if(e.getDistance()>=6 && Skill.CUSHION.owned(Progress.mask(p)))
                    p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,50,0));
            }
            e.setDistance(Math.max(0,e.getDistance()-LegStats.SAFE));
            e.setDamageMultiplier(e.getDamageMultiplier()*(100-LegStats.of(Progress.mask(p)).reduction())/100f);
        }
    }
}