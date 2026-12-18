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
    private static String key(KeyMapping k){return k.getTranslatedKeyMessage().getString();}
    private static String num(double value){
        return BigDecimal.valueOf(value).setScale(3,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    private static String time(int ticks){return num(ticks/20.0);}
    private static void line(List<Component> out,int rgb,String value){
        out.add(Component.literal(value).withColor(rgb));
    }
    private static long mask(){return Client.profile==null?0:Client.profile.mask();}
    private static String type(Item i){
        if(i==Sv.IMPLANT.get())return "spine";
        if(i==Sv.EYES.get())return "eyes";
        if(i==Sv.DECK.get())return "deck";
        if(i==Sv.BLADES.get())return "blades";
        if(i==Sv.WIRE.get())return "wire";
        if(i==Sv.SPRINGS.get() || i==Sv.DAMPERS.get())return "springs";
        if(i==Sv.RUNNERS.get())return "runners";
        return "";
    }
    static String summary(Item item){
        long m=mask();
        return switch(type(item)){
            case "spine" -> {
                if(Client.profile==null)yield tr("sync");
                var s=Client.profile.stats();
                yield tr("field",s.radius(),num(100*s.speed()),time(new Cycle().remaining(s)),time(s.cooldown()),time(s.lock()));
            }
            case "eyes" -> {
                var e=EyeStats.of(m);
                yield tr("optics",e.tier(),e.range(),time(e.delay()),e.zoom());
            }
            case "deck" -> tr("ram",Deck.capacity(m),num(Tuning.regen(m)*20.0/Tuning.UNITS_PER_RAM),Deck.ALL.length,Tuning.LOCAL_RANGE);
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
        append(event.getItemStack().getItem(),event.getToolTip(),Screen.hasShiftDown());
    }

    static void append(Item item,List<Component> out,boolean expanded){
        String id=type(item);
        if(id.isEmpty())return;
        line(out,CORAL,"// "+tr(id));
        line(out,TEXT,tr(id+".about"));
        for(String row:summary(item).split("\n"))line(out,MINT,row);
        if(!expanded){
            line(out,DIM,tr("shift"));
            return;
        }
        long m=mask();
        switch(id){
            case "spine" -> {
                if(Client.profile!=null){
                    var s=Client.profile.stats();
                    line(out,TEXT,tr("heat",num(s.gain()),time(s.fade())));
                    if(s.penalty()>0 && s.weak()+s.slow()+s.nausea()>0){
                        line(out,CORAL,tr("overload",time(s.penalty())));
                        if(s.weak()>0)line(out,DIM,penalty("weakness",s.weak()));
                        if(s.slow()>0)line(out,DIM,penalty("slowness",s.slow()));
                        if(s.nausea()>0)line(out,DIM,penalty("nausea",s.nausea()));
                    }
                }
                line(out,GOLD,tr("toggle",key(Client.toggle)));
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
                line(out,DIM,tr("columns"));
                int range=EyeStats.of(m).range();
                for(var p:Deck.ALL)line(out,TEXT,I18n.get("deck.name"+p.ordinal())+"   "+p.cost+"  /  "+
                    Math.min(p.range,range)+"  /  "+time(p.delay(m))+"  /  "+time(p.cool));
                line(out,GOLD,I18n.get("deck.keys",key(DeckClient.next),key(DeckClient.upload)));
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
            }
            case "runners" -> line(out,GOLD,tr("auto"));
        }
        line(out,DIM,tr("clinic",key(Client.menu)));
    }
    private static String penalty(String name,int level){
        return "  "+I18n.get("effect.minecraft."+name)+"  "+level;
    }
}
