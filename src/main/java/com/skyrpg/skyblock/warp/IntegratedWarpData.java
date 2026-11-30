package com.skyrpg.skyblock.warp;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Operator-recorded, measured warp landing points for an integrated world save. */
public final class IntegratedWarpData extends PersistentState {
    public static final String STORAGE_ID = "skyblockrpg_integrated_warps";
    public static final PersistentState.Type<IntegratedWarpData> TYPE =
            new PersistentState.Type<>(IntegratedWarpData::new, IntegratedWarpData::fromNbt, DataFixTypes.LEVEL);

    public record Point(String id, String name, String dimension,
                        double x, double y, double z, float yaw, float pitch) {}

    private final Map<String, Point> points = new LinkedHashMap<>();

    private IntegratedWarpData() {}

    public static IntegratedWarpData get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, STORAGE_ID);
    }

    public Optional<Point> get(String id) {
        return Optional.ofNullable(points.get(key(id)));
    }

    public Collection<Point> all() {
        return List.copyOf(points.values());
    }

    public void set(Point point) {
        if (point == null) throw new IllegalArgumentException("Warp point is required");
        points.put(key(point.id()), point);
        markDirty();
    }

    public boolean remove(String id) {
        boolean removed = points.remove(key(id)) != null;
        if (removed) markDirty();
        return removed;
    }

    private static String key(String id) {
        return id == null ? "" : id.toLowerCase(Locale.ROOT);
    }

    private static IntegratedWarpData fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        IntegratedWarpData data = new IntegratedWarpData();
        NbtList list = nbt.getList("points", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound entry = list.getCompound(i);
            try {
                Point point = new Point(entry.getString("id"), entry.getString("name"),
                        entry.getString("dimension"), entry.getDouble("x"), entry.getDouble("y"),
                        entry.getDouble("z"), entry.getFloat("yaw"), entry.getFloat("pitch"));
                if (!point.id().isBlank() && !point.name().isBlank() && !point.dimension().isBlank()
                        && Double.isFinite(point.x()) && Double.isFinite(point.y()) && Double.isFinite(point.z())
                        && Float.isFinite(point.yaw()) && Float.isFinite(point.pitch())) {
                    data.points.put(key(point.id()), point);
                }
            } catch (RuntimeException ignored) {
                // Ignore malformed saved entries; keep the remaining measured points.
            }
        }
        return data;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        NbtList list = new NbtList();
        for (Point point : points.values()) {
            NbtCompound entry = new NbtCompound();
            entry.putString("id", point.id());
            entry.putString("name", point.name());
            entry.putString("dimension", point.dimension());
            entry.putDouble("x", point.x());
            entry.putDouble("y", point.y());
            entry.putDouble("z", point.z());
            entry.putFloat("yaw", point.yaw());
            entry.putFloat("pitch", point.pitch());
            list.add(entry);
        }
        nbt.put("points", list);
        nbt.putInt("dataVersion", 1);
        return nbt;
    }
}
