package com.optimizacion.server;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Puente seguro y thread-safe (sin dependencias obligatorias en compilacion) entre Chunky y Distant Horizons.
 * Coordina la generacion para evitar que ambos compitan por hilos/chunks y corrompan LODs.
 */
public final class ChunkyDhBridge {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Object stateLock = new Object();
    private final Set<String> activeChunkyWorlds = new HashSet<>();
    private final Map<String, Float> lastProgressByWorld = new ConcurrentHashMap<>();
    private final Map<String, Long> lastChunksByWorld = new ConcurrentHashMap<>();
    private final Map<String, Boolean> lastCompleteByWorld = new ConcurrentHashMap<>();

    private Boolean previousGlobalDhWorldGen = null;
    private volatile boolean listenersRegistered = false;
    private volatile boolean autoPausedByMspt = false;
    private volatile String autoPausedWorld = null;
    private volatile boolean coordinateChunkyDhCached = true;
    private long lastTickStartNanos = 0L;
    private volatile double smoothedMspt = 0.0;
    private int tickCounter = 0;

    private final BooleanSupplier chunkyLoadedCheck;
    private final BooleanSupplier dhLoadedCheck;

    // Cache de reflexion para evitar lookups repetidos cada tick.
    private volatile Method chunkyGetMethod;
    private volatile Method chunkyGetApiMethod;
    private volatile Method apiIsRunningMethod;
    private volatile Method apiStartTaskMethod;
    private volatile Method apiPauseTaskMethod;
    private volatile Method apiContinueTaskMethod;
    private volatile Method apiCancelTaskMethod;

    public ChunkyDhBridge() {
        this(() -> isModLoaded("chunky"), () -> isModLoaded("distanthorizons"));
    }

    ChunkyDhBridge(BooleanSupplier chunkyLoadedCheck, BooleanSupplier dhLoadedCheck) {
        this.chunkyLoadedCheck = chunkyLoadedCheck;
        this.dhLoadedCheck = dhLoadedCheck;
    }

    private static boolean isModLoaded(String modId) {
        ModList modList = ModList.get();
        return modList != null && modList.isLoaded(modId);
    }

    public boolean isChunkyLoaded() {
        return chunkyLoadedCheck.getAsBoolean();
    }

    public boolean isDistantHorizonsLoaded() {
        return dhLoadedCheck.getAsBoolean();
    }

    public void onServerStarted() {
        synchronized (stateLock) {
            activeChunkyWorlds.clear();
            previousGlobalDhWorldGen = null;
            autoPausedByMspt = false;
            autoPausedWorld = null;
        }
        lastProgressByWorld.clear();
        lastChunksByWorld.clear();
        lastCompleteByWorld.clear();
        listenersRegistered = false;
        lastTickStartNanos = 0L;
        smoothedMspt = 0.0;
        tickCounter = 0;
        coordinateChunkyDhCached = shouldCoordinateChunkyDh();
        ensureChunkyListeners();
    }

    public void onServerStopping() {
        synchronized (stateLock) {
            activeChunkyWorlds.clear();
            restoreDhWorldGenLocked();
            autoPausedByMspt = false;
            autoPausedWorld = null;
        }
        lastProgressByWorld.clear();
        lastChunksByWorld.clear();
        lastCompleteByWorld.clear();
        listenersRegistered = false;
        lastTickStartNanos = 0L;
        smoothedMspt = 0.0;
        tickCounter = 0;
    }

    /**
     * Inicia una pregeneracion segura coordinando Chunky y Distant Horizons.
     */
    public BridgeResult startPregen(String dimensionId, double centerX, double centerZ, int radiusBlocks) {
        if (!isChunkyLoaded()) {
            return BridgeResult.error("Chunky no esta instalado en el servidor. Instalalo para usar /opt pregen.");
        }

        ensureChunkyListeners();
        Object api = getChunkyApi();
        if (api == null) {
            return BridgeResult.error("No se pudo acceder a la API de Chunky.");
        }

        try {
            boolean alreadyRunning = isChunkyRunning(api, dimensionId);
            if (alreadyRunning) {
                return BridgeResult.error("Ya hay una pregeneracion activa en " + dimensionId + ". Usa /opt status o /opt stop.");
            }

            boolean coordinate = shouldCoordinateChunkyDh();
            coordinateChunkyDhCached = coordinate;
            synchronized (stateLock) {
                if (coordinate) {
                    markWorldActiveAndPauseDhLocked(dimensionId);
                }
            }

            boolean started = Boolean.TRUE.equals(apiStartTaskMethod.invoke(
                    api, dimensionId, "square",
                    centerX, centerZ, (double) radiusBlocks, (double) radiusBlocks,
                    "concentric"
            ));

            if (!started) {
                synchronized (stateLock) {
                    activeChunkyWorlds.remove(dimensionId);
                    if (activeChunkyWorlds.isEmpty()) {
                        restoreDhWorldGenLocked();
                    }
                }
                return BridgeResult.error("Chunky rechazo la tarea para " + dimensionId + ".");
            }

            synchronized (stateLock) {
                autoPausedByMspt = false;
                autoPausedWorld = null;
            }
            lastProgressByWorld.put(dimensionId, 0.0f);
            lastChunksByWorld.put(dimensionId, 0L);
            lastCompleteByWorld.put(dimensionId, Boolean.FALSE);

            String dhNote = isDistantHorizonsLoaded() && coordinate
                    ? " (Distant Horizons pausado temporalmente para evitar huecos de LOD)"
                    : "";
            return BridgeResult.ok("Pregeneracion iniciada en " + dimensionId + " radio " + radiusBlocks + " bloques" + dhNote + ".");
        } catch (ReflectiveOperationException ex) {
            LOGGER.error("Error iniciando pregeneracion Chunky", ex);
            synchronized (stateLock) {
                activeChunkyWorlds.remove(dimensionId);
                if (activeChunkyWorlds.isEmpty()) {
                    restoreDhWorldGenLocked();
                }
            }
            return BridgeResult.error("Error al invocar ChunkyAPI: " + ex.getMessage());
        }
    }

    public BridgeResult pausePregen(String dimensionId) {
        if (!isChunkyLoaded()) {
            return BridgeResult.error("Chunky no esta instalado.");
        }
        Object api = getChunkyApi();
        if (api == null) {
            return BridgeResult.error("ChunkyAPI no disponible.");
        }
        try {
            boolean paused = Boolean.TRUE.equals(apiPauseTaskMethod.invoke(api, dimensionId));
            synchronized (stateLock) {
                if (dimensionId.equals(autoPausedWorld)) {
                    autoPausedByMspt = false;
                    autoPausedWorld = null;
                }
                if (paused) {
                    activeChunkyWorlds.remove(dimensionId);
                    if (activeChunkyWorlds.isEmpty()) {
                        restoreDhWorldGenLocked();
                    }
                }
            }
            if (paused) {
                return BridgeResult.ok("Pregeneracion pausada en " + dimensionId + ".");
            }
            return BridgeResult.error("No habia tarea activa para pausar en " + dimensionId + ".");
        } catch (ReflectiveOperationException ex) {
            return BridgeResult.error("Error pausando Chunky: " + ex.getMessage());
        }
    }

    public BridgeResult resumePregen(String dimensionId) {
        if (!isChunkyLoaded()) {
            return BridgeResult.error("Chunky no esta instalado.");
        }
        Object api = getChunkyApi();
        if (api == null) {
            return BridgeResult.error("ChunkyAPI no disponible.");
        }
        try {
            boolean coordinate = shouldCoordinateChunkyDh();
            coordinateChunkyDhCached = coordinate;
            synchronized (stateLock) {
                if (coordinate) {
                    markWorldActiveAndPauseDhLocked(dimensionId);
                }
            }
            boolean resumed = Boolean.TRUE.equals(apiContinueTaskMethod.invoke(api, dimensionId));
            if (resumed) {
                lastCompleteByWorld.put(dimensionId, Boolean.FALSE);
                synchronized (stateLock) {
                    autoPausedByMspt = false;
                    autoPausedWorld = null;
                }
                return BridgeResult.ok("Pregeneracion reanudada en " + dimensionId + ".");
            }
            synchronized (stateLock) {
                activeChunkyWorlds.remove(dimensionId);
                if (activeChunkyWorlds.isEmpty()) {
                    restoreDhWorldGenLocked();
                }
            }
            return BridgeResult.error("No hay tarea pausada para reanudar en " + dimensionId + ".");
        } catch (ReflectiveOperationException ex) {
            synchronized (stateLock) {
                activeChunkyWorlds.remove(dimensionId);
                if (activeChunkyWorlds.isEmpty()) {
                    restoreDhWorldGenLocked();
                }
            }
            return BridgeResult.error("Error reanudando Chunky: " + ex.getMessage());
        }
    }

    public BridgeResult stopPregen(String dimensionId) {
        if (!isChunkyLoaded()) {
            return BridgeResult.error("Chunky no esta instalado.");
        }
        Object api = getChunkyApi();
        if (api == null) {
            return BridgeResult.error("ChunkyAPI no disponible.");
        }
        try {
            boolean cancelled = Boolean.TRUE.equals(apiCancelTaskMethod.invoke(api, dimensionId));
            synchronized (stateLock) {
                if (dimensionId.equals(autoPausedWorld)) {
                    autoPausedByMspt = false;
                    autoPausedWorld = null;
                }
                activeChunkyWorlds.remove(dimensionId);
                if (activeChunkyWorlds.isEmpty()) {
                    restoreDhWorldGenLocked();
                }
            }
            if (cancelled) {
                return BridgeResult.ok("Pregeneracion detenida en " + dimensionId + ". Distant Horizons restaurado.");
            }
            return BridgeResult.error("No habia tarea activa para detener en " + dimensionId + ".");
        } catch (ReflectiveOperationException ex) {
            return BridgeResult.error("Error deteniendo Chunky: " + ex.getMessage());
        }
    }

    public void onServerTickPre() {
        lastTickStartNanos = System.nanoTime();
    }

    /**
     * Supervisa cada 20 ticks el MSPT del servidor para frenar Chunky si hay picos de lag
     * y restaurar Distant Horizons si una tarea externa (/chunky cancel) termino.
     */
    public void onServerTick(MinecraftServer server) {
        if (lastTickStartNanos > 0L) {
            double tickMs = (System.nanoTime() - lastTickStartNanos) / 1_000_000.0;
            smoothedMspt = smoothedMspt == 0.0 ? tickMs : (smoothedMspt * 0.8 + tickMs * 0.2);
        }

        tickCounter++;
        if (tickCounter % 20 != 0) {
            return;
        }
        coordinateChunkyDhCached = shouldCoordinateChunkyDh();
        ensureChunkyListeners();
        if (!isChunkyLoaded()) {
            return;
        }

        Set<String> trackedCopy;
        boolean pausedSnapshot;
        String pausedWorldSnapshot;
        synchronized (stateLock) {
            if (activeChunkyWorlds.isEmpty()) {
                return;
            }
            if (coordinateChunkyDhCached && previousGlobalDhWorldGen == null) {
                pauseDhWorldGenLocked();
            }
            trackedCopy = new HashSet<>(activeChunkyWorlds);
            pausedSnapshot = autoPausedByMspt;
            pausedWorldSnapshot = autoPausedWorld;
        }

        Object api = getChunkyApi();
        if (api == null) {
            return;
        }

        double mspt = smoothedMspt;
        double pauseThreshold = getPauseMsptThreshold();
        double resumeThreshold = Math.min(getResumeMsptThreshold(), pauseThreshold - 5.0);
        boolean autoThrottle = isAutoThrottleEnabled();

        try {
            String runningWorld = null;
            for (String world : trackedCopy) {
                boolean running = isChunkyRunning(api, world);
                if (running) {
                    runningWorld = world;
                } else {
                    synchronized (stateLock) {
                        boolean keepForMsptPause = autoPausedByMspt && world.equals(autoPausedWorld);
                        if (!keepForMsptPause) {
                            activeChunkyWorlds.remove(world);
                            if (activeChunkyWorlds.isEmpty()) {
                                restoreDhWorldGenLocked();
                            }
                        }
                    }
                }
            }

            if (!autoThrottle) {
                return;
            }

            if (!pausedSnapshot && runningWorld != null && mspt > pauseThreshold) {
                // Marcar la pausa antes de invocar Chunky para evitar carrera con GenerationCompleteEvent asincrono.
                synchronized (stateLock) {
                    autoPausedByMspt = true;
                    autoPausedWorld = runningWorld;
                }
                boolean paused = false;
                try {
                    paused = Boolean.TRUE.equals(apiPauseTaskMethod.invoke(api, runningWorld));
                    if (paused) {
                        LOGGER.info("Pregeneracion en {} pausada automaticamente por MSPT alto ({} ms)", runningWorld, String.format("%.1f", mspt));
                    }
                } finally {
                    if (!paused) {
                        synchronized (stateLock) {
                            if (runningWorld.equals(autoPausedWorld)) {
                                autoPausedByMspt = false;
                                autoPausedWorld = null;
                            }
                        }
                    }
                }
            } else if (pausedSnapshot && pausedWorldSnapshot != null && mspt < resumeThreshold) {
                // Esperar si el hilo de Chunky aun esta cerrando la tarea tras pauseTask().
                if (!isChunkyRunning(api, pausedWorldSnapshot)) {
                    boolean resumed = Boolean.TRUE.equals(apiContinueTaskMethod.invoke(api, pausedWorldSnapshot));
                    synchronized (stateLock) {
                        if (pausedWorldSnapshot.equals(autoPausedWorld)) {
                            autoPausedByMspt = false;
                            autoPausedWorld = null;
                        }
                        if (!resumed) {
                            // La tarea pausada fue cancelada externamente mientras estaba en pausa por MSPT.
                            activeChunkyWorlds.remove(pausedWorldSnapshot);
                            if (activeChunkyWorlds.isEmpty()) {
                                restoreDhWorldGenLocked();
                            }
                        }
                    }
                    if (resumed) {
                        LOGGER.info("Pregeneracion en {} reanudada automaticamente tras estabilizar MSPT ({} ms)", pausedWorldSnapshot, String.format("%.1f", mspt));
                    }
                }
            }
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo regular Chunky por MSPT", ex);
        }
    }

    public StatusSnapshot getStatus(MinecraftServer server, String dimensionId) {
        double mspt = smoothedMspt;
        double tps = mspt <= 0.0 ? 20.0 : Math.min(20.0, 1000.0 / mspt);
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);

        boolean chunkyRunning = false;
        if (isChunkyLoaded()) {
            Object api = getChunkyApi();
            if (api != null) {
                try {
                    chunkyRunning = isChunkyRunning(api, dimensionId);
                } catch (ReflectiveOperationException ex) {
                    LOGGER.debug("No se pudo consultar si Chunky sigue ejecutandose en {}", dimensionId, ex);
                }
            }
        }

        Boolean dhWorldGen = getDhWorldGenEnabled();
        float progress = lastProgressByWorld.getOrDefault(dimensionId, 0.0f);
        long chunks = lastChunksByWorld.getOrDefault(dimensionId, 0L);

        return new StatusSnapshot(tps, mspt, usedMb, maxMb, chunkyRunning, autoPausedByMspt, progress, chunks, dhWorldGen);
    }

    private void ensureChunkyListeners() {
        if (listenersRegistered || !isChunkyLoaded()) {
            return;
        }
        Object api = getChunkyApi();
        if (api == null) {
            return;
        }
        try {
            Class<?> apiIface = Class.forName("org.popcraft.chunky.api.ChunkyAPI");
            Consumer<Object> onProgress = event -> {
                try {
                    String world = String.valueOf(event.getClass().getMethod("world").invoke(event));
                    float progress = ((Number) event.getClass().getMethod("progress").invoke(event)).floatValue();
                    long chunks = ((Number) event.getClass().getMethod("chunks").invoke(event)).longValue();
                    boolean complete = readEventComplete(event, progress);
                    lastProgressByWorld.put(world, progress);
                    lastChunksByWorld.put(world, chunks);
                    lastCompleteByWorld.put(world, complete);
                    if (complete || progress >= 100.0f || !isChunkyRunning(api, world)) {
                        return;
                    }
                    if (coordinateChunkyDhCached) {
                        synchronized (stateLock) {
                            if (activeChunkyWorlds.add(world)) {
                                pauseDhWorldGenLocked();
                                LOGGER.info("Detectada tarea de Chunky en {}; Distant Horizons pausado automaticamente.", world);
                            }
                        }
                    }
                } catch (ReflectiveOperationException ex) {
                    LOGGER.debug("Error leyendo evento de progreso de Chunky", ex);
                }
            };
            Consumer<Object> onComplete = event -> {
                try {
                    String world = String.valueOf(event.getClass().getMethod("world").invoke(event));
                    String reason = readEventReason(event);
                    boolean completed;
                    synchronized (stateLock) {
                        completed = "COMPLETED".equals(reason)
                                || ("UNKNOWN".equals(reason) && Boolean.TRUE.equals(lastCompleteByWorld.get(world)));
                        boolean isOurMsptPause = autoPausedByMspt && world.equals(autoPausedWorld);
                        if (!completed && ("PAUSED".equals(reason) || "UNKNOWN".equals(reason)) && isOurMsptPause) {
                            return;
                        }
                        lastCompleteByWorld.remove(world);
                        if (world.equals(autoPausedWorld)) {
                            autoPausedByMspt = false;
                            autoPausedWorld = null;
                        }
                        activeChunkyWorlds.remove(world);
                        if (activeChunkyWorlds.isEmpty()) {
                            restoreDhWorldGenLocked();
                        }
                    }
                    if (completed) {
                        lastProgressByWorld.put(world, 100.0f);
                        LOGGER.info("Pregeneracion de {} completada. Distant Horizons restaurado.", world);
                    } else {
                        LOGGER.info("Pregeneracion de {} detenida o pausada ({}). Distant Horizons restaurado.", world, reason);
                    }
                } catch (ReflectiveOperationException ex) {
                    LOGGER.debug("Error procesando evento de finalizacion de Chunky", ex);
                }
            };

            apiIface.getMethod("onGenerationProgress", Consumer.class).invoke(api, onProgress);
            apiIface.getMethod("onGenerationComplete", Consumer.class).invoke(api, onComplete);
            listenersRegistered = true;
        } catch (ReflectiveOperationException ex) {
            LOGGER.warn("No se pudieron registrar listeners de ChunkyAPI", ex);
        }
    }

    private Object getChunkyApi() {
        try {
            if (chunkyGetMethod == null) {
                Class<?> provider = Class.forName("org.popcraft.chunky.ChunkyProvider");
                chunkyGetMethod = provider.getMethod("get");
            }
            Object chunky = chunkyGetMethod.invoke(null);
            if (chunky == null) {
                return null;
            }
            if (chunkyGetApiMethod == null) {
                chunkyGetApiMethod = chunky.getClass().getMethod("getApi");
            }
            Object api = chunkyGetApiMethod.invoke(chunky);
            if (api != null && apiIsRunningMethod == null) {
                synchronized (stateLock) {
                    if (apiIsRunningMethod == null) {
                        Class<?> apiIface = Class.forName("org.popcraft.chunky.api.ChunkyAPI");
                        apiStartTaskMethod = apiIface.getMethod("startTask", String.class, String.class, double.class, double.class, double.class, double.class, String.class);
                        apiPauseTaskMethod = apiIface.getMethod("pauseTask", String.class);
                        apiContinueTaskMethod = apiIface.getMethod("continueTask", String.class);
                        apiCancelTaskMethod = apiIface.getMethod("cancelTask", String.class);
                        // Publicar apiIsRunningMethod al final para garantizar visibilidad de todos los Method.
                        apiIsRunningMethod = apiIface.getMethod("isRunning", String.class);
                    }
                }
            }
            return api;
        } catch (Throwable t) {
            LOGGER.debug("No se pudo obtener ChunkyAPI por reflexion", t);
            return null;
        }
    }

    private static boolean readEventComplete(Object event, float progress) {
        try {
            return Boolean.TRUE.equals(event.getClass().getMethod("complete").invoke(event));
        } catch (NoSuchMethodException ex) {
            return progress >= 100.0f;
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo leer complete() del evento de Chunky", ex);
            return progress >= 100.0f;
        }
    }

    private static String readEventReason(Object event) {
        try {
            Object reason = event.getClass().getMethod("reason").invoke(event);
            return reason != null ? String.valueOf(reason) : "UNKNOWN";
        } catch (NoSuchMethodException ex) {
            return "UNKNOWN";
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo leer reason() del evento de Chunky", ex);
            return "UNKNOWN";
        }
    }

    private boolean isChunkyRunning(Object api, String dimensionId) throws ReflectiveOperationException {
        return apiIsRunningMethod != null && Boolean.TRUE.equals(apiIsRunningMethod.invoke(api, dimensionId));
    }

    private void markWorldActiveAndPauseDhLocked(String dimensionId) {
        activeChunkyWorlds.add(dimensionId);
        pauseDhWorldGenLocked();
    }

    private void pauseDhWorldGenLocked() {
        if (!isDistantHorizonsLoaded()) {
            return;
        }
        Object configValue = getDhWorldGenConfigValue();
        if (configValue == null) {
            return;
        }
        try {
            if (previousGlobalDhWorldGen == null) {
                boolean wasEnabled = Boolean.TRUE.equals(getDhConfigValue(configValue));
                previousGlobalDhWorldGen = wasEnabled;
                if (wasEnabled) {
                    setDhConfigValue(configValue, Boolean.FALSE);
                }
            }
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo pausar la generacion distante de DH", ex);
        }
    }

    private void restoreDhWorldGenLocked() {
        Boolean previous = previousGlobalDhWorldGen;
        previousGlobalDhWorldGen = null;
        if (!Boolean.TRUE.equals(previous) || !isDistantHorizonsLoaded()) {
            return;
        }
        Object configValue = getDhWorldGenConfigValue();
        if (configValue == null) {
            return;
        }
        try {
            clearDhConfigValue(configValue);
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo restaurar la generacion distante de DH", ex);
        }
    }

    private static void clearDhConfigValue(Object configValue) throws ReflectiveOperationException {
        Class<?> iface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue");
        try {
            iface.getMethod("clearValue").invoke(configValue);
        } catch (NoSuchMethodException fallback) {
            setDhConfigValue(configValue, Boolean.TRUE);
        }
    }

    private static Object getDhConfigValue(Object configValue) throws ReflectiveOperationException {
        Class<?> iface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue");
        return iface.getMethod("getValue").invoke(configValue);
    }

    private static boolean setDhConfigValue(Object configValue, Object val) throws ReflectiveOperationException {
        Class<?> iface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue");
        try {
            return Boolean.TRUE.equals(iface.getMethod("setValue", Object.class, String.class)
                    .invoke(configValue, val, "Optimizacion Server"));
        } catch (NoSuchMethodException fallback) {
            return Boolean.TRUE.equals(iface.getMethod("setValue", Object.class).invoke(configValue, val));
        }
    }

    private Boolean getDhWorldGenEnabled() {
        if (!isDistantHorizonsLoaded()) {
            return null;
        }
        Object configValue = getDhWorldGenConfigValue();
        if (configValue == null) {
            return null;
        }
        try {
            return Boolean.TRUE.equals(getDhConfigValue(configValue));
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo leer el estado de generacion distante de DH", ex);
            return null;
        }
    }

    private Object getDhWorldGenConfigValue() {
        try {
            Class<?> delayed = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
            Object configs = delayed.getField("configs").get(null);
            if (configs == null) {
                return null;
            }
            Class<?> configIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig");
            Object worldGen = configIface.getMethod("worldGenerator").invoke(configs);
            Class<?> worldGenIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.both.IDhApiWorldGenerationConfig");
            return worldGenIface.getMethod("enableDistantWorldGeneration").invoke(worldGen);
        } catch (Throwable t) {
            LOGGER.debug("La configuracion API de Distant Horizons aun no esta disponible", t);
            return null;
        }
    }

    private static boolean shouldCoordinateChunkyDh() {
        return !ServerOptConfig.SPEC.isLoaded() || ServerOptConfig.COORDINATE_CHUNKY_DH.get();
    }

    private static boolean isAutoThrottleEnabled() {
        return !ServerOptConfig.SPEC.isLoaded() || ServerOptConfig.AUTO_THROTTLE_PREGEN.get();
    }

    private static double getPauseMsptThreshold() {
        return ServerOptConfig.SPEC.isLoaded() ? ServerOptConfig.PAUSE_MSPT_THRESHOLD.get() : 45.0;
    }

    private static double getResumeMsptThreshold() {
        return ServerOptConfig.SPEC.isLoaded() ? ServerOptConfig.RESUME_MSPT_THRESHOLD.get() : 32.0;
    }

    public record BridgeResult(boolean success, String message) {
        public static BridgeResult ok(String message) {
            return new BridgeResult(true, message);
        }

        public static BridgeResult error(String message) {
            return new BridgeResult(false, message);
        }
    }

    public record StatusSnapshot(
            double tps,
            double mspt,
            long usedRamMb,
            long maxRamMb,
            boolean chunkyRunning,
            boolean autoPaused,
            float progressPercent,
            long generatedChunks,
            Boolean dhWorldGenEnabled
    ) {
    }
}
