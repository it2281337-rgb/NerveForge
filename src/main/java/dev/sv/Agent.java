package dev.sv;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.ParticleTypes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;

final class Agent extends Monster {
    static final String[] IDS={"cyberpsycho","corporate_soldier","combat_drone","hostile_netrunner"};
    static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(Registries.ENTITY_TYPE,"sandevistan");
    static final List<DeferredHolder<EntityType<?>,EntityType<Agent>>> TYPES=new ArrayList<>();
    static final List<DeferredItem<DeferredSpawnEggItem>> eggs=new ArrayList<>();
    static void register(IEventBus bus){
        int[] colors={0xff842e,0xf21e4d,0x52eaff,0x5676ff};
        for(int i=0;i<4;i++){
            int k=i;String id=IDS[k];
            DeferredHolder<EntityType<?>,EntityType<Agent>> type=ENTITIES.register(id,()->EntityType.Builder.<Agent>of(Agent::new,MobCategory.MONSTER)
                .sized(k==2?1.25f:.67f,k==2?.68f:1.98f).clientTrackingRange(9).build("sandevistan:"+id));
            TYPES.add(type);
            eggs.add(Sv.ITEMS.registerItem(id+"_spawn_egg",p->new DeferredSpawnEggItem(type,0x202431,colors[k],p)));
        }
        ENTITIES.register(bus);bus.addListener(Agent::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent e){
        for(int i=0;i<4;i++)e.put(TYPES.get(i).get(),Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH,new int[]{42,28,16,22}[i])
            .add(Attributes.ATTACK_DAMAGE,new int[]{6,4,3,3}[i])
            .add(Attributes.ARMOR,i==1?7:i==0?4:2)
            .add(Attributes.MOVEMENT_SPEED,i==0?.30:.245)
            .add(Attributes.FLYING_SPEED,.36).add(Attributes.FOLLOW_RANGE,22).build());
    }
    int kind(){
        for(int i=0;i<TYPES.size();i++)if(getType()==TYPES.get(i).get())return i;
        throw new IllegalStateException("unknown agent");
    }
    private int spec,delay=45,charge;
    private float healthAtStart;
    private UUID marked;
    private BlockPos base;
    Agent(EntityType<? extends Monster> type,Level level){
        super(type,level);
        spec=random.nextInt(kind()==0?3:2);
        if(kind()==2){moveControl=new FlyingMoveControl(this,14,true);setNoGravity(true);}
        xpReward=kind()==0?12:6;
    }
    @Override protected PathNavigation createNavigation(Level level){
        return kind()==2?new FlyingPathNavigation(this,level):super.createNavigation(level);
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        if(kind()!=2){
            goalSelector.addGoal(2,new MeleeAttackGoal(this,1.08,false){
                @Override public boolean canUse(){return charge==0 && super.canUse();}
                @Override public boolean canContinueToUse(){return charge==0 && super.canContinueToUse();}
            });
            goalSelector.addGoal(4,new MoveTowardsRestrictionGoal(this,1));
            goalSelector.addGoal(6,new WaterAvoidingRandomStrollGoal(this,.85));
        }
        goalSelector.addGoal(7,new LookAtPlayerGoal(this,Player.class,10));
        targetSelector.addGoal(1,new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }
    void home(BlockPos pos){base=pos;restrictTo(pos,16);}
    @Override public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);t.putInt("role",spec);t.putInt("delay",delay);
        if(base!=null)t.putLong("facility",base.asLong());
    }
    @Override public void readAdditionalSaveData(CompoundTag t){
        super.readAdditionalSaveData(t);spec=Math.clamp(t.getInt("role"),0,kind()==0?2:1);
        delay=Math.max(20,t.getInt("delay"));
        if(t.contains("facility"))home(BlockPos.of(t.getLong("facility")));
    }
    private void signal(){
        if(base!=null && level().hasChunkAt(base) && level().getBlockEntity(base) instanceof Security s)s.raise(1);
    }
    @Override public boolean hurt(DamageSource source,float amount){
        boolean hit=super.hurt(source,amount);
        if(hit && !level().isClientSide && source.getEntity() instanceof ServerPlayer){
            signal();if(charge>0 && healthAtStart-getHealth()>=3)cancel();
        }
        return hit;
    }
    @Override public void die(DamageSource source){
        boolean first=!dead;
        release();
        super.die(source);
        if(first && source.getEntity() instanceof ServerPlayer killer){
            int task=kind()==0?4:3;
            Contracts.objective(killer,task);
            for(var p:killer.serverLevel().getEntitiesOfClass(ServerPlayer.class,getBoundingBox().inflate(12),
                p->p!=killer && p.hasLineOfSight(this)))Contracts.objective(p,task);
        }
    }
    @Override public boolean isAlliedTo(Entity e){return e instanceof Agent || super.isAlliedTo(e);}
    @Override public boolean causeFallDamage(float d,float mult,DamageSource source){
        return kind()!=2 && super.causeFallDamage(d,mult,source);
    }
    // A slowed attacker may need far more world ticks than its local wind-up.
    // Keep ownership for the action itself, without retaining entity references.
    boolean prepare(ServerPlayer p){
        var state=Sv.user(p);
        if(state.attacker!=null && p.serverLevel().getEntity(state.attacker) instanceof Agent other
            && other.isAlive() && other.charge>0 && p.getUUID().equals(other.marked))return false;
        int k=kind();
        state.attacker=getUUID();
        charge=k==3?Settings.uploadDelay.get():k==0?18:26;
        healthAtStart=getHealth();
        marked=p.getUUID();
        return true;
    }
    private void release(){
        if(marked!=null && level() instanceof net.minecraft.server.level.ServerLevel world
            && world.getPlayerByUUID(marked) instanceof ServerPlayer p){
            var state=Sv.user(p);
            if(getUUID().equals(state.attacker))state.attacker=null;
        }
        marked=null;
        charge=0;
    }
    @Override public void onRemovedFromLevel(){
        release();
        super.onRemovedFromLevel();
    }
    private void cancel(){delay=70;release();setAggressive(false);}
    private void patrol(LivingEntity victim){
        if(tickCount%10!=0 || charge>0)return;
        if(base==null)home(blockPosition());
        if(victim!=null && distanceToSqr(victim)<256){
            Vec3 v=position().subtract(victim.position()).normalize().scale(4);
            getMoveControl().setWantedPosition(victim.getX()+v.x,victim.getY()+2.1,victim.getZ()+v.z,1);
        }else if(!getMoveControl().hasWanted() || tickCount%70==0){
            getNavigation().moveTo(base.getX()+random.nextInt(9)-4,base.getY()+2,base.getZ()+random.nextInt(9)-4,1);
        }
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        int k=kind();
        if(k==2)patrol(getTarget());
        if(charge>0 && getTarget()==null){cancel();return;}
        if(delay>0){delay--;return;}
        if(charge==0 && tickCount%10!=0)return;
        if(!(getTarget() instanceof ServerPlayer p) || !p.isAlive() || p.isCreative() || p.isSpectator() ||
            p.isInvisible() || distanceToSqr(p)>(k==0?81:256) || !hasLineOfSight(p) || hasEffect(MobEffects.BLINDNESS)){
            if(charge>0)cancel();return;
        }
        var world=p.serverLevel();
        if(charge==0){
            if(!prepare(p))return;
            signal();getNavigation().stop();setAggressive(true);
            playSound(Sv.sounds.get(IDS[k]).get(),.8f,1);
            Corporations.say(p,"warn"+k);
            return;
        }
        if(!getUUID().equals(Sv.user(p).attacker) || !p.getUUID().equals(marked) || healthAtStart-getHealth()>=3){cancel();return;}
        getLookControl().setLookAt(p,40,40);
        if(charge%5==0)world.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getEyeY(),getZ(),5,.22,.11,.22,.02);
        if(--charge>0)return;
        release();
        delay=Settings.specialDelay.get()+random.nextInt(30);
        setAggressive(false);swing(InteractionHand.MAIN_HAND);
        if(k==0){
            if(spec==0){setDeltaMovement(p.position().subtract(position()).normalize().scale(1.1).add(0,.22,0));hasImpulse=true;}
            if(spec==1)addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,65,0));
            if(spec==2){addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,70,1));addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,70,1));}
        }else if(k==1 && spec==0){
            for(var other:world.getEntitiesOfClass(Agent.class,getBoundingBox().inflate(10),a->a.kind()==1)){
                other.setTarget(p);other.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,60,0));
            }
        }else if(k==3){
            if(!Physiology.blockAgent(p,this)){
                int ticks=Corporations.fitted(p,BodySlot.NERVES,5)?20:BodySlot.NERVES.occupied(p)?40:70;
                var d=Sv.data(p);d.putInt("net_silence",Math.max(d.getInt("net_silence"),ticks));
                Sv.effect(p,MobEffects.WEAKNESS,1,ticks);Neural.use(p,BodySlot.NERVES,ticks*.12);
                Corporations.say(p,"breach");
            }else Corporations.say(p,"ice");
        }else{
            var arrow=new net.minecraft.world.entity.projectile.Arrow(world,this,net.minecraft.world.item.Items.ARROW.getDefaultInstance(),null);
            Vec3 aim=p.getBoundingBox().getCenter().subtract(arrow.position());
            arrow.shoot(aim.x,aim.y+.04*aim.length(),aim.z,1.55f,4);
            arrow.setBaseDamage(k==2?1.5:2);world.addFreshEntity(arrow);
        }
    }
}
