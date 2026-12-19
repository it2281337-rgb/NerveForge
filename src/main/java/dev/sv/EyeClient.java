package dev.sv;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="sandevistan", value=Dist.CLIENT)
public final class EyeClient {
    static final KeyMapping toggle=key("toggle",GLFW.GLFW_KEY_V), night=key("night",GLFW.GLFW_KEY_UNKNOWN),
        mark=key("mark",GLFW.GLFW_KEY_UNKNOWN), zoomKey=key("zoom",GLFW.GLFW_KEY_C);
    private static KeyMapping key(String id,int code){
        return new KeyMapping("key.sandevistan.optic."+id,code,"key.categories.sandevistan");
    }
    @EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){
            event.register(toggle);event.register(night);event.register(mark);event.register(zoomKey);
        }
    }

    static boolean active,nightOn;
    static int zoom=1,age,lockTicks;
    static long changed;
    public static float nightPower;
    private static float magnification=1,previous=1;
    private static int preset=2;
    static float factor(){return magnification;}
    private static boolean canZoom(Minecraft mc){
        return mc.screen==null && mc.player!=null && mc.player.isAlive() && !mc.player.isSpectator()
            && Client.profile!=null && Client.profile.eyes() && !Client.profile.inventory().containsKey("offline.eyes") && Client.profile.jam()==0 && zoomKey.isDown() && !Wheel.conflict(zoomKey);
    }
    private static ClientLevel scene;
    private static Player viewer;
    static Scan.Result target;
    static Entity tagged;
    static long focusedAt;
    static BlockPos pin;
    private static Block pinned;
    private static int expires,step,idle,lastTone;
    static final List<LivingEntity> enemies=new ArrayList<>();
    static final LinkedHashSet<BlockPos> ores=new LinkedHashSet<>();
    private static final BlockPos.MutableBlockPos cursor=new BlockPos.MutableBlockPos();

    static EyeStats stats(){return EyeStats.of(Client.profile.mask());}
    static boolean locked(){return target!=null && lockTicks>=stats().delay();}
    static void receive(Scan.Result r){
        if(!active)return;
        idle=0;
        if(r.entity()==-2){target=null;lockTicks=0;return;}
        if(target==null || target.entity()!=r.entity() || r.entity()<0 && !Objects.equals(target.pos(),r.pos())){
            focusedAt=Util.getMillis();
            lockTicks=0;
        }
        target=r;
    }

    private static void clearMark(){tagged=null;pin=null;pinned=null;}
    private static void clear(){
        active=nightOn=false;zoom=1;age=lockTicks=idle=0;lastTone=-20;
        clearMark();enemies.clear();ores.clear();target=null;
    }
    private static void switchTo(boolean value){
        clear();active=value; changed=Util.getMillis();
        Client.play(active?"eyes_on":"eyes_off");
        PacketDistributor.sendToServer(new Scan.Toggle(value));
    }
    private static void hint(String id){
        Minecraft.getInstance().player.displayClientMessage(Component.translatable("optic.sv."+id),true);
    }
    static void scan(){switchTo(!active);}
    static void nightVision(){if(stats().night()){nightOn=!nightOn;Client.play("night");}else hint("locked");}
    static void tag(){
        if(!locked()){
            if(pin!=null || tagged!=null)clearMark();else hint("wait");
            return;
        }
        var e=scene.getEntity(target.entity());
        boolean same=tagged!=null && tagged==e || pin!=null && pin.equals(target.pos()) && target.entity()<0;
        clearMark();
        if(same)return;
        if(target.entity()<0){
            pin=target.pos();
            pinned=scene.getBlockState(pin).getBlock();
        } else if(e instanceof LivingEntity || e instanceof ItemEntity)tagged=e;
        else return;
        expires=age+EyeStats.MARK_TICKS;
        Client.play("mark");
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(scene!=mc.level || viewer!=p){
            clear();nightPower=0;previous=magnification=1;preset=2;scene=mc.level;viewer=p;changed=0;EyeHud.resetPanel();
        }
        if(p==null || scene==null || mc.isPaused())return;
        if(!p.isAlive() || p.isSpectator()){
            if(active)switchTo(false);
            previous=magnification=1;zoom=1;nightPower=0;
            return;
        }
        boolean equipped=Client.profile!=null && Client.profile.eyes() && !Client.profile.inventory().containsKey("offline.eyes") && Client.profile.jam()==0;
        if(active && !equipped)switchTo(false);
        while(night.consumeClick())if(!Wheel.conflict(night))Wheel.run("night");
        while(mark.consumeClick())if(!Wheel.conflict(mark))Wheel.run("mark");
        if(active){
            age++;
            EyeStats s=stats();
            if(++idle>40){switchTo(false);hint("offline");}
            else {
                if(!s.night())nightOn=false;
                if(target!=null && ++lockTicks==s.delay() && age-lastTone>=12){Client.play("scan");lastTone=age;}
                if(age>=expires || tagged!=null && (!tagged.isAlive() || tagged.isRemoved()) ||
                        pin!=null && !scene.getBlockState(pin).is(pinned))clearMark();
                if(age%5==1){
                    enemies.clear();
                    if(s.track()){
                        for(var e:scene.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(s.range()),
                                mob->mob instanceof Enemy && mob.isAlive() && !mob.isInvisible() &&
                                    p.distanceToSqr(mob)<=s.range()*s.range())){
                            if(p.hasLineOfSight(e))enemies.add(e);
                            if(enemies.size()>=12)break;
                        }
                    }
                    ores.removeIf(pos->!visibleOre(p,pos));
                }
                if(s.ore())findOres(p);else ores.clear();
            }
        }
        while(zoomKey.consumeClick()){} // Hold only. Never latch a press across GUI changes.
        zoom=canZoom(mc)?Math.min(preset,stats().zoom()):1;
        if(!zoomKey.isDown() && preset==1)preset=2;
        previous=magnification;
        // Approach in optical stops. The same timing applies to a 2x and an 8x release.
        magnification=(float)(magnification*Math.pow(zoom/magnification,.38));

        if(Math.abs(magnification-zoom)<.001f)magnification=zoom;
        nightPower=Mth.approach(nightPower,nightOn?.95f:0,.12f);
    }

    // Round-robin sampling, no chunk requests or scans behind opaque surfaces.
    private static void findOres(Player p){
        var center=p.blockPosition();
        int rays=0;
        for(int i=0;i<420 && rays<6 && ores.size()<8;i++){
            int n=step;
            step=(step+499)%9261;
            int x=n%21-10,y=n/21%21-10,z=n/441-10;
            if(x*x+y*y+z*z>100)continue;
            cursor.setWithOffset(center,x,y,z);
            if(scene.hasChunkAt(cursor) && ore(cursor) && !ores.contains(cursor)){
                rays++;
                if(visibleOre(p,cursor))ores.add(cursor.immutable());
            }
        }
    }
    private static boolean ore(BlockPos pos){
        var state=scene.getBlockState(pos);
        return state.is(Tags.Blocks.ORES) || state.is(Blocks.ANCIENT_DEBRIS);
    }
    private static boolean visibleOre(Player p,BlockPos pos){
        if(!pos.closerToCenterThan(p.position(),10) || !ore(pos))return false;
        var hit=scene.clip(new ClipContext(p.getEyePosition(),pos.getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent event){
        if(!canZoom(Minecraft.getInstance()) || event.getScrollDeltaY()==0)return;
        int limit=stats().zoom();
        int before=zoom;
        preset=zoom=Mth.clamp(Math.min(preset,limit)+(int)Math.signum(event.getScrollDeltaY()),1,limit);
        if(before!=zoom)Client.play("zoom");
        event.setCanceled(true);
    }
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event){
        if(!event.usedConfiguredFov() || previous==1 && magnification==1)return;
        float z=Mth.lerp(Mth.clamp((float)event.getPartialTick(),0f,1f),previous,magnification);
        event.setFOV(Math.toDegrees(2*Math.atan(Math.tan(Math.toRadians(event.getFOV())*.5)/z)));
    }
}
