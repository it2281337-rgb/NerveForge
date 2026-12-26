package dev.sv;

import java.util.*;
import java.nio.file.*;
import java.io.IOException;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import static dev.sv.BodySlot.*;

@EventBusSubscriber(modid="sandevistan",value=Dist.CLIENT)
public final class Wheel {
    static final KeyMapping other=key("other",GLFW.GLFW_KEY_B),one=key("one",-1),two=key("two",-1);
    private static KeyMapping key(String id,int code){
        return new KeyMapping("key.sandevistan."+id,code,"key.categories.sandevistan");
    }
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){
        e.register(other);e.register(one);e.register(two);
    }
    private static final KeyMapping[] keys={EyeClient.toggle,ArmsClient.toggle,Client.toggle,other,one,two};
    static boolean conflict(KeyMapping k){
        if(k.isUnbound())return true;
        for(var primary:keys){
            if(primary==k)return false;
            if(primary.getKey().equals(k.getKey()))return true;
        }
        return false;
    }
    static Component tr(String id,Object... args){return Component.translatable("wheel.sv."+id,args);}
    private static Minecraft mc(){return Minecraft.getInstance();}
    private static void os(){PacketDistributor.sendToServer(new Net.Toggle());}
    record Action(String id,int group,BodySlot slot,int variant,Runnable execute){
        int kind(){return Client.profile.kind(slot);}
        boolean installed(){
            if(kind()==0 || variant>0 && kind()!=variant)return false;
            return switch(id){
                case "mark" -> EyeClient.active;
                case "night" -> EyeClient.active && EyeClient.stats().night();
                case "relay" -> Client.profile.deck() && Skill.RELAY.owned(Client.profile.mask()) && !programs().isEmpty();
                case "dash" -> kind()!=2 && ArmsClient.deployed(kind());
                default -> true;
            };
        }
        Component name(){
            return switch(id){
                case "mark","night","relay" -> tr(id);
                case "dash" -> tr(kind()==3?"slam":"dash");
                default -> slot.item(kind()).getDescription();
            };
        }
        boolean active(){
            return switch(id){
                case "scan" -> EyeClient.active;
                case "night" -> EyeClient.nightOn;
                case "mark" -> EyeClient.tagged!=null || EyeClient.pin!=null;
                case "arms" -> ArmsClient.deployed(kind());
                case "spine" -> Client.frame.state()==1;
                case "rage" -> ArmsClient.raging();
                case "deck" -> DeckClient.status!=null && DeckClient.status.left()>0;
                case "camo" -> PhysiologyClient.skinLeft(true)>0;
                default -> false;
            };
        }
        int waitTicks(){
            return switch(id){
                case "dash" -> ArmsClient.dashLeft();
                case "camo" -> PhysiologyClient.skinLeft(false);
                case "rage" -> ArmsClient.berserkRemaining();
                case "spine" -> Client.frame.lock();
                default -> 0;
            };
        }
        Component reason(){
            var p=mc().player;
            if(Client.profile.jam()>0 || Client.profile.inventory().containsKey("offline."+slot.id()))return tr("offline");
            if(slot==ARMS && !p.getMainHandItem().isEmpty())return Component.translatable("sv.arms.free");
            if(id.equals("mark") && !EyeClient.locked() && !active())return Component.translatable("optic.sv.wait");
            if(active())return null;
            if(waitTicks()>0)return tr("wait",(waitTicks()+19)/20);
            if(id.equals("camo") && (p.isSprinting() || p.swinging || p.isUsingItem()))return tr("still");
            return null;
        }
        Component state(){
            var r=reason();
            var text=Component.empty().append(r==null?tr(active()?"on":"ready"):r);
            if(id.equals("deck") && DeckClient.status!=null)text.append("  RAM "+HackScreen.memoryText(DeckClient.status.availableTenths()));
            if(id.equals("spine"))text.append("  "+Math.round(Client.frame.heat()*100)+"%");
            if(id.equals("camo") && active())text.append("  "+(PhysiologyClient.skinLeft(true)+19)/20);
            return text;
        }
    }
    private static final List<Action> actions=List.of(
        new Action("scan",0,EYES,0,EyeClient::scan),
        new Action("mark",0,EYES,0,EyeClient::tag),
        new Action("night",0,EYES,0,EyeClient::nightVision),
        new Action("arms",1,ARMS,0,()->ArmsClient.activate(false)),
        new Action("relay",1,ARMS,2,Wheel::nextProgram),
        new Action("dash",1,ARMS,0,()->ArmsClient.activate(true)),
        new Action("spine",2,SPINE,0,Wheel::os),
        new Action("rage",2,BERSERK,0,Wheel::os),
        new Action("deck",2,DECK,0,()->HackScreen.open()),
        new Action("camo",3,SKIN,2,()->PacketDistributor.sendToServer(new Physiology.Cloak())));
    static void run(String id){
        if(!live() || mc().screen!=null)return;
        for(var a:actions)if(a.id.equals(id) && a.installed()){
            var reason=a.reason();
            if(reason==null)a.execute.run();else mc().player.displayClientMessage(reason,true);
            return;
        }
    }
    private static boolean live(){
        var p=mc().player;
        return Client.profile!=null && p!=null && p.isAlive() && !p.isSpectator() && !p.isSleeping();
    }
    private static final Properties prefs=new Properties();
    private static final Path file=net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get().resolve("sandevistan-wheel.properties");
    private static String scope;
    private static String pref(int group){return scope+"."+group;}
    private static void save(int group,Action a){
        if(a==null)prefs.remove(pref(group));else prefs.setProperty(pref(group),a.id+"."+a.kind());
        try(var out=Files.newOutputStream(file)){prefs.store(out,"NerveForge");}
        catch(IOException e){com.mojang.logging.LogUtils.getLogger().warn("Saving wheel",e);}
    }
    private static Action selected(int group){
        String value=prefs.getProperty(pref(group));
        Action first=null;
        for(var a:actions)if((a.group==group || group>=4 && a.group!=0 && !a.id.equals("dash") || group>=4 && a.id.equals("scan")) && a.installed()){
            if(first==null && group<4)first=a;
            if(value!=null && value.equals(a.id+"."+a.kind()))return a;
        }
        if(value!=null)save(group,null);
        return first;
    }
    private static final long[] start=new long[6];
    private static final Action[] pressed=new Action[6];
    private static Object player;
    private static Net.Profile checked;
    static boolean longPress(long elapsed,int threshold){return elapsed>=threshold;}
    @SubscribeEvent public static void tick(ClientTickEvent.Pre e){
        var m=mc();
        if(player!=m.player){
            Arrays.fill(start,0);
            player=m.player;checked=null;
            if(player!=null){
                if(scope==null && Files.exists(file))try(var in=Files.newInputStream(file)){prefs.load(in);}
                catch(IOException ex){com.mojang.logging.LogUtils.getLogger().warn("Loading wheel",ex);}
                var server=m.getCurrentServer();
                scope=m.player.getUUID()+"."+(server==null?"local":Integer.toHexString(server.ip.hashCode()));
            }
        }
        if(live() && checked!=Client.profile){
            checked=Client.profile;
            for(int i=3;i<keys.length;i++)if(prefs.containsKey(pref(i)))selected(i);
        }
        long now=Util.getMillis();
        for(int i=0;i<keys.length;i++){
            var k=keys[i];
            boolean click=k.consumeClick();
            while(k.consumeClick()){}
            if(!live() || m.screen!=null || conflict(k) || !m.isWindowActive() && start[i]!=0){start[i]=0;continue;}
            if(click && start[i]==0){start[i]=now;pressed[i]=selected(i);}
            if(start[i]==0)continue;
            var a=selected(i);
            if(a!=pressed[i]){start[i]=0;continue;}
            if(longPress(now-start[i],Settings.wheelHold.get())){
                start[i]=0;
                int group=i;
                var list=actions.stream().filter(x->x.installed() && (group>=4? !x.id.equals("dash") && (x.group!=0 || x.id.equals("scan")):
                    x.group==group && !x.id.equals("scan"))).toList();
                if(k.isDown() && !list.isEmpty())m.setScreen(new Ring(i,list));
            }else if(!k.isDown()){
                start[i]=0;
                if(a!=null)run(a.id);else m.player.displayClientMessage(tr(i>=4?"assign":"empty"),true);
            }
        }
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        if(!live() || mc().screen!=null || mc().options.hideGui || scope==null)return;
        var a=selected(3);
        if(a==null)return;
        var g=event.getGuiGraphics();
        int y=g.guiHeight()-24;
        var f=mc().font;
        var key=other.getTranslatedKeyMessage();
        int x=24+f.width(key);
        Hud.panel(g,3,y,x+5,20,a.reason()==null?0xff4cefc8:0xffff685d,false);
        g.renderItem(a.slot.item(a.kind()).getDefaultInstance(),5,y+2);
        g.drawString(f,key,23,y+6,a.reason()==null?0xff4cefc8:0xffff685d,false);
    }
    private static List<Integer> programs(){
        var available=new ArrayList<Integer>();
        var profile=Client.profile;
        var inv=profile.inventory();
        int count=Rig.of(profile.kind(DECK)).slots;
        for(int i=0;i<=count;i++){
            int code=inv.getOrDefault(Rig.key(i==count?Rig.WIRE:i),-1);
            if(code>=0 && code<Deck.ALL.length && !Deck.ALL[code].block() && !available.contains(code))available.add(code);
        }
        return available;
    }
    private static void route(int code){PacketDistributor.sendToServer(new Arms.Input(Arms.ROUTE+code));}
    private static void nextProgram(){
        var options=programs();
        if(!options.isEmpty())route(options.get((options.indexOf(Client.profile.inventory().getOrDefault(Rig.ROUTE,-1))+1)%options.size()));
    }
    static int sector(double x,double y,int count){
        if(x*x+y*y<324)return -1;
        return Math.floorMod((int)Math.round(Math.atan2(x,-y)*count/(Math.PI*2)),count);
    }
    private static final class Ring extends Screen {
        final int group;
        final List<Action> list;
        final Object owner=mc().player;
        int hover=-1,program=-1;
        private boolean relay(){return group==1 && hover>=0 && list.get(hover).id.equals("relay");}
        @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
            if(!relay() || !valid() || dy==0)return false;
            var options=programs();
            program=options.get(Math.floorMod(options.indexOf(program)+(dy>0?-1:1),options.size()));
            Client.play("select");
            return true;
        }
        Ring(int group,List<Action> list){super(tr("title"));this.group=group;this.list=list;}
        @Override public boolean isPauseScreen(){return false;}
        boolean valid(){
            return live() && mc().player==owner && mc().isWindowActive() && list.stream().allMatch(Action::installed);
        }
        @Override public void tick(){if(!valid())onClose();}
        void confirm(){
            Action a=hover<0 || !valid()?null:list.get(hover);
            onClose();
            if(a==null)return;
            if(group==1 && a.id.equals("relay") && program>=0 && a.reason()==null){
                route(program);return;
            }
            if(group>=3){save(group,a);Client.play("select");}
            else run(a.id);
        }
        @Override public boolean keyReleased(int code,int scan,int mods){
            if(keys[group].matches(code,scan)){confirm();return true;}
            return super.keyReleased(code,scan,mods);
        }
        @Override public boolean mouseReleased(double x,double y,int button){
            if(keys[group].matchesMouse(button)){confirm();return true;}
            return super.mouseReleased(x,y,button);
        }
        @Override public void render(GuiGraphics g,int mx,int my,float partial){
            if(!valid())return;
            int x=width/2,y=height/2,r=Math.min(82,Math.min(width,height)/2-45);
            hover=sector(mx-x,my-y,list.size());
            g.fill(0,0,width,height,0x9906111a);
            for(int j=0;j<90;j++){
                double angle=Math.PI*2*j/90;
                int dx=(int)Math.round(r*Math.sin(angle)),dy=(int)Math.round(-r*Math.cos(angle));
                int c=sector(dx,dy,list.size())==hover?0xff45fff0:0xff415d70;
                g.fill(x+dx,y+dy,x+dx+2,y+dy+2,c);
            }
            for(int i=0;i<list.size();i++){
                Action a=list.get(i);
                double angle=Math.PI*2*i/list.size();
                int u=x+(int)Math.round(r*Math.sin(angle)),v=y-(int)Math.round(r*Math.cos(angle));
                int c=a.reason()!=null?0xffff6666:i==hover?0xfffbd960:0xff48fadc;
                Hud.panel(g,u-13,v-13,26,26,c,i==hover);
                g.renderItem(a.slot.item(a.kind()).getDefaultInstance(),u-8,v-8);
                if(group==0)g.drawCenteredString(font,a.name(),u,v+15,c);
            }
            if(relay() && list.get(hover).reason()==null){
                var options=programs();
                if(!options.contains(program))program=Client.profile.inventory().getOrDefault(Rig.ROUTE,-1);
                if(!options.contains(program))program=options.getFirst();
                g.drawCenteredString(font,Component.translatable("deck.name"+program),x,y-10,0xffffffff);
                g.drawCenteredString(font,"RAM "+Deck.ALL[program].cost,x,y+3,0xff65ffff);
                g.drawCenteredString(font,tr("route"),x,height-13,0xffd5eeee);
                return;
            }
            g.drawCenteredString(font,hover<0?title:list.get(hover).name(),x,y-10,0xffffffff);
            g.drawCenteredString(font,hover<0?tr("cancel"):list.get(hover).state(),x,y+3,0xff65ffff);
            g.drawCenteredString(font,tr(group>=3?"select":"use"),x,height-13,0xffd5eeee);
        }
    }
}
