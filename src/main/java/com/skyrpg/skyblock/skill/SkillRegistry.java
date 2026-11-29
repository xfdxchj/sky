package com.skyrpg.skyblock.skill;

import net.minecraft.util.Identifier;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Runtime registry for built-in and extension-provided skills. */
public final class SkillRegistry {
    private static final Map<Identifier, SkillRegistration> SKILLS = new LinkedHashMap<>();
    private static final double[] STANDARD_XP = {
            50, 125, 200, 300, 500, 750, 1_000, 1_500, 2_000, 3_500,
            5_000, 7_500, 10_000, 15_000, 20_000, 30_000, 50_000, 75_000, 100_000, 200_000,
            300_000, 400_000, 500_000, 600_000, 700_000, 800_000, 900_000, 1_000_000, 1_100_000, 1_200_000,
            1_300_000, 1_400_000, 1_500_000, 1_600_000, 1_700_000, 1_800_000, 1_900_000, 2_000_000, 2_100_000, 2_200_000,
            2_300_000, 2_400_000, 2_500_000, 2_600_000, 2_750_000, 2_900_000, 3_100_000, 3_400_000, 3_700_000, 4_000_000,
            4_300_000, 4_600_000, 4_900_000, 5_200_000, 5_500_000, 5_800_000, 6_100_000, 6_400_000, 6_700_000, 7_000_000
    };
    private static final double[] RUNECRAFTING_XP = {
            50, 100, 125, 160, 200, 250, 315, 400, 500, 625,
            785, 1_000, 1_250, 1_600, 2_000, 2_465, 3_125, 4_000, 5_000, 6_200,
            7_800, 9_800, 12_200, 15_300, 19_050
    };
    private static final double[] SOCIAL_XP = {
            50, 100, 150, 250, 500, 750, 1_000, 1_250, 1_500, 2_000,
            2_500, 3_000, 3_750, 4_500, 6_000, 8_000, 10_000, 12_500, 15_000, 20_000,
            25_000, 30_000, 35_000, 40_000, 50_000
    };
    private static boolean builtinsRegistered;
    private SkillRegistry() {}

    public static synchronized void registerBuiltins() {
        if (builtinsRegistered) return;
        for (SkillType type : SkillType.values()) {
            String lower = type.name().toLowerCase(Locale.ROOT);
            String name = Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
            double[] curve = switch (type) {
                case RUNECRAFTING -> RUNECRAFTING_XP;
                case SOCIAL -> SOCIAL_XP;
                default -> STANDARD_XP;
            };
            int maxLevel = switch (type) {
                case FORAGING -> 57;
                case FISHING, ALCHEMY, CARPENTRY, HUNTING -> 50;
                case RUNECRAFTING, SOCIAL -> 25;
                default -> 60;
            };
            register(new SkillRegistration(type.identifier(), name, maxLevel,
                    java.util.Arrays.stream(curve).limit(maxLevel).boxed().toList()));
        }
        builtinsRegistered = true;
    }

    public static synchronized boolean register(SkillRegistration definition) {
        if (definition == null || SKILLS.containsKey(definition.id())) return false;
        SKILLS.put(definition.id(), definition);
        return true;
    }

    public static Optional<SkillRegistration> get(Identifier id) {
        return Optional.ofNullable(id == null ? null : SKILLS.get(id));
    }

    public static Optional<SkillRegistration> resolve(String rawId) {
        if (rawId == null || rawId.isBlank()) return Optional.empty();
        String normalized = rawId.trim().toLowerCase(Locale.ROOT);
        Identifier id = Identifier.tryParse(normalized.contains(":") ? normalized : "skyblockrpg:" + normalized);
        return get(id);
    }

    public static Collection<SkillRegistration> all() {
        return Collections.unmodifiableCollection(SKILLS.values());
    }
}
