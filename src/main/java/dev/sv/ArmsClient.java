package dev.sv;

import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
public final class ArmsClient {
    static final KeyMapping toggle=new KeyMapping("key.sandevistan.arms",GLFW.GLFW_KEY_R,"key.categories.sandevistan");
    static final KeyMapping dash=new KeyMapping("key.sandevistan.dash",GLFW.GLFW_KEY_UNKNOWN,"key.categories.sandevistan");
    @EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
    public static final class Keys {
        @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){
            event.register(toggle);
            event.register(dash);
        }
    }

    static final class Animation {
        int kind,previousSwing,hit=-100,expiry,dashUntil,burst=-100;
        boolean deployed;
        int holdStart,required=1;
        boolean holding;
        float power(){return holding?Mth.clamp((clock-holdStart)/(float)required,0,1):0;}
        float old,extension;
        float length(float t){
            float v=old+(extension-old)*t;
            return v*v*(3-2*v);
        }
        // Phase clocks stay inside the minimum recovery of each implant.
        float phase(float t){return Mth.clamp((clock-hit+t)/(kind==1?8f:kind==3?10f:14f),0,1);}
        static float pulse(float u,float apex){
            float v=Mth.clamp(u<apex?u/apex:(1-u)/(1-apex),0,1);
            return v*v*(3-2*v);
        }
        float cut(float t){
            float delay=kind==1?.095f:kind==3?.155f:.08f;
            return pulse((phase(t)-delay)/(1-delay),kind==1?.28f:.34f);
        }
        float wind(float t){return pulse(phase(t)*(kind==3?3.1f:4f),.49f);}
        float dash(float t){return kind==1?pulse((clock-burst+t)/7,.32f):0;}
        boolean lead(boolean main){return (previousSwing%2!=0)==main;}
    }
    private static int clock,nextAttack,hintUntil;
    private static boolean charging;
    private static int rageUntil,rechargeUntil,maximum;
    private static Object world;
    private static final Map<UUID,Animation> views=new HashMap<>();
    private static void scene(){
        var level=Minecraft.getInstance().level;
        if(level!=world){world=level;views.clear();hintUntil=0;nextAttack=0;clock=0;charging=false;rageUntil=rechargeUntil=0;}
    }
    static void receive(Arms.State packet){
        scene();
        var p=Minecraft.getInstance().player;
        if(p==null)return;
        var a=views.computeIfAbsent(packet.id(),key->new Animation());
        if(packet.id().equals(p.getUUID())){
            rageUntil=clock+packet.rage();
            rechargeUntil=clock+packet.rest();
            maximum=Math.max(1,packet.maximum());
        }
        a.holding=packet.held()>=0;
        a.holdStart=clock-packet.held();
        a.required=packet.required();
        if(packet.kind()!=0){
            if(!a.deployed || a.kind!=packet.kind())a.hit=a.burst=-100;
            if(a.kind!=packet.kind()){a.old=a.extension=0;a.kind=packet.kind();}
            if(a.deployed && packet.dash()>4 && a.dashUntil<=clock)a.burst=clock;
            if(!a.deployed && packet.id().equals(p.getUUID())){
                // Keep the scanner clear of overlays while optics are active.
                if(EyeClient.active){
                    p.displayClientMessage(hint(a.kind),true);
                    hintUntil=0;
                }else hintUntil=clock+40;
            }
            if(a.deployed && packet.swing()!=a.previousSwing)a.hit=clock;
        }
        a.expiry=clock+70;
        a.previousSwing=packet.swing();
        a.dashUntil=clock+packet.dash();
        a.deployed=packet.kind()!=0;
    }
    static boolean rendering(net.minecraft.world.entity.player.Player p){
        Animation a=views.get(p.getUUID());
        return a!=null && a.kind!=0 && p.isAlive();
    }
    static boolean deployed(int kind){
        var a=local();
        return a!=null && a.deployed && a.kind==kind && a.extension>0;
    }
    private static Animation local(){
        var p=Minecraft.getInstance().player;
        return p==null?null:views.get(p.getUUID());
    }
    public static void pose(AbstractClientPlayer p,PlayerModel<?> model,float age){
        Animation a=views.get(p.getUUID());
        if(a==null || !rendering(p) || p.isSleeping() || p.isSwimming() || p.isFallFlying() ||
           p.isAutoSpinAttack() || p.isUsingItem() || !p.getMainHandItem().isEmpty())return;
        float t=Mth.clamp(age-p.tickCount,0,1);
        float s=a.length(t),wind=a.wind(t),cut=a.cut(t),dash=a.dash(t);
        boolean wire=a.kind==2;
        for(int side=-1;side<=1;side+=2){
            boolean main=(side==1)==(p.getMainArm()==HumanoidArm.RIGHT);
            if(!main && !p.getOffhandItem().isEmpty())continue;
            boolean lead=a.lead(main) || !p.getOffhandItem().isEmpty();
            var arm=side>0?model.rightArm:model.leftArm;
            float strike=cut*(lead?1:wire?.51f:.09f);
            float draw=wind*(lead?1:.22f)+a.power()*(lead?.1f:.94f);
            float release=Animation.pulse((a.phase(t)-.36f)/.64f,.39f)*(lead?1:.22f);
            float raise=(wire?.87f:a.kind==3?.95f:.53f)+.035f*Mth.sin(age*.16f+side)+strike*(wire?.88f:1.04f)
                        +.36f*draw-.26f*release+dash*.84f;
            float sweep=(wire?.26f:.13f)-draw*.54f+strike*(wire?.73f:a.kind==3?.25f:.63f)+.30f*release;
            // Keep a fraction of vanilla locomotion. Handedness mirrors the strike.
            float blend=s*(.76f+.24f*cut);
            arm.xRot=Mth.lerp(blend,arm.xRot,-raise+model.head.xRot*.43f);
            arm.yRot=Mth.lerp(blend,arm.yRot,-side*sweep);
            arm.zRot=Mth.lerp(blend,arm.zRot,side*(.14f+draw*.38f+.21f*dash-.24f*strike+.18f*release+.16f*Mth.sin(s*Mth.PI)));
            (side>0?model.rightSleeve:model.leftSleeve).copyFrom(arm);
        }
    }
    private static void send(int op){PacketDistributor.sendToServer(new Arms.Input(op));}
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        scene();
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.isPaused())return;
        clock++;
        views.values().removeIf(a->{
            a.old=a.extension;
            if(clock>a.expiry)a.deployed=false;
            a.extension=Math.clamp(a.extension+(a.deployed?.16f:-.16f),0,1);
            return a.old==0 && !a.deployed;
        });
        var a=local();
        if(a!=null && (!mc.player.isAlive() || Client.profile==null || Client.profile.jam()>0
            || a.kind!=Client.profile.arms() || !mc.player.getMainHandItem().isEmpty()))a.deployed=false;
        if(charging){
            boolean cancel=mc.screen!=null || a==null || !a.deployed || !mc.isWindowActive() || mc.player.isUsingItem();
            if(cancel || !mc.options.keyAttack.isDown()){
                send(cancel?Arms.CANCEL:Arms.HIT);
                charging=false;
            }
        }
        while(dash.consumeClick())if(!Wheel.conflict(dash))Wheel.run("dash");
    }
    static boolean raging(){return rageUntil>clock;}
    static int dashLeft(){var a=local();return a==null?0:Math.max(0,a.dashUntil-clock);}
    static void activate(boolean special){send(special?Arms.DASH:Arms.TOGGLE);}
    @SubscribeEvent public static void click(InputEvent.InteractionKeyMappingTriggered event){

        var a=local();
        if(a==null || !a.deployed || !Minecraft.getInstance().player.getMainHandItem().isEmpty())return;
        if(event.isUseItem() && a.kind!=2){
            if(event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
            event.setSwingHand(false);
            event.setCanceled(true);
            Wheel.run("dash");
            return;
        }
        if(!event.isAttack())return;
        if(a.kind!=3 && (charging || Minecraft.getInstance().player.isShiftKeyDown())){
            event.setSwingHand(false);
            event.setCanceled(true);
            if(!charging){send(Arms.CHARGE);charging=true;}
            return;
        }
        if(a.kind==3){
            var hit=Minecraft.getInstance().hitResult;
            if(!charging && hit!=null && hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK)return;
            event.setSwingHand(false);
            event.setCanceled(true);
            if(!charging){send(Arms.CHARGE);charging=true;}
            return;
        }
        event.setSwingHand(false);
        event.setCanceled(true);
        if(nextAttack<=clock){send(Arms.HIT);nextAttack=clock+4;}
    }

    private static Component hint(int kind){
        if(kind==3)return Component.translatable("sv.arms.gorilla",Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage());
        return kind==1?Component.translatable("sv.arms.blade",Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage()):
                      Component.translatable("sv.arms.wire");
    }

    // Brief deployment instructions, then an unobtrusive cooldown in the free
    // space to the right of the hotbar. Dash time follows the server packet.
    static int berserkRemaining(){return Math.max(rageUntil,rechargeUntil)-clock;}
    @SubscribeEvent public static void berserk(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.screen!=null || mc.options.hideGui || !mc.player.isAlive() || mc.player.isSpectator())return;
        int left=berserkRemaining();
        if(left<=0)return;
        var g=event.getGuiGraphics();
        int w=g.guiWidth(),h=g.guiHeight(),x=w/2-57;
        boolean hot=rageUntil>clock;
        int accent=hot?0xffff5140:0xff56e5ff;
        if(hot && Visual.strength>0){
            int tint=((int)(Visual.strength*(65+23*Math.sin(net.minecraft.Util.getMillis()*.013)))<<24)|0xef140a;
            g.fillGradient(0,0,w,h/5,tint,0x00ef140a);
            g.fillGradient(0,h*4/5,w,h,0x00ef140a,tint);
        }
        Hud.panel(g,x,6,114,19,accent,true);
        Hud.text(g,mc.font,Component.translatable(hot?"sv.berserk":"sv.berserk.wait").getString(),x+5,9,73,accent,false);
        Hud.text(g,mc.font,CyberScreen.seconds(left),x+109,9,28,accent,true);
        float fill=Mth.clamp(left/(float)maximum,0,1);
        Hud.gauge(g,x+5,19,104,14,hot?fill:1-fill,accent);
    }
    @SubscribeEvent public static void overlay(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        var a=local();
        if(a==null || !a.deployed || mc.screen!=null || mc.options.hideGui ||
           mc.player.isSpectator() || Client.profile==null || Client.profile.jam()>0)return;
        var g=event.getGuiGraphics();
        boolean blades=a.kind!=2;
        int accent=0xff55eff9,coral=0xffff585b;
        int left=a.dashUntil-clock;
        if(blades && left>0){
            int x=g.guiWidth()-57,y=g.guiHeight()-25;
            if(x>g.guiWidth()/2+92){
                Hud.panel(g,x,y,51,20,coral,true);
                Hud.text(g,mc.font,Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage().getString(),x+5,y+3,18,coral,false);
                Hud.text(g,mc.font,CyberScreen.seconds(left),x+45,y+3,21,accent,true);
                Hud.gauge(g,x+5,y+13,40,8,Math.max(0,1-left/(float)(a.kind==3?CombatConfig.slamDelay.get():Tuning.arm(Client.profile.mask(),false).dashDelay())),accent);
            }
        }
        int remaining=hintUntil-clock;
        if(a.holding){
            int x=g.guiWidth()/2-35,y=g.guiHeight()/2+22;
            Hud.panel(g,x,y,70,17,coral,false);
            Hud.text(g,mc.font,Component.translatable("sv.arms.power").getString(),x+4,y+2,61,accent,false);
            Hud.gauge(g,x+4,y+12,62,10,a.power(),a.power()>=1?coral:accent);
            return;
        }
        if(remaining<=0 || (left>0 && blades) || EyeClient.active)return;
        String hint=hint(a.kind).getString();
        int w=Math.min(g.guiWidth()-14,mc.font.width(hint)+28);
        int x=(g.guiWidth()-w)/2,y=PhysiologyClient.hintTop(mc.player.level().getGameTime());
        Hud.panel(g,x,y,w,16,coral,false);
        for(int i=0;i<6;i++){
            int u=x+6+i,v=y+10-i;
            if(blades){
                g.fill(u,v,u+2,v+2,coral);
                g.fill(u+4,v,u+6,v+2,coral);
            }else{
                g.fill(u,v,u+2,v+2,coral);
                g.fill(u+5,y+5+i,u+7,y+7+i,coral);
            }
        }
        Hud.text(g,mc.font,hint,x+21,y+4,w-27,accent,false);
        g.fill(x+4,y+15,x+4+(w-8)*remaining/40,y+16,coral);
    }

    @SubscribeEvent public static void hand(RenderHandEvent event){
        var a=local();
        var p=Minecraft.getInstance().player;
        if(a==null || a.kind==0 || p.isInvisible() || !p.getMainHandItem().isEmpty())return;
        if(event.getHand()!=InteractionHand.MAIN_HAND)return;
        event.setCanceled(true);
        ArmMesh.first(event,a,p,clock);
    }
    @SubscribeEvent public static void body(RenderPlayerEvent.Post event){
        var p=event.getEntity();
        var a=views.get(p.getUUID());
        if(a==null || a.kind==0 || !p.isAlive() || p.isSpectator() || p.isSleeping() || p.isInvisible())return;
        ArmMesh.third(event,a,clock);
    }
}
