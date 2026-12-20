package dev.sv;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Locale;
import static net.minecraft.commands.Commands.*;

final class TestCommands {
    static void register(RegisterCommandsEvent event) {
        Landmarks.register(event);
        var root=literal("sv").requires(source -> source.hasPermission(2));
        root.executes(c -> report(c.getSource(), c.getSource().getPlayerOrException()));
        root.then(target(literal("status"), (s,p,n) -> report(s,p)));
        root.then(target(literal("kit"), (source,p,n) -> {
            for(int i=1;i<=BodySlot.SPINE.size();i++)p.getInventory().placeItemBackInInventory(BodySlot.SPINE.item(i).getDefaultInstance());
            p.getInventory().placeItemBackInInventory(Sv.CAPACITY_SHARD.get().getDefaultInstance());
            p.getInventory().placeItemBackInInventory(Sv.EYES.get().getDefaultInstance());
            p.getInventory().placeItemBackInInventory(Clinic.COUCH_ITEM.get().getDefaultInstance());
            for(var item:java.util.List.of(Sv.DECK,Sv.BLADES,Sv.WIRE,Sv.SPRINGS,Sv.RUNNERS,Sv.GORILLA_ARMS,Sv.BERSERK,Sv.BIOMONITOR,Sv.SECOND_HEART,Sv.SUBDERMAL_ARMOR,Sv.OPTICAL_CAMO,Sv.TITANIUM_BONES,Sv.SELF_ICE,Sv.KERENZIKOV))
                p.getInventory().placeItemBackInInventory(item.get().getDefaultInstance());
            source.sendSuccess(() -> Component.translatable("sv.cmd.kit",p.getDisplayName()),true);
            return 1;
        }));
        root.then(target(literal("cool"), (source,p,n) -> heat(source,p,0)));
        for(String op : new String[]{"level","xp","points","heat"}) {
            var value=argument("amount",IntegerArgumentType.integer(op.equals("heat")?0:1,
                switch(op){case "heat" -> 99; case "level" -> 10000; default -> 1000000000;}));
            root.then(literal(op).then(target(value,(source,p,n) -> grant(source,p,op,n))));
        }
        event.getDispatcher().register(root);
    }

    private interface Action {
        int apply(CommandSourceStack source,ServerPlayer player,int amount) throws CommandSyntaxException;
    }
    private static <B extends ArgumentBuilder<CommandSourceStack,B>> B target(B node,Action action) {
        boolean numeric=node instanceof com.mojang.brigadier.builder.RequiredArgumentBuilder<?,?>;
        return node.executes(c -> action.apply(c.getSource(), c.getSource().getPlayerOrException(),numeric?IntegerArgumentType.getInteger(c,"amount"):0))
            .then(argument("player",EntityArgument.player())
                .executes(c -> action.apply(c.getSource(),EntityArgument.getPlayer(c,"player"),numeric?IntegerArgumentType.getInteger(c,"amount"):0)));
    }

    private static int grant(CommandSourceStack source, ServerPlayer p,String op,int amount) {
        if(op.equals("heat"))return heat(source,p,amount);
        switch(op){
            case "level" -> Progress.addLevels(p,amount);
            case "points" -> Progress.addPoints(p,amount);
            case "xp" -> Progress.addXp(p,amount);
        }
        Sv.user(p).menu.sync(p,false,false);
        return report(source,p);
    }

    private static int heat(CommandSourceStack source,ServerPlayer p,int amount){
        Cycle cycle=Sv.user(p).cycle;
        cycle.setHeat(amount,Chrome.stats(p));
        cycle.save(Sv.data(p));
        return report(source,p);
    }

    private static int report(CommandSourceStack source,ServerPlayer p){
        Cycle cycle=Sv.user(p).cycle;
        source.sendSuccess(() -> Component.translatable("sv.cmd.status",p.getDisplayName(),
            Progress.level(p),String.format(Locale.ROOT,"%.2f",Progress.xp(p)),(int)Progress.need(p),
            Progress.points(p),Progress.mask(p).size(),Math.round(cycle.heat),cycle.lock),false);
        return 1;
    }
}