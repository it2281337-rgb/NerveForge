package dev.sv;

import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.*;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Only cooldowns survive clone, logout and dimension transfer. Active effects belong to a live User. */
final class Physiology {
    private static final ModConfigSpec.Builder cfg=new ModConfigSpec.Builder();
    private static final ModConfigSpec.IntValue
        bioHeal=cfg.defineInRange("monitorHealHP",4,1,100),
        threshold=cfg.defineInRange("monitorHealthPercent",30,1,80),
        heartHeal=cfg.defineInRange("secondHeartHP",8,1,100),
        plate=cfg.defineInRange("dermalArmor",4,1,20),
        bone=cfg.defineInRange("boneArmor",2,1,20),
        knock=cfg.defineInRange("boneKnockbackPercent",20,1,80),
        stealth=cfg.defineInRange("camoTicks",120,20,1200),
        detect=cfg.defineInRange("camoDetectionBlocks",3,1,16),
        length=cfg.defineInRange("pulseTicks",24,4,100),
        range=cfg.defineInRange("pulseRadius",6,2,24),
        rate=cfg.defineInRange("pulseTimePercent",30,5,90);
    private enum Timer {
        BIO("biomonitor",600), HEART("second_heart",3600), ICE("self_ice",600),
        CAMO("optical_camo",700), KER("kerenzikov",400);
        final String key;
        final ModConfigSpec.IntValue duration;
        Timer(String id,int ticks){
            key="cd_"+id;
            duration=cfg.defineInRange(id+"_cooldownTicks",ticks,40,720000);
        }
        int get(ServerPlayer p){return Math.max(0,Sv.data(p).getInt(key));}
        void start(ServerPlayer p,int percent,int extra){
            Neural.use(p,switch(this){case HEART,BIO->BodySlot.BLOOD;case CAMO->BodySlot.SKIN;default->BodySlot.NERVES;},this==HEART?20:6);
            Sv.data(p).putInt(key,duration.get()*percent/100+extra);
        }
    }
    private static final Timer[] timers=Timer.values();
    static void register(ModContainer container){
        container.registerConfig(ModConfig.Type.SERVER,cfg.build(),"sandevistan-physiology.toml");
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,false,Physiology::rescue);
        bus.addListener(Physiology::damage);
        bus.addListener(Physiology::target);
        bus.addListener((AttackEntityEvent e)->{if(e.getEntity() instanceof ServerPlayer p)reveal(p);});
    }
    record Signal(UUID owner,int veil,int pulse,int blood,int skin,int nerves) implements CustomPacketPayload {
        static final Type<Signal> ID=new Type<>(Sv.id("physiology"));
        public Type<Signal> type(){return ID;}
        Signal(FriendlyByteBuf b){this(b.readUUID(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt());}
        void write(FriendlyByteBuf b){
            b.writeUUID(owner); b.writeVarInt(veil); b.writeVarInt(pulse);
            b.writeVarInt(blood); b.writeVarInt(skin); b.writeVarInt(nerves);
        }
    }
    record Cloak() implements CustomPacketPayload {
        static final Type<Cloak> ID=new Type<>(Sv.id("cloak"));
        public Type<Cloak> type(){return ID;}
    }
    private void toggle(ServerPlayer p){
        if(!viable(p) || !p.isAlive() || BodySlot.SKIN.kind(p)!=2)return;
        if(veil>0){veil=still=0;return;}
        if(Timer.CAMO.get(p)>0 || Neural.offline(p,BodySlot.SKIN) || Sv.blocked(p) ||
            p.isSleeping() || p.isSprinting() || p.swinging || p.isUsingItem())return;
        cloak(p,Progress.mask(p));
    }
    private void cloak(ServerPlayer p,java.util.Set<String> skills){
        still=0;
        veil=stealth.get()+(Skill.MIRAGE.owned(skills)?40:0);
        Timer.CAMO.start(p,Skill.REFRACTION.owned(skills)?75:100,veil);
        feedback(p,Timer.CAMO);
    }
    static void network(PayloadRegistrar r){
        r.playToServer(Cloak.ID,StreamCodec.unit(new Cloak()),(v,c)->{
            var p=(ServerPlayer)c.player();
            Sv.user(p).phys.toggle(p);
        });
        r.playToClient(Signal.ID,StreamCodec.ofMember(Signal::write,Signal::new),(v,c)->PhysiologyClient.receive(v));
    }
    private int veil,still,sprint,window;
    int pulse;
    private double phase;
    private boolean dodged,counter;
    private boolean canReact(ServerPlayer p){
        var cycle=Sv.user(p).cycle;
        return viable(p) && p.isAlive() && BodySlot.NERVES.kind(p)==2 &&
            !Neural.offline(p,BodySlot.NERVES) && cycle.reflexBlock()==null &&
            !p.isPassenger() && !p.getAbilities().flying && !Sv.blocked(p);
    }
    private void react(ServerPlayer p){
        var skills=Progress.mask(p);
        pulse=length.get()+(Skill.FOOTWORK.owned(skills)?6:0);
        dodged=counter=false;
        window=0;
        phase=0;
        Timer.KER.start(p,Skill.FASTTRACK.owned(skills)?80:100,pulse);
        feedback(p,Timer.KER);
    }
    private boolean evade(ServerPlayer p,LivingIncomingDamageEvent event){
        var source=event.getSource();
        if(source.getEntity()==p || !canReact(p) || event.getAmount()<=0 ||
            source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))return false;
        boolean projectile=source.is(DamageTypeTags.IS_PROJECTILE);
        if(pulse==0){
            if(!projectile || !p.isSprinting() || !p.onGround() || sprint<4 || Timer.KER.get(p)>0)return false;
            react(p);
        }
        if(dodged || !(projectile || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.PLAYER_ATTACK)))return false;
        dodged=true;
        counter=true;
        event.setCanceled(true);
        Arms.sound(p,"dash");
        return true;
    }
    private Signal sent;
    private boolean wasSneaking,moved;
    private long nextHint;
    private double lastX=Double.NaN,lastZ;
    private static boolean viable(ServerPlayer p){
        return !Sv.jammed(p) && !p.isSpectator() && !p.isRemoved();
    }
    private static void feedback(ServerPlayer p,Timer ability){
        var level=p.serverLevel();
        var particles=switch(ability){
            case BIO,HEART->ParticleTypes.HEART;
            case CAMO->ParticleTypes.REVERSE_PORTAL;
            default->ParticleTypes.ELECTRIC_SPARK;
        };
        level.sendParticles(particles,p.getX(),p.getY()+1,p.getZ(),10,.35,.55,.35,.06);
        String cue=ability.name().toLowerCase(java.util.Locale.ROOT);
        if(ability==Timer.CAMO)p.playNotifySound(Sv.sounds.get(cue).get(),SoundSource.PLAYERS,.75f,1);
        else Arms.sound(p,cue);
    }

    // Vanilla consumes a held totem before calling ServerPlayer.die.
    private static void rescue(LivingDeathEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p) || !viable(p) || p.getHealth()>0 ||
            e.getSource().is(DamageTypes.FELL_OUT_OF_WORLD) || e.getSource().is(DamageTypes.GENERIC_KILL) ||
            e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) ||
            BodySlot.BLOOD.kind(p)!=2 || Timer.HEART.get(p)>0)return;
        var skills=Progress.mask(p);
        Timer.HEART.start(p,Skill.DEFIB.owned(skills)?80:100,0);
        e.setCanceled(true);
        p.setHealth(Math.min(p.getMaxHealth(),heartHeal.get()+(Skill.REBOOT.owned(skills)?4:0)));
        if(Skill.LIFELINE.owned(skills))Sv.effect(p,MobEffects.DAMAGE_RESISTANCE,1,80);
        feedback(p,Timer.HEART);
    }
    static boolean blockAgent(ServerPlayer p,Agent attacker){
        if(!viable(p) || BodySlot.NERVES.kind(p)!=1 || Timer.ICE.get(p)>0 || Neural.offline(p,BodySlot.NERVES))return false;
        Timer.ICE.start(p,Skill.FIREWALL.owned(Progress.mask(p))?80:100,0);
        if(Skill.BACKLASH.owned(Progress.mask(p)))attacker.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.WEAKNESS,80,0));
        feedback(p,Timer.ICE);
        return true;
    }
    static boolean intercept(ServerPlayer defender,ServerPlayer attacker){
        if(!viable(defender) || BodySlot.NERVES.kind(defender)!=1 || Timer.ICE.get(defender)>0)return false;
        var skills=Progress.mask(defender);
        Timer.ICE.start(defender,Skill.FIREWALL.owned(skills)?80:100,0);
        if(Skill.TRACEBACK.owned(skills))Sv.effect(attacker,MobEffects.GLOWING,1,80);
        if(Skill.BACKLASH.owned(skills))Sv.effect(attacker,MobEffects.WEAKNESS,1,80);
        feedback(defender,Timer.ICE);
        return true;
    }
    static void reveal(ServerPlayer p){
        var state=Sv.user(p).phys;
        state.veil=0;state.still=0;
    }
    private static void damage(LivingIncomingDamageEvent e){
        var source=e.getSource();
        if(source.getEntity() instanceof ServerPlayer attacker)reveal(attacker);
        if(e.getEntity() instanceof ServerPlayer defender && Sv.user(defender).phys.evade(defender,e))return;
        if(source.is(DamageTypes.PLAYER_ATTACK) && source.getEntity() instanceof ServerPlayer attacker){
            var reflex=Sv.user(attacker).phys;
            if(reflex.pulse>0 && reflex.counter && reflex.canReact(attacker)){
                reflex.counter=false;
                e.setAmount(e.getAmount()*1.5f);
            }
        }
        if(!(e.getEntity() instanceof ServerPlayer p) || !viable(p) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))return;
        if(source.is(DamageTypeTags.IS_PROJECTILE) && BodySlot.SKIN.kind(p)==1 && Skill.REFRACT.owned(Progress.mask(p)))
            e.setAmount(e.getAmount()*.85f);
        if(source.is(DamageTypeTags.IS_EXPLOSION) && p.isShiftKeyDown() && BodySlot.SKELETON.occupied(p) && Skill.ANCHOR.owned(Progress.mask(p)))
            e.setAmount(e.getAmount()*.75f);
    }
    private static void target(LivingChangeTargetEvent e){
        if(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p && e.getEntity() instanceof Mob mob &&
            Sv.user(p).phys.hidden(p,mob))e.setCanceled(true);
    }
    private boolean moving(ServerPlayer p){
        return moved || p.isSprinting();
    }
    private boolean hidden(ServerPlayer p,Mob mob){
        if(veil<=0 || !viable(p))return false;
        int radius=detect.get()+(moving(p)?(Skill.GHOST.owned(Progress.mask(p))?2:4):0);
        return mob.distanceToSqr(p)>radius*radius;
    }
    private static void attribute(AttributeInstance a,String name,double amount){
        if(a==null)return;
        var key=Sv.id(name);
        var old=a.getModifier(key);
        if(old!=null && old.amount()==amount)return;
        if(old!=null)a.removeModifier(key);
        if(amount>0)a.addTransientModifier(new AttributeModifier(key,amount,AttributeModifier.Operation.ADD_VALUE));
    }
    void tick(ServerPlayer p){
        // ServerPlayer positions arrive via movement packets. xo may already have caught up.
        double dx=p.getX()-lastX,dz=p.getZ()-lastZ;
        moved=dx*dx+dz*dz>.0004 || p.getDeltaMovement().horizontalDistanceSqr()>.0004;
        lastX=p.getX(); lastZ=p.getZ();
        var data=Sv.data(p);
        for(var timer:timers){
            int left=data.getInt(timer.key);
            if(left>0)data.putInt(timer.key,left-1);
            if(left==1 && viable(p) && switch(timer){
                case BIO -> BodySlot.BLOOD.kind(p)==1;
                case HEART -> BodySlot.BLOOD.kind(p)==2;
                case ICE -> BodySlot.NERVES.kind(p)==1;
                case KER -> BodySlot.NERVES.kind(p)==2;
                case CAMO -> BodySlot.SKIN.kind(p)==2;
            })Arms.readyTone(p);
        }
        boolean live=viable(p) && p.isAlive();
        int blood=live?BodySlot.BLOOD.kind(p):0,skin=live?BodySlot.SKIN.kind(p):0,nerves=live?BodySlot.NERVES.kind(p):0;
        boolean bones=live && BodySlot.SKELETON.occupied(p);
        var skills=blood+skin+nerves>0 || bones?Progress.mask(p):java.util.Set.<String>of();
        int armor=(skin==1?plate.get()+(Skill.PLATING.owned(skills)?2:0):0)+(bones?bone.get()+(Skill.BRACE.owned(skills)?1:0):0);
        attribute(p.getAttribute(Attributes.ARMOR),"body_armor",armor);
        attribute(p.getAttribute(Attributes.ARMOR_TOUGHNESS),"laminate",skin==1 && Skill.LAMINATE.owned(skills)?2:0);
        attribute(p.getAttribute(Attributes.KNOCKBACK_RESISTANCE),"skeleton",bones?.01*(knock.get()+(Skill.ALLOY.owned(skills)?10:0)):0);

        if(blood==1 && Timer.BIO.get(p)==0 && p.getHealth()*100<=p.getMaxHealth()*(threshold.get()+(Skill.TRIAGE.owned(skills)?10:0))){
            Timer.BIO.start(p,100,0);
            p.heal(bioHeal.get()+(Skill.INFUSION.owned(skills)?2:0));
            if(Skill.DIALYSIS.owned(skills)){p.removeEffect(MobEffects.POISON);p.removeEffect(MobEffects.WITHER);}
            feedback(p,Timer.BIO);
        }

        boolean sneak=p.isShiftKeyDown();
        if(skin!=2 || Neural.offline(p,BodySlot.SKIN)){veil=still=0;}
        else if(veil>0){
            if(p.isSprinting() || p.swinging || p.isUsingItem())veil=0;
            else if(--veil>0 && p.tickCount%5==0){
                for(var mob:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(48),m->m.getTarget()==p))
                    if(hidden(p,mob)){mob.setTarget(null);mob.getNavigation().stop();}
            }
        }else if(!sneak || !p.onGround() || moving(p) || p.swinging || p.isUsingItem() || Timer.CAMO.get(p)>0)still=0;
        else if(++still>=20)cloak(p,skills);

        var c=Sv.user(p).cycle;
        boolean offline=nerves==2 && Neural.offline(p,BodySlot.NERVES);
        if(nerves==2 && sneak && !wasSneaking && p.onGround() && p.level().getGameTime()>=nextHint){
            String reason=offline?"offline":c.reflexBlock();
            if(reason==null && Timer.KER.get(p)>0)reason="cooling";
            if(reason!=null){
                nextHint=p.level().getGameTime()+60;
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("ker.block."+reason),true);
            }
        }
        if(nerves!=2 || offline || c.reflexBlock()!=null || p.isPassenger() || p.getAbilities().flying){
            sprint=window=pulse=0;
        }else{
            if(window>0)window--;
            if(p.onGround() && p.isSprinting() && moved){
                if(++sprint>=4)window=4;
            }else sprint=0;
            if(window>0 && p.onGround() && sneak && !wasSneaking && Timer.KER.get(p)==0 && !Sv.blocked(p)){
                react(p);
            }
            if(pulse>0){
                double speed=rate.get()*.01;
                phase+=speed;
                boolean advance=phase>=1;
                if(advance)phase--;
                Sv.zones.computeIfAbsent(p.level(),l->new ArrayList<>()).add(new Net.Field(p.getId(),p.position(),
                    range.get()+(Skill.PERIMETER.owned(skills)?2:0),advance,true,speed));
                pulse--;
            }
        }
        wasSneaking=sneak;
        int b=blood==1?Timer.BIO.get(p):blood==2?Timer.HEART.get(p):0;
        int s=skin==2?Timer.CAMO.get(p):0;
        int n=nerves==1?Timer.ICE.get(p):nerves==2?Timer.KER.get(p):0;
        if(sent!=null && live && sent.veil()>0 && veil==0)
            p.playNotifySound(Sv.sounds.get("camo_off").get(),SoundSource.PLAYERS,.75f,1);
        if(sent==null || (sent.veil()>0)!=(veil>0) || (sent.pulse()>0)!=(pulse>0) ||
            (sent.blood()>0)!=(b>0) || (sent.skin()>0)!=(s>0) || (sent.nerves()>0)!=(n>0) ||
            p.tickCount%10==0 && (b+s+n>0 || veil>0 || pulse>0)){
            if(veil>0 || sent!=null && sent.veil()>0)
                PacketDistributor.sendToPlayersTrackingEntity(p,new Signal(p.getUUID(),veil,0,0,0,0));
            sent=new Signal(p.getUUID(),veil,pulse,b,s,n);
            PacketDistributor.sendToPlayer(p,sent);
        }
    }
}
