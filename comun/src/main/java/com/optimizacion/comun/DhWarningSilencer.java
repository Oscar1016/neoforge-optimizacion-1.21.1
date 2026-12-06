package com.optimizacion.comun;

import com.mojang.logging.LogUtils;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.core.Filter;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.filter.AbstractFilter;
import org.apache.logging.log4j.message.Message;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/**
 * Silencia avisos informativos o alarmistas innecesarios de Distant Horizons (por ejemplo Chunky detectado,
 * G1GC, memoria baja o falta de C2ME) manteniendo errores reales. Codigo comun a cliente y servidor: cada mod
 * indica con {@link #configurar(BooleanSupplier)} si el jugador quiere silenciar los avisos.
 */
public final class DhWarningSilencer {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicBoolean LOG_FILTER_INSTALLED = new AtomicBoolean(false);
    // Por defecto silencia (igual que cuando la config del mod aun no esta cargada).
    private static volatile BooleanSupplier silenciar = () -> true;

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

    /** Cada mod indica aqui su opcion de config; mientras no se llame, se silencia. */
    public static void configurar(BooleanSupplier silenciarAvisos) {
        silenciar = silenciarAvisos != null ? silenciarAvisos : () -> true;
    }

    public static boolean debeSilenciar() {
        return silenciar.getAsBoolean();
    }

    public static void applyConfigOverrides() {
        installLogFilterIfNeeded();
        if (!debeSilenciar()) {
            return;
        }
        try {
            Class<?> warningClass = Class.forName("com.seibel.distanthorizons.core.config.Config$Common$Logging$Warning");
            Class<?> entryClass = Class.forName("com.seibel.distanthorizons.core.config.types.ConfigEntry");
            Method setWithoutSaving = entryClass.getMethod("setWithoutSaving", Object.class);

            for (String fieldName : WARNING_CONFIG_FIELDS) {
                try {
                    Field field = warningClass.getField(fieldName);
                    Object entry = field.get(null);
                    if (entry != null) {
                        setWithoutSaving.invoke(entry, Boolean.FALSE);
                    }
                } catch (NoSuchFieldException ex) {
                    LOGGER.debug("Campo de aviso no presente en Distant Horizons: {}", fieldName);
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("No se pudieron ajustar flags de avisos de Distant Horizons", t);
        }
    }

    /**
     * Instala un filtro Log4j2 para suprimir avisos alarmistas de DhLogger sin usar un Mixin sobre DhLogger
     * (DistantHorizons carga DhLogger dentro de su propio IMixinConfigPlugin antes de transformar clases).
     */
    public static void installLogFilterIfNeeded() {
        if (!LOG_FILTER_INSTALLED.compareAndSet(false, true)) {
            return;
        }
        try {
            if (!(LogManager.getContext(false) instanceof LoggerContext ctx)) {
                return;
            }
            Configuration config = ctx.getConfiguration();
            if (config == null) {
                return;
            }
            DhLogWarningFilter filter = new DhLogWarningFilter();
            filter.start();
            Filter existing = config.getFilter();
            if (existing != null) {
                // Insertar antes de ThresholdFilter (onMatch=ACCEPT) para interceptar WARNs de DH antes del cortocircuito.
                config.removeFilter(existing);
                config.addFilter(filter);
                config.addFilter(existing);
            } else {
                config.addFilter(filter);
            }
            ctx.updateLoggers();
        } catch (Throwable t) {
            LOG_FILTER_INSTALLED.set(false);
            LOGGER.debug("No se pudo registrar filtro Log4j2 para Distant Horizons", t);
        }
    }

    public static boolean shouldSuppressWarningMessage(String message) {
        if (message == null || message.isEmpty() || !debeSilenciar()) {
            return false;
        }
        for (String marker : SUPPRESSED_WARNING_MARKERS) {
            if (message.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    private static Filter.Result evaluateLog(String loggerName, Level level, String message) {
        if (loggerName == null || level == null || level.intLevel() < Level.WARN.intLevel()) {
            return Filter.Result.NEUTRAL;
        }
        if (!(loggerName.startsWith("DistantHorizons") || loggerName.contains("distanthorizons"))) {
            return Filter.Result.NEUTRAL;
        }
        return shouldSuppressWarningMessage(message) ? Filter.Result.DENY : Filter.Result.NEUTRAL;
    }

    private static final class DhLogWarningFilter extends AbstractFilter {
        @Override
        public Result filter(LogEvent event) {
            if (event == null || event.getMessage() == null) {
                return Result.NEUTRAL;
            }
            return evaluateLog(event.getLoggerName(), event.getLevel(), event.getMessage().getFormattedMessage());
        }

        @Override
        public Result filter(org.apache.logging.log4j.core.Logger logger, Level level, Marker marker, Message msg, Throwable t) {
            return evaluateLog(logger != null ? logger.getName() : null, level, msg != null ? msg.getFormattedMessage() : null);
        }

        @Override
        public Result filter(org.apache.logging.log4j.core.Logger logger, Level level, Marker marker, Object msg, Throwable t) {
            return evaluateLog(logger != null ? logger.getName() : null, level, msg != null ? String.valueOf(msg) : null);
        }

        @Override
        public Result filter(org.apache.logging.log4j.core.Logger logger, Level level, Marker marker, String msg) {
            return evaluateLog(logger != null ? logger.getName() : null, level, msg);
        }

        @Override
        public Result filter(org.apache.logging.log4j.core.Logger logger, Level level, Marker marker, String msg, Object... params) {
            return evaluateLog(logger != null ? logger.getName() : null, level, msg);
        }

        @Override
        public Result filter(org.apache.logging.log4j.core.Logger logger, Level level, Marker marker, String msg, Object p0) {
            return evaluateLog(logger != null ? logger.getName() : null, level, msg);
        }

        @Override
        public Result filter(org.apache.logging.log4j.core.Logger logger, Level level, Marker marker, String msg, Object p0, Object p1) {
            return evaluateLog(logger != null ? logger.getName() : null, level, msg);
        }

        @Override
        public Result filter(org.apache.logging.log4j.core.Logger logger, Level level, Marker marker, String msg, Object p0, Object p1, Object p2) {
            return evaluateLog(logger != null ? logger.getName() : null, level, msg);
        }
    }
}
