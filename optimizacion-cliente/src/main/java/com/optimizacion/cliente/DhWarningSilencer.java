package com.optimizacion.cliente;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Silencia avisos informativos o alarmistas innecesarios de Distant Horizons
 * (por ejemplo Chunky detectado, G1GC, memoria baja o falta de C2ME) manteniendo errores reales.
 */
public final class DhWarningSilencer {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final List<String> WARNING_CONFIG_FIELDS = List.of(
            "showLowMemoryWarningOnStartup",
            "showPoolInsufficientMemoryWarning",
            "showHighVanillaRenderDistanceWarning",
            "showReplayWarningOnStartup",
            "showUpdateQueueOverloadedChatWarning",
            "showSlowWorldGenSettingWarnings",
            "showModCompatibilityWarningsOnStartup",
            "logGarbageCollectorWarning",
            "showGarbageCollectorWarning",
            "logExplicitGcDisabledWarning",
            "showExplicitGcDisabledWarning"
    );

    private static final List<String> SUPPRESSED_WARNING_MARKERS = List.of(
            "Chunky detected",
            "Chunky can cause DH LODs to have holes",
            "G1 Garbage collector detected",
            "Explicit Garbage Collection Disabled",
            "Low memory detected",
            "Insufficient memory detected",
            "High vanilla render distance detected",
            "C2ME missing",
            "Replay detected",
            "Distant Horizons overloaded"
    );

    private DhWarningSilencer() {
    }

    public static void applyConfigOverrides() {
        if (!ClientOptConfig.shouldSilenceWarnings()) {
            return;
        }
        try {
            Class<?> warningClass = Class.forName("com.seibel.distanthorizons.core.config.Config$Common$Logging$Warning");
            Class<?> entryClass = Class.forName("com.seibel.distanthorizons.core.config.types.ConfigEntry");
            Method setWithoutSaving = entryClass.getMethod("setWithoutSaving", Object.class);

            for (String fieldName : WARNING_CONFIG_FIELDS) {
                Field field = warningClass.getField(fieldName);
                Object entry = field.get(null);
                if (entry != null) {
                    setWithoutSaving.invoke(entry, Boolean.FALSE);
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("No se pudieron ajustar flags de avisos de Distant Horizons", t);
        }
    }

    public static boolean shouldSuppressWarningMessage(String message) {
        if (message == null || message.isEmpty() || !ClientOptConfig.shouldSilenceWarnings()) {
            return false;
        }
        for (String marker : SUPPRESSED_WARNING_MARKERS) {
            if (message.contains(marker)) {
                return true;
            }
        }
        return false;
    }
}
