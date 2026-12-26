package dev.sv;

import java.util.ArrayList;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Runtime state belongs to one player in one dimension. The client never chooses hit entities. */
final class Arms {
    static final int ROUTE=16;
    static final int TOGGLE=0,HIT=1,DASH=2,CHARGE=3,CANCEL=4;
    private int held=-1;
    private int chain,expires;
    private UUID victim;
    private boolean plunged;
    private int windup(ServerPlayer p){return kind==3?required(p):CombatConfig.windup.get();}
    private void resetChain(){victim=null;chain=expires=0;}
    private boolean chained(LivingEntity target){
        return chain==2 && expires>0 && target.getUUID().equals(victim);
    }
    private boolean initial=true;
    private static final String DASH_KEY="arm_dash_recovery";
    private void saveCooldown(ServerPlayer p){
        if(dashCooldown<=0)Sv.data(p).remove(DASH_KEY);
        else Sv.data(p).putInt(DASH_KEY,dashCooldown);
    }
    int kind;
    private int swing, ready, recovery, dashCooldown, sync, counter;
    record Input(int op) implements CustomPacketPayload {
        static final Type<Input> ID=new Type<>(Sv.id("arm_input"));
        public Type<Input> type(){return ID;}
    }
    record State(UUID id,int kind,int swing,int dash,int held,int required,int rage,int rest,int maximum) implements CustomPacketPayload {
        static final Type<State> ID=new Type<>(Sv.id("arm_state"));
        State(FriendlyByteBuf b){this(b.readUUID(),b.readByte(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt());}
        void write(FriendlyByteBuf b){b.writeUUID(id);b.writeByte(kind);b.writeVarInt(swing);b.writeVarInt(dash);b.writeVarInt(held);b.writeVarInt(required);b.writeVarInt(rage);b.writeVarInt(rest);b.writeVarInt(maximum);}
        public Type<State> type(){return ID;}
    }
    static void register(PayloadRegistrar r){
        r.playToServer(Input.ID,StreamCodec.of((buf,a)->buf.writeByte(a.op),buf->new Input(buf.readByte())),
            (a,ctx)->{ServerPlayer p=(ServerPlayer)ctx.player();Sv.user(p).arms.handle(p,a.op);});
        r.playToClient(State.ID,StreamCodec.ofMember(State::write,State::new),(a,ctx)->ArmsClient.receive(a));
    }

    void update(ServerPlayer p){
        var tag=Sv.data(p);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new State(p.getUUID(),kind,swing,dashCooldown,held,windup(p),tag.getInt(Berserk.ACTIVE),tag.getInt(Berserk.REST),tag.getInt(Berserk.MAX)));
        sync=20;
    }
    static void readyTone(ServerPlayer p){
        if(p.isAlive() && !p.isSpectator())
            p.playNotifySound(Sv.sounds.get("rearmed").get(),SoundSource.PLAYERS,.56f,1);
    }
    static void sound(ServerPlayer p,String id){
        p.serverLevel().playSound(null,p.getX(),p.getY(),p.getZ(),Sv.sounds.get(id).get(),SoundSource.PLAYERS,.75f,.95f+p.getRandom().nextFloat()*.1f);
    }
    private void deploy(ServerPlayer p,int value){
        if(value!=0)Neural.use(p,BodySlot.ARMS,5);
        int hardware=value==0?kind:value;
        kind=value;held=-1;resetChain();
        counter=0;
        ready=7;
        sound(p,switch(hardware){
            case 2 -> kind==0?"wire_off":"wire_on";
            case 3 -> kind==0?"grip_off":"grip_on";
            default -> kind==0?"retract":"extend";
        });
        update(p);
    }
    private boolean valid(ServerPlayer p){
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && p.getMainHandItem().isEmpty()
            && !Sv.jammed(p) && !Neural.offline(p,BodySlot.ARMS) && !p.isSleeping();
    }
    void tick(ServerPlayer p){
        if(initial)dashCooldown=Math.clamp(Sv.data(p).getInt(DASH_KEY),0,2400);
        boolean refresh=Berserk.tick(p);
        if(initial || refresh){initial=false;update(p);}
        if(kind!=0 && (!valid(p) || BodySlot.ARMS.kind(p)!=kind)){
            deploy(p,0);
            return;
        }
        if(kind!=0 && --sync<=0)update(p);
        if(Sv.blocked(p))return;
        if(p.onGround())plunged=false;
        if(expires>0 && --expires==0)resetChain();
        if(held>=0){
            if(p.isUsingItem() || ++held>windup(p)+60)held=-1;
            if(held<0 || held%4==0 || held==windup(p))update(p);
        }
        if(counter>0)counter--;
        if(ready>0)ready--;
        if(recovery>0)recovery--;
        if(dashCooldown>0){
            dashCooldown--;saveCooldown(p);
            if(dashCooldown==0 && kind!=0)readyTone(p);
        }
    }

    void handle(ServerPlayer p,int op){
        if(op==CANCEL && held>=0){held=-1;recovery=2;update(p);return;}
        if(!valid(p) || Sv.blocked(p) || ready>0 || p.isUsingItem())return;
        int equipped=BodySlot.ARMS.kind(p);
        if(equipped==0)return;
        if(op>=ROUTE){
            int code=op-ROUTE;
            if(equipped!=2 || !BodySlot.DECK.occupied(p) || !Skill.RELAY.owned(Progress.mask(p))
                || Neural.offline(p,BodySlot.DECK) || Sv.user(p).deck.busy() || !Rig.routable(p,code))return;
            if(Sv.data(p).contains(Rig.ROUTE) && Sv.data(p).getInt(Rig.ROUTE)==code)return;
            Sv.data(p).putInt(Rig.ROUTE,code);
            Sv.user(p).menu.sync(p,false,false);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("deck.name"+code),true);
            return;
        }
        if(op==TOGGLE){deploy(p,kind==0?equipped:0);return;}
        if(kind==3 && equipped==kind){
            if(recovery>0)return;
            if(op==CHARGE && held<0){held=0;update(p);}
            else if(op==HIT && held>=0)strike(p,false);
            else if(op==DASH && dashCooldown<=0 && p.onGround() && !p.getAbilities().flying && !p.isPassenger()
                && !p.level().noCollision(p,p.getBoundingBox().move(0,-.055,0)))strike(p,true);
            return;
        }
        if(kind!=equipped)return;
        if(op==CHARGE && held<0 && recovery==0 && p.isShiftKeyDown()){
            held=0;update(p);return;
        }
        if(op!=HIT && op!=DASH)return;
        if(held>=0 && op==DASH)return;
        boolean dash=op==DASH, wire=kind==2;
        if(dash){
            if(wire || dashCooldown>0 || !p.onGround() || p.getAbilities().flying || p.isPassenger()
                || p.isInWaterOrBubble() || p.isFallFlying() || p.isInLava()
                || p.level().noCollision(p,p.getBoundingBox().move(0,-.055,0)))return;
            dashCooldown=4; // bound repeated targeting attempts, even on a miss
        }else if(recovery>0)return;
        var skills=Progress.mask(p);
        var stats=Tuning.arm(skills,wire);
        double range=dash?stats.dashRange():stats.range();
        var origin=p.getEyePosition();
        var look=p.getViewVector(1);
        var end=origin.add(look.scale(range));
        var targets=new ArrayList<LivingEntity>();
        for(var e:p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(range))){
            if(e==p || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand || e.isInvisibleTo(p)
                || e.isAlliedTo(p) || p.isAlliedTo(e) || !e.isAttackable() || !p.canAttack(e)
                || e instanceof TamableAnimal pet && pet.isTame()
                || e instanceof Player other && (!p.getServer().isPvpAllowed() || !p.canHarmPlayer(other) || other.isCreative()))continue;
            var bounds=e.getBoundingBox();
            if(bounds.distanceToSqr(origin)>range*range)continue;
            var beam=bounds.inflate(.13);
            boolean direct=beam.contains(origin)||beam.clip(origin,end).isPresent();
            if(!direct && (!wire || !(e instanceof Enemy || e instanceof Player)
                || bounds.getCenter().subtract(origin).normalize().dot(look)<.74))continue;
            if(p.hasLineOfSight(e))targets.add(e);
        }
        targets.sort(Comparator.comparingDouble(e->e.getBoundingBox().distanceToSqr(origin)));
        if(dash){
            if(targets.isEmpty())return;
            var d=targets.getFirst().position().subtract(p.position()).multiply(1,0,1);
            if(d.length()<1.8)return;
            // Keep gravity, collision and step height under normal movement control.
            p.setDeltaMovement(d.normalize().scale(Math.min(1.95,(d.length()-1.15)*.47)));
            p.hurtMarked=true;
            Neural.use(p,BodySlot.ARMS,5);
            dashCooldown=stats.dashDelay();saveCooldown(p);
            if(Skill.RIPOSTE.owned(skills))counter=30;
            sound(p,"dash");
            p.serverLevel().sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.1,p.getZ(),9,.14,.08,.14,.04);
            update(p);
            return;
        }
        boolean charged=held>=windup(p);
        held=-1;
        boolean drop=!wire && !charged && !plunged && !p.onGround() && p.fallDistance>=1.5f
            && p.getDeltaMovement().y<0 && !p.isPassenger() && !p.getAbilities().flying && !p.isFallFlying()
            && !p.isInWaterOrBubble() && !p.onClimbable() && !p.isInLava();
        if(drop)plunged=true;
        if(charged || drop){
            resetChain();
            Neural.use(p,BodySlot.ARMS,charged?5:3);
        }
        recovery=stats.recovery()+(charged?6:drop?4:0);
        swing++;
        p.resetAttackStrengthTicker();
        p.swing(InteractionHand.MAIN_HAND,true);
        sound(p,wire?"wire":"slash");
        update(p);
        int limit=stats.targets();
        float power=stats.damage();
        int applied=0,hostiles=0;
        for(var target:targets){
            if(!CommonHooks.onPlayerAttackTarget(p,target))continue;
            boolean finish=!wire && chained(target);
            double multiplier=wire?1:charged?CombatConfig.heavy.get():drop?CombatConfig.plunge.get():
                finish?CombatConfig.finisher.get():1;
            if(target.hurt(p.damageSources().playerAttack(p),(float)(power*multiplier))){
                if(!wire && !charged && !drop && !finish){
                    chain=target.getUUID().equals(victim)?chain+1:1;
                    victim=target.getUUID();expires=CombatConfig.comboWindow.get();
                }
                if(finish)resetChain();
                if(!wire && (finish || charged || drop)){
                    p.serverLevel().sendParticles(drop?ParticleTypes.CLOUD:ParticleTypes.SWEEP_ATTACK,
                        target.getX(),target.getY(drop?.1:.6),target.getZ(),drop?12:2,.32,.18,.32,.04);

                }
                if(wire && charged && applied==0 && GorillaStun.apply(target,CombatConfig.bind.get()))
                    p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,target.getX(),target.getY(.4),target.getZ(),16,.3,.45,.3,.02);
                if(!wire)p.serverLevel().playSound(null,target.getX(),target.getY(.55),target.getZ(),
                    Sv.sounds.get("cut").get(),SoundSource.PLAYERS,charged?.72f:.43f,charged?.73f:finish?1.32f:drop?.87f:1f);
                if(!wire && counter>0){
                    counter=0;
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,60,0));
                }
                if(target instanceof Enemy){
                    hostiles++;
                    if(wire && Skill.SNARE.owned(skills))
                        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,35,1));
                    if(!wire && !target.isAlive() && Skill.SUTURE.owned(skills)){
                        p.heal(2);
                        dashCooldown=0;saveCooldown(p);
                        update(p);
                        p.serverLevel().sendParticles(ParticleTypes.HEART,p.getX(),p.getY(1),p.getZ(),2,.15,.1,.15,0);
                    }
                }
                p.serverLevel().sendParticles(wire?ParticleTypes.ELECTRIC_SPARK:ParticleTypes.CRIT,
                    target.getX(),target.getY(.55),target.getZ(),8,.23,.23,.23,.12);
                if(applied++==0 && wire && Skill.RELAY.owned(skills) && target.isAlive() && BodySlot.DECK.occupied(p))
                    Deck.transmit(p,target);
                if(applied>=limit)break;
            }
            if(!wire)break;
        }
        if(!wire && applied==0)resetChain();
        if(wire && hostiles>=2 && Skill.SIPHON.owned(skills))Sv.user(p).deck.refund(p,1);
    }

    static int required(ServerPlayer p){
        return CombatConfig.charge.get()*(Skill.CAPACITOR.owned(Progress.mask(p))?3:4)/4;
    }
    private void strike(ServerPlayer p, boolean slam){
        var mask=Progress.mask(p);
        float fraction=Math.clamp(held/(float)required(p),0,1);
        boolean full=fraction>=1;
        double radius=slam?CombatConfig.radius.get()+(Skill.FAULT.owned(mask)?1:0):Math.min(3.2,p.entityInteractionRange());
        double damage=slam?CombatConfig.slam.get():CombatConfig.base.get()+CombatConfig.extra.get()*fraction*fraction+
            CombatConfig.bonusScale.get()*((Skill.PISTON.owned(mask)?2:0)+(full && Berserk.active(p) && Skill.ONSLAUGHT.owned(mask)?4:0));
        if(slam || full)Neural.use(p,BodySlot.ARMS,slam?7:CombatConfig.fullStress.get());
        if(slam){dashCooldown=CombatConfig.slamDelay.get();saveCooldown(p);}
        held=-1; recovery=slam?14:10;
        swing++;
        p.resetAttackStrengthTicker();
        p.swing(InteractionHand.MAIN_HAND,true);
        sound(p,slam?"quake":"knuckle");
        update(p);
        var world=p.serverLevel();
        if(slam){
            for(int i=0;i<24;i++){
                double a=i*Math.PI/12;
                world.sendParticles(ParticleTypes.CLOUD,p.getX()+radius*Math.sin(a),p.getY()+.1,p.getZ()+radius*Math.cos(a),1,.05,.04,.05,.021);
            }
        }
        var origin=slam?p.position():p.getEyePosition();
        var end=origin.add(p.getViewVector(1).scale(radius));
        var targets=world.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius));
        targets.sort(Comparator.comparingDouble(e->e.getBoundingBox().distanceToSqr(origin)));
        int hits=0;
        boolean landed=false;
        for(var e:targets){
            if(e==p || !e.isAlive() || e.isSpectator() || e instanceof ArmorStand || e.isInvisibleTo(p)
                || e.isAlliedTo(p) || p.isAlliedTo(e) || !e.isAttackable() || !p.canAttack(e)
                || e instanceof TamableAnimal pet && pet.isTame()
                || e instanceof Player other && (!p.getServer().isPvpAllowed() || !p.canHarmPlayer(other) || other.isCreative()))continue;
            var bounds=e.getBoundingBox();
            if(bounds.distanceToSqr(origin)>radius*radius || !p.hasLineOfSight(e))continue;
            if(slam){
                if(!(e instanceof Enemy || e instanceof Player) || Math.abs(e.getY()-p.getY())>1.3)continue;
            }else if(!bounds.contains(origin) && bounds.inflate(.08).clip(origin,end).isEmpty())continue;
            if(!CommonHooks.onPlayerAttackTarget(p,e))continue;
            if(e.hurt(p.damageSources().playerAttack(p),(float)damage)){
                landed=true;
                e.knockback(slam?.8:full?1.35:.35,p.getX()-e.getX(),p.getZ()-e.getZ());
                if(e instanceof Player)e.hurtMarked=true;
                if(e instanceof Enemy && e.isAlive() && (slam?Skill.AFTERSHOCK.owned(mask):full)){
                    GorillaStun.apply(e,CombatConfig.stun.get()+(Skill.CONCUSSION.owned(mask)?10:0));
                }
                world.sendParticles(ParticleTypes.CRIT,e.getX(),e.getY(.55),e.getZ(),12,.21,.2,.21,.16);
            }
            if(!slam || ++hits>=8)break;
        }
        if(full && !slam && !landed){
            recovery=CombatConfig.miss.get();
            Sv.effect(p,MobEffects.WEAKNESS,1,recovery);
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("sv.arms.miss"),true);
        }
    }
}
