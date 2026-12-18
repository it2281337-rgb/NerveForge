package dev.sv;

import net.minecraft.nbt.CompoundTag;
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
    static long mask(Player player) { return Sv.data(player).getLong(SKILLS); }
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
        long mask = mask(player);
        int available = points(player);
        if (skill == null || !skill.canBuy(mask, level(player), available)) return false;
        CompoundTag tag = Sv.data(player);
        tag.putLong(SKILLS, mask | skill.bit());
        tag.putInt(POINTS, available - skill.cost());
        return true;
    }
}
