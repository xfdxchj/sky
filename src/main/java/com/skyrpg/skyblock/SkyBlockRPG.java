package com.skyrpg.skyblock;

import com.skyrpg.skyblock.command.SkyBlockCommands;
import com.skyrpg.skyblock.config.SkyBlockConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.skyrpg.skyblock.profile.ProfileManager;
import com.skyrpg.skyblock.profile.PlayerHealthManager;
import com.skyrpg.skyblock.profile.PlayerHealthRegenManager;
import com.skyrpg.skyblock.profile.ManaManager;
import com.skyrpg.skyblock.item.ItemAbilityManager;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import com.skyrpg.skyblock.stats.StatEffectManager;
import com.skyrpg.skyblock.skill.SkillRegistry;
import com.skyrpg.skyblock.combat.MobRegistry;
import com.skyrpg.skyblock.item.ItemRegistry;
import com.skyrpg.skyblock.item.SkyBlockMenuItem;
import com.skyrpg.skyblock.accessory.PowerRegistry;
import com.skyrpg.skyblock.reforge.ReforgeRegistry;
import com.skyrpg.skyblock.economy.ShopRegistry;
import com.skyrpg.skyblock.region.RegionRegistry;
import com.skyrpg.skyblock.region.RegionManager;
import com.skyrpg.skyblock.warp.WarpRegistry;
import com.skyrpg.skyblock.island.IslandRegistry;
import com.skyrpg.skyblock.island.PrivateIslandManager;
import com.skyrpg.skyblock.structure.StructureRegistry;
import com.skyrpg.skyblock.map.MapRegistry;
import com.skyrpg.skyblock.map.MapAssemblyManager;
import com.skyrpg.skyblock.connection.ConnectionRegistry;
import com.skyrpg.skyblock.hub.HubRegistry;
import com.skyrpg.skyblock.hub.HubManager;
import com.skyrpg.skyblock.npc.NpcRegistry;
import com.skyrpg.skyblock.npc.NpcManager;
import com.skyrpg.skyblock.quest.QuestRegistry;
import com.skyrpg.skyblock.world.SkyBlockWorldResolver;
import com.skyrpg.skyblock.gui.SkyBlockGui;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.util.ActionResult;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.text.Text;

/**
 * Main entry point for SkyBlock RPG.
 * Keep this class limited to bootstrapping; gameplay systems belong in their own packages.
 */
public final class SkyBlockRPG implements ModInitializer {
    public static final String MOD_ID = "skyblockrpg";
    public static final String MOD_NAME = "SkyBlock RPG";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    @Override
    public void onInitialize() {
        SkyBlockConfig.load();
        SkillRegistry.registerBuiltins();
        SkyBlockGui.register();
        SkyBlockMenuItem.registerUseCallback();

        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> SkyBlockCommands.register(dispatcher)
        );

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            MobRegistry.reload(server.getResourceManager());
            ItemRegistry.reload(server.getResourceManager());
            PowerRegistry.reload(server.getResourceManager());
            ReforgeRegistry.reload(server.getResourceManager());
            ShopRegistry.reload(server.getResourceManager());
            RegionRegistry.reload(server.getResourceManager());
            WarpRegistry.reload(server.getResourceManager());
            HubRegistry.reload(server.getResourceManager());
            ConnectionRegistry.reload(server.getResourceManager());
            IslandRegistry.reload(server.getResourceManager());
            StructureRegistry.reload(server.getResourceManager());
            MapRegistry.reload(server.getResourceManager());
            MapAssemblyManager.recover(server);
            NpcRegistry.reload(server.getResourceManager());
            QuestRegistry.reload(server.getResourceManager());
            if (SkyBlockWorldResolver.resolve(server) == null) {
                LOGGER.warn("The active Overworld is not the void-based SkyBlock preset. SkyBlock-only world operations are disabled until a new world is created with the SkyBlock RPG preset.");
            } else {
                LOGGER.info("Resolved dedicated SkyBlock overworld for '{}'.", server.getSaveProperties().getLevelName());
            }
            LOGGER.info("SkyBlock RPG is active in world '{}'.", server.getSaveProperties().getLevelName());
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            MapAssemblyManager.tick(server);
            StatEffectManager.tick(server);
            for (net.minecraft.server.network.ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                RegionManager.tick(player);
                PlayerHealthManager.tick(player);
                PlayerHealthRegenManager.tick(player);
                ManaManager.tick(player);
                ItemAbilityManager.tick(server);
            }
        });

        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
            if (world.isClient || !(world instanceof net.minecraft.server.world.ServerWorld serverWorld)
                    || !(player instanceof net.minecraft.server.network.ServerPlayerEntity serverPlayer)) return true;
            return !PrivateIslandManager.isProtectedFrom(serverPlayer, serverWorld, pos);
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClient || !(player instanceof net.minecraft.server.network.ServerPlayerEntity serverPlayer)) {
                return ActionResult.PASS;
            }
            var serverWorld = serverPlayer.getServerWorld();
            var clicked = hitResult.getBlockPos();
            var placementTarget = clicked.offset(hitResult.getSide());
            if (PrivateIslandManager.isProtectedFrom(serverPlayer, serverWorld, clicked)
                    || PrivateIslandManager.isProtectedFrom(serverPlayer, serverWorld, placementTarget)) {
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });

        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClient || !(player instanceof net.minecraft.server.network.ServerPlayerEntity serverPlayer)
                    || serverPlayer.isSpectator()) return ActionResult.PASS;
            return NpcManager.interact(serverPlayer, entity) ? ActionResult.SUCCESS : ActionResult.PASS;
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            RegionManager.remove(handler.getPlayer());
            PlayerHealthManager.remove(handler.getPlayer());
            PlayerHealthRegenManager.remove(handler.getPlayer());
            ManaManager.remove(handler.getPlayer());
            ItemAbilityManager.remove(handler.getPlayer());
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            MapAssemblyManager.clear();
            RegionManager.clear();
            PlayerHealthManager.clear();
            PlayerHealthRegenManager.clear();
            ManaManager.clear();
            ItemAbilityManager.clear(server);
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            PlayerHealthManager.onRespawn(newPlayer);
            PlayerHealthRegenManager.onRespawn(newPlayer);
            ManaManager.onRespawn(newPlayer);
            ItemAbilityManager.remove(newPlayer);
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            var player = handler.getPlayer();
            var profile = ProfileManager.get(player);
            if (SkyBlockWorldResolver.resolve(server) != null) {
                SkyBlockMenuItem.ensurePresent(player);
            }
            PlayerHealthManager.onJoin(player);
            PlayerHealthRegenManager.onJoin(player);
            ManaManager.onJoin(player);

            // Hub routing is deliberately gated by a completed map assembly and
            // a separately validated, persistent landing point. Until then we
            // leave the player at the preset's safe spawn instead of guessing.
            HubManager.Result hubResult = HubManager.visit(player);
            if (!hubResult.success()) {
                player.sendMessage(Text.literal("Welcome to SkyBlock. " + hubResult.message()), false);
                if (PrivateIslandManager.get(player) == null) {
                    player.sendMessage(Text.literal(
                            "Your Private Island is not created yet. Once Hub is ready, choose Create Private Island there."
                    ), false);
                }
            }

            LOGGER.info("Loaded SkyBlock profile for {} ({}).",
                    player.getName().getString(), profile.getPlayerId());
        });

        LOGGER.info("{} v{} initialized. Hub-first routing is gated by validated Hub map data.", MOD_NAME, "0.1.0-alpha.3");
    }
}
