package dev.sv;

import net.minecraft.nbt.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

/** Server-owned progression. The player's implant slot and progress have separate lifetimes. */
final class Progress {
    private static final int CAP = 10_000;
    private static final String LEVEL = "level", POINTS = "points", XP = "xp", SKILLS = "skills";

    static void register() {
        // Observe the final non-cancelled point award; never consume the orb or alter vanilla XP.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, Progress::gain);
    }

    static int level(Player player) { return Math.clamp(Sv.data(player).getInt(LEVEL), 0, CAP); }
    static int points(Player player) { return Math.max(0, Sv.data(player).getInt(POINTS)); }
    static Set<String> mask(Player player){
        var data=Sv.data(player);
        if(!(player instanceof ServerPlayer p))return read(data);
        // All writes replace the list. Reuse its immutable projection until purchase or restore.
        var u=Sv.user(p);
        if(u.learnedSource!=data.get(SKILLS)){
            u.learned=read(data);
            u.learnedSource=data.get(SKILLS);
        }
        return u.learned;
    }
    static Set<String> read(CompoundTag data){
        if(data.contains(SKILLS,Tag.TAG_ANY_NUMERIC)){
            var ids=Skill.legacy(data.contains(SKILLS,Tag.TAG_INT)?Integer.toUnsignedLong(data.getInt(SKILLS)):data.getLong(SKILLS));
            data.remove(SKILLS);
            write(data,ids);
            return ids;
        }
        var list=data.getList(SKILLS,Tag.TAG_STRING);
        if(list.isEmpty())return Set.of();
        var ids=new HashSet<String>();
        for(int i=0;i<list.size();i++)ids.add(list.getString(i));
        return Set.copyOf(ids);
    }
    static void write(CompoundTag data,Set<String> ids){
        var list=new ListTag();
        ids.stream().sorted().forEach(id->list.add(StringTag.valueOf(id)));
        data.put(SKILLS,list);
    }
    static double xp(Player player) { return Math.max(0, Sv.data(player).getDouble(XP)); }
    static double need(Player player) { return threshold(level(player)); }
    private static double threshold(int level) { return 10 + level * 2; }

    private static void gain(PlayerXpEvent.XpChange event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0) return;
        double amount = event.getAmount() * Settings.xpRate.get();
        addXp(player,amount);
    }

    static void addPoints(ServerPlayer p,int amount) {
        Sv.data(p).putInt(POINTS,(int)Math.min(Integer.MAX_VALUE,(long)points(p)+amount));
    }

    static void addLevels(ServerPlayer p,int amount) {
        int before=level(p), after=Math.min(CAP,before+amount);
        Sv.data(p).putInt(LEVEL,after);
        if(after==CAP)Sv.data(p).putDouble(XP,threshold(CAP));
        addPoints(p,after-before);
    }

    static void addXp(ServerPlayer player,double amount) {
        if (amount <= 0 || !Double.isFinite(amount)) return;
        int oldLevel = level(player), level = oldLevel;
        if (level >= CAP) return;
        CompoundTag tag = Sv.data(player);
        double xp = xp(player) + amount;
        // Keep sub-point awards; splitting an XP orb cannot change rewards.
        while (level < CAP && xp + 1e-8 >= threshold(level)) {
            xp -= threshold(level++);
        }
        tag.putDouble(XP, level == CAP ? threshold(level) : Math.max(0, xp));
        if (level > oldLevel) {
            tag.putInt(LEVEL, level);
            addPoints(player,level-oldLevel);
        }
    }

    /** Called on the logical server thread after validating access to the operating table. */
    static boolean buy(ServerPlayer player, Skill skill) {
        var mask = mask(player);
        int available = points(player);
        if (skill == null || !skill.canBuy(mask, level(player), available)) return false;
        CompoundTag tag = Sv.data(player);
        var next=new HashSet<>(mask);
        next.add(skill.id());
        write(tag,next);
        tag.putInt(POINTS, available - skill.cost());
        return true;
    }
}
