package com.skyrpg.skyblock.item;

import com.skyrpg.skyblock.inventory.EquipmentSlot;
import com.skyrpg.skyblock.profile.ManaManager;
import com.skyrpg.skyblock.profile.ProfileManager;
import com.skyrpg.skyblock.stats.StatEffectManager;
import com.skyrpg.skyblock.stats.StatModifier;
import com.skyrpg.skyblock.stats.StatSource;
import com.skyrpg.skyblock.stats.StatType;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server-side implementations for Core item abilities. */
public final class ItemAbilityManager {
    private static final double AOTE_DISTANCE = 8.0;
    private static final double AOTE_MANA_COST = 50.0;
    private static final long AOTE_SPEED_TICKS = 60L;
    private static final Map<UUID, List<SpeedModifier>> SPEED_MODIFIERS = new HashMap<>();

    private ItemAbilityManager() {}

    public static Result use(ServerPlayerEntity player, String itemId) {
        if (player == null || player.getServer() == null || itemId == null) return Result.failure("Invalid item ability request.");
        if (!"aspect_of_the_end".equals(itemId.trim().toLowerCase(java.util.Locale.ROOT))) {
            return Result.failure("No active ability is registered for: " + itemId);
        }
        String equippedWeapon = ProfileManager.get(player).getInventory().getEquipment().get(EquipmentSlot.WEAPON);
        if (!"aspect_of_the_end".equals(equippedWeapon)) {
            return Result.failure("Equip Aspect of the End in your Weapon slot first.");
        }
        ServerWorld world = player.getServerWorld();
        Vec3d destination = findSafeDestination(player, world);
        if (destination == null) return Result.failure("Instant Transmission failed: no collision-free landing position within range.");
        if (!ManaManager.consume(player, AOTE_MANA_COST)) {
            return Result.failure("Not enough Mana. Instant Transmission costs 50 Mana.");
        }
        player.setVelocity(Vec3d.ZERO);
        player.requestTeleport(destination.x, destination.y, destination.z);
        player.setVelocity(Vec3d.ZERO);
        applySpeedBoost(player);
        return Result.success("Instant Transmission! Teleported up to 8 blocks. +50 Speed for 3 seconds.");
    }

    private static Vec3d findSafeDestination(ServerPlayerEntity player, ServerWorld world) {
        Vec3d direction = player.getRotationVec(1.0F).normalize();
        if (direction.lengthSquared() < 1.0E-8) return null;
        Vec3d start = player.getEyePos();
        Vec3d end = start.add(direction.multiply(AOTE_DISTANCE));
        BlockHitResult hit = world.raycast(new RaycastContext(start, end,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
        double maxDistance = AOTE_DISTANCE;
        if (hit.getType() != net.minecraft.util.hit.HitResult.Type.MISS) {
            maxDistance = Math.min(maxDistance, start.distanceTo(hit.getPos()) - 0.35);
        }
        Box originalBox = player.getBoundingBox();
        for (double distance = maxDistance; distance >= 0.5; distance -= 0.25) {
            Vec3d feetPosition = player.getPos().add(direction.multiply(distance));
            if (feetPosition.y <= world.getBottomY() + 1.0) continue;
            Box candidateBox = originalBox.offset(feetPosition.subtract(player.getPos()));
            if (!world.getWorldBorder().contains(candidateBox)) continue;
            if (world.isSpaceEmpty(player, candidateBox)) return feetPosition;
        }
        return null;
    }

    private static void applySpeedBoost(ServerPlayerEntity player) {
        UUID boostId = UUID.randomUUID();
        Identifier modifierId = Identifier.of("skyblockrpg", "aote_speed_" + boostId.toString().replace("-", ""));
        EntityAttributeInstance movement = player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (movement != null) {
            // Each cast adds +50% of base movement speed; unique IDs allow overlapping casts to stack.
            movement.addTemporaryModifier(new EntityAttributeModifier(modifierId, 0.5,
                    EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            long expiresAt = player.getServer().getOverworld().getTime() + AOTE_SPEED_TICKS;
            SPEED_MODIFIERS.computeIfAbsent(player.getUuid(), ignored -> new ArrayList<>())
                    .add(new SpeedModifier(modifierId, expiresAt));
        }
        StatEffectManager.apply(player, "aote_speed_" + boostId, "buff:aote_instant_transmission",
                StatSource.BUFF, StatType.SPEED, 50.0, StatModifier.Operation.ADDITIVE, AOTE_SPEED_TICKS);
    }

    public static void tick(MinecraftServer server) {
        if (server == null || SPEED_MODIFIERS.isEmpty()) return;
        long now = server.getOverworld().getTime();
        Iterator<Map.Entry<UUID, List<SpeedModifier>>> players = SPEED_MODIFIERS.entrySet().iterator();
        while (players.hasNext()) {
            Map.Entry<UUID, List<SpeedModifier>> entry = players.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player == null) { players.remove(); continue; }
            EntityAttributeInstance movement = player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
            Iterator<SpeedModifier> modifiers = entry.getValue().iterator();
            while (modifiers.hasNext()) {
                SpeedModifier modifier = modifiers.next();
                if (now >= modifier.expiresAt()) {
                    if (movement != null) movement.removeModifier(modifier.id());
                    modifiers.remove();
                }
            }
            if (entry.getValue().isEmpty()) players.remove();
        }
    }

    public static void remove(ServerPlayerEntity player) {
        if (player == null) return;
        List<SpeedModifier> modifiers = SPEED_MODIFIERS.remove(player.getUuid());
        if (modifiers == null) return;
        EntityAttributeInstance movement = player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (movement != null) modifiers.forEach(modifier -> movement.removeModifier(modifier.id()));
    }

    public static void clear(MinecraftServer server) {
        if (server != null) for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) remove(player);
        SPEED_MODIFIERS.clear();
    }

    public record Result(boolean success, String message) {
        private static Result success(String message) { return new Result(true, message); }
        private static Result failure(String message) { return new Result(false, message); }
    }
    private record SpeedModifier(Identifier id, long expiresAt) {}
}