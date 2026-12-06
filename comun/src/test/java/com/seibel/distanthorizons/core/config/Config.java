package com.seibel.distanthorizons.core.config;

import com.seibel.distanthorizons.api.enums.config.EDhApiMcRenderingFadeMode;
import com.seibel.distanthorizons.api.enums.config.quickOptions.EDhApiQualityPreset;
import com.seibel.distanthorizons.api.enums.config.quickOptions.EDhApiThreadPreset;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.core.config.types.ConfigEntry;

/** Stub de test de la config de Distant Horizons (mismas rutas de campos que la real). */
public final class Config {
    private Config() {
    }

    public static final class Client {
        public static ConfigEntry<Boolean> quickEnableRendering = new ConfigEntry<>(true);
        public static ConfigEntry<EDhApiQualityPreset> qualityPresetSetting =
                new ConfigEntry<>(EDhApiQualityPreset.MEDIUM);
        public static ConfigEntry<EDhApiThreadPreset> threadPresetSetting =
                new ConfigEntry<>(EDhApiThreadPreset.BALANCED);

        public static final class Advanced {
            public static final class Graphics {
                public static ConfigEntry<Boolean> enableSsao = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> enableAntiAliasing = new ConfigEntry<>(true);

                public static final class Quality {
                    public static ConfigEntry<Integer> lodChunkRenderDistanceRadius = new ConfigEntry<>(256);
                    public static ConfigEntry<EDhApiMcRenderingFadeMode> vanillaFadeMode =
                            new ConfigEntry<>(EDhApiMcRenderingFadeMode.DOUBLE_PASS);
                }
            }
        }
    }

    public static final class Common {
        public static final class WorldGenerator {
            public static ConfigEntry<EDhApiGeneratorPlan> generatorPlan =
                    new ConfigEntry<>(EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS);
            public static ConfigEntry<EDhApiDistantGeneratorMode> chunkGeneratorMode =
                    new ConfigEntry<>(EDhApiDistantGeneratorMode.FEATURES);
            public static ConfigEntry<Boolean> limitIfServerUnhealthy = new ConfigEntry<>(true);
        }

        public static final class MultiThreading {
            public static ConfigEntry<Integer> numberOfThreads = new ConfigEntry<>(6);
        }

        public static final class Logging {
            public static final class Warning {
                public static ConfigEntry<Boolean> showLowMemoryWarningOnStartup = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> showPoolInsufficientMemoryWarning = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> showHighVanillaRenderDistanceWarning = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> showReplayWarningOnStartup = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> showUpdateQueueOverloadedChatWarning = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> showSlowWorldGenSettingWarnings = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> showModCompatibilityWarningsOnStartup = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> logGarbageCollectorWarning = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> showGarbageCollectorWarning = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> logExplicitGcDisabledWarning = new ConfigEntry<>(true);
                public static ConfigEntry<Boolean> showExplicitGcDisabledWarning = new ConfigEntry<>(true);
            }
        }
    }

    /** Devuelve todas las entradas a su valor por defecto y saveCount a 0. */
    public static void resetAll() {
        Client.quickEnableRendering.reset();
        Client.qualityPresetSetting.reset();
        Client.threadPresetSetting.reset();
        Client.Advanced.Graphics.enableSsao.reset();
        Client.Advanced.Graphics.enableAntiAliasing.reset();
        Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.reset();
        Client.Advanced.Graphics.Quality.vanillaFadeMode.reset();
        Common.WorldGenerator.generatorPlan.reset();
        Common.WorldGenerator.chunkGeneratorMode.reset();
        Common.WorldGenerator.limitIfServerUnhealthy.reset();
        Common.MultiThreading.numberOfThreads.reset();
        Common.Logging.Warning.showLowMemoryWarningOnStartup.reset();
        Common.Logging.Warning.showPoolInsufficientMemoryWarning.reset();
        Common.Logging.Warning.showHighVanillaRenderDistanceWarning.reset();
        Common.Logging.Warning.showReplayWarningOnStartup.reset();
        Common.Logging.Warning.showUpdateQueueOverloadedChatWarning.reset();
        Common.Logging.Warning.showSlowWorldGenSettingWarnings.reset();
        Common.Logging.Warning.showModCompatibilityWarningsOnStartup.reset();
        Common.Logging.Warning.logGarbageCollectorWarning.reset();
        Common.Logging.Warning.showGarbageCollectorWarning.reset();
        Common.Logging.Warning.logExplicitGcDisabledWarning.reset();
        Common.Logging.Warning.showExplicitGcDisabledWarning.reset();
    }
}
