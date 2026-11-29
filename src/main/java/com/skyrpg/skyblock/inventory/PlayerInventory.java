package com.skyrpg.skyblock.inventory;

import com.skyrpg.skyblock.item.ItemDefinition;
import com.skyrpg.skyblock.item.ItemInstance;
import com.skyrpg.skyblock.item.ItemInstanceNbtCodec;
import com.skyrpg.skyblock.item.ItemRegistry;
import com.skyrpg.skyblock.item.ItemType;
import com.skyrpg.skyblock.stats.StatModifier;
import com.skyrpg.skyblock.stats.StatSource;
import com.skyrpg.skyblock.stats.StatType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;

import java.util.*;

/**
 * Logical SkyBlock inventory, separate from vanilla's inventory.
 *
 * <p>The item container is instance-backed. The legacy ID/count view remains
 * available as a read-only aggregation for existing Core and extension callers.</p>
 */
public final class PlayerInventory {
    public static final int CAPACITY = 36;
    public static final int ACCESSORY_BAG_CAPACITY = 18;

    private final List<ItemInstance> instances = new ArrayList<>();
    private final List<NbtCompound> quarantinedInstances = new ArrayList<>();
    private final EnumMap<EquipmentSlot, String> equipment = new EnumMap<>(EquipmentSlot.class);
    private final List<String> accessoryBag = new ArrayList<>();
    private final EnumMap<EquipmentSlot, String> reforges = new EnumMap<>(EquipmentSlot.class);

    /** Compatibility snapshot aggregated by definition ID; mutating it never mutates the inventory. */
    public Map<String, Integer> getItems() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (ItemInstance instance : instances) {
            counts.merge(instance.definitionId().toString(), instance.count(), Integer::sum);
        }
        return Collections.unmodifiableMap(counts);
    }

    /** Stable per-stack view for instance-aware Core systems. */
    public List<ItemInstance> getItemInstances() { return List.copyOf(instances); }

    public Optional<ItemInstance> getItemInstance(UUID instanceId) {
        if (instanceId == null) return Optional.empty();
        return instances.stream().filter(item -> item.instanceId().equals(instanceId)).findFirst();
    }

    /** Replaces one existing stack while preserving its container position and identity. */
    public boolean replaceItemInstance(ItemInstance replacement) {
        if (replacement == null) return false;
        for (int i = 0; i < instances.size(); i++) {
            if (!instances.get(i).instanceId().equals(replacement.instanceId())) continue;
            ItemDefinition definition = ItemRegistry.get(replacement.definitionId().toString()).orElse(null);
            if (definition == null) return false;
            try {
                replacement.validateAgainst(definition);
            } catch (IllegalArgumentException invalid) {
                return false;
            }
            instances.set(i, replacement);
            return true;
        }
        return false;
    }

    public Map<EquipmentSlot, String> getEquipment() { return Collections.unmodifiableMap(equipment); }
    public List<String> getAccessoryBag() { return Collections.unmodifiableList(accessoryBag); }
    public Map<EquipmentSlot, String> getReforges() { return Collections.unmodifiableMap(reforges); }
    public String getReforge(EquipmentSlot slot) { return reforges.get(slot); }

    public void setReforge(EquipmentSlot slot, String reforgeId) {
        if (slot == null || slot == EquipmentSlot.ACCESSORY || reforgeId == null || reforgeId.isBlank()) return;
        reforges.put(slot, reforgeId.trim().toLowerCase(Locale.ROOT));
    }

    public int getCount(String itemId) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null) return 0;
        int count = 0;
        for (ItemInstance instance : instances) {
            if (matchesDefinition(instance, definition)) {
                count = Math.addExact(count, instance.count());
            }
        }
        return count;
    }

    public int getUsedSlots() { return instances.size(); }

    private static boolean matchesDefinition(ItemInstance instance, ItemDefinition definition) {
        return ItemRegistry.get(instance.definitionId().toString())
                .map(resolved -> resolved.id().equals(definition.id())).orElse(false);
    }

    /**
     * Inserts ordinary, unmodified stacks. Existing compatible stacks are filled
     * first; new stacks receive independent UUIDs. The operation is all-or-nothing.
     */
    public boolean add(String itemId, int count) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null || count <= 0) return false;

        long current = getCount(definition.id());
        if ((long) count + current > Integer.MAX_VALUE) return false;
        int remaining = count;
        int freeCapacity = (CAPACITY - instances.size()) * definition.maxStackSize();
        for (ItemInstance instance : instances) {
            if (matchesDefinition(instance, definition) && !instance.hasInstanceState()) {
                freeCapacity += definition.maxStackSize() - instance.count();
            }
        }
        if (remaining > freeCapacity) return false;

        for (int i = 0; i < instances.size() && remaining > 0; i++) {
            ItemInstance existing = instances.get(i);
            if (!matchesDefinition(existing, definition) || existing.hasInstanceState() || existing.count() >= definition.maxStackSize()) continue;
            int moved = Math.min(remaining, definition.maxStackSize() - existing.count());
            ItemInstance addition = ItemInstance.create(definition, moved);
            ItemInstance merged = existing.mergeFrom(addition, definition).orElse(null);
            if (merged == null) return false;
            instances.set(i, merged);
            remaining -= moved;
        }

        while (remaining > 0) {
            int stackSize = Math.min(remaining, definition.maxStackSize());
            instances.add(ItemInstance.create(definition, stackSize));
            remaining -= stackSize;
        }
        return true;
    }

    /** Removes a quantity from ordinary stacks; stateful stacks are never silently consumed. */
    public boolean remove(String itemId, int count) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null || count <= 0 || getCount(definition.id()) < count) return false;

        int ordinaryAvailable = instances.stream()
                .filter(item -> matchesDefinition(item, definition) && !item.hasInstanceState())
                .mapToInt(ItemInstance::count).sum();
        if (ordinaryAvailable < count) return false;

        int remaining = count;
        for (int i = instances.size() - 1; i >= 0 && remaining > 0; i--) {
            ItemInstance existing = instances.get(i);
            if (!matchesDefinition(existing, definition) || existing.hasInstanceState()) continue;
            if (existing.count() <= remaining) {
                remaining -= existing.count();
                instances.remove(i);
            } else {
                ItemInstance.SplitResult split = existing.split(remaining);
                instances.set(i, split.remainder());
                remaining = 0;
            }
        }
        return remaining == 0;
    }

    public boolean equip(String itemId) {
        ItemDefinition def = ItemRegistry.get(itemId).orElse(null);
        if (def == null || !def.isEquippable() || getCount(def.id()) < 1) return false;
        EquipmentSlot slot = def.equipmentSlot();
        String previous = equipment.get(slot);
        if (previous != null && !add(previous, 1)) return false;
        if (!remove(def.id(), 1)) {
            if (previous != null) remove(previous, 1);
            return false;
        }
        equipment.put(slot, def.id());
        if (previous != null) reforges.remove(slot);
        return true;
    }

    public boolean unequip(EquipmentSlot slot) {
        String itemId = equipment.get(slot);
        if (itemId == null || !add(itemId, 1)) return false;
        equipment.remove(slot);
        reforges.remove(slot);
        return true;
    }

    /** Moves one accessory into the bag. Duplicate copies may be stored; line resolution prevents stacking. */
    public boolean addAccessory(String itemId) {
        ItemDefinition def = ItemRegistry.get(itemId).orElse(null);
        if (def == null || def.type() != ItemType.ACCESSORY || accessoryBag.size() >= ACCESSORY_BAG_CAPACITY
                || getCount(def.id()) < 1) return false;
        if (!remove(def.id(), 1)) return false;
        accessoryBag.add(def.id());
        return true;
    }

    /** Returns an accessory to the logical inventory; the bag is unchanged if inventory insertion fails. */
    public boolean removeAccessory(String itemId) {
        ItemDefinition def = ItemRegistry.get(itemId).orElse(null);
        if (def == null) return false;
        int index = accessoryBag.indexOf(def.id());
        if (index < 0 || !add(def.id(), 1)) return false;
        accessoryBag.remove(index);
        return true;
    }

    /** Resolves duplicate items and upgrade lines; only the highest rarity in each line is effective. */
    public List<String> getEffectiveAccessories() {
        Map<String, ItemDefinition> winners = new LinkedHashMap<>();
        for (String id : accessoryBag) {
            ItemDefinition candidate = ItemRegistry.get(id).orElse(null);
            if (candidate == null || candidate.type() != ItemType.ACCESSORY) continue;
            ItemDefinition current = winners.get(candidate.accessoryLine());
            if (current == null || candidate.rarity().upgradeRank() > current.rarity().upgradeRank()
                    || (candidate.rarity() == current.rarity()
                    && candidate.accessoryPower() > current.accessoryPower())) {
                winners.put(candidate.accessoryLine(), candidate);
            }
        }
        return winners.values().stream().map(ItemDefinition::id).toList();
    }

    public List<StatModifier> getStatModifiers() { return getStatModifiers(false); }

    /** Ender Armor's set bonus doubles its own item and reforge stats only while in The End. */
    public List<StatModifier> getStatModifiers(boolean inEnd) {
        List<StatModifier> result = new ArrayList<>();
        equipment.forEach((slot, id) -> {
            boolean doublePiece = inEnd && isEnderArmorPiece(id);
            double multiplier = doublePiece ? 2.0 : 1.0;
            addItemModifiers(result, "equipment:" + slot.id() + ":" + id, id, StatSource.EQUIPMENT, multiplier);
            String reforgeId = reforges.get(slot);
            if (reforgeId != null) {
                for (StatModifier modifier : com.skyrpg.skyblock.reforge.ReforgeManager.modifiers(slot, reforgeId)) {
                    result.add(doublePiece ? new StatModifier(modifier.sourceId(), modifier.stat(),
                            modifier.amount() * 2.0, modifier.operation(), modifier.source()) : modifier);
                }
            }
        });
        for (String id : getEffectiveAccessories()) {
            addItemModifiers(result, "accessory:" + id, id, StatSource.ACCESSORY, 1.0);
        }
        return List.copyOf(result);
    }

    private static boolean isEnderArmorPiece(String id) {
        return "ender_helmet".equals(id) || "ender_chestplate".equals(id)
                || "ender_leggings".equals(id) || "ender_boots".equals(id);
    }

    private static void addItemModifiers(List<StatModifier> result, String source, String id,
                                         StatSource category, double multiplier) {
        ItemRegistry.get(id).ifPresent(def -> def.stats().forEach((stat, amount) ->
                result.add(new StatModifier(source, stat, amount * multiplier,
                        StatModifier.Operation.ADDITIVE, category))));
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putInt("formatVersion", 2);

        NbtList encodedInstances = new NbtList();
        for (ItemInstance instance : instances) encodedInstances.add(ItemInstanceNbtCodec.encode(instance));
        nbt.put("instances", encodedInstances);

        // Keep a derived legacy view for downgrade compatibility and existing external readers.
        NbtList legacyItems = new NbtList();
        getItems().forEach((id, count) -> {
            NbtCompound entry = new NbtCompound();
            entry.putString("id", id);
            entry.putInt("count", count);
            legacyItems.add(entry);
        });
        nbt.put("items", legacyItems);

        NbtList quarantine = new NbtList();
        quarantinedInstances.forEach(tag -> quarantine.add(tag.copy()));
        nbt.put("quarantinedInstances", quarantine);

        NbtCompound equipped = new NbtCompound();
        equipment.forEach((slot, id) -> equipped.putString(slot.id(), id));
        nbt.put("equipment", equipped);
        NbtCompound reforgeData = new NbtCompound();
        reforges.forEach((slot, id) -> reforgeData.putString(slot.id(), id));
        nbt.put("reforges", reforgeData);
        NbtList accessories = new NbtList();
        accessoryBag.forEach(id -> accessories.add(NbtString.of(id)));
        nbt.put("accessoryBag", accessories);
        return nbt;
    }

    public static PlayerInventory fromNbt(NbtCompound nbt) {
        PlayerInventory inventory = new PlayerInventory();
        if (nbt.contains("instances", NbtElement.LIST_TYPE)) {
            NbtList stored = nbt.getList("instances", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < stored.size(); i++) {
                NbtCompound raw = stored.getCompound(i).copy();
                try {
                    ItemInstance instance = ItemInstanceNbtCodec.decode(raw);
                    if (inventory.instances.size() >= CAPACITY) {
                        inventory.quarantinedInstances.add(raw);
                    } else {
                        inventory.instances.add(instance);
                    }
                } catch (RuntimeException invalid) {
                    inventory.quarantinedInstances.add(raw);
                }
            }
        } else {
            // Legacy ID/count inventories are upgraded in memory; the next save writes instance NBT.
            NbtList legacy = nbt.getList("items", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < legacy.size(); i++) {
                NbtCompound entry = legacy.getCompound(i);
                String id = entry.getString("id");
                int count = entry.getInt("count");
                if (count > 0 && !inventory.add(id, count)) {
                    NbtCompound overflow = entry.copy();
                    overflow.putString("quarantineReason", "legacy_inventory_capacity_or_definition_error");
                    inventory.quarantinedInstances.add(overflow);
                }
            }
        }

        NbtList quarantined = nbt.getList("quarantinedInstances", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < quarantined.size(); i++) inventory.quarantinedInstances.add(quarantined.getCompound(i).copy());

        NbtCompound equipped = nbt.getCompound("equipment");
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot == EquipmentSlot.ACCESSORY) continue;
            String id = equipped.getString(slot.id());
            ItemDefinition def = ItemRegistry.get(id).orElse(null);
            if (def != null && def.isEquippable() && def.equipmentSlot() == slot) inventory.equipment.put(slot, id);
        }
        NbtCompound reforgeData = nbt.getCompound("reforges");
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot == EquipmentSlot.ACCESSORY) continue;
            String reforgeId = reforgeData.getString(slot.id());
            if (!reforgeId.isBlank() && inventory.equipment.containsKey(slot)) inventory.reforges.put(slot, reforgeId);
        }
        NbtList accessories = nbt.getList("accessoryBag", NbtElement.STRING_TYPE);
        for (int i = 0; i < accessories.size() && inventory.accessoryBag.size() < ACCESSORY_BAG_CAPACITY; i++) {
            String id = accessories.getString(i);
            ItemDefinition def = ItemRegistry.get(id).orElse(null);
            if (def != null && def.type() == ItemType.ACCESSORY) inventory.accessoryBag.add(def.id());
        }
        return inventory;
    }

    public List<NbtCompound> getQuarantinedInstances() {
        return quarantinedInstances.stream().map(NbtCompound::copy).toList();
    }
}
