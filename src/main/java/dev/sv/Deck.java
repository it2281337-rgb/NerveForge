package dev.sv;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid="sandevistan")
public final class Deck {
    enum Program {
        SWITCH(2,20,10,26), HOLD(3,18,14,100), BLIND(2,22,12,80), SURGE(4,16,19,64),
        SCRAMBLE(3,24,17,120), JAM(6,14,30,240), RESET(7,12,38,320),
        OVERHEAT(4,18,18,100), LURE(2,20,10,80), REBOOT(5,16,24,160),
        PSYCHOSIS(6,16,28,220), PING(2,22,12,80), HIJACK(7,15,32,260),
        SILENCE(5,16,22,200), DISABLE(3,18,16,100), REPEAT(4,16,18,100), TRACE(2,20,14,60);
        final String chip="sandevistan:chip_"+name().toLowerCase(Locale.ROOT);
        boolean block(){return this==SWITCH||this==LURE||this==PING||this==DISABLE||this==REPEAT||this==TRACE;}
        boolean hostile(){return this==JAM||this==RESET||this==SILENCE;}
        final int cost,range,load,cool;
        Program(int cost,int range,int load,int cool){
            this.cost=cost;this.range=range;this.load=load;this.cool=cool;
        }
        int delay(Set<String> mask){return Skill.COMPILE.owned(mask)?Math.round(load*.7f):load;}
    }
    static final Program[] ALL=Program.values();
    // Negative request code starts the currently selected program, never a client-provided target.
    record Request(int code) implements CustomPacketPayload {
        static final Type<Request> ID=new Type<>(Sv.id("deck_request"));
        public Type<Request> type(){return ID;}
    }
    record Status(int index,int charge,int waiting,int left,int total,int reason,int lockedId,List<Integer> queue,List<Integer> cooldowns,int resistance,int effect,int duration) implements CustomPacketPayload {
        int reserved(){
            int total=0;
            for(int i:queue)total+=ALL[i].cost;
            return total;
        }
        int availableTenths(){return Math.max(0,charge-10*reserved());}
        static final Type<Status> ID=new Type<>(Sv.id("deck_status"));
        public Type<Status> type(){return ID;}
        Status(FriendlyByteBuf b){this(b.readByte(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readByte(),b.readInt(),b.readList(buf->buf.readVarInt()),b.readList(buf->buf.readVarInt()),b.readVarInt(),b.readVarInt(),b.readVarInt());}
        void write(FriendlyByteBuf b){
            b.writeByte(index);b.writeVarInt(charge);b.writeVarInt(waiting);
            b.writeVarInt(left);b.writeVarInt(total);b.writeByte(reason);b.writeInt(lockedId);
            b.writeCollection(queue,(buf,n)->buf.writeVarInt(n));
            b.writeCollection(cooldowns,(buf,n)->buf.writeVarInt(n));
            b.writeVarInt(resistance);b.writeVarInt(effect);b.writeVarInt(duration);
        }
    }
    static void register(PayloadRegistrar r){
        r.playToServer(Request.ID,StreamCodec.of((buf,t)->buf.writeByte(t.code()),buf->new Request(buf.readByte())),(t,c)->{
            var p=(ServerPlayer)c.player();
            Deck deck=Sv.user(p).deck;
            int op=t.code();
            if(op==-1)deck.request(p);
            else if(op==-2)deck.cancel();
            else if(op>=32 && op<32+ALL.length)deck.enqueue(p,op-32);
            else deck.select(p,op);
        });
        r.playToClient(Status.ID,StreamCodec.ofMember(Status::write,Status::new),(data,c)->DeckClient.receive(data));
    }

    private static final String POWER="deck_power", PROGRAM="deck_program", TIMERS="deck_timers";
    private int selected,units=-1,left,total,lastStart=-1000;
    private final int[] timers=new int[ALL.length];
    private boolean wire,online,intercepted;
    private int fraction,activeEffect=-1,effectTicks,resistance;
    private final Deque<Integer> pending=new ArrayDeque<>();
    int uploading(){return busy()?selected:-1;}
    boolean busy(){return left>0;}
    int reserved(){
        int cost=busy()?ALL[selected].cost:0;
        for(int i:pending)cost+=ALL[i].cost;
        return cost;
    }
    private int previousProgram=-1;
    private void finishWire(){
        if(previousProgram>=0)selected=previousProgram;
        previousProgram=-1;
        wire=false;
    }
    void cancel(){
        finishWire();
        pending.clear();
        left=0;
        target=null;
        pos=null;
        reason=5;
        last=null;
    }
    void enqueue(ServerPlayer p,int index){
        if(!usable(p)){reason=9;return;}
        if(index<0||index>=ALL.length||!Rig.powered(p,index)){reason=10;return;}
        if(!busy()){
            select(p,index);
            request(p);
            return;
        }
        if(wire || pending.size()+1>=Settings.queueSize.get()){reason=8;return;}
        if(index==selected || pending.contains(index) || timers[index]>0){reason=2;return;}
        if((reserved()+ALL[index].cost)*Tuning.UNITS_PER_RAM>units){reason=3;return;}
        if(!valid(p,ALL[index])){reason=4;return;}
        pending.addLast(index);
        last=null;
    }
    private List<Integer> sequence(){
        if(!busy())return List.of();
        var result=new ArrayList<Integer>();
        result.add(selected);result.addAll(pending);
        return List.copyOf(result);
    }
    static int resistance(Entity entity){
        if(entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon ||
            entity instanceof net.minecraft.world.entity.boss.wither.WitherBoss ||
            entity instanceof net.minecraft.world.entity.monster.warden.Warden)return 100;
        if(entity instanceof net.minecraft.world.entity.animal.AbstractGolem)return 40;
        if(entity instanceof ServerPlayer player)return BodySlot.NERVES.kind(player)==1?50:20;
        return 0;
    }
    private void begin(ServerPlayer p){
        Program program=ALL[selected];
        resistance=resistance(target);
        int delay=Rig.of(p).ticks(program,Progress.mask(p))*(100+resistance)/100;
        total=left=wire?Math.max(program==Program.SURGE?12:1,(delay+1)/2):delay;
        Neural.use(p,BodySlot.DECK,Rig.of(p)==Rig.ARASAKA?4:7);
        reason=1;
    }
    private BlockPos pos;
    private Block block;
    private LivingEntity target;
    private final Scan.Focus focus=new Scan.Focus();
    LivingEntity locked(){return !wire && left>0?target:null;}
    private int range(ServerPlayer p,Program program){
        if(wire)return 10;
        return Rig.of(p).range(program,Sv.user(p).scanning && Scan.enabled(p),EyeStats.installed(p));
    }
    private boolean eligible(ServerPlayer p,Program program,Entity entity){
        if(!(entity instanceof LivingEntity e) || e==p || p.isAlliedTo(e) || e.isAlliedTo(p))return false;
        if(program.block() || (program==Program.PSYCHOSIS && !(e instanceof Mob)))return false;
        if(program==Program.HIJACK)return e instanceof net.minecraft.world.entity.animal.IronGolem golem && !golem.isPlayerCreated();
        if(resistance(e)==100 && program!=Program.SURGE && program!=Program.OVERHEAT)return false;
        if(program.hostile()){
            if(!(e instanceof ServerPlayer other) || other.isCreative() || other.isSpectator() ||
                !Settings.hostileHacks.get() || !p.getServer().isPvpAllowed() || !p.canHarmPlayer(other)
                || Sv.data(other).getInt("net_guard")>0 || Sv.jammed(other))return false;
            if(program==Program.SILENCE)return BodySlot.DECK.occupied(other);
            for(var slot:BodySlot.values())if(slot.occupied(other))return true;
            return false;
        }
        return e instanceof Enemy && p.canAttack(e);
    }
    private int host(ServerPlayer p,Program program){
        int limit=range(p,program);
        return Scan.host(p,focus,limit,e->p.distanceToSqr(e)<=limit*limit && eligible(p,program,e),target);
    }
    private Status last;
    private int reason,age;
    static int capacity(Set<String> mask){return Skill.RAM.owned(mask)?14:10;}
    private void init(ServerPlayer p){
        if(units>=0)return;
        var tag=Sv.data(p);
        units=tag.contains(POWER)?Math.clamp(tag.getInt(POWER),0,Rig.of(p).capacity(Progress.mask(p))*Tuning.UNITS_PER_RAM):Rig.of(p).capacity(Progress.mask(p))*Tuning.UNITS_PER_RAM;
        selected=Math.clamp(tag.getInt(PROGRAM),0,ALL.length-1);
        int[] old=tag.getIntArray(TIMERS);
        for(int i=0;i<Math.min(old.length,ALL.length);i++)timers[i]=Math.clamp(old[i],0,ALL[i].cool);
    }
    int ram(ServerPlayer p){init(p);return units*10/Tuning.UNITS_PER_RAM;}
    private static boolean equipped(ServerPlayer p){
        return p.isAlive() && !p.isRemoved() && !p.isSpectator() && !BodySlot.SPINE.occupied(p) && BodySlot.DECK.occupied(p);
    }
    private static boolean usable(ServerPlayer p){return equipped(p) && Sv.data(p).getInt("net_silence")==0 && !Sv.jammed(p) && !Neural.offline(p,BodySlot.DECK);}
    void refund(ServerPlayer p,int amount){
        if(!usable(p))return;
        init(p);
        units=Math.min(units+amount*Tuning.UNITS_PER_RAM,Rig.of(p).capacity(Progress.mask(p))*Tuning.UNITS_PER_RAM);
        Sv.data(p).putInt(POWER,units);
        last=null;
    }
    void select(ServerPlayer p,int index){
        if(index<0 || index>=ALL.length || left>0 || !usable(p) || !Rig.powered(p,index))return;
        init(p);
        selected=index;
        Sv.data(p).putInt(PROGRAM,index);
        last=null;
    }
    void request(ServerPlayer p){start(p,null);}
    static void transmit(ServerPlayer p,LivingEntity victim){
        if(victim!=null && usable(p) && Skill.RELAY.owned(Progress.mask(p)))Sv.user(p).deck.start(p,victim);
    }
    private void start(ServerPlayer p,LivingEntity via){
        if(!usable(p)||left>0){reason=9;return;}
        init(p);
        int now=p.getServer().getTickCount();
        if(now-lastStart<3)return;
        lastStart=now;
        int route=via==null?-1:Rig.route(p);
        int code=route>=0?route:selected;
        if(route<0 && !Rig.powered(p,code)){reason=10;return;}
        Program program=ALL[code];
        if(timers[code]>0){reason=2;return;}
        if(units<program.cost*Tuning.UNITS_PER_RAM){reason=3;return;}
        wire=via!=null;
        if(wire){previousProgram=selected;selected=code;}
        target=via;block=null;pos=null;
        if(!wire && program.block()){
            var scan=Scan.trace(p,range(p,program));
            if(scan.entity()==-1){
                pos=scan.pos();
                block=p.serverLevel().getBlockState(pos).getBlock();
            }
        }else if(!wire){
            if(Sv.user(p).scanning && Scan.enabled(p))focus.seed(Sv.user(p).focus);
            else focus.reset();
            int id=host(p,program);
            if(id>=0 && p.serverLevel().getEntity(id) instanceof LivingEntity e)target=e;
        }
        if(!valid(p,program)){
            target=null;
            if(!wire)reason=4;
            finishWire();
            return;
        }
        begin(p);
    }

    private boolean valid(ServerPlayer p,Program program){
        ServerLevel level=p.serverLevel();
        int range=range(p,program);
        if(wire && (BodySlot.ARMS.kind(p)!=2 || Neural.offline(p,BodySlot.ARMS)
            || !Skill.RELAY.owned(Progress.mask(p)) || !Rig.routable(p,selected)))return false;
        if(program.block()){
            if(wire || pos==null || !level.hasChunkAt(pos) || !pos.closerToCenterThan(p.getEyePosition(),range+.5)
                || !p.getAbilities().mayBuild || !p.mayInteract(level,pos) || !level.mayInteract(p,pos)
                || !level.getWorldBorder().isWithinBounds(pos))return false;
            BlockState s=level.getBlockState(pos);
            return s.is(block) && Network.valid(p,pos,program,left<=1);
        }
        if(target==null || target==p || target.level()!=level || !target.isAlive() || target.isRemoved() ||
            target.isInvisibleTo(p) || p.isAlliedTo(target) || p.distanceToSqr(target)>range*range || !p.hasLineOfSight(target))return false;
        return eligible(p,program,target);
    }

    void tick(ServerPlayer p){
        if(!equipped(p)){
            if(online){online=false;cancel();effectTicks=0;}
            return;
        }
        online=true;init(p);age++;
        if(effectTicks>0)effectTicks--;
        int max=Rig.of(p).capacity(Progress.mask(p))*Tuning.UNITS_PER_RAM;
        if(units>max){units=max;Sv.data(p).putInt(POWER,units);}
        if(!busy() && (last==null || age%10==0) && !Rig.powered(p,selected)){
            for(int i=0;i<Rig.of(p).slots;i++){
                int code=Rig.program(p,i);
                if(code>=0){selected=code;break;}
            }
        }
        Set<String> mask=Progress.mask(p);
        boolean dirty=false;
        for(int i=0;i<timers.length;i++)if(timers[i]>0){timers[i]--;dirty=true;}
        if(dirty)Sv.data(p).putIntArray(TIMERS,timers.clone());
        if(left>0){
            Program program=ALL[selected];
            boolean ok=usable(p)&&valid(p,program);
            if(ok && !wire && (left==1 || left%4==0)){
                if(target!=null)ok=host(p,program)==target.getId();
                else{
                    var hit=Scan.trace(p,range(p,program));
                    ok=hit.entity()==-1 && hit.pos().equals(pos);
                }
            }
            if(!ok)cancel();
            else if(--left==0){
                if(apply(p,program)){
                    units-=program.cost*Tuning.UNITS_PER_RAM;
                    if(Skill.SALVAGE.owned(mask) && program==Program.SWITCH)refund(p,1);
                    if(Skill.SHUNT.owned(mask) && target instanceof Enemy)
                        effect(p,MobEffects.DAMAGE_RESISTANCE,1,40);
                    if((Skill.ECHO.owned(mask) || Rig.of(p)==Rig.RAVEN) && target instanceof Enemy &&
                            (program==Program.BLIND || program==Program.HOLD || program==Program.SCRAMBLE))
                        propagate(p,program);
                    timers[selected]=program.cool;
                    Sv.data(p).putIntArray(TIMERS,timers.clone());
                    Sv.data(p).putInt(POWER,units);
                    reason=intercepted?11:6;
                    activeEffect=selected;
                    boolean permanent=program==Program.DISABLE && p.level().getBlockState(pos).is(Security.CORE.get());
                    effectTicks=intercepted || permanent?0:duration(program);
                    if(!pending.isEmpty()){
                        selected=pending.removeFirst();
                        if(valid(p,ALL[selected]) && Rig.powered(p,selected))begin(p);
                        else cancel();
                    }
                }else {pending.clear();reason=4;}
            }
            if(left==0){target=null;finishWire();}
        }else if(units<max && !Sv.jammed(p)){
            fraction+=Tuning.regen(mask)*Rig.of(p).regen*(Corporations.fitted(p,BodySlot.DECK,0)?1.2:1);
            units=Math.min(units+fraction/100,max);
            fraction%=100;
            Sv.data(p).putInt(POWER,units);
        }
        if(reason!=0 || last==null || age%4==0){
            var status=new Status(selected,units*10/Tuning.UNITS_PER_RAM,timers[selected],left,total,reason,target==null?-1:target.getId(),sequence(),Arrays.stream(timers).boxed().toList(),resistance,activeEffect,effectTicks);
            if(!status.equals(last)||age%80==0)PacketDistributor.sendToPlayer(p,status);
            last=status;
            reason=0;
        }
    }
    private void propagate(ServerPlayer p,Program pr){
        var neighbor=p.serverLevel().getEntitiesOfClass(Mob.class,target.getBoundingBox().inflate(4),
            m->m!=target && resistance(m)<100 && m instanceof Enemy && m.isAlive() && !m.isInvisibleTo(p) && !p.isAlliedTo(m)
                && p.canAttack(m) && m.distanceToSqr(target)<=16 && target.hasLineOfSight(m) && p.hasLineOfSight(m))
            .stream().min(Comparator.comparingDouble(m->target.distanceToSqr(m))).orElse(null);
        if(neighbor==null)return;
        switch(pr){
            case HOLD -> {effect(neighbor,MobEffects.MOVEMENT_SLOWDOWN,8,25);disrupt(neighbor,pr,25);}
            case BLIND -> {effect(neighbor,MobEffects.BLINDNESS,1,40);disrupt(neighbor,pr,40);}
            case SCRAMBLE -> {effect(neighbor,MobEffects.WEAKNESS,2,50);disrupt(neighbor,pr,34);}
            default -> {return;}
        }
        var a=target.getBoundingBox().getCenter();
        var delta=neighbor.getBoundingBox().getCenter().subtract(a);
        for(int i=1;i<=8;i++){
            var v=a.add(delta.scale(i/8.0));
            p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,v.x,v.y,v.z,1,.04,.04,.04,0);
        }
    }
    private static void effect(LivingEntity e,net.minecraft.core.Holder<MobEffect> effect,int level,int ticks){
        e.addEffect(new MobEffectInstance(effect,ticks,level-1));
    }
    private int duration(Program program){
        return switch(program){
            case HOLD -> 50;
            case BLIND,JAM,SILENCE,PSYCHOSIS -> 80;
            case RESET -> 40;
            case SCRAMBLE -> 68;
            case HIJACK -> 120;
            case REBOOT -> 36;
            case OVERHEAT -> target.getRemainingFireTicks();
            case DISABLE -> 60;
            default -> 0;
        };
    }
    private boolean apply(ServerPlayer p,Program program){
        var level=p.serverLevel();
        if(Rig.of(p)!=Rig.ARASAKA)Physiology.reveal(p);
        intercepted=target instanceof ServerPlayer victim && Physiology.intercept(victim,p);
        if(intercepted)return true;
        switch(program){
            case SWITCH,REPEAT,DISABLE,TRACE,PING,LURE -> {if(!Network.execute(p,pos,program))return false;}
            case SURGE -> {if(!target.hurt(p.damageSources().indirectMagic(p,p), (target instanceof Agent drone && drone.kind()==2?16:Rig.of(p)==Rig.TETRA?11:8)*(resistance==100?.5f:1)))return false;}
            case HOLD -> {effect(target,MobEffects.MOVEMENT_SLOWDOWN,8,50);disrupt(target,program,50);}
            case BLIND -> {effect(target,MobEffects.BLINDNESS,1,80);disrupt(target,program,80);}
            case SCRAMBLE -> {effect(target,MobEffects.WEAKNESS,2,100);disrupt(target,program,68);}
            case OVERHEAT -> target.igniteForSeconds(Rig.of(p)==Rig.TETRA?7:4);
            case REBOOT -> {disrupt(target,Program.HOLD,36);disrupt(target,Program.BLIND,36);}
            case PSYCHOSIS,HIJACK -> {if(!Network.redirect(p,(Mob)target,program==Program.HIJACK))return false;}
            case SILENCE -> Sv.data((ServerPlayer)target).putInt("net_silence",80);
            case JAM -> {Sv.jam((ServerPlayer)target,80,false);effect(target,MobEffects.WEAKNESS,1,80);}
            case RESET -> {Sv.jam((ServerPlayer)target,40,true);effect(target,MobEffects.MOVEMENT_SLOWDOWN,1,60);}
        }
        if(target instanceof ServerPlayer other)Sv.data(other).putInt("net_guard",duration(program)+Settings.hackGuard.get());
        var point=target!=null?target.getBoundingBox().getCenter():pos.getCenter();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,point.x,point.y,point.z,18,.28,.36,.28,.05);
        if(program!=Program.LURE)level.playSound(p,BlockPos.containing(point),Sv.sounds.get("hack_done").get(),SoundSource.PLAYERS,.38f,1);
        return true;
    }

    private static final Map<LivingEntity,long[]> affected=new WeakHashMap<>();
    private static void disrupt(LivingEntity e,Program pr,int ticks){
        affected.computeIfAbsent(e,key->new long[ALL.length])[pr.ordinal()]=e.level().getGameTime()+ticks;
    }
    @SubscribeEvent public static void onRetarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.getNewAboutToBeSetTarget()==null || affected.isEmpty() || event.getEntity().level().isClientSide)return;
        long[] until=affected.get(event.getEntity());
        if(until==null)return;
        long now=event.getEntity().level().getGameTime();
        if(now<until[Program.BLIND.ordinal()] || now<until[Program.SCRAMBLE.ordinal()])event.setCanceled(true);
    }
    @SubscribeEvent public static void onMob(EntityTickEvent.Pre event){
        if(!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || affected.isEmpty())return;
        long[] until=affected.get(mob);
        if(until==null)return;
        long now=mob.level().getGameTime();
        boolean hold=now<until[1],blind=now<until[2],confused=now<until[4];
        if(!hold&&!blind&&!confused){affected.remove(mob);return;}
        if(blind||confused)mob.setTarget(null);
        if(hold){
            mob.getNavigation().stop();
            mob.setDeltaMovement(0,Math.min(0,mob.getDeltaMovement().y),0);
        }else if(confused && now%8==0){
            var r=mob.getRandom();
            mob.getNavigation().moveTo(mob.getX()+r.nextInt(9)-4,mob.getY(),mob.getZ()+r.nextInt(9)-4,1.1);
        }
    }

    private record OverrideSignal(boolean on,long end){}
    private static final Map<ServerLevel,Map<BlockPos,OverrideSignal>> pulses=new WeakHashMap<>();
    public static Boolean signal(ServerLevel world,BlockPos pos){
        var map=pulses.get(world);
        var forced=map==null?null:map.get(pos);
        return forced!=null && forced.end>world.getGameTime()?forced.on:null;
    }
    static boolean pulse(ServerPlayer p,BlockPos pos,Block block){return pulse(p,pos,block,20);}
    static boolean pulse(ServerPlayer p,BlockPos pos,Block block,int duration){
        var world=p.serverLevel();
        BlockState state=world.getBlockState(pos);
        if(block instanceof LeverBlock lever)lever.pull(state,world,pos,p);
        else if(block instanceof ButtonBlock button){
            if(state.getValue(ButtonBlock.POWERED))return false;
            button.press(state,world,pos,p);
        }else if(block instanceof DoorBlock door)door.setOpen(p,world,state,pos,!door.isOpen(state));
        else if(block instanceof TrapDoorBlock || block instanceof FenceGateBlock)
            world.setBlock(pos,state.cycle(BlockStateProperties.OPEN),3);
        else if(block instanceof DispenserBlock)world.scheduleTick(pos,block,2);
        else if(block instanceof PistonBaseBlock){
            var map=pulses.computeIfAbsent(world,k->new HashMap<>());
            long now=world.getGameTime();
            map.values().removeIf(t->t.end<=now);
            if(map.containsKey(pos))return false;
            map.put(pos,new OverrideSignal(!state.getValue(PistonBaseBlock.EXTENDED),now+duration));
            world.scheduleTick(pos,block,duration);
            world.neighborChanged(pos,block,pos);
        }else return false;
        return true;
    }
}
