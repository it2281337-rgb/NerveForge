package dev.sv;

import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.*;
import net.minecraft.client.resources.sounds.*;

import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static dev.sv.Settings.*;

@EventBusSubscriber(modid="sandevistan", value=Dist.CLIENT)
public final class Client {
    @EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){event.register(toggle);event.register(menu);}
    }
    static final KeyMapping toggle=new KeyMapping("key.sandevistan.toggle",GLFW.GLFW_KEY_G,"key.categories.sandevistan");
    static final KeyMapping menu=new KeyMapping("key.sandevistan.menu",GLFW.GLFW_KEY_K,"key.categories.sandevistan");
    private static final Map<UUID,Net.Appearance> equipment=new HashMap<>();
    private static final Map<UUID,Long> impacts=new HashMap<>();
    static int gear(Player p){
        var a=equipment.get(p.getUUID());
        return a==null?0:a.gear();
    }
    static float charge(Player p){
        var a=equipment.get(p.getUUID());
        return a==null?0:(a.motion()&127)/100f;
    }
    static float landing(Player p){
        return Math.max(0,(impacts.getOrDefault(p.getUUID(),0L)-net.minecraft.Util.getMillis())/380f);
    }
    static Net.Profile profile;
    static String notice="";
    static long surgeryAt,noticeAt;
    static void action(int op){
        if(Minecraft.getInstance().getConnection()!=null)
            PacketDistributor.sendToServer(new Net.Action(op,profile==null?0:profile.revision()));
    }
    static void appearance(Net.Appearance p){
        if(scene!=Minecraft.getInstance().level)reset();
        if(p.gear()==0)equipment.remove(p.player());else equipment.put(p.player(),p);
        if((p.motion()&128)!=0)impacts.put(p.player(),net.minecraft.Util.getMillis()+380);
    }
    static boolean equipped(net.minecraft.world.entity.player.Player p){
        return p==Minecraft.getInstance().player ? profile!=null && profile.installed() : (gear(p)&1)!=0;
    }
    static void notifyError(String key){notice=key;noticeAt=net.minecraft.Util.getMillis();play("denied");}
    static void receive(Net.Profile next){
        var mc=Minecraft.getInstance();
        if(scene!=mc.level)reset();
        profile=next;
        if(next.operated()){surgeryAt=net.minecraft.Util.getMillis(); noticeAt=0;notice="";}
        if(next.open() && mc.player!=null && mc.player.isAlive()){
            noticeAt=surgeryAt=0;notice="";
            if(!(mc.screen instanceof CyberScreen))mc.setScreen(new CyberScreen());
        }
    }
    static final Net.Frame EMPTY=new Net.Frame(0,0,0,1,0,0,0,List.of());
    static Net.Frame frame=EMPTY;
    static List<Net.Field> current=List.of();
    static Level scene;
    static int age;
    private static Hum loop;
    // Only mutually exclusive sounds retire one another. Keep the attack of the
    // incoming cue in sync with the animation and fade the previous tail.
    private enum Voice {
        SPINE, OPTICS, DECK, PROGRAM, SERVICE;
        int serial;
        String last;
        static Voice of(String name){
            return switch(name){
                case "start","stop","overload" -> SPINE;
                case "eyes_on","eyes_off" -> OPTICS;
                case "deck_open","deck_close" -> DECK;
                case "hack","hack_done","hack_fail" -> PROGRAM;
                case "link_open","link_close" -> SERVICE;
                default -> null;
            };
        }
    }
    private static final class Transition extends AbstractTickableSoundInstance {
        private final Voice voice;
        private final int serial;
        private final float trim;
        private float gain=1;
        Transition(String name,float rate,Voice voice){
            super(Sv.sounds.get(name).get(),voice==Voice.SPINE?net.minecraft.sounds.SoundSource.PLAYERS:
                net.minecraft.sounds.SoundSource.MASTER,SoundInstance.createUnseededRandom());
            this.voice=voice;
            serial=++voice.serial;
            trim=voice==Voice.SPINE?.89f:voice==Voice.SERVICE?.72f:.9f;
            relative=true;
            attenuation=SoundInstance.Attenuation.NONE;
            pitch=rate;
            volume=trim*Settings.volume.get().floatValue();
        }
        @Override public void tick(){
            if(voice.serial!=serial)gain=Math.max(0,gain-(voice==Voice.SPINE?.25f:.34f));
            volume=gain*gain*trim*Settings.volume.get().floatValue();
            if(volume==0)stop();
        }
    }
    private static final Map<String,Long> previousCue=new HashMap<>();
    // A single native loop keeps phase independent of packet timing and local TPS.
    private static final class Hum extends AbstractTickableSoundInstance {
        private float gain=.04f;
        Hum(){
            super(Sv.sounds.get("hum").get(),net.minecraft.sounds.SoundSource.PLAYERS,SoundInstance.createUnseededRandom());
            relative=true;
            attenuation=SoundInstance.Attenuation.NONE;
            looping=true;
            volume=gain*gain*(3-2*gain)*Settings.volume.get().floatValue();
        }
        @Override public void tick(){
            if(loop!=this){stop();return;}
            boolean active=frame.state()==1 && Settings.volume.get()>0;
            gain=Math.clamp(gain+(active?.12f:-.2f),0f,1f);
            pitch=1+.12f*frame.heat();
            volume=gain*gain*(3-2*gain)*Settings.volume.get().floatValue();
            if(gain<=0)stop();
        }
    }
    static final Set<Integer> pulses=new HashSet<>();
    static List<Net.Field> fields(Level level){return level==scene ? current : List.of();}
    static SoundInstance play(String name){
        if(volume.get()==0)return null;
        long now=net.minecraft.Util.getMillis();
        int delay=switch(name){
            case "scan" -> 310;
            case "zoom" -> 88;
            case "hack_fail" -> 320;
            case "hack" -> 160;
            case "warn" -> 540;
            case "select" -> 82;
            case "denied" -> 245;
            default -> 105;
        };
        Voice voice=Voice.of(name);
        // A fast open/close/open sequence must still end on the open cue.
        if((voice==null || name.equals(voice.last)) && now-previousCue.getOrDefault(name,-1000L)<delay)return null;
        if(voice!=null)voice.last=name;
        previousCue.put(name,now);
        int stage=profile==null?0:profile.inventory().getOrDefault("severity",0);
        float pitch=1f+(float)(Math.sin(now*.012)*stage*.14*Settings.distortion.get());
        SoundInstance s;
        if(voice!=null)s=new Transition(name,pitch,voice);
        else {
            float trim=switch(name){
                case "select","zoom" -> .72f;
                case "denied","scan" -> .85f;
                default -> 1;
            };
            s=SimpleSoundInstance.forUI(Sv.sounds.get(name).get(),pitch,trim*volume.get().floatValue());
        }
        Minecraft.getInstance().getSoundManager().play(s);
        return s;
    }
    static void stop(){
        if(loop!=null)Minecraft.getInstance().getSoundManager().stop(loop);
        for(var voice:Voice.values()){voice.serial++;voice.last=null;}
        announcedUnlock=false;
        loop=null; previousCue.clear();
    }
    static void reset(){
        ActivationClip.stop();
        frame=EMPTY; current=List.of(); pulses.clear(); stop();
        profile=null; HackScreen.clearCache(); equipment.clear(); impacts.clear();
        scene=Minecraft.getInstance().level;
    }
    private static boolean announcedUnlock;
    static void receive(Net.Frame next){
        if(scene!=Minecraft.getInstance().level)reset();
        if(next.state()!=frame.state()){
            if(next.state()==1){play("start");ActivationClip.start();}
            else ActivationClip.stop();
            if(frame.state()==1)play(next.state()==2?"overload":"stop");
            // A lock may expire before the temperature reaches zero. Announce
            // availability once per cycle even when both transitions arrive.
            if(next.state()==3 && frame.state()==2){
                play("ready");
                announcedUnlock=true;
            }else{
                if(next.state()==0 && frame.state()>=2 && !announcedUnlock)play("ready");
                announcedUnlock=false;
            }
        }
        if(next.state()==1 && next.heat()>=.8f && (frame.state()!=1 || frame.heat()<.8f))play("warn");
        frame=next;
        for(var f:next.fields())if(f.pulse())pulses.add(f.owner());
        age=0;
    }
    @SubscribeEvent public static void pre(ClientTickEvent.Pre e){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=scene || mc.player==null)reset();
        if(mc.isPaused() || mc.player==null)return;
        if(mc.player.tickCount%80==0){
            long now=net.minecraft.Util.getMillis();
            impacts.values().removeIf(until->until<=now);
            equipment.keySet().removeIf(id->mc.level.getPlayerByUUID(id)==null);
        }
        if(++age>40 && frame!=EMPTY){ActivationClip.stop();frame=EMPTY;current=List.of();pulses.clear();stop();}
        if(!mc.player.isAlive() || mc.screen!=null)ActivationClip.stop();
        if(!mc.player.isAlive() && mc.screen instanceof CyberScreen)mc.setScreen(null);
        while(menu.consumeClick())if(mc.screen==null && mc.player.isAlive())action(Surgery.VIEW);
        current=frame.fields().isEmpty()?List.of():frame.fields().stream().map(f->
            new Net.Field(f.owner(),f.point(),f.radius(),pulses.contains(f.owner()),f.active(),f.speed())).toList();
        pulses.clear();
    }
    @SubscribeEvent public static void post(ClientTickEvent.Post e){
        if(Minecraft.getInstance().isPaused())return;
        var audio=Minecraft.getInstance().getSoundManager();
        if(loop!=null && (loop.isStopped() || !audio.isActive(loop)))loop=null;
        if(frame.state()==1 && loop==null && volume.get()>0 &&
                Minecraft.getInstance().options.getSoundSourceVolume(net.minecraft.sounds.SoundSource.PLAYERS)>0 &&
                Minecraft.getInstance().options.getSoundSourceVolume(net.minecraft.sounds.SoundSource.MASTER)>0){
            loop=new Hum();
            audio.play(loop);
        }
        NeuralHud.audio();
        Visual.strength=fx.get().floatValue();
        Visual.tick(frame.state()==1 || frame.shock()>0?Visual.strength:0,frame.heat(),frame.shock()>0 && frame.state()!=1);
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post e){
        ActivationClip.draw(e.getGuiGraphics());
        NeuralHud.render(e.getGuiGraphics());
        var p=Minecraft.getInstance().player;
        if(p!=null && Sv.equipped(p) && !(Minecraft.getInstance().screen instanceof CyberScreen))Hud.render(e.getGuiGraphics(),frame.state(),frame.heat(),frame.remaining(),
            frame.progress(),frame.lock(),x.get(),y.get(),fx.get().floatValue());
    }
}
