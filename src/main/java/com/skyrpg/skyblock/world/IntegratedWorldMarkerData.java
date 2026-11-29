package com.skyrpg.skyblock.world;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/**
 * Explicit opt-in marker for an integrated SkyBlock world save.
 * Ordinary vanilla worlds are never claimed automatically.
 */
public final class IntegratedWorldMarkerData extends PersistentState {
    public static final String STORAGE_ID = "skyblockrpg_integrated_world";
    public static final PersistentState.Type<IntegratedWorldMarkerData> TYPE =
            new PersistentState.Type<>(IntegratedWorldMarkerData::new,
                    IntegratedWorldMarkerData::fromNbt, DataFixTypes.LEVEL);

    private boolean enabled;

    private IntegratedWorldMarkerData() {}

    public static IntegratedWorldMarkerData get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, STORAGE_ID);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean value) {
        if (enabled == value) return;
        enabled = value;
        markDirty();
    }

    private static IntegratedWorldMarkerData fromNbt(
            NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        IntegratedWorldMarkerData data = new IntegratedWorldMarkerData();
        data.enabled = nbt.getBoolean("enabled");
        return data;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        nbt.putBoolean("enabled", enabled);
        nbt.putInt("dataVersion", 1);
        return nbt;
    }
}
