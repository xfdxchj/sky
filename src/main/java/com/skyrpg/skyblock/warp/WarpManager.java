package com.skyrpg.skyblock.warp;

import com.skyrpg.skyblock.profile.ProfileManager;
import com.skyrpg.skyblock.world.SkyBlockWorldResolver;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Set;

public final class WarpManager {
    public record WarpResult(boolean success, String message) {}
    private WarpManager() {}

    public static WarpResult teleport(ServerPlayerEntity player, String warpId) {
        if (player == null || player.getServer() == null
                || SkyBlockWorldResolver.resolve(player.getServer()) == null) {
            return fail("Warps require an explicitly marked integrated SkyBlock world or the legacy void preset.");
        }

        WarpDefinition definition = WarpRegistry.get(warpId).orElse(null);
        IntegratedWarpData.Point recorded = IntegratedWarpData.get(player.getServer()).get(warpId).orElse(null);
        if (definition == null && recorded == null) return fail("Unknown warp: " + warpId);
        if (definition != null && !definition.enabled() && recorded == null)
            return fail("This destination is not available yet.");
        if (definition != null && !definition.requiredRegionId().isBlank()
                && !ProfileManager.get(player).hasDiscoveredRegion(definition.requiredRegionId()))
            return fail("Warp locked. Discover region '" + definition.requiredRegionId() + "' first.");

        String dimension = recorded != null ? recorded.dimension() : definition.dimension();
        double x = recorded != null ? recorded.x() : definition.x();
        double y = recorded != null ? recorded.y() : definition.y();
        double z = recorded != null ? recorded.z() : definition.z();
        float yaw = recorded != null ? recorded.yaw() : definition.yaw();
        float pitch = recorded != null ? recorded.pitch() : definition.pitch();
        String displayName = recorded != null ? recorded.name() : definition.displayName();
        String description = recorded != null ? "operator-recorded landing point" : definition.description();

        Identifier dimensionId = Identifier.tryParse(dimension);
        if (dimensionId == null) return fail("Warp has an invalid dimension: " + dimension);
        RegistryKey<World> worldKey = RegistryKey.of(RegistryKeys.WORLD, dimensionId);
        ServerWorld targetWorld = player.getServer().getWorld(worldKey);
        if (targetWorld == null) return fail("Warp dimension is not loaded: " + dimension);
        if (!SkyBlockWorldResolver.isSkyBlockWorld(targetWorld))
            return fail("SkyBlock destinations must be placed in the marked SkyBlock Overworld.");

        if (y < targetWorld.getBottomY() || y >= targetWorld.getTopY())
            return fail("Warp Y coordinate is outside the target world's build height.");
        BlockPos targetPos = BlockPos.ofFloored(x, y, z);
        if (!targetWorld.getWorldBorder().contains(targetPos))
            return fail("Warp destination is outside the world border.");
        if (!targetWorld.getBlockState(targetPos.down()).isSolidBlock(targetWorld, targetPos.down())
                || !targetWorld.getBlockState(targetPos).isAir()
                || !targetWorld.getBlockState(targetPos.up()).isAir()) {
            return fail("Warp destination is not a safe two-block landing space. Re-record it at a clear standing position.");
        }

        player.teleport(targetWorld, x, y, z, Set.of(), yaw, pitch);
        return new WarpResult(true, "Warped to " + displayName
                + (description.isBlank() ? "." : ": " + description));
    }

    private static WarpResult fail(String message) {
        return new WarpResult(false, message);
    }
}
