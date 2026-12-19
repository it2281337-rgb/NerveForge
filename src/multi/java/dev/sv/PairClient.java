package dev.sv;

import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.multiplayer.*;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import java.util.*;
import static dev.sv.PairProbe.*;

@EventBusSubscriber(modid="sandevistan", value=Dist.CLIENT)
public class PairClient {
    static boolean joined,on,off,exit;
    static int life,ready;
    static void optical(Minecraft mc){
        if(!on && has("scan") && Client.profile!=null && Client.profile.eyes()){
            on=true;
            KeyMapping.click(EyeClient.toggle.getKey());
        }
        var r=EyeClient.target;
        if(r==null || !EyeClient.locked() || off)return;
        if(r.entity()==-1 && r.pos().equals(WALL) && has("wall") && !has("occluded")){
            if(r.implants()!=0 || r.armor()!=0 || !r.effects().isEmpty())throw new AssertionError("data through wall");
            System.out.println("SV OPTICAL WALL "+r);
            send("occluded");
        }
        if(r.entity()<0 || !(mc.level.getEntity(r.entity()) instanceof net.minecraft.world.entity.player.Player other))return;
        if(!other.getGameProfile().getName().equals("PulseB") || r.health()!=20 || r.maxHealth()!=20 ||
                r.implants()!=3 || r.armor()!=6 || !r.effects().contains("effect.minecraft.speed"))
            throw new AssertionError("Optical target "+r);
        if(!has("acquired")){
            System.out.println("SV OPTICAL ACQUIRED "+r);
            send("acquired");
        }else if(has("opened")){
            System.out.println("SV OPTICAL RESTORED "+r);
            off=true;
            KeyMapping.click(EyeClient.toggle.getKey());
            send("restored");
        }
    }
    @SubscribeEvent public static void step(ClientTickEvent.Post e){
        if(System.getProperty("pair.dir")==null || exit)return;
        var mc=Minecraft.getInstance();
        String name=mc.getUser().getName();
        boolean host=name.equals("PulseA");
        if(++life>2300 || has("finish") || (!host && has("quitB"))){
            exit=true;
            System.out.println("MP END "+life);
            if(mc.level!=null)mc.level.disconnect();
            mc.stop();return;
        }
        if(!joined && mc.screen instanceof TitleScreen && mc.getOverlay()==null && has("listening")){
            joined=true;
            String address="127.0.0.1:"+System.getProperty("pair.port");
            System.out.println("MP CONNECT "+name);
            ConnectScreen.startConnecting(mc.screen,mc,ServerAddress.parseString(address),
                new ServerData("Local",address,ServerData.Type.LAN),false,null);
        }
        if(host && has("respawn") && mc.player!=null && mc.screen instanceof DeathScreen){
            mc.player.respawn();
            mc.setScreen(null);
        }
        if("tech".equals(System.getProperty("pair.mode")) && Client.profile!=null){
            var p=Client.profile;
            if(host && mc.screen instanceof PracticeScreen lab && !has("labClick")){
                float scale=Math.min(lab.width/424f,lab.height/236f);
                if(lab.mouseClicked(lab.width/2+160*scale,lab.height/2+94*scale,0))send("labClick");
            }
            if(host && mc.player!=null && Practice.tuning(mc.player.getMainHandItem()).getInt(Practice.QUALITY)==1 && !has("upgradeSynced"))send("upgradeSynced");
            if(host && p.deck() && p.arms()==1 && p.legs()==1 && !has("techProfile"))send("techProfile");
            if(host && p.deck() && p.arms()==2 && p.legs()==2 && !has("techWire"))send("techWire");
            if(host && Skill.MOMENTUM.owned(p.mask()) && Skill.SIPHON.owned(p.mask())
                    && Skill.CUSHION.owned(p.mask()) && Skill.ECHO.owned(p.mask())
                    && p.mask().size()==24 && !Skill.ENDURANCE.owned(p.mask())
                    && !has("techHighSkills"))send("techHighSkills");
            if(!host && p.jam()>0 && !has("techJam"))send("techJam");
            if(mc.screen instanceof CyberScreen screen)screen.onClose();
        }
        if(mc.player==null || mc.level==null || mc.screen!=null)return;
        if(++ready==15)send(name+".ready");
        if("optical".equals(System.getProperty("pair.mode"))){
            if(host)optical(mc);
            return;
        }
        if(has("walk"))mc.options.keyUp.setDown(true);
        if(!on && has(host?"onA":"onB")){on=true;KeyMapping.click(Client.toggle.getKey());}
        if(host && !off && has("offA")){off=true;KeyMapping.click(Client.toggle.getKey());}
        var p=mc.player;
        var remote=mc.level.players().stream().filter(other->other!=p).findFirst().orElse(null);
        if(!host && remote!=null && "tech".equals(System.getProperty("pair.mode"))){
            int gear=Client.gear(remote);
            if(gear==(4|8|32) && Client.charge(remote)>.4 && !has("remoteCharge"))send("remoteCharge");
            if(gear==(4|16|64) && !has("remoteSwap"))send("remoteSwap");
        }
        System.out.printf(Locale.ROOT,"VIEW %d %d %.5f %b %b %d %.5f %b %d %.5f%n",ready,p.tickCount,p.getZ(),Sv.active(p),Sv.blocked(p),
            remote==null?-1:remote.tickCount,remote==null?-1:remote.getZ(),remote!=null && Sv.active(remote),Client.frame.state(),remote==null?-1:remote.lerpTargetZ());
    }
}
