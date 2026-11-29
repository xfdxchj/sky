package com.skyrpg.skyblock.api;

import com.skyrpg.skyblock.profile.ManaManager;
import com.skyrpg.skyblock.profile.ProfileManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

/** Public API for extensions that consume or restore a player's Core Mana pool. */
public final class ManaAPI {
    public static final int API_VERSION = 1;
    private ManaAPI() {}
    public static double getCurrent(ServerPlayerEntity player) {
        if (player == null) return 0.0;
        return ProfileManager.get(player).getCurrentMana(player.getServerWorld().getRegistryKey().equals(World.END));
    }
    public static double getMaximum(ServerPlayerEntity player) {
        if (player == null) return 0.0;
        return ProfileManager.get(player).getMaxMana(player.getServerWorld().getRegistryKey().equals(World.END));
    }
    public static boolean consume(ServerPlayerEntity player, double amount) { return ManaManager.consume(player, amount); }
    public static boolean restore(ServerPlayerEntity player, double amount) { return ManaManager.restore(player, amount); }
}