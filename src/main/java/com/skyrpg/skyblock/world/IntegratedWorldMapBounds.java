package com.skyrpg.skyblock.world;

import java.util.List;
import java.util.Optional;

/**
 * Conservative X/Z envelopes measured from the integrated save's occupied MCA
 * chunks. Y is intentionally unbounded: private islands must not be allocated
 * above or below a public destination's terrain envelope.
 *
 * Source: Integrated World Save Audit workflow run 46278690923.
 */
public final class IntegratedWorldMapBounds {
    public record Destination(String id, WorldRegionBounds bounds) {}

    private static final String OVERWORLD = "minecraft:overworld";
    private static final List<Destination> DESTINATIONS = List.of(
            destination("hub", -672, 576, -688, 560),
            destination("gold_mine", 9488, 10464, 9152, 10432),
            destination("deep_caverns", 19632, 20448, 9568, 10480),
            destination("dwarven_mines", 29424, 30672, 9472, 10528),
            destination("crystal_hollows", 39568, 41504, 9648, 11504),
            destination("the_park", 9120, 10432, 19456, 20496),
            destination("spiders_den", 18896, 20576, 18928, 20608),
            destination("the_end", 28832, 30432, 19184, 20432),
            destination("crimson_isle", 39600, 40432, 19600, 20432),
            destination("farming_islands", 9632, 10784, 28992, 30336),
            destination("dungeon_hub", 19504, 20416, 29584, 30480)
    );

    private IntegratedWorldMapBounds() {}

    private static Destination destination(String id, int minX, int maxX, int minZ, int maxZ) {
        return new Destination(id, new WorldRegionBounds(
                OVERWORLD, minX, Integer.MIN_VALUE, minZ,
                maxX, Integer.MAX_VALUE, maxZ));
    }

    public static List<Destination> all() {
        return DESTINATIONS;
    }

    public static Optional<String> overlappingDestination(WorldRegionBounds candidate) {
        if (candidate == null) return Optional.empty();
        return DESTINATIONS.stream()
                .filter(destination -> destination.bounds().overlaps(candidate))
                .map(Destination::id)
                .findFirst();
    }
}
