package dev.sv;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.*;
import static dev.sv.Settings.*;

@Mod("sandevistan")
public final class Sv {
    public static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath("sandevistan",key);}
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("sandevistan");
    public static final DeferredItem<Item> IMPLANT=ITEMS.registerItem("implant",Implant::new);
    public static final DeferredItem<Item> EYES=ITEMS.registerSimpleItem("eyes",new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    static final DeferredItem<Item> LENS=ITEMS.registerSimpleItem("lens");
    private static DeferredItem<Item> part(String id){
        return ITEMS.registerSimpleItem(id,new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    }
    static final DeferredItem<Item> DYNALAR=part("dynalar"), ZETATECH=part("zetatech"),
        QIANT=part("qiant"), FALCON=part("falcon"), APOGEE=part("apogee"),
        CAPACITY_SHARD=ITEMS.registerItem("capacity_shard",CapacityShard::new),
        GORILLA_ARMS=part("gorilla_arms"),
        BERSERK=part("berserk"),
        BIOMONITOR=part("biomonitor"),
        SECOND_HEART=part("second_heart"),
        SUBDERMAL_ARMOR=part("subdermal_armor"),
        OPTICAL_CAMO=part("optical_camo"),
        TITANIUM_BONES=part("titanium_bones"),
        SELF_ICE=part("self_ice"),
        KERENZIKOV=part("kerenzikov");
    static final List<DeferredItem<Item>> CHIPS=Arrays.stream(Deck.ALL).map(pr->part(pr.chip.substring(12))).toList();
    static final DeferredItem<Item> RAVEN=part("deck_raven"), TETRA=part("deck_tetratronic"),
        WATCH=part("deck_netwatch"), ARASAKA=part("deck_arasaka");
    static final DeferredItem<Item> DECK=part("deck"), BLADES=part("blades"), WIRE=part("wire"),
        SPRINGS=part("springs"), RUNNERS=part("runners"), DAMPERS=part("dampers"),
        SERVO=ITEMS.registerSimpleItem("servo");
    static final DeferredItem<Streetwear> SIGNAL_JACKET=ITEMS.register("signal_jacket",()->new Streetwear("signal_jacket",ArmorItem.Type.CHESTPLATE)),
        RIOT_JACKET=ITEMS.register("riot_jacket",()->new Streetwear("riot_jacket",ArmorItem.Type.CHESTPLATE)),
        SMOKE_SHADES=ITEMS.register("smoke_shades",()->new Streetwear("smoke_shades",ArmorItem.Type.HELMET));
    static final DeferredRegister<SoundEvent> AUDIO=DeferredRegister.create(Registries.SOUND_EVENT,"sandevistan");
    static final Map<String,DeferredHolder<SoundEvent,SoundEvent>> sounds=new HashMap<>();
    public Sv(IEventBus bus,ModContainer container){
        for(String name:List.of("start","stop","hum","warn","overload","ready","eyes_on","eyes_off","scan","extend","retract","slash","wire","dash","spring","land","shockwave","link_open","link_close","select","unlock","denied","berserk","knuckle","quake",
                "wire_on","wire_off","grip_on","grip_off","hack","cut","rage_end","boost","bio","heart","ice","ker","camo","camo_off","lure","night","mark","zoom","rearmed","charge","hack_done","hack_fail","deck_open","deck_close","air_dash","double_jump","ripper_work","ripper_scan","ripper_forge"))
            sounds.put(name,AUDIO.register(name,()->SoundEvent.createVariableRangeEvent(id(name))));
        Physiology.register(container);
        Ripper.register(bus);
        Corporations.register(bus);
        Clinic.register(bus);
        Memorial.register(bus);
        ITEMS.register(bus); AUDIO.register(bus);
        bus.addListener(Net::register);
        Progress.register();
        NeoForge.EVENT_BUS.addListener(TestCommands::register);
        container.registerConfig(ModConfig.Type.SERVER,SERVER);
        container.registerConfig(ModConfig.Type.CLIENT,CLIENT);
        var game=NeoForge.EVENT_BUS;
        game.addListener(Sv::tick);
        game.addListener(Legs::fall);
        game.addListener((PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p){Surgery.migrate(p);Neural.welcome(p);}
        });
        game.addListener((PlayerEvent.StartTracking e)->{
            if(e.getEntity() instanceof ServerPlayer viewer && e.getTarget() instanceof ServerPlayer target)
                PacketDistributor.sendToPlayer(viewer,appearance(target));
        });
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e)->remove(e.getEntity()));
        game.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->remove(e.getEntity()));
        game.addListener((PlayerEvent.Clone e)->{
            remove(e.getOriginal());
            e.getEntity().getPersistentData().put(DATA,data(e.getOriginal()).copy());
        });
        game.addListener((ServerStoppedEvent e)->{users.clear(); zones.clear();});
    }
    public static final String DATA="sv_cyber";
    static CompoundTag data(Player p){
        var root=p.getPersistentData();
        if(!root.contains(DATA,net.minecraft.nbt.Tag.TAG_COMPOUND))root.put(DATA,new CompoundTag());
        return root.getCompound(DATA);
    }
    static final class User {
        java.util.UUID attacker;
        net.minecraft.nbt.Tag learnedSource;
        Set<String> learned=Set.of();
        final Physiology phys=new Physiology();
        final Cycle cycle=new Cycle();
        final Deck deck=new Deck();
        final Arms arms=new Arms();
        final Legs legs=new Legs();
        Net.Appearance lastGear;
        final Surgery menu=new Surgery();
        final Practice practice=new Practice();
        long last=-100;
        final Scan.Focus focus=new Scan.Focus();
        boolean scanning;
        boolean sent, wearing, first=true;
        User(ServerPlayer p) {
            var tag=data(p);
            cycle.load(tag);
            var root=p.getPersistentData();
            if(root.contains("sv_cooldown")){
                if(!tag.contains("heat")){
                    cycle.total=Stats.of(Set.of()).cooldown();
                    cycle.left=Math.clamp(root.getInt("sv_cooldown"),0,cycle.total);
                    cycle.heat=100.0*cycle.left/cycle.total;
                    cycle.save(tag);
                }
                root.remove("sv_cooldown");
            }
        }
    }
    private static final Map<ServerPlayer,User> users=new IdentityHashMap<>();
    static User user(ServerPlayer p){return users.computeIfAbsent(p,User::new);}
    static final Map<Level,List<Net.Field>> zones=new IdentityHashMap<>();
    public static boolean equipped(Player p){
        return p.level().isClientSide ? Client.equipped(p) : BodySlot.SPINE.occupied(p);
    }
    static Net.Appearance appearance(ServerPlayer p){
        int arms=BodySlot.ARMS.kind(p),legs=BodySlot.LEGS.kind(p),spine=BodySlot.SPINE.kind(p);
        int gear=(spine>0?1:0)|(BodySlot.EYES.occupied(p)?2:0)|(BodySlot.DECK.occupied(p)?4:0)
            |(arms==1?8:arms==2?16:arms==3?128:0)|(legs==1?32:legs==2?64:0);
        return new Net.Appearance(p.getUUID(),gear | (spine<<8),user(p).legs.motion(p));
    }
    static boolean jammed(Player p){return data(p).getInt("jam")>0;}
    static void jam(ServerPlayer p,int ticks,boolean forceCooldown){
        var u=user(p);
        var c=u.cycle;
        var stats=Chrome.stats(p);
        u.scanning=false;
        data(p).putInt("jam",Math.max(data(p).getInt("jam"),ticks));
        if(c.running)c.stop(stats);
        c.recovery=0;
        if(forceCooldown && equipped(p)){
            int lock=Math.max(c.lock,stats.lock()),shock=c.shock;
            c.setHeat(100,stats);
            c.lock=lock;c.shock=shock;
        }
        c.save(data(p));
        for(var fs:zones.values())fs.removeIf(f->f.owner()==p.getId());
        u.menu.sync(p,false,false);
    }
    static boolean valid(Player p){return !BodySlot.DECK.occupied(p) && !jammed(p) && p.isAlive() && !p.isRemoved() && !p.isSpectator() && equipped(p);}
    static void remove(Player p){
        users.remove(p);
        for(var fields:zones.values()) fields.removeIf(f->f.owner()==p.getId());
    }
    static void toggle(ServerPlayer p){
        if(!p.isAlive() || p.isRemoved() || p.isSpectator() || jammed(p))return;
        if(BodySlot.BERSERK.occupied(p)){Berserk.activate(p);return;}
        if(!valid(p)||user(p).phys.pulse>0)return;
        User u=user(p);
        long now=p.getServer().getTickCount();
        if(now-u.last<3)return;
        u.last=now;
        Cycle c=u.cycle;
        if(c.running)c.stop(Chrome.stats(p));
        else if(!Neural.offline(p,BodySlot.SPINE) && c.start())Neural.use(p,BodySlot.SPINE,10);
        c.save(data(p));
    }
    static void effect(ServerPlayer p,Holder<MobEffect> type,int level,int ticks){
        if(level>0 && ticks>0)p.addEffect(new MobEffectInstance(type,ticks,level-1));
    }
    private static void tick(ServerTickEvent.Pre e){
        zones.clear();
        var players=e.getServer().getPlayerList().getPlayers();
        for(ServerPlayer p:players){
            User u=user(p);
            Cycle c=u.cycle;
            int jam=data(p).getInt("jam");
            if(jam>0){
                data(p).putInt("jam",jam-1);
                if(jam==1 || jam%5==0)u.menu.sync(p,false,false);
            }

            Practice.tick(p);
            Neural.tick(p,c);
            u.phys.tick(p);
            if(!c.running && c.left==0 && c.lock==0 && c.shock==0 && c.recovery==0)continue;
            Stats stats=Chrome.stats(p);
            if(!valid(p)){
                if(c.running)c.stop(stats);
                c.recovery=0;
            }
            if(c.advance(stats)){
                Neural.use(p,BodySlot.SPINE,30);
                effect(p,MobEffects.WEAKNESS,stats.weak(),stats.penalty());
                effect(p,MobEffects.CONFUSION,stats.nausea(),stats.penalty());
                effect(p,MobEffects.MOVEMENT_SLOWDOWN,stats.slow(),stats.penalty());
            }
            c.save(data(p));
            if(c.running || c.recovery>0){
                double speed=c.effectiveSpeed(stats.speed());
                zones.computeIfAbsent(p.level(),k->new ArrayList<>())
                    .add(new Net.Field(p.getId(),p.position(),stats.radius(),c.pulse(speed),c.running,speed));
            }
        }
        // Equal rates retain one stable phase across reconnects and on both sides.
        for(var entry:zones.entrySet()){
            var fields=entry.getValue();
            if(fields.size()>1)fields.sort(java.util.Comparator.comparing(f->{
                var owner=entry.getKey().getEntity(f.owner());
                return owner==null?new java.util.UUID(0,0):owner.getUUID();
            }));
        }
        for(ServerPlayer p:players){
            User u=user(p);
            Cycle c=u.cycle;
            u.legs.tick(p);
            u.arms.tick(p);
            u.deck.tick(p);
            Scan.tick(p,u);
            List<Net.Field> fields=zones.getOrDefault(p.level(),List.of());
            if(!fields.isEmpty()) fields=fields.stream().filter(f->p.distanceToSqr(f.point())<Math.pow(f.radius()+96,2)).toList();
            boolean send=!fields.isEmpty() || c.running || c.left>0 || c.lock>0 || c.shock>0;
            boolean worn=equipped(p);
            boolean periodic=e.getServer().getTickCount()%20==0;
            if(u.first || worn!=u.wearing || periodic || u.menu.viewing())u.menu.sync(p,false,false);
            var gear=appearance(p);
            if(!gear.equals(u.lastGear)){
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,gear);
                u.lastGear=gear;
            }
            if(u.first || send || u.sent || worn!=u.wearing || (worn && (periodic || u.menu.viewing()))){
                Stats stats=Chrome.stats(p);
                PacketDistributor.sendToPlayer(p,new Net.Frame(c.state(),(float)c.heat/100,
                    c.remaining(stats),1-(float)c.heat/100,c.left,c.lock,c.shock,fields));
            }
            u.first=false; u.sent=send; u.wearing=worn;
        }
    }
    static List<Net.Field> fields(Level l){
        return l.isClientSide ? Client.fields(l) : zones.getOrDefault(l,List.of());
    }
    public static boolean active(Entity e){
        for(var f:fields(e.level())) if(f.owner()==e.getId() && f.active())return true;
        return false;
    }
    public static boolean blocked(Entity e){
        if(e instanceof Player p && (!p.isAlive() || p.isSpectator()))return false;
        var list=fields(e.level());
        if(list.isEmpty())return false;
        for(var f:list) if(f.owner()==e.getId())return false;
        return blocked(list,e.getX(),e.getY(),e.getZ());
    }
    public static boolean blocked(Level l,BlockPos pos){
        return blocked(fields(l),pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
    }
    private static boolean blocked(List<Net.Field> list,double x,double y,double z){
        // One clock per position. Overlap must not multiply independent pulse masks.
        Net.Field best=null;
        for(var f:list){
            if(f.point().distanceToSqr(x,y,z)>f.radius()*f.radius())continue;
            if(best==null || (f.active() && !best.active()) ||
               (f.active()==best.active() && f.speed()<best.speed()))best=f;
        }
        return best!=null && !best.pulse();
    }
}