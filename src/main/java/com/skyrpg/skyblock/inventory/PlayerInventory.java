package com.skyrpg.skyblock.inventory;

import com.skyrpg.skyblock.item.ItemDefinition;
import com.skyrpg.skyblock.item.ItemInstance;
import com.skyrpg.skyblock.item.ItemInstanceNbtCodec;
import com.skyrpg.skyblock.item.ItemRegistry;
import com.skyrpg.skyblock.item.ItemType;
import com.skyrpg.skyblock.reforge.ReforgeDefinition;
import com.skyrpg.skyblock.reforge.ReforgeRegistry;
import com.skyrpg.skyblock.stats.StatModifier;
import com.skyrpg.skyblock.stats.StatSource;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;

import java.util.*;

/**
 * Logical SkyBlock inventory. Every owned item has one stable ItemInstance identity;
 * backpack, equipment and accessory bag contain references into the same instance table.
 */
public final class PlayerInventory {
    public static final int CAPACITY = 36;
    public static final int ACCESSORY_BAG_CAPACITY = 18;
    private static final int FORMAT_VERSION = 3;

    private final Map<UUID, ItemInstance> instances = new LinkedHashMap<>();
    private final List<UUID> inventoryRefs = new ArrayList<>();
    private final EnumMap<EquipmentSlot, UUID> equipmentRefs = new EnumMap<>(EquipmentSlot.class);
    private final List<UUID> accessoryRefs = new ArrayList<>();
    private final List<NbtCompound> quarantinedInstances = new ArrayList<>();
    private final NbtCompound legacyExtensions = new NbtCompound();

    /** Legacy ID/count snapshot of backpack contents only. */
    public Map<String, Integer> getItems() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (UUID ref : inventoryRefs) {
            ItemInstance instance = instances.get(ref);
            if (instance != null) {
                String id = ItemRegistry.get(instance.definitionId().toString())
                        .map(ItemDefinition::id).orElse(instance.definitionId().toString());
                counts.merge(id, instance.count(), Integer::sum);
            }
        }
        return Collections.unmodifiableMap(counts);
    }

    public List<ItemInstance> getItemInstances() { return List.copyOf(instances.values()); }
    public Optional<ItemInstance> getItemInstance(UUID id) { return Optional.ofNullable(instances.get(id)); }
    public List<UUID> getInventoryReferences() { return List.copyOf(inventoryRefs); }
    public Map<EquipmentSlot, UUID> getEquipmentReferences() { return Collections.unmodifiableMap(equipmentRefs); }
    public List<UUID> getAccessoryReferences() { return List.copyOf(accessoryRefs); }

    /** Replaces an item in-place; its UUID and container reference remain unchanged. */
    public boolean replaceItemInstance(ItemInstance replacement) {
        if (replacement == null || !instances.containsKey(replacement.instanceId())) return false;
        ItemDefinition definition = ItemRegistry.get(replacement.definitionId().toString()).orElse(null);
        if (definition == null) return false;
        try {
            replacement.validateAgainst(definition);
            if (!replacement.reforgeId().isBlank()) {
                ReforgeDefinition reforge = ReforgeRegistry.get(replacement.reforgeId()).orElse(null);
                if (reforge == null || definition.equipmentSlot() == null
                        || !reforge.allows(definition.equipmentSlot().id())) return false;
            }
        } catch (IllegalArgumentException invalid) {
            return false;
        }
        instances.put(replacement.instanceId(), replacement);
        return true;
    }

    /** Compatibility view for existing Core callers. */
    public Map<EquipmentSlot, String> getEquipment() {
        EnumMap<EquipmentSlot, String> result = new EnumMap<>(EquipmentSlot.class);
        equipmentRefs.forEach((slot, ref) -> {
            ItemInstance item = instances.get(ref);
            if (item != null) result.put(slot, ItemRegistry.get(item.definitionId().toString())
                    .map(ItemDefinition::id).orElse(item.definitionId().toString()));
        });
        return Collections.unmodifiableMap(result);
    }

    public List<String> getAccessoryBag() {
        return accessoryRefs.stream().map(instances::get).filter(Objects::nonNull)
                .map(item -> ItemRegistry.get(item.definitionId().toString())
                        .map(ItemDefinition::id).orElse(item.definitionId().toString())).toList();
    }

    /** Compatibility view; reforge state itself is stored on the equipped instance. */
    public Map<EquipmentSlot, String> getReforges() {
        EnumMap<EquipmentSlot, String> result = new EnumMap<>(EquipmentSlot.class);
        equipmentRefs.forEach((slot, ref) -> {
            ItemInstance item = instances.get(ref);
            if (item != null && !item.reforgeId().isBlank()) result.put(slot, item.reforgeId());
        });
        return Collections.unmodifiableMap(result);
    }

    public String getReforge(EquipmentSlot slot) {
        UUID ref = equipmentRefs.get(slot);
        ItemInstance item = ref == null ? null : instances.get(ref);
        return item == null || item.reforgeId().isBlank() ? null : item.reforgeId();
    }

    public void setReforge(EquipmentSlot slot, String reforgeId) {
        if (slot == null || slot == EquipmentSlot.ACCESSORY || reforgeId == null || reforgeId.isBlank()) return;
        UUID ref = equipmentRefs.get(slot);
        ItemInstance item = ref == null ? null : instances.get(ref);
        if (item == null) return;
        ItemDefinition definition = ItemRegistry.get(item.definitionId().toString()).orElse(null);
        ReforgeDefinition reforge = ReforgeRegistry.get(reforgeId).orElse(null);
        if (definition == null || reforge == null || !definition.reforgeable() || !reforge.allows(slot.id())) return;
        try {
            instances.put(ref, item.withReforge(reforge.id(), definition));
        } catch (IllegalArgumentException ignored) {
            // Invalid reforge data must never replace a valid equipped item.
        }
    }

    public int getCount(String itemId) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null) return 0;
        int count = 0;
        for (UUID ref : inventoryRefs) {
            ItemInstance item = instances.get(ref);
            if (item != null && matchesDefinition(item, definition)) count = Math.addExact(count, item.count());
        }
        return count;
    }

    public int getUsedSlots() { return inventoryRefs.size(); }
    public int getOwnedInstanceCount() { return instances.size(); }

    private static boolean matchesDefinition(ItemInstance instance, ItemDefinition definition) {
        return ItemRegistry.get(instance.definitionId().toString())
                .map(resolved -> resolved.id().equals(definition.id())).orElse(false);
    }

    /** Adds ordinary, unmodified stacks atomically. */
    public boolean add(String itemId, int count) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null || count <= 0) return false;
        long current = getCount(definition.id());
        if ((long) current + count > Integer.MAX_VALUE) return false;

        int freeCapacity = (CAPACITY - inventoryRefs.size()) * definition.maxStackSize();
        for (UUID ref : inventoryRefs) {
            ItemInstance item = instances.get(ref);
            if (item != null && matchesDefinition(item, definition) && !item.hasInstanceState()) {
                freeCapacity += definition.maxStackSize() - item.count();
            }
        }
        if (count > freeCapacity) return false;

        int remaining = count;
        for (UUID ref : inventoryRefs) {
            if (remaining == 0) break;
            ItemInstance existing = instances.get(ref);
            if (existing == null || !matchesDefinition(existing, definition)
                    || existing.hasInstanceState() || existing.count() >= definition.maxStackSize()) continue;
            int moved = Math.min(remaining, definition.maxStackSize() - existing.count());
            ItemInstance addition = ItemInstance.create(definition, moved);
            ItemInstance merged = existing.mergeFrom(addition, definition).orElse(null);
            if (merged == null) return false;
            instances.put(ref, merged);
            remaining -= moved;
        }
        while (remaining > 0) {
            int stackSize = Math.min(remaining, definition.maxStackSize());
            ItemInstance created = ItemInstance.create(definition, stackSize);
            instances.put(created.instanceId(), created);
            inventoryRefs.add(created.instanceId());
            remaining -= stackSize;
        }
        return true;
    }

    /** Removes only ordinary backpack stacks; equipment/accessory contents are never consumed implicitly. */
    public boolean remove(String itemId, int count) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null || count <= 0 || getCount(definition.id()) < count) return false;
        int available = 0;
        for (UUID ref : inventoryRefs) {
            ItemInstance item = instances.get(ref);
            if (item != null && matchesDefinition(item, definition) && !item.hasInstanceState()) available += item.count();
        }
        if (available < count) return false;

        int remaining = count;
        for (int i = inventoryRefs.size() - 1; i >= 0 && remaining > 0; i--) {
            UUID ref = inventoryRefs.get(i);
            ItemInstance item = instances.get(ref);
            if (item == null || !matchesDefinition(item, definition) || item.hasInstanceState()) continue;
            if (item.count() <= remaining) {
                remaining -= item.count();
                inventoryRefs.remove(i);
                instances.remove(ref);
            } else {
                ItemInstance.SplitResult split = item.split(remaining);
                instances.put(ref, split.remainder());
                remaining = 0;
            }
        }
        return remaining == 0;
    }

    /**
     * Equips one matching backpack item. A swap is transactional: if the old item
     * cannot be returned to the backpack, all references and instances are restored.
     */
    public boolean equip(String itemId) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null || !definition.isEquippable()) return false;
        int index = -1;
        ItemInstance candidate = null;
        for (int i = 0; i < inventoryRefs.size(); i++) {
            ItemInstance item = instances.get(inventoryRefs.get(i));
            if (item != null && matchesDefinition(item, definition)) { index = i; candidate = item; break; }
        }
        if (candidate == null) return false;

        Map<UUID, ItemInstance> oldInstances = new LinkedHashMap<>(instances);
        List<UUID> oldInventory = new ArrayList<>(inventoryRefs);
        EnumMap<EquipmentSlot, UUID> oldEquipment = new EnumMap<>(equipmentRefs);
        UUID previous = equipmentRefs.get(definition.equipmentSlot());

        UUID equippedId;
        if (candidate.count() == 1) {
            equippedId = candidate.instanceId();
            inventoryRefs.remove(index);
        } else {
            ItemInstance.SplitResult split = candidate.split(1);
            instances.put(candidate.instanceId(), split.remainder());
            instances.put(split.split().instanceId(), split.split());
            equippedId = split.split().instanceId();
        }
        equipmentRefs.put(definition.equipmentSlot(), equippedId);

        if (previous != null && !insertExisting(previous)) {
            instances.clear(); instances.putAll(oldInstances);
            inventoryRefs.clear(); inventoryRefs.addAll(oldInventory);
            equipmentRefs.clear(); equipmentRefs.putAll(oldEquipment);
            return false;
        }
        return true;
    }

    public boolean unequip(EquipmentSlot slot) {
        UUID ref = equipmentRefs.remove(slot);
        if (ref == null) return false;
        if (insertExisting(ref)) return true;
        equipmentRefs.put(slot, ref);
        return false;
    }

    /** Moves one accessory instance into the bag without changing its identity. */
    public boolean addAccessory(String itemId) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null || definition.type() != ItemType.ACCESSORY
                || accessoryRefs.size() >= ACCESSORY_BAG_CAPACITY) return false;
        int index = -1;
        ItemInstance candidate = null;
        for (int i = 0; i < inventoryRefs.size(); i++) {
            ItemInstance item = instances.get(inventoryRefs.get(i));
            if (item != null && matchesDefinition(item, definition)) { index = i; candidate = item; break; }
        }
        if (candidate == null) return false;
        UUID movedId;
        if (candidate.count() == 1) {
            movedId = candidate.instanceId();
            inventoryRefs.remove(index);
        } else {
            ItemInstance.SplitResult split = candidate.split(1);
            instances.put(candidate.instanceId(), split.remainder());
            instances.put(split.split().instanceId(), split.split());
            movedId = split.split().instanceId();
        }
        accessoryRefs.add(movedId);
        return true;
    }

    public boolean removeAccessory(String itemId) {
        ItemDefinition definition = ItemRegistry.get(itemId).orElse(null);
        if (definition == null) return false;
        for (int i = 0; i < accessoryRefs.size(); i++) {
            UUID ref = accessoryRefs.get(i);
            ItemInstance item = instances.get(ref);
            if (item != null && matchesDefinition(item, definition)) {
                accessoryRefs.remove(i);
                if (insertExisting(ref)) return true;
                accessoryRefs.add(i, ref);
                return false;
            }
        }
        return false;
    }

    /** Returns the highest-rarity item in each accessory upgrade line. */
    public List<String> getEffectiveAccessories() {
        Map<String, ItemDefinition> winners = new LinkedHashMap<>();
        for (UUID ref : accessoryRefs) {
            ItemInstance instance = instances.get(ref);
            ItemDefinition candidate = instance == null ? null
                    : ItemRegistry.get(instance.definitionId().toString()).orElse(null);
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

    /** Insert an existing single instance into a free backpack slot; never merges away its UUID. */
    private boolean insertExisting(UUID ref) {
        if (ref == null || !instances.containsKey(ref) || inventoryRefs.size() >= CAPACITY) return false;
        if (inventoryRefs.contains(ref) || equipmentRefs.containsValue(ref) || accessoryRefs.contains(ref)) return false;
        inventoryRefs.add(ref);
        return true;
    }

    public List<StatModifier> getStatModifiers() { return getStatModifiers(false); }

    /** Ender Armor doubles its own item and reforge stats only while in The End. */
    public List<StatModifier> getStatModifiers(boolean inEnd) {
        List<StatModifier> result = new ArrayList<>();
        equipmentRefs.forEach((slot, ref) -> {
            ItemInstance instance = instances.get(ref);
            if (instance == null) return;
            String id = instance.definitionId().toString();
            boolean doubled = inEnd && isEnderArmorPiece(id);
            double multiplier = doubled ? 2.0 : 1.0;
            addItemModifiers(result, "equipment:" + slot.id() + ":" + id, id, StatSource.EQUIPMENT, multiplier);
            if (!instance.reforgeId().isBlank()) {
                for (StatModifier modifier : com.skyrpg.skyblock.reforge.ReforgeManager.modifiers(slot, instance.reforgeId())) {
                    result.add(doubled ? new StatModifier(modifier.sourceId(), modifier.stat(),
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
        return id.endsWith(":ender_helmet") || id.endsWith(":ender_chestplate")
                || id.endsWith(":ender_leggings") || id.endsWith(":ender_boots")
                || id.equals("ender_helmet") || id.equals("ender_chestplate")
                || id.equals("ender_leggings") || id.equals("ender_boots");
    }

    private static void addItemModifiers(List<StatModifier> result, String source, String id,
                                         StatSource category, double multiplier) {
        ItemRegistry.get(id).ifPresent(def -> def.stats().forEach((stat, amount) ->
                result.add(new StatModifier(source, stat, amount * multiplier,
                        StatModifier.Operation.ADDITIVE, category))));
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putInt("formatVersion", FORMAT_VERSION);
        NbtList encoded = new NbtList();
        instances.values().forEach(item -> encoded.add(ItemInstanceNbtCodec.encode(item)));
        nbt.put("instances", encoded);

        NbtList backpack = new NbtList();
        inventoryRefs.forEach(ref -> backpack.add(NbtString.of(ref.toString())));
        nbt.put("inventoryRefs", backpack);
        NbtCompound equipped = new NbtCompound();
        equipmentRefs.forEach((slot, ref) -> equipped.putString(slot.id(), ref.toString()));
        nbt.put("equipmentRefs", equipped);
        NbtList accessories = new NbtList();
        accessoryRefs.forEach(ref -> accessories.add(NbtString.of(ref.toString())));
        nbt.put("accessoryRefs", accessories);

        // Read-only downgrade compatibility fields. New versions always prefer UUID references.
        NbtList legacyItems = new NbtList();
        getItems().forEach((id, count) -> {
            NbtCompound entry = new NbtCompound();
            entry.putString("id", id);
            entry.putInt("count", count);
            legacyItems.add(entry);
        });
        nbt.put("items", legacyItems);
        NbtCompound legacyEquipment = new NbtCompound();
        getEquipment().forEach((slot, id) -> legacyEquipment.putString(slot.id(), id));
        nbt.put("equipment", legacyEquipment);
        NbtCompound legacyReforges = new NbtCompound();
        getReforges().forEach((slot, id) -> legacyReforges.putString(slot.id(), id));
        nbt.put("reforges", legacyReforges);
        NbtList legacyAccessories = new NbtList();
        getAccessoryBag().forEach(id -> legacyAccessories.add(NbtString.of(id)));
        nbt.put("accessoryBag", legacyAccessories);

        NbtList quarantine = new NbtList();
        quarantinedInstances.forEach(tag -> quarantine.add(tag.copy()));
        nbt.put("quarantinedInstances", quarantine);
        nbt.put("legacyExtensions", legacyExtensions.copy());
        return nbt;
    }

    public static PlayerInventory fromNbt(NbtCompound nbt) {
        PlayerInventory inventory = new PlayerInventory();
        if (nbt.contains("legacyExtensions", NbtElement.COMPOUND_TYPE)) {
            NbtCompound storedExtensions = nbt.getCompound("legacyExtensions");
            for (String key : storedExtensions.getKeys()) {
                inventory.legacyExtensions.put(key, storedExtensions.get(key).copy());
            }
        }
        int storedVersion = nbt.getInt("formatVersion");
        if (storedVersion > FORMAT_VERSION || storedVersion < 0) {
            inventory.quarantine(nbt, "unsupported_inventory_format_version:" + storedVersion);
            return inventory;
        }
        boolean hasReferenceFormat = nbt.contains("inventoryRefs", NbtElement.LIST_TYPE)
                || nbt.contains("equipmentRefs", NbtElement.COMPOUND_TYPE)
                || nbt.contains("accessoryRefs", NbtElement.LIST_TYPE);
        if (storedVersion >= FORMAT_VERSION
                && (!hasReferenceFormat || !nbt.contains("instances", NbtElement.LIST_TYPE))) {
            inventory.quarantine(nbt, "missing_instance_table_or_container_references");
            return inventory;
        }

        if (nbt.contains("instances", NbtElement.LIST_TYPE)) {
            NbtList stored = nbt.getList("instances", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < stored.size(); i++) {
                NbtCompound raw = stored.getCompound(i).copy();
                try {
                    ItemInstance item = ItemInstanceNbtCodec.decode(raw);
                    if (inventory.instances.putIfAbsent(item.instanceId(), item) != null) {
                        inventory.quarantine(raw, "duplicate_instance_uuid");
                    }
                } catch (RuntimeException invalid) {
                    inventory.quarantine(raw, "invalid_or_unknown_instance: " + invalid.getMessage());
                }
            }
            if (hasReferenceFormat) {
                inventory.loadReferences(nbt);
            } else {
                // Transitional v2 format: all instances were backpack stacks; legacy equipment is migrated below.
                for (ItemInstance item : inventory.instances.values()) {
                    if (inventory.inventoryRefs.size() < CAPACITY) inventory.inventoryRefs.add(item.instanceId());
                    else inventory.quarantine(ItemInstanceNbtCodec.encode(item), "backpack_capacity_exceeded");
                }
                inventory.loadLegacyEquipmentAndAccessories(nbt);
            }
        } else {
            inventory.captureLegacyExtensions(nbt);
            inventory.loadLegacyItems(nbt);
            inventory.loadLegacyEquipmentAndAccessories(nbt);
        }

        NbtList quarantined = nbt.getList("quarantinedInstances", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < quarantined.size(); i++) inventory.quarantinedInstances.add(quarantined.getCompound(i).copy());
        return inventory;
    }

    private void loadReferences(NbtCompound nbt) {
        Set<UUID> assigned = new HashSet<>();
        NbtList backpack = nbt.getList("inventoryRefs", NbtElement.STRING_TYPE);
        for (int i = 0; i < backpack.size(); i++) {
            UUID ref = parseUuid(backpack.getString(i));
            if (ref == null || !instances.containsKey(ref) || assigned.contains(ref) || inventoryRefs.size() >= CAPACITY) {
                quarantine(NbtString.of(backpack.getString(i)), "invalid_or_duplicate_inventory_reference");
            } else { assigned.add(ref); inventoryRefs.add(ref); }
        }
        NbtCompound equipped = nbt.getCompound("equipmentRefs");
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot == EquipmentSlot.ACCESSORY || !equipped.contains(slot.id(), NbtElement.STRING_TYPE)) continue;
            String raw = equipped.getString(slot.id());
            UUID ref = parseUuid(raw);
            ItemInstance item = ref == null ? null : instances.get(ref);
            ItemDefinition def = item == null ? null : ItemRegistry.get(item.definitionId().toString()).orElse(null);
            if (ref == null || item == null || assigned.contains(ref) || def == null
                    || !def.isEquippable() || def.equipmentSlot() != slot || item.count() != 1) {
                quarantine(NbtString.of(raw), "invalid_or_duplicate_equipment_reference:" + slot.id());
            } else { assigned.add(ref); equipmentRefs.put(slot, ref); }
        }
        NbtList accessories = nbt.getList("accessoryRefs", NbtElement.STRING_TYPE);
        for (int i = 0; i < accessories.size(); i++) {
            String raw = accessories.getString(i);
            UUID ref = parseUuid(raw);
            ItemInstance item = ref == null ? null : instances.get(ref);
            ItemDefinition def = item == null ? null : ItemRegistry.get(item.definitionId().toString()).orElse(null);
            if (ref == null || item == null || assigned.contains(ref) || def == null
                    || def.type() != ItemType.ACCESSORY || item.count() != 1
                    || accessoryRefs.size() >= ACCESSORY_BAG_CAPACITY) {
                quarantine(NbtString.of(raw), "invalid_or_duplicate_accessory_reference");
            } else { assigned.add(ref); accessoryRefs.add(ref); }
        }
        // Unreferenced decoded instances are preserved in quarantine rather than silently becoming inaccessible items.
        for (UUID ref : new ArrayList<>(instances.keySet())) {
            if (!assigned.contains(ref)) quarantine(ItemInstanceNbtCodec.encode(instances.remove(ref)), "orphaned_item_instance");
        }
    }

    private void captureLegacyExtensions(NbtCompound nbt) {
        Set<String> known = Set.of("formatVersion", "items", "equipment", "reforges",
                "accessoryBag", "instances", "inventoryRefs", "equipmentRefs", "accessoryRefs",
                "quarantinedInstances", "legacyExtensions");
        for (String key : nbt.getKeys()) {
            if (!known.contains(key)) legacyExtensions.put(key, nbt.get(key).copy());
        }
    }

    private void loadLegacyItems(NbtCompound nbt) {
        if (nbt.contains("items") && !nbt.contains("items", NbtElement.LIST_TYPE)) {
            quarantine(nbt.get("items"), "legacy_items_field_wrong_type");
            return;
        }
        NbtList rawItems = nbt.getList("items", NbtElement.LIST_TYPE);
        if (!rawItems.isEmpty() && rawItems.getHeldType() != NbtElement.COMPOUND_TYPE) {
            quarantine(nbt.get("items"), "legacy_items_list_element_type_invalid");
            return;
        }
        NbtList legacy = nbt.getList("items", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < legacy.size(); i++) {
            NbtCompound entry = legacy.getCompound(i);
            String id = entry.getString("id");
            int count = entry.getInt("count");
            if (count <= 0 || !add(id, count)) {
                NbtCompound raw = entry.copy();
                raw.putString("quarantineReason", "legacy_inventory_capacity_or_definition_error");
                quarantinedInstances.add(raw);
            }
        }
    }

    private void loadLegacyEquipmentAndAccessories(NbtCompound nbt) {
        if (nbt.contains("equipment") && !nbt.contains("equipment", NbtElement.COMPOUND_TYPE)) {
            quarantine(nbt.get("equipment"), "legacy_equipment_field_wrong_type");
        }
        if (nbt.contains("reforges") && !nbt.contains("reforges", NbtElement.COMPOUND_TYPE)) {
            quarantine(nbt.get("reforges"), "legacy_reforges_field_wrong_type");
        }
        NbtCompound equipped = nbt.getCompound("equipment");
        NbtCompound reforgeData = nbt.getCompound("reforges");
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot == EquipmentSlot.ACCESSORY) continue;
            String id = equipped.getString(slot.id());
            if (id.isBlank()) continue;
            ItemDefinition def = ItemRegistry.get(id).orElse(null);
            if (def == null || !def.isEquippable() || def.equipmentSlot() != slot) {
                quarantine(NbtString.of(id), "unknown_or_incompatible_legacy_equipment:" + slot.id());
                continue;
            }
            ItemInstance item = ItemInstance.create(def, 1);
            String reforgeId = reforgeData.getString(slot.id());
            if (!reforgeId.isBlank()) {
                ReforgeDefinition reforge = ReforgeRegistry.get(reforgeId).orElse(null);
                if (reforge != null && def.reforgeable() && reforge.allows(slot.id())) {
                    item = item.withReforge(reforge.id(), def);
                } else {
                    NbtCompound bad = new NbtCompound();
                    bad.putString("item", id);
                    bad.putString("reforgeId", reforgeId);
                    quarantine(bad, "unknown_or_incompatible_legacy_reforge:" + slot.id());
                }
            }
            instances.put(item.instanceId(), item);
            equipmentRefs.put(slot, item.instanceId());
        }

        if (nbt.contains("accessoryBag") && !nbt.contains("accessoryBag", NbtElement.LIST_TYPE)) {
            quarantine(nbt.get("accessoryBag"), "legacy_accessory_bag_wrong_type");
            return;
        }
        NbtList rawAccessories = nbt.getList("accessoryBag", NbtElement.LIST_TYPE);
        if (!rawAccessories.isEmpty() && rawAccessories.getHeldType() != NbtElement.STRING_TYPE) {
            quarantine(nbt.get("accessoryBag"), "legacy_accessory_list_element_type_invalid");
            return;
        }
        NbtList accessories = nbt.getList("accessoryBag", NbtElement.STRING_TYPE);
        for (int i = 0; i < accessories.size(); i++) {
            String id = accessories.getString(i);
            ItemDefinition def = ItemRegistry.get(id).orElse(null);
            if (def == null || def.type() != ItemType.ACCESSORY || accessoryRefs.size() >= ACCESSORY_BAG_CAPACITY) {
                quarantine(NbtString.of(id), "unknown_non_accessory_or_over_capacity_legacy_accessory");
                continue;
            }
            ItemInstance item = ItemInstance.create(def, 1);
            instances.put(item.instanceId(), item);
            accessoryRefs.add(item.instanceId());
        }
    }

    private void quarantine(NbtElement raw, String reason) {
        NbtCompound entry = new NbtCompound();
        entry.putString("reason", reason == null ? "unknown" : reason);
        entry.put("raw", raw == null ? NbtString.of("") : raw.copy());
        quarantinedInstances.add(entry);
    }

    private static UUID parseUuid(String raw) {
        try { return UUID.fromString(raw); } catch (RuntimeException invalid) { return null; }
    }

    public List<NbtCompound> getQuarantinedInstances() {
        return quarantinedInstances.stream().map(NbtCompound::copy).toList();
    }
}
