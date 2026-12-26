package dev.sv;

import java.util.List;
import java.math.BigDecimal;
import java.math.RoundingMode;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Inventory and clinic read the same effective characteristics. No client copy of server config. */
@EventBusSubscriber(modid="sandevistan", value=Dist.CLIENT)
public final class Tips {
    private static final int MINT=0x52fad6, CORAL=0xff6072, TEXT=0xc6deec, DIM=0x89a1bc, GOLD=0xffca74;
    private static final String PREFIX="tip.sandevistan.";
    private static String tr(String id,Object... args){return I18n.get(PREFIX+id,args);}
    private static String key(KeyMapping k){
        if(k.isUnbound() || Wheel.conflict(k)){
            if(k==EyeClient.mark || k==EyeClient.night)return EyeClient.toggle.getTranslatedKeyMessage().getString()+"…";
            if(k==ArmsClient.dash)return ArmsClient.toggle.getTranslatedKeyMessage().getString()+"…";
        }
        return k.getTranslatedKeyMessage().getString();
    }
    private static String num(double value){
        return BigDecimal.valueOf(value).setScale(3,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private static String time(int ticks){return num(ticks/20.0);}
    private static void line(List<Component> out,int rgb,String value){
        out.add(Component.literal(value).withColor(rgb));
    }
    private static java.util.Set<String> mask(){return Client.profile==null?java.util.Set.of():Client.profile.mask();}
    private static String type(Item i){
        for(int k=1;k<=BodySlot.SPINE.size();k++)if(i==BodySlot.SPINE.item(k))return "spine";
        if(i==Sv.EYES.get())return "eyes";
        for(int k=1;k<=BodySlot.DECK.size();k++)if(i==BodySlot.DECK.item(k))return "deck";
        if(i==Sv.BLADES.get())return "blades";
        if(i==Sv.WIRE.get())return "wire";
        if(i==Sv.SPRINGS.get() || i==Sv.DAMPERS.get())return "springs";
        if(i==Sv.RUNNERS.get())return "runners";
        return "";
    }
    private static final java.util.Set<String> EXTRA=java.util.Set.of("sandevistan:gorilla_arms","sandevistan:berserk","sandevistan:biomonitor","sandevistan:second_heart","sandevistan:subdermal_armor","sandevistan:optical_camo","sandevistan:titanium_bones","sandevistan:self_ice","sandevistan:kerenzikov");
    private static boolean extra(Item item){
        return EXTRA.contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString());
    }
    static String summary(Item item){
        if(extra(item))return I18n.get(item.getDescriptionId()+".desc");
        java.util.Set<String> m=mask();
        return switch(type(item)){
            case "spine" -> {
                if(Client.profile==null)yield tr("sync");
                var s=Chrome.of(item).tune(Client.profile.baseStats());
                yield tr("field",s.radius(),num(100*s.speed()),time(new Cycle().remaining(s)),time(s.cooldown()),time(s.lock()));
            }
            case "eyes" -> {
                var e=EyeStats.of(m);
                yield tr("optics",e.tier(),e.range(),time(e.delay()),e.zoom());
            }
            case "deck" -> {
                var rig=Rig.RELAY;
                for(int k=1;k<=BodySlot.DECK.size();k++)if(item==BodySlot.DECK.item(k))rig=Rig.of(k);
                yield I18n.get("net.rig",rig.capacity(m),num(Tuning.regen(m)*rig.regen*.2/Tuning.UNITS_PER_RAM),rig.slots,rig.delay);
            }
            case "wire","blades" -> {
                boolean wire=item==Sv.WIRE.get();
                var a=Tuning.arm(m,wire);
                yield tr("attack",a.damage(),num(a.range()),time(a.recovery()))+"\n"+
                    (wire?tr("arc",a.targets()):tr("dash",a.dashRange(),time(a.dashDelay())));
            }
            case "springs" -> {
                var l=LegStats.of(m);
                yield tr("jump",time(l.charge()),time(l.cooldown()),LegStats.SAFE,l.reduction());
            }
            case "runners" -> tr("speed",LegStats.of(m).speed());
            default -> "";
        };
    }

    @SubscribeEvent public static void tooltip(ItemTooltipEvent event){
        var spec=Chrome.of(event.getItemStack().getItem());
        var lines=event.getToolTip();
        if(spec!=null && !lines.isEmpty() && !event.getItemStack().has(net.minecraft.core.component.DataComponents.CUSTOM_NAME))
            lines.set(0,lines.getFirst().copy().withColor(spec.color()&0xffffff));
        append(event.getItemStack().getItem(),lines,Screen.hasShiftDown());
        PracticeScreen.details(event.getItemStack(),lines);
    }

    static void append(Item item,List<Component> out,boolean expanded){
        var chrome=Chrome.of(item);
        if(chrome!=null){
            line(out,chrome.color()&0xffffff,I18n.get(chrome.key())+(chrome.load>0?" / "+I18n.get("edge.cost",chrome.load):""));
        }
        String id=type(item);
        String name=item.getDescriptionId();
        if(id.isEmpty()){
            if(!name.contains(".sandevistan.") || !I18n.exists(name+".category"))return;
            line(out,CORAL,"// "+I18n.get(name+".category"));
            line(out,TEXT,I18n.get(name+".about"));
            line(out,MINT,I18n.get(name+".desc"));
            if(!expanded){
                line(out,DIM,tr("shift"));
                return;
            }
            line(out,GOLD,I18n.get(name+".use",key(Client.toggle),key(ArmsClient.toggle),key(ArmsClient.dash)));
            line(out,CORAL,I18n.get(name+".limit"));
            if(chrome!=null && chrome.load>0)line(out,DIM,tr("clinic",key(Client.menu)));
            return;
        }
        line(out,CORAL,"// "+tr(id));
        line(out,TEXT,tr(id+".about"));
        if(id.equals("spine") && item!=Sv.IMPLANT.get())line(out,TEXT,I18n.get(name+".desc"));
        for(String row:summary(item).split("\n"))line(out,MINT,row);
        if(!expanded){
            line(out,DIM,tr("shift"));
            return;
        }
        java.util.Set<String> m=mask();
        switch(id){
            case "spine" -> {
                if(Client.profile!=null){
                    var s=Chrome.of(item).tune(Client.profile.baseStats());
                    line(out,TEXT,tr("heat",num(s.gain()),time(s.fade())));
                    if(s.penalty()>0 && s.weak()+s.slow()+s.nausea()>0){
                        line(out,CORAL,tr("overload",time(s.penalty())));
                        if(s.weak()>0)line(out,DIM,penalty("weakness",s.weak()));
                        if(s.slow()>0)line(out,DIM,penalty("slowness",s.slow()));
                        if(s.nausea()>0)line(out,DIM,penalty("nausea",s.nausea()));
                    }
                }
                line(out,GOLD,tr("toggle",key(Client.toggle)));
                line(out,DIM,tr("heatDebt"));
                line(out,CORAL,tr("mutex"));
            }
            case "eyes" -> {
                var e=EyeStats.of(m);
                line(out,GOLD,tr("scan",key(EyeClient.toggle)));
                line(out,GOLD,tr("zoom",key(EyeClient.zoomKey)));
                line(out,GOLD,tr("mark",key(EyeClient.mark),time(EyeStats.MARK_TICKS)));
                if(e.night())line(out,GOLD,tr("night",key(EyeClient.night)));
                if(e.track())line(out,MINT,tr("track"));
                if(e.ore())line(out,MINT,tr("ore"));
            }
            case "deck" -> {
                line(out,TEXT,I18n.get(name+".desc"));
                line(out,GOLD,I18n.get("net.open",key(Client.toggle)));
                line(out,DIM,tr("deckTimer"));
                line(out,CORAL,tr("mutex"));
            }
            case "wire","blades" -> {
                line(out,GOLD,tr("equip",key(ArmsClient.toggle)));
                line(out,GOLD,tr("hit",key(Minecraft.getInstance().options.keyAttack)));
                if(id.equals("blades"))line(out,GOLD,tr("lunge",key(ArmsClient.dash)));
                else line(out,Skill.RELAY.owned(m)?MINT:DIM,tr(Skill.RELAY.owned(m)?"relay":"locked"));
            }
            case "springs" -> {
                line(out,TEXT,tr("launch",num(LegStats.of(m).velocity())));
                line(out,GOLD,tr("hold",key(LegClient.key)));
                if(Skill.DOUBLE_JUMP.owned(m))line(out,GOLD,I18n.get("sv.do_jump",key(Minecraft.getInstance().options.keyJump)));
            }
            case "runners" -> {
                line(out,GOLD,tr("auto"));
                if(Skill.AIR_DASH.owned(m))line(out,GOLD,I18n.get("sv.do_dash",key(LegClient.key)));
            }
        }
        line(out,DIM,tr("clinic",key(Client.menu)));
    }
    private static String penalty(String name,int level){
        return "  "+I18n.get("effect.minecraft."+name)+"  "+level;
    }
}
