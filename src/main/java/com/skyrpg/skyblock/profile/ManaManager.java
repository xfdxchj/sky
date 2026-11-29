package com.skyrpg.skyblock.profile;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative Mana pool and one-second regeneration. */
public final class ManaManager {
    private static final long REGEN_INTERVAL_TICKS = 20L;
    private static final double MAX_REGEN_PER_SECOND = 1_000_000.0;
    private static final Map<UUID, Long> LAST_REGEN_TIME = new HashMap<>();

    private ManaManager() {}

    public static void onJoin(ServerPlayerEntity player) {
        if (player == null || player.getServer() == null) return;
        PlayerProfile profile = ProfileManager.get(player);
        boolean inEnd = player.getServerWorld().getRegistryKey().equals(World.END);
        profile.getCurrentMana(inEnd);
        ProfileManager.markChanged(player);
        LAST_REGEN_TIME.put(player.getUuid(), player.getServer().getOverworld().getTime());
    }

    public static void onRespawn(ServerPlayerEntity player) {
        if (player == null || player.getServer() == null) return;
        PlayerProfile profile = ProfileManager.get(player);
        boolean inEnd = player.getServerWorld().getRegistryKey().equals(World.END);
        profile.setCurrentMana(profile.getMaxMana(inEnd) * 0.5, inEnd);
        ProfileManager.markChanged(player);
        LAST_REGEN_TIME.put(player.getUuid(), player.getServer().getOverworld().getTime());
    }

    public static void tick(ServerPlayerEntity player) {
        if (player == null || player.getServer() == null || !player.isAlive() || player.isSpectator()) return;
        long now = player.getServer().getOverworld().getTime();
        Long last = LAST_REGEN_TIME.get(player.getUuid());
        if (last == null || now < last) { LAST_REGEN_TIME.put(player.getUuid(), now); return; }
        if (now - last < REGEN_INTERVAL_TICKS) return;
        LAST_REGEN_TIME.put(player.getUuid(), now);

        PlayerProfile profile = ProfileManager.get(player);
        boolean inEnd = player.getServerWorld().getRegistryKey().equals(World.END);
        double current = profile.getCurrentMana(inEnd);
        double maximum = profile.getMaxMana(inEnd);
        if (current >= maximum) return;
        double intelligence = Math.max(0.0, profile.getFinalStat(
                com.skyrpg.skyblock.stats.StatType.INTELLIGENCE, inEnd));
        // Hypixel baseline: 2% of maximum Mana per second, plus 1 Mana/s per 50 Intelligence.
        double regeneration = maximum * 0.02 + intelligence / 50.0;
        if (!Double.isFinite(regeneration) || regeneration <= 0.0) return;
        regeneration = Math.min(regeneration, MAX_REGEN_PER_SECOND);
        if (profile.setCurrentMana(Math.min(maximum, current + regeneration), inEnd)) {
            ProfileManager.markChanged(player);
        }
    }

    public static boolean consume(ServerPlayerEntity player, double amount) {
        if (player == null || player.getServer() == null || !Double.isFinite(amount) || amount <= 0.0) return false;
        PlayerProfile profile = ProfileManager.get(player);
        boolean inEnd = player.getServerWorld().getRegistryKey().equals(World.END);
        double current = profile.getCurrentMana(inEnd);
        if (current + 1.0E-7 < amount) return false;
        if (!profile.setCurrentMana(current - amount, inEnd)) return false;
        ProfileManager.markChanged(player);
        return true;
    }

    public static boolean restore(ServerPlayerEntity player, double amount) {
        if (player == null || player.getServer() == null || !Double.isFinite(amount) || amount <= 0.0) return false;
        PlayerProfile profile = ProfileManager.get(player);
        boolean inEnd = player.getServerWorld().getRegistryKey().equals(World.END);
        double current = profile.getCurrentMana(inEnd);
        if (!profile.setCurrentMana(current + amount, inEnd)) return false;
        ProfileManager.markChanged(player);
        return true;
    }

    public static void remove(ServerPlayerEntity player) {
        if (player != null) LAST_REGEN_TIME.remove(player.getUuid());
    }
    public static void clear() { LAST_REGEN_TIME.clear(); }
}