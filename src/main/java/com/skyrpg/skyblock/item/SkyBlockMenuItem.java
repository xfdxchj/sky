package com.skyrpg.skyblock.item;

import com.skyrpg.skyblock.SkyBlockRPG;
import com.skyrpg.skyblock.gui.GuiMenuManager;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;

/**
 * Registers and distributes the persistent SkyBlock Menu hotbar item.
 * The compass remains the Fast Travel entry inside the menu, matching the
 * original SkyBlock interaction flow.
 */
public final class SkyBlockMenuItem {
    public static final Item ITEM = Registry.register(
            Registries.ITEM,
            Identifier.of(SkyBlockRPG.MOD_ID, "skyblock_menu"),
            new Item(new Item.Settings().maxCount(1))
    );

    private SkyBlockMenuItem() {}

    public static void registerUseCallback() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(ITEM)) return TypedActionResult.pass(stack);

            if (!world.isClient && player instanceof ServerPlayerEntity serverPlayer) {
                GuiMenuManager.openMain(serverPlayer);
            }
            return TypedActionResult.success(stack, world.isClient);
        });
    }

    /** Give one menu item if the player does not already have one. */
    public static void ensurePresent(ServerPlayerEntity player) {
        boolean alreadyHasItem = player.getInventory().main.stream().anyMatch(stack -> stack.isOf(ITEM));
        if (alreadyHasItem) return;

        ItemStack stack = new ItemStack(ITEM);
        stack.set(DataComponentTypes.CUSTOM_NAME, Text.translatable("item.skyblockrpg.skyblock_menu"));
        if (player.getInventory().getStack(8).isEmpty()) {
            player.getInventory().setStack(8, stack);
            return;
        }
        if (!player.getInventory().insertStack(stack)) {
            player.sendMessage(Text.literal(
                    "Your inventory is full. Clear one slot to receive the SkyBlock Menu item; /skyblock menu remains available."
            ), false);
        }
    }
}
