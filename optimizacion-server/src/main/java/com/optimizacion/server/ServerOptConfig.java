package com.optimizacion.server;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Configuracion ligera del modulo de servidor.
 */
public final class ServerOptConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue COORDINATE_CHUNKY_DH;
    public static final ModConfigSpec.BooleanValue AUTO_THROTTLE_PREGEN;
    public static final ModConfigSpec.DoubleValue PAUSE_MSPT_THRESHOLD;
    public static final ModConfigSpec.DoubleValue RESUME_MSPT_THRESHOLD;

    public static final ModConfigSpec.BooleanValue ENABLE_DISTANT_MOB_THROTTLE;
    public static final ModConfigSpec.IntValue DISTANT_MOB_RANGE_BLOCKS;
    public static final ModConfigSpec.IntValue DISTANT_MOB_TICK_INTERVAL;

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
        builder.pop();

        builder.push("entidades_lejanas");
        ENABLE_DISTANT_MOB_THROTTLE = builder
                .comment("Reduce ticks de mobs comunes lejos de jugadores para ahorrar CPU sin afectar granjas cercanas.")
                .define("activarAhorroMobsLejanos", true);
        DISTANT_MOB_RANGE_BLOCKS = builder
                .comment("Distancia minima en bloques al jugador mas cercano para aplicar ahorro de ticks.")
                .defineInRange("distanciaMobsLejanos", 48, 24, 128);
        DISTANT_MOB_TICK_INTERVAL = builder
                .comment("Ejecuta 1 de cada N ticks completos en mobs lejanos (2 = mitad de carga).")
                .defineInRange("intervaloTickMobsLejanos", 3, 2, 6);
        builder.pop();

        SPEC = builder.build();
    }

    private ServerOptConfig() {
    }
}
