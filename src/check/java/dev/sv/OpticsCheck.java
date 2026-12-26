package dev.sv;

import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="sandevistan", value=Dist.CLIENT)
public class OpticsCheck {
    static boolean started;
    // Optional real game frames at one sample per tick. No screenshots in release builds.
    static int sequence;
    static void record(Minecraft mc){
        if(!Boolean.getBoolean("sv.capture"))return;
        if(t==190){
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.options.hideGui=true;
            mc.options.fov().set(30);
        }
        if(t==221)mc.options.hideGui=false;
        if(t==1183 || t==1282)mc.options.fov().set(41);
        if(t==1283)net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Arms.Input(Arms.HIT));
        if(t==1884)net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Arms.Input(Arms.HIT));
        if(t>=191 && t<=220 || t>=1160 && t<=1194 || t>=1253 && t<=1291 || t>=1864 && t<=1920){
            net.minecraft.client.Screenshot.grab(mc.gameDirectory,"take"+(sequence++)+".png",mc.getMainRenderTarget(),msg->{});
        }
    }
    static final net.minecraft.core.BlockPos pos=new net.minecraft.core.BlockPos(0,120,2);
    static int timeout,t,last;
    private record ThermalSample(int tick,double heat,double cooling,double gain) {}
    private static ThermalSample beforeRestart;
    static final boolean audioTest=Boolean.getBoolean("sv.audio");
    static net.minecraft.client.resources.sounds.SoundInstance hum;
    static final java.util.Set<String> heard=new java.util.TreeSet<>();
    static final java.util.List<String> audition=new java.util.ArrayList<>();
    static final net.minecraft.client.sounds.SoundEventListener listener=(sound,definition,range)->{
        if(sound.getLocation().getNamespace().equals("sandevistan")){
            heard.add(sound.getLocation().getPath());
            if(sound.isLooping()){
                check(sound.getLocation().equals(Sv.id("hum")),"only hum loops");
                hum=sound;
            }
        }
    };
    static void audio(Minecraft mc){
        var manager=mc.getSoundManager();
        if(t==2){
            manager.addListener(listener);
            double volume=Settings.volume.get();
            try{
                Settings.volume.set(0.0);
                check(Client.play("zoom")==null,"local mute");
                var p=mc.player;
                manager.play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(Sv.sounds.get("cut").get(),
                    net.minecraft.sounds.SoundSource.PLAYERS,.2f,1,p.getRandom(),p.getX(),p.getEyeY(),p.getZ()));
                check(!heard.contains("cut"),"spatial mute");
            }finally{Settings.volume.set(volume);}
            audition.addAll(Sv.sounds.keySet());
            audition.add("install");
            for(String key:audition){
                var event=manager.getSoundEvent(Sv.id(key));
                check(event!=null && event.getWeight()>0,"registered sound "+key);
            }
        }
        if(t==2264){
            check(hum!=null && !manager.isActive(hum),"no Sandevistan loop after shutdown");
            System.out.println("SV audio from gameplay "+heard);
            audition.removeAll(heard);
            System.out.println("SV isolated audio "+audition);
        }
        if(t<2264 || t%12!=8)return;
        int n=(t-2264)/12;
        if(n<audition.size()){
            String key=audition.get(n);
            var p=mc.player;
            var sound=key.equals("install")?Clinic.INSTALL.get():Sv.sounds.get(key).get();
            manager.play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(sound,
                net.minecraft.sounds.SoundSource.PLAYERS,.11f,1,p.getRandom(),p.getX(),p.getEyeY(),p.getZ()));
        }else{
            check(heard.containsAll(Sv.sounds.keySet()) && heard.contains("install"),"all events heard by sound engine "+heard.size());
            manager.removeListener(listener);
            System.out.println("SV INTEGRATED PASS");
            mc.stop();
        }
    }
    static int scanA,scanB,drop;
    static final net.minecraft.core.BlockPos shutter=new net.minecraft.core.BlockPos(4,121,2);
    static void hold(CyberScreen s,int x,int y){
        check(s.mouseClicked(s.screenX(x),s.screenY(y),0),"press skill");
        s.advanceHold(net.minecraft.Util.getMillis()+550,true);
        s.advanceHold(net.minecraft.Util.getMillis()+850,true);
        s.mouseReleased(s.screenX(x),s.screenY(y),0);
    }
    static void click(CyberScreen s,int x,int y){
        if(!s.mouseClicked(s.screenX(x),s.screenY(y),0))throw new AssertionError("button "+x+","+y);
        s.mouseReleased(s.screenX(x),s.screenY(y),0);
    }
    static void serviceClick(Minecraft mc,int x,int y){
        var screen=(PracticeScreen)mc.screen;
        float scale=Math.min(screen.width/420f,screen.height/232f);
        check(screen.mouseClicked(screen.width*.5+(x-210)*scale,screen.height*.5+(y-116)*scale,0),"service click "+x+"/"+y);
    }
    static void grab(Minecraft mc,String name){
        System.out.println("SV FPS "+name+" "+mc.getFps());
        net.minecraft.client.Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),msg->{});
    }
    static void check(boolean ok,String name){
        if(!ok)throw new AssertionError("SV FAIL "+name+" t="+t+" frame="+Client.frame+" profile="+Client.profile);
        System.out.println("SV PASS "+name);
    }
    static void key(){KeyMapping.click(Client.toggle.getKey());}
    static void checkTips(Minecraft mc){
        for(var item:java.util.List.of(Sv.IMPLANT,Sv.EYES,Sv.DECK,Sv.BLADES,Sv.WIRE,Sv.SPRINGS,Sv.RUNNERS,Sv.DAMPERS)){
            var brief=new ArrayList<Component>();
            var full=new ArrayList<Component>();
            Tips.append(item.get(),brief,false);
            Tips.append(item.get(),full,true);
            var label=item.get().getDescriptionId();
            check(brief.size()>=4 && full.size()>brief.size()
                && !item.get().getDescription().getString().equals(label)
                && java.util.stream.Stream.concat(brief.stream(),full.stream()).map(Component::getString)
                    .noneMatch(s->s.isBlank() || s.contains("tip.sandevistan.") || s.contains("deck.name") || s.contains("%s")),
                "translated tooltip "+label);
            check(mc.getItemRenderer().getModel(item.get().getDefaultInstance(),null,null,0)!=mc.getModelManager().getMissingModel(),
                "baked model "+label);
        }
        check(Tips.summary(Sv.SPRINGS.get()).contains(LegStats.of(Client.profile.mask()).reduction()+"%"),
            "fall reduction tooltip tracks skill");
    }
    @SubscribeEvent public static void profile(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre e){
        if(t>=1630 && t<=1636){
            var player=e.getEntity();
            player.yHeadRot=player.yHeadRotO=player.yBodyRot+55;
        }
    }
    static boolean capturedTip,capturedDeck;
    @SubscribeEvent public static void onGui(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event){
        if((t>=23 && t<=30 && !capturedDeck)||t==32){
            var mc=Minecraft.getInstance();
            var g=event.getGuiGraphics();
            int w=g.guiWidth(),h=g.guiHeight();
            float size=Math.min(w/4f,h*.8f)/16;
            g.fill(0,0,w,h,0xff101621);
            int i=0;
            for(var item:t==32?java.util.List.of(Sv.SPRINGS,Sv.RUNNERS,Sv.SIGNAL_JACKET,Sv.RIOT_JACKET):java.util.List.of(Sv.IMPLANT,Sv.BLADES,Sv.WIRE,Sv.EYES)){
                g.pose().pushPose();
                g.pose().translate(w*(.125f+i++*.25f)-size*8,h*.5f-size*8,0);
                g.pose().scale(size,size,1);
                g.renderItem(item.get().getDefaultInstance(),0,0);
                g.pose().popPose();
            }
            g.flush();
            grab(mc,t==32?"legsGear":"gear");
            capturedDeck=true;
        }
        if(t<1199 || t>1213 || capturedTip)return;
        var mc=Minecraft.getInstance();
        var g=event.getGuiGraphics();
        var stack=Sv.SPRINGS.get().getDefaultInstance();
        var lines=new ArrayList<Component>();
        lines.add(stack.getHoverName().copy().withColor(0x52fad6));
        Tips.append(stack.getItem(),lines,true);
        int x=Math.max(42,(g.guiWidth()-lines.stream().mapToInt(line->mc.font.width(line)).max().orElse(0))/2);
        int y=g.guiHeight()/2-lines.size()*5;
        g.renderItem(stack,x-25,y);
        g.renderComponentTooltip(mc.font,lines,x,y+12,stack);
        g.flush();
        grab(mc,"tooltip");
        capturedTip=true;
    }
    @SubscribeEvent public static void onFrame(ClientTickEvent.Post e) {
        Minecraft mc=Minecraft.getInstance();
        if(started){
            if(++timeout>(audioTest?3000:2600)){System.out.println("SV TIMEOUT");mc.stop();return;}
            if(mc.player==null || mc.level==null || mc.getSingleplayerServer()==null)return;
            if(t==0 && mc.screen!=null)return;
            var server=mc.getSingleplayerServer();
            var id=mc.player.getUUID();
            // Wait for the initial teleport, XP award and terrain before timing GUI input.
            if(t==6 && (mc.player.totalExperience!=1987 || mc.screen!=null ||
                mc.level.getBlockState(pos).getBlock()!=Clinic.COUCH.get()))return;
            if(t==6 && Boolean.getBoolean("sv.arms36")){
                if(mc.player.tickCount<80)return;
                server.submit(()->CombatCheck.techniques(server.getPlayerList().getPlayer(id))).join();
                System.out.println("SV TECHNIQUES PASS");
                mc.stop();return;
            }
            if(t>=6 && Boolean.getBoolean("sv.corp")){
                if(t==6){t=10;server.submit(()->CorpCheck.start(server.getPlayerList().getPlayer(id))).join();mc.options.hideGui=true;}
                if(++t==47)grab(mc,"hub");
                if(t==55)server.submit(()->CorpCheck.models(server.getPlayerList().getPlayer(id))).join();
                if(t==90){
                    check(mc.level.getEntitiesOfClass(Agent.class,mc.player.getBoundingBox().inflate(10)).size()==4,"four agent types");
                    grab(mc,"agents");
                    server.submit(()->server.getPlayerList().getPlayer(id).teleportTo(server.overworld(),44,120,33,180,5)).join();
                }
                if(t==96)grab(mc,"agentsRear");
                if(t==102)server.submit(()->{var p=server.getPlayerList().getPlayer(id);p.teleportTo(p.serverLevel(),44,120,21,0,5);CorpCheck.attack(p);}).join();
                if(t==237){
                    server.submit(()->CorpCheck.checkIce(server.getPlayerList().getPlayer(id))).join();
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    mc.options.fov().set(32);
                }
                if(t>=240 && t<400){
                    int index=(t-240)/20;
                    if(t%20==0)server.submit(()->CorpCheck.spine(server.getPlayerList().getPlayer(id),index)).join();
                    if(t%20==16){
                        check(Client.gear(mc.player)>>>8==Math.min(index+1,6),"spine appearance "+index);
                        grab(mc,"spine"+index);
                    }
                }
                if(t==401){
                    System.out.println("SV CORP PASS");mc.stop();
                }
                return;
            }
            if(t==6 && Boolean.getBoolean("sv.ripperOnly") && !audioTest){
                server.submit(()->{
                    var who=server.getPlayerList().getPlayer(id);
                    var l=who.serverLevel();
                    for(int x=20;x<=30;x++)for(int z=-12;z<=12;z++)
                        l.setBlock(new net.minecraft.core.BlockPos(x,119,z),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
                    who.teleportTo(l,25.5,120,.5,0,0);
                    var d=Sv.data(who);
                    for(var item:new net.minecraft.world.item.Item[]{Sv.EYES.get(),Sv.SPRINGS.get(),Sv.BIOMONITOR.get()}){
                        for(var slot:BodySlot.values())for(int k=1;k<=slot.size();k++)
                            if(slot.item(k)==item)d.put("slot_"+slot.id(),item.getDefaultInstance().save(who.registryAccess()));
                    }
                    Progress.buy(who,Skill.HEADROOM);
                    Sv.user(who).menu.sync(who,false,false);
                }).join();
                t=2112;
            }
            t++;
            if(audioTest)audio(mc);
            record(mc);
            if(t==5){
                server.execute(()->{
                    var player=server.getPlayerList().getPlayer(id);
                    var dispatcher=server.getCommands().getDispatcher();
                    var src=player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
                    var saved=Sv.data(player).copy();
                    try {
                        check(dispatcher.parse("sv level 10",src.withPermission(0)).getReader().canRead(),"deny non-op");
                        for(String command:new String[]{"sv status","sv level 10","sv xp 30 @s","sv points 7","sv heat 95","sv kit"})
                            check(dispatcher.execute(command,src)==1,command);
                        check(Progress.level(player)==11 && Progress.points(player)==18 && Progress.xp(player)==0
                            && Sv.user(player).cycle.heat==95 && BodySlot.SPINE.count(player)==1
                            && player.getInventory().contains(Clinic.COUCH_ITEM.get().getDefaultInstance()),"command results");
                        dispatcher.execute("sv cool",src);
                        check(Sv.user(player).cycle.heat==0,"cool");
                        var legacy=Sv.DAMPERS.get().getDefaultInstance();
                        var serial=Component.literal("Legacy-217");
                        legacy.set(DataComponents.CUSTOM_NAME,serial);
                        Sv.data(player).put("slot_legs",legacy.save(player.registryAccess()));
                        BodySlot.migrateLegs(player);
                        BodySlot.migrateLegs(player);
                        var migrated=ItemStack.parseOptional(player.registryAccess(),Sv.data(player).getCompound("slot_legs"));
                        check(BodySlot.LEGS.kind(player)==1 && migrated.is(Sv.SPRINGS.get()) && migrated.getCount()==1
                            && serial.equals(migrated.get(DataComponents.CUSTOM_NAME)),"legacy leg slot migration preserves components");
                        player.getInventory().clearContent();
                        player.inventoryMenu.sendAllDataToRemote();
                        player.getPersistentData().put(Sv.DATA,saved);
                    } catch(com.mojang.brigadier.exceptions.CommandSyntaxException ex){throw new AssertionError(ex);}
                    var level=player.serverLevel();
                    for(int i=-5;i<=5;i++)for(int j=-4;j<=6;j++)
                        level.setBlock(new net.minecraft.core.BlockPos(i,119,j),net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState(),2);
                    var foot=Clinic.COUCH.get().defaultBlockState().setValue(Clinic.Couch.FACING,net.minecraft.core.Direction.EAST);
                    level.setBlock(pos,foot,26);
                    Clinic.COUCH.get().setPlacedBy(level,pos,foot,player,Clinic.COUCH_ITEM.get().getDefaultInstance());
                    player.teleportTo(level,0.3,120,-.3,-13,17);
                    player.getInventory().setItem(1,Sv.IMPLANT.get().getDefaultInstance());
                    player.getInventory().setItem(2,Sv.IMPLANT.get().getDefaultInstance());
                    player.getInventory().setItem(3,Sv.EYES.get().getDefaultInstance());
                    player.getInventory().setItem(4,Sv.EYES.get().getDefaultInstance());
                    player.giveExperiencePoints(1987);
                });
            }
            var p=Client.profile;
            var f=Client.frame;
            if(f.state()!=last){last=f.state();System.out.println("SV STATE "+last+" HEAT "+f.heat()+" tick "+t);}
            // Keep the scripted line of sight on the stationary husk while the upload completes.
            if(t>=1298 && t<=1345){mc.player.setYRot(0);mc.player.setXRot(0);}
            switch(t){
                case 2 -> {
                    check(!Wheel.longPress(249,250) && Wheel.longPress(250,250),"wheel threshold");
                    check(Wheel.sector(0,0,2)==-1 && Wheel.sector(0,-40,2)==0 && Wheel.sector(0,40,2)==1,"wheel cancel and sectors");
                    check(EyeClient.mark.getDefaultKey().getValue()==-1 && Wheel.one.getDefaultKey().getValue()==-1 &&
                        Wheel.two.getDefaultKey().getValue()==-1,"optional keys unassigned");
                    EyeClient.mark.setKey(Wheel.other.getKey());
                    check(Wheel.conflict(EyeClient.mark) && !Wheel.conflict(Wheel.other),"legacy B conflict");
                    var input=com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM;
                    EyeClient.mark.setKey(input.getOrCreate(77));
                    EyeClient.night.setKey(input.getOrCreate(78));
                    check(LegClient.key.getDefaultKey().getValue()==90,"dedicated Z for legs");
                    LegClient.key.setKey(input.getOrCreate(90));
                    DeckClient.next.setKey(input.getOrCreate(72));
                    DeckClient.upload.setKey(input.getOrCreate(74));
                    KeyMapping.resetMapping();
                    check(!Wheel.conflict(EyeClient.mark) && EyeClient.mark.getKey().getValue()==77,"custom mark binding");
                }
                case 33 -> {grab(mc,"couch");KeyMapping.click(Client.menu.getKey());}
                case 44 -> {
                    check(mc.screen instanceof CyberScreen && !p.clinic() && p.level()==10 && p.points()==10 && mc.player.totalExperience==1987,"K and cyber XP");
                    Client.action(Surgery.INSTALL);Client.action(Surgery.EYE_INSTALL);
                }
                case 51 -> {check(!p.installed() && !p.eyes(),"readonly");mc.screen.onClose();}
                case 58 -> {
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false);
                    var result=mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
                    System.out.println("SV COUCH "+result);
                }
                case 72 -> {
                    check(mc.screen instanceof CyberScreen && p.clinic() && p.available()==2,"right-click");
                    click((CyberScreen)mc.screen,304,175);
                    Client.action(Surgery.INSTALL);
                }
                case 84 -> {
                    check(p.installed() && p.available()==1,"install once");
                    click((CyberScreen)mc.screen,304,175);
                }
                case 92 -> {
                    check(p.installed() && p.available()==1,"replace");
                    click((CyberScreen)mc.screen,374,175);
                }
                case 101 -> {
                    check(!p.installed() && p.available()==2,"remove");
                    click((CyberScreen)mc.screen,304,175);
                }
                case 115 -> grab(mc,"operation");
                case 117 -> click((CyberScreen)mc.screen,185,113);
                case 135 -> grab(mc,"implant");
                case 141 -> click((CyberScreen)mc.screen,260,14);
                case 143 -> {
                    var screen=(CyberScreen)mc.screen;
                    click(screen,41,169);
                    check(!screen.mouseClicked(screen.screenX(330),screen.screenY(196),0),"no purchase button");
                    screen.mouseClicked(screen.screenX(41),screen.screenY(169),0);
                    screen.mouseDragged(screen.screenX(91),screen.screenY(169),0,50,0);
                    screen.mouseMoved(screen.screenX(41),screen.screenY(169));
                    screen.advanceHold(net.minecraft.Util.getMillis()+650,true);
                    screen.mouseReleased(screen.screenX(41),screen.screenY(169),0);
                }
                case 148 -> {
                    check(p.mask().isEmpty() && p.points()==10,"tap and pointer exit cancel skill purchase");
                    var screen=(CyberScreen)mc.screen;
                    check(screen.mouseClicked(screen.screenX(41),screen.screenY(169),0),"start skill hold");
                }
                case 153 -> {
                    grab(mc,"skillCharge");
                    var screen=(CyberScreen)mc.screen;
                    // The test window may be in the background. Exercise loss of focus and
                    // a full uninterrupted press using the same clock as the other two trees.
                    screen.advanceHold(net.minecraft.Util.getMillis()+700,false);
                    screen.mouseReleased(screen.screenX(41),screen.screenY(169),0);
                }
                case 157 -> {
                    check(p.mask().isEmpty() && p.points()==10,"focus loss cancels early press");
                    hold((CyberScreen)mc.screen,41,169);
                }
                case 163 -> {
                    var screen=(CyberScreen)mc.screen;
                    screen.mouseReleased(screen.screenX(41),screen.screenY(169),0);
                    grab(mc,"skillUnlocked");
                }
                case 167 -> {
                    check(p.mask().equals(Skill.legacy(1)) && p.points()==9 && p.stats().duration()==240,"skill once");
                    var screen=(CyberScreen)mc.screen;
                    click(screen,41,129);
                }
                case 179 -> grab(mc,"skills");
                case 186 -> {
                    var screen=(CyberScreen)mc.screen;
                    check(screen.mouseScrolled(screen.screenX(100),screen.screenY(111),0,1),"tree zoom");
                    screen.onClose();
                }
                case 195 -> key();
                case 209 -> {check(ActivationClip.playing(),"activation sequence");grab(mc,"activation");}
                case 203 -> {mc.options.fov().set(30);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);}
                case 216 -> grab(mc,"spine");
                case 221 -> {mc.options.fov().set(70);mc.options.setCameraType(CameraType.FIRST_PERSON);}
                case 242 -> {check(!ActivationClip.playing(),"activation ends");Settings.intro.set(false);check(f.state()==1 && f.heat()>.1,"active");key();}
                case 255 -> {check(f.state()==3 && f.heat()>0,"warm");key();}
                case 268 -> {check(!ActivationClip.playing(),"activation disabled");Settings.intro.set(true);check(f.state()==1 && f.heat()>.15 && f.remaining()<220,"restart");}
                case 290 -> EchoCheck.run(mc);
                case 291 -> {
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    mc.options.keyLeft.setDown(true);
                }
                case 307 -> {check(Visual.visibleToCamera(mc.player,mc),"rear camera");grab(mc,"echo");}
                case 310 -> {mc.options.keyLeft.setDown(false);mc.options.setCameraType(CameraType.FIRST_PERSON);}
                case 312 -> mc.options.keyRight.setDown(true);
                case 321 -> {check(!Visual.visibleToCamera(mc.player,mc),"clear first person");grab(mc,"first");}
                case 322 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                case 330 -> {check(Visual.visibleToCamera(mc.player,mc),"front camera");grab(mc,"front");}
                case 332 -> {mc.options.keyRight.setDown(false);mc.options.setCameraType(CameraType.FIRST_PERSON);}
                case 420 -> grab(mc,"heat");
                case 483 -> {check(f.state()==2 && f.lock()>0,"overload");key();}
                case 495 -> check(f.state()==2,"lock");
                case 642 -> {
                    check(f.state()==3 && f.heat()>0,"lock ends");
                    beforeRestart=server.submit(()->{
                        var player=server.getPlayerList().getPlayer(id);
                        var cycle=Sv.user(player).cycle;
                        return new ThermalSample(server.getTickCount(),cycle.heat,100.0/cycle.total,
                            Chrome.stats(player).gain()/20);
                    }).join();
                    key();
                }
                case 656 -> {
                    // Bound both cooling during input latency and heating after activation in server time.
                    boolean retained=server.submit(()->{
                        var cycle=Sv.user(server.getPlayerList().getPlayer(id)).cycle;
                        var start=beforeRestart;
                        int ticks=server.getTickCount()-start.tick()+1;
                        double min=start.heat()-ticks*start.cooling();
                        double maxGain=ticks*start.gain();
                        return cycle.running && min>maxGain && cycle.heat>=min && cycle.heat<=start.heat()+maxGain;
                    }).join();
                    check(f.state()==1 && f.heat()>0 && retained,"post-overheat restart");
                    key();
                    server.execute(()->{
                        var player=server.getPlayerList().getPlayer(id);
                        player.teleportTo(player.serverLevel(),.3,120,-.3,-13,17);
                        Progress.addPoints(player,10);
                    });
                }
                case 678 -> {
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false);
                    mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
                }
                case 695 -> {check(p.clinic()&&p.lenses()==2,"lens inventory");click((CyberScreen)mc.screen,84,78);}
                case 705 -> click((CyberScreen)mc.screen,304,175);
                case 719 -> {check(p.eyes()&&p.lenses()==1&&p.installed(),"dual implants");click((CyberScreen)mc.screen,304,175);}
                case 731 -> {check(p.eyes()&&p.lenses()==1,"eye swap");click((CyberScreen)mc.screen,374,175);}
                case 745 -> {check(!p.eyes()&&p.lenses()==2&&p.installed(),"eye extraction");click((CyberScreen)mc.screen,304,175);}
                case 780 -> grab(mc,"eyes");
                case 782 -> click((CyberScreen)mc.screen,260,14);
                case 792 -> hold((CyberScreen)mc.screen,70,169);
                case 801 -> {check(Skill.RANGE.owned(p.mask()),"eye skill");Client.action(Skill.FOCUS.ordinal());}
                case 809 -> Client.action(Skill.ZOOM.ordinal());
                case 817 -> Client.action(Skill.NIGHT.ordinal());
                case 825 -> Client.action(Skill.TRACK.ordinal());
                case 833 -> Client.action(Skill.ORE.ordinal());
                case 866 -> {
                    check(EyeStats.of(p.mask()).tier()==3&&EyeStats.of(p.mask()).ore()&&p.points()==7,"all eye skills");
                    grab(mc,"eyeTree");mc.screen.onClose();
                    server.execute(()->{
                        var pl=server.getPlayerList().getPlayer(id);
                        var world=pl.serverLevel();
                        pl.teleportTo(world,.5,120,-.5,0,0);
                        pl.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,Sv.SMOKE_SHADES.get().getDefaultInstance());
                        pl.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,Sv.SIGNAL_JACKET.get().getDefaultInstance());
                        var zombie=new net.minecraft.world.entity.monster.Husk(net.minecraft.world.entity.EntityType.HUSK,world);
                        zombie.setNoAi(true);zombie.moveTo(.5,120,5.5,0,0);
                        zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,300));
                        world.addFreshEntity(zombie);
                        world.setBlock(new net.minecraft.core.BlockPos(-2,121,4),net.minecraft.world.level.block.Blocks.DIAMOND_ORE.defaultBlockState(),3);
                    });
                }
                case 875 -> KeyMapping.click(Wheel.other.getKey());
                case 878 -> check(!EyeClient.active && EyeClient.tagged==null,"B does not enable scanner");
                case 880 -> KeyMapping.click(EyeClient.toggle.getKey());
                case 901 -> KeyMapping.click(Wheel.other.getKey());
                case 906 -> {
                    check(EyeClient.active && EyeClient.tagged==null,"B does not mark while scanning");
                    check(EyeClient.locked()&&EyeClient.target.entity()>=0&&!EyeClient.target.effects().isEmpty(),"mob scan");
                    check(mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(Sv.SMOKE_SHADES.get())
                        && mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Sv.SIGNAL_JACKET.get()),"scanner with shades and jacket");
                    KeyMapping.click(EyeClient.mark.getKey());KeyMapping.click(EyeClient.night.getKey());
                }
                case 925 -> {
                    check(EyeClient.nightOn,"night");
                    check(EyeClient.tagged!=null,"target mark");
                    check(!EyeClient.enemies.isEmpty(),"hostiles");
                    check(EyeClient.ores.contains(new net.minecraft.core.BlockPos(-2,121,4)),"exposed ore");
                    grab(mc,"mob");
                    server.execute(()->server.getPlayerList().getPlayer(id).serverLevel().setBlock(new net.minecraft.core.BlockPos(0,121,3),net.minecraft.world.level.block.Blocks.IRON_ORE.defaultBlockState(),3));
                }
                case 927 -> {
                    var normal=new net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent(0,1,false,false,false,0,0);
                    EyeClient.scroll(normal);
                    check(EyeClient.zoom==1 && EyeClient.factor()==1 && !normal.isCanceled(),"hotbar wheel when not holding C");
                    EyeClient.zoomKey.setDown(true);
                }
                case 932 -> {
                    check(EyeClient.zoom==2 && EyeClient.factor()>1 && EyeClient.factor()<2,"smooth optical entry");
                    var scroll=new net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent(0,1,false,false,false,0,0);
                    EyeClient.scroll(scroll);
                    check(EyeClient.zoom==3 && scroll.isCanceled(),"zoom wheel consumed with C");
                }
                case 942 -> {
                    check(EyeClient.factor()>2.9,"3x with shades");
                    grab(mc,"zoom");EyeClient.zoomKey.setDown(false);
                }
                case 946 -> {
                    var normal=new net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent(0,-1,false,false,false,0,0);
                    EyeClient.scroll(normal);
                    check(!normal.isCanceled() && EyeClient.zoom==1 && EyeClient.factor()>1 && EyeClient.factor()<2,"smooth release, wheel restored");
                }
                case 960 -> {
                    check(EyeClient.factor()==1,"full FOV restored");
                    check(EyeClient.locked()&&EyeClient.target.entity()==-1,"block scan");
                    grab(mc,"block");KeyMapping.click(EyeClient.toggle.getKey());
                }
                case 977 -> {
                    check(!EyeClient.active && !EyeClient.nightOn && EyeClient.tagged==null,"optics reset");
                    server.execute(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        // Keep the combat render fixture below the fault threshold. EdgeCheck covers untrained overload.
                        Progress.addLevels(who,50);
                        for(var skill:new Skill[]{Skill.HEADROOM,Skill.COMPOSURE,Skill.CONDITIONING,Skill.INTEGRATION})
                            check(Progress.buy(who,skill),"combat fixture training "+skill.id());
                        int idx=9;
                        for(var item:java.util.List.of(Sv.DECK,Sv.BLADES,Sv.WIRE,Sv.SPRINGS,Sv.RUNNERS))
                            who.getInventory().setItem(idx++,item.get().getDefaultInstance());
                        who.teleportTo(who.serverLevel(),.3,120,-.3,-13,17);
                    });
                }
                case 995,1215,1356 -> {
                    var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false);
                    mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
                }
                case 1001 -> click((CyberScreen)mc.screen,186,37);
                case 1006 -> {grab(mc,"organics");click((CyberScreen)mc.screen,186,37);}
                case 1010 -> click((CyberScreen)mc.screen,191,72);
                case 1020 -> {grab(mc,"conflict");Client.action(Surgery.operation(BodySlot.DECK,1,Surgery.INSTALL));}
                case 1030 -> {
                    check(!p.deck()&&p.installed(),"mutual exclusion");
                    click((CyberScreen)mc.screen,185,113);
                    click((CyberScreen)mc.screen,374,175);
                }
                case 1042 -> {
                    check(!p.installed(),"OS extraction");
                    click((CyberScreen)mc.screen,191,72);click((CyberScreen)mc.screen,304,175);
                }
                case 1055 -> {
                    check(p.deck(),"deck installation");
                    check(p.inventory().getOrDefault(Rig.key(6),-1)==6,"starter chips synced");
                    click((CyberScreen)mc.screen,335,66);
                }
                case 1060 -> {
                    grab(mc,"rack");
                    click((CyberScreen)mc.screen,380,57);
                    click((CyberScreen)mc.screen,77,131);click((CyberScreen)mc.screen,304,175);
                }
                case 1070 -> {
                    check(p.arms()==1,"blades installed");
                    click((CyberScreen)mc.screen,185,165);click((CyberScreen)mc.screen,371,130);click((CyberScreen)mc.screen,304,175);
                }
                case 1082 -> {check(p.legs()==2,"runners installed"); click((CyberScreen)mc.screen,301,130);click((CyberScreen)mc.screen,304,175);}
                case 1095 -> {check(p.legs()==1,"leg swap");Client.action(Skill.IMPACT.ordinal());}
                case 1118 -> {grab(mc,"legs");click((CyberScreen)mc.screen,77,131);}
                case 1134 -> {grab(mc,"arms");click((CyberScreen)mc.screen,260,14);}
                case 1145 -> {grab(mc,"armTree");mc.screen.onClose();}
                case 1154 -> {
                    checkTips(mc);
                    server.execute(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        var fall=new net.neoforged.neoforge.event.entity.living.LivingFallEvent(who,14,1);
                        Legs.fall(fall);
                        check(fall.getDistance()==11,"spring fall allowance");
                        check(Math.abs(fall.getDamageMultiplier()-.2)<.001,"upgraded fall damping");
                        who.getInventory().selected=1;
                    });
                    mc.player.getInventory().selected=1;
                }
                case 1162 -> KeyMapping.click(ArmsClient.toggle.getKey());
                case 1166 -> grab(mc,"deploy");
                case 1178 -> {check(ArmsClient.deployed(1),"render blades");grab(mc,"blades");}
                case 1181 -> {mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Arms.Input(Arms.HIT));}
                case 1184 -> grab(mc,"strike");
                case 1187 -> grab(mc,"blades3");
                case 1190 -> {mc.options.fov().set(30);mc.options.hideGui=true;mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);}
                case 1194 -> grab(mc,"signalBack");
                case 1195 -> {mc.options.fov().set(70);mc.options.hideGui=false;
                    server.execute(()->server.getPlayerList().getPlayer(id).setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,Sv.RIOT_JACKET.get().getDefaultInstance()));
                    mc.options.setCameraType(CameraType.FIRST_PERSON);KeyMapping.click(ArmsClient.toggle.getKey());}
                case 1231 -> {click((CyberScreen)mc.screen,77,131);click((CyberScreen)mc.screen,336,130);click((CyberScreen)mc.screen,304,175);}
                case 1245 -> {check(p.arms()==2,"wire swap");mc.screen.onClose();}
                case 1255 -> KeyMapping.click(ArmsClient.toggle.getKey());
                case 1268 -> grab(mc,"wireIdle");
                case 1270 -> net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Arms.Input(Arms.HIT));
                case 1275 -> {check(ArmsClient.deployed(2),"render wire");grab(mc,"wire");}
                case 1280 -> {mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);}
                case 1281 -> mc.options.fov().set(53);
                case 1285 -> grab(mc,"wireReturn");
                case 1290 -> {
                    check(mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(Sv.RIOT_JACKET.get()),"feedback jacket and wire");
                    grab(mc,"wire3");
                }
                case 1292 -> {mc.options.fov().set(70);
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    KeyMapping.click(ArmsClient.toggle.getKey());
                    KeyMapping.click(EyeClient.toggle.getKey());
                    KeyMapping.click(DeckClient.next.getKey());
                    server.execute(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        who.serverLevel().removeBlock(new net.minecraft.core.BlockPos(0,121,3),false);
                        who.teleportTo(who.serverLevel(),.5,120,-.5,0,0);
                    });
                }
                case 1308 -> key();
                case 1316 -> {
                    check(mc.screen instanceof HackScreen && EyeClient.active && EyeClient.target!=null && EyeClient.locked(),"deck retains scanned mob");
                    grab(mc,"linkedMob");
                    mc.screen.onClose();
                }
                case 1320 -> KeyMapping.click(DeckClient.upload.getKey());
                case 1329 -> grab(mc,"deck");
                case 1345 -> {
                    check(DeckClient.status!=null && DeckClient.status.waiting()>0,"mob program cooldown");
                    KeyMapping.click(EyeClient.toggle.getKey());
                }
                case 1370 -> {
                    click((CyberScreen)mc.screen,185,165);
                    click((CyberScreen)mc.screen,301,130);
                }
                case 1376 -> {
                    check(p.legs()==1,"retained springs");
                    click((CyberScreen)mc.screen,260,14);
                    hold((CyberScreen)mc.screen,96,91);
                }
                case 1382 -> grab(mc,"springPurchase");
                case 1385 -> {
                    check(Skill.CUSHION.owned(p.mask()),"wide skill purchase from UI");
                    grab(mc,"legsTree");
                    click((CyberScreen)mc.screen,127,196);
                    click((CyberScreen)mc.screen,186,144);
                }
                case 1394 -> {grab(mc,"deckTree");mc.screen.onClose();}
                case 1395 -> KeyMapping.click(Wheel.other.getKey());
                case 1396 -> {check(LegClient.held==0,"B independent from legs");LegClient.key.setDown(true);}
                case 1418 -> {grab(mc,"charge");LegClient.key.setDown(false);}
                case 1426 -> {
                    check(capturedTip,"expanded tooltip rendered");
                    check(mc.player.getY()>122,"client Z jump");
                }
                case 1450 -> {
                    server.execute(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        var world=who.serverLevel();
                        who.teleportTo(world,4.5,120,.5,0,0);
                        var a=new net.minecraft.world.entity.monster.Husk(net.minecraft.world.entity.EntityType.HUSK,world);
                        a.setNoAi(true);a.moveTo(5.09,120,5.5,0,0);world.addFreshEntity(a);scanA=a.getId();
                        check(Scan.trace(who).entity()!=scanA,"soft lock does not grant combat hit");
                        var focus=new Scan.Focus();
                        check(Scan.acquire(who,focus).entity()==scanA,"soft acquisition off crosshair");
                        a.moveTo(3.0,120,5.5,0,0);
                        check(Scan.acquire(who,focus).entity()==scanA,"grace on loss");
                        a.moveTo(5.09,120,5.5,0,0);
                    });
                }
                case 1460 -> KeyMapping.click(EyeClient.toggle.getKey());
                case 1480 -> {
                    check(EyeClient.locked() && EyeClient.target.entity()==scanA,"client soft acquisition");
                    server.execute(()->{
                        var world=server.getPlayerList().getPlayer(id).serverLevel();
                        world.getEntity(scanA).moveTo(3.76,120,5.5,0,0);
                    });
                }
                case 1496 -> {
                    check(EyeClient.locked() && EyeClient.target.entity()==scanA,"wider retention for moving mob");
                    server.execute(()->{
                        var world=server.getPlayerList().getPlayer(id).serverLevel();
                        var b=new net.minecraft.world.entity.monster.Husk(net.minecraft.world.entity.EntityType.HUSK,world);
                        b.setNoAi(true);b.moveTo(4.5,120,4.5,0,0);world.addFreshEntity(b);scanB=b.getId();
                    });
                }
                case 1515 -> {
                    check(EyeClient.locked() && EyeClient.target.entity()==scanB,"direct target wins");
                    server.execute(()->{
                        var world=server.getPlayerList().getPlayer(id).serverLevel();
                        world.getEntity(scanA).discard();
                        world.setBlock(shutter,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
                    });
                }
                case 1534 -> {
                    check(EyeClient.locked() && EyeClient.target.entity()==-1 && EyeClient.target.pos().equals(shutter),
                        "wall cancels soft lock");
                    server.execute(()->{
                        var world=server.getPlayerList().getPlayer(id).serverLevel();
                        world.removeBlock(shutter,false);
                    });
                }
                case 1554 -> {
                    check(EyeClient.locked() && EyeClient.target.entity()==scanB,"reacquired after wall");
                    server.execute(()->server.getPlayerList().getPlayer(id).serverLevel().getEntity(scanB).moveTo(2.5,120,4.5,0,0));
                }
                case 1571 -> {
                    check(EyeClient.target==null || EyeClient.target.entity()!=scanB,"target expires after grace");
                    server.execute(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        var world=who.serverLevel();
                        world.getEntity(scanB).discard();
                        who.teleportTo(world,4.5,120,.5,0,19);
                        var stack=new ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE,7);
                        var loot=new net.minecraft.world.entity.item.ItemEntity(world,4.5,120.1,4.5,stack);
                        loot.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                        world.addFreshEntity(loot);drop=loot.getId();
                    });
                }
                case 1598 -> {
                    check(EyeClient.locked() && EyeClient.target.entity()==drop &&
                        mc.level.getEntity(drop) instanceof net.minecraft.world.entity.item.ItemEntity loot &&
                        loot.getItem().is(net.minecraft.world.item.Items.GOLDEN_APPLE) && loot.getItem().getCount()==7 &&
                        loot.getItem().getRarity()==net.minecraft.world.item.Rarity.RARE,"dropped item stack and rarity");
                    grab(mc,"item");
                    KeyMapping.click(EyeClient.mark.getKey());
                }
                case 1605 -> {mc.options.fov().set(30);mc.options.hideGui=true;
                    check(EyeClient.tagged!=null && EyeClient.tagged.getId()==drop,"mark dropped item");
                    KeyMapping.click(EyeClient.toggle.getKey());
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    server.execute(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        who.teleportTo(who.serverLevel(),.5,120,-.5,0,0);
                        who.getInventory().setItem(4,Sv.DECK.get().getDefaultInstance());
                        who.getInventory().setItem(5,Sv.SIGNAL_JACKET.get().getDefaultInstance());
                        who.getInventory().setItem(6,Sv.RIOT_JACKET.get().getDefaultInstance());
                        who.getInventory().setItem(7,Sv.SMOKE_SHADES.get().getDefaultInstance());
                    });
                }
                case 1622 -> {
                    grab(mc,"riotBack");
                    for(var item:java.util.List.of(Sv.SIGNAL_JACKET,Sv.RIOT_JACKET,Sv.SMOKE_SHADES))
                        check(mc.getItemRenderer().getModel(item.get().getDefaultInstance(),null,null,0)!=mc.getModelManager().getMissingModel(),"baked "+item.get().getDescriptionId());
                    mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    mc.options.keyUp.setDown(true);
                }
                case 1628 -> {grab(mc,"street");mc.options.keyUp.setDown(false);}
                case 1635 -> grab(mc,"angle");
                case 1638 -> {mc.options.fov().set(70);mc.options.hideGui=false;
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    KeyMapping.click(EyeClient.toggle.getKey());
                }
                case 1652 -> {
                    check(EyeHud.motion.position()==215 && DeckClient.motion.position()==247,"panels open");
                    KeyMapping.click(EyeClient.toggle.getKey());
                }
                case 1655 -> {
                    grab(mc,"retract");
                    check(!EyeClient.active && EyeClient.target==null && EyeHud.motion.position()>0 &&
                        EyeHud.motion.position()<215 && DeckClient.motion.position()>0 &&
                        DeckClient.motion.position()<247,"retract while scan is off");
                    KeyMapping.click(EyeClient.toggle.getKey());
                }
                case 1666 -> {
                    check(EyeHud.motion.position()==215 && DeckClient.motion.position()==247,"reverse retraction");
                    KeyMapping.click(EyeClient.toggle.getKey());
                }
                case 1676 -> {
                    check(EyeHud.motion.position()==0 && DeckClient.motion.position()==0,"panels hidden");
                    KeyMapping.click(DeckClient.next.getKey());
                }
                case 1694 -> key();
                case 1702 -> {check(mc.screen instanceof HackScreen,"G opens deck");grab(mc,"scripts");mc.screen.onClose();}
                case 1690 -> check(!EyeClient.active && DeckClient.motion.position()==247,"deck standalone");
                case 1706 -> KeyMapping.click(EyeClient.toggle.getKey());
                case 1718 -> key();
                case 1730 -> {
                    check(mc.screen instanceof HackScreen && EyeClient.active && EyeHud.motion.position()==215,"simultaneous scan and deck");
                    grab(mc,"linked");
                    mc.screen.onClose();
                }
                case 1734 -> KeyMapping.click(EyeClient.toggle.getKey());
                case 1755 -> {
                    check(DeckClient.motion.position()==0,"deck timeout");
                    var who=server.getPlayerList().getPlayer(id);
                    server.submit(()->{
                        var legacy=new net.minecraft.nbt.CompoundTag();
                        legacy.putLong("skills",(1L<<42)-1);
                        check(Progress.read(legacy).size()==42 && Progress.read(legacy).contains("momentum"),"42 skills migrate once");
                        var all=new java.util.HashSet<String>();
                        for(int i=0;i<Skill.values().length;i++)for(var skill:Skill.values())if(skill.canBuy(all,100,100))all.add(skill.id());
                        Progress.write(legacy,all);
                        check(all.size()==86 && all.equals(Progress.read(legacy)),"86 skills reachable and saved");
                        PhysiologyChecks.run(who);
                        CombatCheck.run(who);
                        EdgeCheck.run(who);
                    }).join();
                    for(var item:java.util.List.of(Sv.DYNALAR,Sv.ZETATECH,Sv.QIANT,Sv.FALCON,Sv.APOGEE,Sv.CAPACITY_SHARD,Sv.GORILLA_ARMS,Sv.BERSERK,Sv.BIOMONITOR,Sv.SECOND_HEART,Sv.SUBDERMAL_ARMOR,Sv.OPTICAL_CAMO,Sv.TITANIUM_BONES,Sv.SELF_ICE,Sv.KERENZIKOV)){
                        var lines=new ArrayList<Component>();
                        var shortLines=new ArrayList<Component>();
                        Tips.append(item.get(),shortLines,false);
                        Tips.append(item.get(),lines,true);
                        check(shortLines.size()>=4 && lines.size()>shortLines.size(),"expanded implant "+item.get().getDescriptionId());
                        check(lines.size()>=2 && lines.stream().noneMatch(c->c.getString().contains("Format error") ||
                            c.getString().startsWith("item.sandevistan.")) &&
                            mc.getItemRenderer().getModel(item.get().getDefaultInstance(),null,null,0)!=mc.getModelManager().getMissingModel(),
                            "model and tooltip "+item.get().getDescriptionId());
                    }
                    server.execute(()->{
                        who.teleportTo(who.serverLevel(),.3,120,-.3,0,0);
                        who.getInventory().setItem(20,Sv.GORILLA_ARMS.get().getDefaultInstance());
                        who.getInventory().setItem(21,Sv.SECOND_HEART.get().getDefaultInstance());
                        who.getInventory().setItem(22,Sv.BERSERK.get().getDefaultInstance());
                        who.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                        Progress.addLevels(who,160);
                        Surgery.open(who,pos);
                    });
                }
                case 1770 -> {
                    check(p.clinic() && p.stock(BodySlot.ARMS,3)>0 && p.stock(BodySlot.BLOOD,2)>0,"expanded inventory");
                    click((CyberScreen)mc.screen,77,131);
                    click((CyberScreen)mc.screen,384,130);
                    click((CyberScreen)mc.screen,304,175);
                }
                case 1780 -> {
                    check(p.arms()==3,"gorilla swap UI");
                    click((CyberScreen)mc.screen,191,72);
                    click((CyberScreen)mc.screen,374,175);
                }
                case 1790 -> {
                    check(!p.deck(),"remove deck before berserk");
                    click((CyberScreen)mc.screen,186,37);
                    click((CyberScreen)mc.screen,371,130);
                    click((CyberScreen)mc.screen,304,175);
                }
                case 1800 -> {
                    check(p.kind(BodySlot.BLOOD)==2,"second heart installed");
                    click((CyberScreen)mc.screen,191,72);
                    click((CyberScreen)mc.screen,304,175);
                }
                case 1810 -> {
                    check(p.kind(BodySlot.BERSERK)==1,"berserk installed");
                    Client.action(Skill.FURY.ordinal());
                }
                case 1832 -> {
                    check(Skill.FURY.owned(p.mask()),"berserk skill synced");
                    grab(mc,"expansion");
                    click((CyberScreen)mc.screen,260,14);
                }
                case 1845 -> {
                    grab(mc,"berserkTree");
                    mc.screen.onClose();
                    var who=server.getPlayerList().getPlayer(id);
                    server.submit(()->{
                        who.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND,new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
                        who.invulnerableTime=0;
                        who.hurt(who.damageSources().generic(),200);
                        check(who.isAlive() && who.getOffhandItem().isEmpty() && Sv.data(who).getInt("cd_second_heart")==0,"totem saves first");
                        who.invulnerableTime=0;
                        who.hurt(who.damageSources().generic(),200);
                        check(who.isAlive() && Sv.data(who).getInt("cd_second_heart")>0,"heart saves next");
                        who.setHealth(20);
                    }).join();
                }
                case 1855 -> {
                    // Removing the deck can fill the previously empty selected slot.
                    var inventory=mc.player.getInventory();
                    int free=inventory.getFreeSlot();
                    check(free>=0 && free<9,"empty hotbar slot after surgery");
                    inventory.selected=free;
                }
                case 1865 -> {
                    check(mc.player.getMainHandItem().isEmpty(),"empty hand for gorilla deployment");
                    key();KeyMapping.click(ArmsClient.toggle.getKey());
                }
                case 1910 -> {
                    check(ArmsClient.deployed(3),"gorilla render");
                    check(ArmsClient.berserkRemaining()>0,"berserk HUD with heart cooldown");
                    check(PhysiologyClient.hintTop(mc.level.getGameTime())>=46,"hand hint clears berserk and heart");
                    grab(mc,"gorilla");
                    mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                }
                case 1921 -> {
                    grab(mc,"gorilla3");
                    KeyMapping.click(Client.menu.getKey());
                }
                case 1937 -> {
                    check(p.inventory().get("levelBonus")==24 && p.inventory().get("training")==48 &&
                        p.inventory().get("capacity")==80,"level ceiling and diminishing returns synced");
                    click((CyberScreen)mc.screen,396,67);
                }
                case 1950 -> {
                    grab(mc,"capacity");
                    click((CyberScreen)mc.screen,260,14);
                    click((CyberScreen)mc.screen,54,36);
                }
                case 1966 -> {
                    grab(mc,"edgerunner");
                    mc.screen.onClose();
                    var who=server.getPlayerList().getPlayer(id);
                    server.execute(()->{
                        Sv.data(who).putDouble(Neural.STRESS,100);
                        Sv.data(who).putInt(Neural.WINDOW,100);
                        Sv.data(who).putInt("level",0);
                        Sv.data(who).putInt(Neural.COOLDOWN,100);
                        Sv.user(who).menu.sync(who,false,false);
                    });
                }
                case 1992 -> {
                    check(p.inventory().get("severity")==3,"critical state synced");
                    grab(mc,"crisis");
                    mc.options.setCameraType(CameraType.FIRST_PERSON);
                    server.submit(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        var data=Sv.data(who);
                        data.putInt("level",100);
                        data.remove(Neural.FAULT);
                        data.remove(Neural.WINDOW);
                        data.remove(Neural.STRESS);
                        data.remove("jam");
                        var world=who.serverLevel();
                        for(int x=20;x<=30;x++)for(int z=-12;z<=12;z++)
                            world.setBlock(new net.minecraft.core.BlockPos(x,119,z),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
                        who.teleportTo(world,25.5,120,.5,0,0);
                        who.getAbilities().flying=false;
                        who.onUpdateAbilities();
                        who.removeAllEffects();
                        data.put("slot_legs",Sv.SPRINGS.get().getDefaultInstance().save(who.registryAccess()));
                        Progress.write(data,java.util.Set.of("spring","stride","parkour"));
                        Progress.addPoints(who,10);
                        check(Progress.buy(who,Skill.DOUBLE_JUMP) && !Progress.buy(who,Skill.DOUBLE_JUMP),"double jump learned once");
                        check(!Sv.user(who).legs.move(who,Legs.DASH_BASE),"dash blocked on tendons");
                        Sv.user(who).menu.sync(who,false,false);
                    }).join();
                }
                case 2010 -> {
                    check(p.legs()==1 && Skill.DOUBLE_JUMP.owned(p.mask()) && mc.player.onGround(),"double jump equipped");
                    mc.options.keyJump.setDown(true);
                }
                case 2015 -> {
                    check(!mc.player.onGround() && mc.player.getY()<121.5,"held jump only launches once");
                    mc.options.keyJump.setDown(false);
                }
                case 2017 -> mc.options.keyJump.setDown(true);
                case 2019 -> mc.options.keyJump.setDown(false);
                case 2024 -> {
                    check(mc.player.getY()>122,"second space launches in midair");
                    server.submit(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        check(!Sv.user(who).legs.move(who,Legs.SECOND),"third jump denied");
                    }).join();
                }
                case 2042 -> {
                    server.submit(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        check(who.onGround() && !Sv.data(who).getBoolean("leg_air_spent"),"landing rearms jump");
                        Sv.data(who).put("slot_legs",Sv.RUNNERS.get().getDefaultInstance().save(who.registryAccess()));
                        check(!Sv.user(who).legs.move(who,Legs.DASH_BASE),"unlearned dash denied");
                        check(Progress.buy(who,Skill.AIR_DASH),"dash learned");
                        Sv.user(who).menu.sync(who,false,false);
                    }).join();
                }
                case 2050 -> {
                    check(p.legs()==2 && Skill.AIR_DASH.owned(p.mask()),"dash synced");
                    mc.options.keyJump.setDown(true);
                }
                case 2054 -> {
                    mc.options.keyJump.setDown(false);
                    check(!mc.player.onGround(),"air dash takeoff");
                    KeyMapping.click(LegClient.key.getKey());
                }
                case 2061 -> {
                    check(mc.player.position().horizontalDistanceSqr()>0 && Math.hypot(mc.player.getX()-25.5,mc.player.getZ()-.5)>2,"air dash moves player");
                    server.submit(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        check(!Sv.user(who).legs.move(who,Legs.DASH_BASE),"dash cooldown enforced");
                    }).join();
                    grab(mc,"airdash");
                }
                case 2110 -> {
                    check(mc.player.onGround(),"dash landed");
                    server.submit(()->{
                        var who=server.getPlayerList().getPlayer(id);
                        check(Sv.user(who).legs.move(who,Legs.DASH_BASE+4),"ground dash after recovery");
                    }).join();
                }
                case 2128 -> {
                    mc.player.getInventory().selected=0;
                    server.submit(()->RipperCheck.station(server.getPlayerList().getPlayer(id))).join();
                }
                case 2134, 2144, 2161, 2170, 2186 -> mc.getToasts().clear();
                case 2135 -> grab(mc,"lab");
                case 2137 -> serviceClick(mc,223,127);
                case 2139 -> serviceClick(mc,136,102);
                case 2145 -> {
                    check(mc.screen instanceof PracticeScreen,"upgrade panel");
                    grab(mc,"chip");mc.screen.onClose();
                }
                case 2151 -> server.submit(()->RipperCheck.doctor(server.getPlayerList().getPlayer(id))).join();
                case 2162 -> grab(mc,"ripper");
                case 2164 -> serviceClick(mc,351,14);
                case 2169 -> { grab(mc,"contracts"); serviceClick(mc,336,212); }
                case 2171 -> {
                    check(mc.screen instanceof PracticeScreen,"doctor panel");
                    server.submit(()->RipperCheck.finishContract(server.getPlayerList().getPlayer(id))).join();
                    mc.screen.onClose();
                }
                case 2175 -> server.submit(()->RipperCheck.terminal(server.getPlayerList().getPlayer(id))).join();
                case 2181 -> serviceClick(mc,347,213);
                case 2187 -> {
                    check(mc.screen instanceof PracticeScreen,"medical terminal");
                    grab(mc,"terminal");mc.screen.onClose();
                }
                case 2194 -> server.submit(()->RipperCheck.recycle(server.getPlayerList().getPlayer(id))).join();
                case 2205 -> {if(mc.screen!=null)mc.screen.onClose();}
                case 2210 -> {
                    mc.options.hideGui=true;
                    server.submit(()->RipperCheck.visit(server.getPlayerList().getPlayer(id))).join();
                }
                case 2240 -> grab(mc,"clinic34");
                case 2252 -> mc.options.hideGui=false;
                case 2264 -> {
                    if(audioTest)return;
                    System.out.println("SV INTEGRATED PASS");
                    mc.stop();
                }
            }
            return;
        }
        if(!(mc.screen instanceof TitleScreen) || mc.getOverlay()!=null)return;
        var target=mc.getMainRenderTarget();
        try(var chain=new PostChain(mc.getTextureManager(),mc.getResourceManager(),target,Sv.id("shaders/post/optic.json"))){
            chain.resize(target.width,target.height);
            chain.setUniform("Power",.75f);
            chain.process(.5f);
            if(mc.getItemRenderer().getModel(Sv.IMPLANT.get().getDefaultInstance(),null,null,0)==mc.getModelManager().getMissingModel())
                throw new IllegalStateException("Missing model");
            System.out.println("SV OPTICS PASS");
        } catch(Exception ex){ex.printStackTrace();}
        finally{ target.bindWrite(true); }
        started=true;
        mc.options.pauseOnLostFocus=false;
        mc.createWorldOpenFlows().createFreshLevel("SV-Test-"+System.currentTimeMillis(),
            net.minecraft.server.MinecraftServer.DEMO_SETTINGS,
            net.minecraft.world.level.levelgen.WorldOptions.DEMO_OPTIONS,
            net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions,mc.screen);
    }
}
