package dev.sv;

import java.nio.file.*;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid="sandevistan")
public class PairProbe {
    static Path mark(String s){ return Path.of(System.getProperty("pair.dir"),s); }
    static void send(String s){
        try { Files.writeString(mark(s),"ok"); } catch(Exception e){throw new RuntimeException(e);}
    }
    static boolean has(String s){return Files.exists(mark(s));}
    // Only the test fixture may seed a slot directly. The integrated test uses the real GUI.
    static void seed(ServerPlayer p){
        p.setItemSlot(EquipmentSlot.CHEST,net.minecraft.world.item.Items.IRON_CHESTPLATE.getDefaultInstance());
        p.getInventory().setItem(1,Sv.IMPLANT.get().getDefaultInstance());
        if(!BodySlot.SPINE.change(p,Surgery.INSTALL) || !Sv.equipped(p) ||
            !p.getItemBySlot(EquipmentSlot.CHEST).is(net.minecraft.world.item.Items.IRON_CHESTPLATE))
            throw new AssertionError("independent spine slot");
    }
    static ServerPlayer original;
    private static double loginStress=-1;
    @SubscribeEvent public static void login(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event){
        if("reload".equals(System.getProperty("pair.mode")) && event.getEntity() instanceof ServerPlayer p &&
            p.getGameProfile().getName().equals("PulseA")){
            loginStress=Neural.stress(p);
            System.out.println("SV LOGIN STRESS "+loginStress);
        }
    }
    static final BlockPos WALL = new BlockPos(0,81,4);
    static void optical(ServerPlayer a,ServerPlayer b){
        if(tick>400)throw new AssertionError("Optical test timeout, acquired="+has("acquired")+", occluded="+has("occluded"));
        var level=a.serverLevel();
        if(tick==0){
            for(int x=-2;x<=2;x++)for(int z=-2;z<=10;z++)
                level.setBlock(new BlockPos(x,79,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
            a.teleportTo(level,.5,80,.5,0,0);
            b.teleportTo(level,.5,80,8.5,180,0);
            seed(b);
            for(var p:List.of(a,b)){
                p.getInventory().setItem(2,Sv.EYES.get().getDefaultInstance());
                if(!BodySlot.EYES.change(p,Surgery.INSTALL))throw new AssertionError("eye install");
            }
            b.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,600));
        }
        if(tick==35)send("scan");
        if(has("acquired") && !has("wall")){
            if(!Sv.user(a).scanning || Scan.trace(a).entity()!=b.getId())throw new AssertionError("server acquisition");
            level.setBlock(WALL,Blocks.DIAMOND_ORE.defaultBlockState(),3);
            send("wall");
        }
        if(has("occluded") && !has("opened")){
            if(Scan.trace(a).entity()!=-1)throw new AssertionError("server occlusion");
            level.removeBlock(WALL,false);
            send("opened");
        }
        if(has("restored") && !Sv.user(a).scanning){
            System.out.println("SV OPTICAL PASS player=PulseB implants=3 armor=6 speed=true occlusion=true reacquired=true");
            send("finish");
        }
    }
    static void persistence(ServerPlayer a,String mode){
        if(tick==0 && mode.equals("save")){
            var level=a.serverLevel();
            for(int x=-4;x<5;x++)for(int z=-3;z<=5;z++)
                level.setBlock(new BlockPos(x,79,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
            a.teleportTo(level,0.5,80,0.5,0,0);
            original=a;
            SaveTest.setup(a);
            int[] timers=new int[Deck.ALL.length];
            timers[Deck.Program.RESET.ordinal()]=320;
            Sv.data(a).putIntArray("deck_timers",timers);
            Sv.data(a).putBoolean("test_paused_reset",true);
            Sv.data(a).putInt(Neural.EPISODES,7);
            Sv.data(a).putInt(Neural.RESIDUE,Settings.episodeRecovery.get());
            Sv.data(a).putBoolean("test_history_36",true);
            Contracts.accept(a);
            Contracts.objective(a,1);
            Sv.data(a).putBoolean("test_contract_351",true);
        }
        if(tick==15 && mode.equals("save")){
            a.kill();
            send("respawn");
        }
        if(tick==85){
            if(mode.equals("save") && (a==original || !a.isAlive()))throw new AssertionError("respawn missing");
            var d=Sv.data(a);
            if(mode.equals("reload") && !d.getBoolean("test_history_36") && d.getBoolean("test_contract_351")){
                int elapsed=Settings.migrationTicks.get()-d.getInt("nf36_safety");
                double relief=Settings.relief.get();
                if(loginStress<57.5 || Neural.stress(a)>Math.max(0,loginStress-elapsed/10*relief))
                    throw new AssertionError("incorrect stress on migration "+loginStress+" -> "+Neural.stress(a));
                SaveTest.verify(a,Math.max(0,loginStress-Math.ceilDiv(elapsed,10)*relief));
            }else SaveTest.verify(a);
            if(d.getBoolean("test_history_36")){
                if(d.getBoolean("test_paused_reset")){
                    int[] timers=d.getIntArray("deck_timers");
                    if(timers.length!=Deck.ALL.length || timers[Deck.Program.RESET.ordinal()]!=320)
                        throw new AssertionError("offline deck timer changed");
                    System.out.println("SV DECK PERSIST PASS");
                }
                var peer=a.getServer().getPlayerList().getPlayerByName("PulseB");
                if(d.getInt(Neural.EPISODES)<7 || Neural.residue(a)<=0 || peer==null ||
                    Sv.data(peer).getInt(Neural.EPISODES)!=0 || Neural.residue(peer)!=0)
                    throw new AssertionError("episode persistence or isolation");
                System.out.println("SV HISTORY PASS episodes="+d.getInt(Neural.EPISODES)+" recovery="+Neural.residue(a));
            }else if(mode.equals("save"))throw new AssertionError("missing episode history");
            else if(d.getBoolean("test_contract_351")){
                int grace=d.getInt("nf36_safety");
                if(grace<=0 || grace>=Settings.migrationTicks.get() || d.contains(Neural.CRISIS))
                    throw new AssertionError("legacy grace missing");
                System.out.println("SV MIGRATION PASS grace="+grace+" stress="+Neural.stress(a));
            }
            if(d.getBoolean("test_contract_351")){
                if(!d.getBoolean("contract_ready") || d.getInt("contract_active")!=1)throw new AssertionError("contract lost");
                System.out.println("SV CONTRACT PERSISTENCE PASS");
            }else if(mode.equals("save"))throw new AssertionError("missing contract data");
            System.out.println("SV "+mode+" PASS");
            send("finish");
        }
    }
    static int tick=-1,age;
    @SubscribeEvent public static void onTick(ServerTickEvent.Pre e){
        var server=e.getServer();
        if(!server.isDedicatedServer() || System.getProperty("pair.dir")==null)return;
        if(++age>2400){server.halt(false);return;}
        var a=server.getPlayerList().getPlayerByName("PulseA");
        var b=server.getPlayerList().getPlayerByName("PulseB");
        String mode=System.getProperty("pair.mode","");
        if(mode.equals("optical") || mode.equals("tech")){
            if(has("finish")){server.halt(false);return;}
            if(a!=null && b!=null && has("PulseA.ready") && has("PulseB.ready")) {
                ++tick;
                if(mode.equals("tech"))TechTest.run(a,b);else optical(a,b);
            }
            return;
        }
        if(mode.equals("save") || mode.equals("reload")){
            if(tick>=85){if(++tick>=96)server.halt(false);return;}
            if(a!=null && b!=null && has("PulseA.ready") && has("PulseB.ready")){
                ++tick;
                persistence(a,mode);
            }
            return;
        }
        if(tick<0 && (a==null || b==null || !has("PulseA.ready") || !has("PulseB.ready")))return;
        tick++;
        if(a==null || (b==null && tick<360)){System.out.println("MP UNEXPECTED EXIT "+tick);send("finish");server.halt(false);return;}
        var level=a.serverLevel();
        if(tick==0){
            for(int x=-4;x<9;x++) for(int z=-3;z<=140;z++)
                level.setBlock(new BlockPos(x,79,z),Blocks.SMOOTH_STONE.defaultBlockState(),2);
            a.teleportTo(level,0.5,80,0.5,0,0);
            b.teleportTo(level,4.5,80,0.5,0,0);
            seed(a);
        }
        if(tick==15)send("walk");
        if(tick==80)send("onA");
        if(!Boolean.getBoolean("pair.walk")){
        if(tick==205)b.teleportTo(level,4.5,80,a.getZ()+42,0,0);
        if(tick==238)b.teleportTo(level,4.5,80,a.getZ(),0,0);
        if(tick==255)send("offA");
        if(tick==312){
            seed(b);
            b.teleportTo(level,4.5,80,a.getZ(),0,0);
        }
        if(tick==325)send("onB");
        if(tick==390)send("quitB");
        }
        if(tick==450)send("finish");
        if(tick>=464){server.halt(false);return;}
        System.out.printf(Locale.ROOT,"PAIR %d %d %.5f %b %b %d %.5f %b %b %d%n",tick,
            a.tickCount,a.getZ(),Sv.active(a),Sv.blocked(a),
            b==null?-1:b.tickCount,b==null?-1:b.getZ(),b!=null && Sv.active(b),b!=null && Sv.blocked(b),Sv.fields(level).size());
    }
}