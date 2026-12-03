package com.optimizacion.server;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * Configuracion ligera del modulo de servidor con listas de exclusion para maxima compatibilidad.
 */
public final class ServerOptConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue COORDINATE_CHUNKY_DH;
    public static final ModConfigSpec.BooleanValue AUTO_THROTTLE_PREGEN;
    public static final ModConfigSpec.DoubleValue PAUSE_MSPT_THRESHOLD;
    public static final ModConfigSpec.DoubleValue RESUME_MSPT_THRESHOLD;
    public static final ModConfigSpec.BooleanValue SILENCE_UNNECESSARY_WARNINGS;

    public static final ModConfigSpec.BooleanValue ENABLE_DISTANT_MOB_THROTTLE;
    public static final ModConfigSpec.IntValue DISTANT_MOB_RANGE_BLOCKS;
    public static final ModConfigSpec.IntValue DISTANT_MOB_TICK_INTERVAL;
    public static final ModConfigSpec.BooleanValue ONLY_THROTTLE_VANILLA_MOBS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_ENTITY_IDS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EXCLUDED_ENTITY_NAMESPACES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CONFLICTING_THROTTLE_MODS;

    public static final List<String> DEFAULT_EXCLUDED_ENTITY_IDS = List.of(
            "minecraft:villager",
            "minecraft:wandering_trader",
            "minecraft:zombie_villager",
            "minecraft:iron_golem",
            "minecraft:snow_golem",
            "minecraft:bee",
            "minecraft:allay",
            "minecraft:warden",
            "minecraft:elder_guardian",
            "minecraft:ravager",
            "minecraft:evoker",
            "minecraft:vindicator",
            "minecraft:axolotl",
            "minecraft:dolphin",
            "minecraft:sniffer",
            "minecraft:camel",
            "minecraft:trader_llama",
            "minecraft:shulker",
            "minecraft:frog",
            "minecraft:armadillo",
            "minecraft:turtle"
    );

    public static final List<String> DEFAULT_EXCLUDED_NAMESPACES = List.of(
            "pixelmon",
            "cobblemon",
            "minecolonies",
            "create",
            "twilightforest",
            "aether",
            "blue_skies",
            "undergarden",
            "deeperdarker",
            "eternal_starlight",
            "the_bumblezone",
            "ad_astra",
            "alexsmobs",
            "alexscaves",
            "iceandfire",
            "cataclysm",
            "mowziesmobs",
            "born_in_chaos_v1",
            "bosses_of_mass_destruction",
            "ars_nouveau",
            "irons_spellbooks",
            "guardvillagers",
            "easy_villagers",
            "touhou_little_maid",
            "naturalist",
            "friendsandfoes",
            "endermanoverhaul",
            "creeperoverhaul"
    );

    public static final List<String> DEFAULT_CONFLICTING_THROTTLE_MODS = List.of(
            "servercore",
            "performant",
            "immersive_optimization",
            "cobblemonoptimizer",
            "adaptive_performance_tweaks",
            "adaptive_performance_tweaks_spawn"
    );

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("puente_chunky_dh");
        COORDINATE_CHUNKY_DH = builder
                .comment("Pausa automaticamente la generacion distante de Distant Horizons mientras Chunky pregenera para evitar huecos y sobrecarga.")
                .define("coordinarChunkyYDH", true);
        AUTO_THROTTLE_PREGEN = builder
                .comment("Pausa temporalmente Chunky si el servidor supera el limite de MSPT y reanuda al estabilizarse.")
                .define("autoRegularPregenPorMspt", true);
        PAUSE_MSPT_THRESHOLD = builder
                .comment("MSPT maximo antes de pausar temporalmente la pregeneracion (50 ms = 20 TPS limite).")
                .defineInRange("umbralMsptPausa", 45.0, 20.0, 200.0);
        RESUME_MSPT_THRESHOLD = builder
                .comment("MSPT seguro para reanudar la pregeneracion tras una pausa automatica.")
                .defineInRange("umbralMsptReanudar", 32.0, 10.0, 100.0);
        SILENCE_UNNECESSARY_WARNINGS = builder
                .comment("Oculta avisos informativos o alarmistas innecesarios de Distant Horizons (GC, C2ME, Chunky ya coordinado) y AllTheLeaks en consola/chat.")
                .define("silenciarAvisosInnecesarios", true);
        builder.pop();

        builder.push("entidades_lejanas");
        ENABLE_DISTANT_MOB_THROTTLE = builder
                .comment("Reduce ticks de mobs comunes lejos de jugadores para ahorrar CPU sin afectar granjas cercanas.")
                .define("activarAhorroMobsLejanos", true);
        DISTANT_MOB_RANGE_BLOCKS = builder
                .comment("Distancia minima en bloques al jugador mas cercano para aplicar ahorro de ticks (64 protege granjas vanilla/AFK cercanas).")
                .defineInRange("distanciaMobsLejanos", 64, 24, 128);
        DISTANT_MOB_TICK_INTERVAL = builder
                .comment("Ejecuta 1 de cada N ticks completos en mobs lejanos (2 = mitad de carga).")
                .defineInRange("intervaloTickMobsLejanos", 3, 2, 6);
        ONLY_THROTTLE_VANILLA_MOBS = builder
                .comment("Si es true, solo optimiza mobs del namespace minecraft: y protege automaticamente todos los mods externos.")
                .define("soloMobsVanilla", true);
        EXCLUDED_ENTITY_IDS = builder
                .comment("Entidades concretas que nunca deben perder ticks (granjas de hierro, abejas, aldeanos, bosses, etc.).")
                .defineListAllowEmpty("entidadesExcluidas", DEFAULT_EXCLUDED_ENTITY_IDS, () -> "", obj -> obj instanceof String);
        EXCLUDED_ENTITY_NAMESPACES = builder
                .comment("Namespaces de mods cuyas entidades nunca seran tocadas (util aunque desactives soloMobsVanilla).")
                .defineListAllowEmpty("modsEntidadesExcluidos", DEFAULT_EXCLUDED_NAMESPACES, () -> "", obj -> obj instanceof String);
        CONFLICTING_THROTTLE_MODS = builder
                .comment("Si alguno de estos mods de ticks esta instalado, nuestro ahorro de mobs se desactiva para no chocar.")
                .defineListAllowEmpty("modsGestoresTicksExcluidos", DEFAULT_CONFLICTING_THROTTLE_MODS, () -> "", obj -> obj instanceof String);
        builder.pop();

        SPEC = builder.build();
    }

    private ServerOptConfig() {
    }

    public static boolean shouldSilenceWarnings() {
        return !SPEC.isLoaded() || SILENCE_UNNECESSARY_WARNINGS.get();
    }
}
