package com.skyrpg.skyblock.world;

import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeKeys;

/**
 * Resolves the SkyBlock gameplay world.
 *
 * Integrated world saves are explicitly opted in through
 * /skyblock hub enable-world. The original dedicated void preset remains
 * supported for existing project worlds.
 */
public final class SkyBlockWorldResolver {
    private static final BlockPos LEGACY_VOID_VALIDATION_POS = new BlockPos(0, 64, 0);

    private SkyBlockWorldResolver() {}

    public static ServerWorld resolve(MinecraftServer server) {
        if (server == null) return null;
        ServerWorld overworld = server.getOverworld();
        return isSkyBlockWorld(overworld) ? overworld : null;
    }

    public static boolean isSkyBlockWorld(ServerWorld world) {
        if (world == null || !World.OVERWORLD.equals(world.getRegistryKey())) return false;
        if (IntegratedWorldMarkerData.get(world.getServer()).isEnabled()) return true;
        return world.getBiome(LEGACY_VOID_VALIDATION_POS).matchesKey(BiomeKeys.THE_VOID);
    }
}
