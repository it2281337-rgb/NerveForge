package dev.sv;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The original 3.5 ledger survives death and logout. Only the server advances it. */
final class Contracts {
    static final String ACTIVE="contract_active", READY="contract_ready", COUNT="contract_count";
    static final int XP=5;
    static int next(int completed){return Math.floorMod(completed,4)+1;}
    static int reward(int completed){return Math.floorMod(completed,Corporations.cores.size());}

    static boolean accept(ServerPlayer player){
        var data=Sv.data(player);
        if(data.getBoolean(READY) || data.getInt(ACTIVE)!=0)return false;
        int job=next(data.getInt(COUNT));
        data.putInt(ACTIVE,job);
        Corporations.say(player,"job"+job);
        notify(player,1);
        return true;
    }

    static void objective(ServerPlayer player,int task){
        var data=Sv.data(player);
        if(player.isSpectator() || !player.isAlive() || data.getInt(ACTIVE)!=task || data.getBoolean(READY))return;
        data.putBoolean(READY,true);
        Corporations.say(player,"return");
        notify(player,1.3f);
    }

    static boolean claim(ServerPlayer player){
        var data=Sv.data(player);
        int completed=data.getInt(COUNT);
        if(!data.getBoolean(READY) || data.getInt(ACTIVE)!=next(completed))return false;
        int amount=Settings.bounty.get();
        var module=Corporations.cores.get(reward(completed)).get();
        // Commit first so inventory and XP callbacks cannot pay this contract twice.
        data.remove(READY);
        data.remove(ACTIVE);
        data.putInt(COUNT,completed+1);
        player.getInventory().placeItemBackInInventory(new ItemStack(Items.EMERALD,amount));
        player.getInventory().placeItemBackInInventory(new ItemStack(module));
        Progress.addXp(player,XP);
        Corporations.award(player,"bounty");
        Corporations.say(player,"paid",amount);
        notify(player,1);
        return true;
    }

    private static void notify(ServerPlayer player,float pitch){
        player.playNotifySound(Sv.sounds.get("contract").get(),SoundSource.PLAYERS,.65f,pitch);
    }
}
