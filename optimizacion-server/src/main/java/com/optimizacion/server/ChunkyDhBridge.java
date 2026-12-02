package com.optimizacion.server;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Puente seguro (sin dependencias obligatorias en compilacion) entre Chunky y Distant Horizons.
 * Coordina la generacion para evitar que ambos compitan por hilos/chunks y corrompan LODs.
 */
public final class ChunkyDhBridge {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Map<String, Boolean> previousDhWorldGenState = new ConcurrentHashMap<>();
    private final Map<String, Float> lastProgressByWorld = new ConcurrentHashMap<>();
    private final Map<String, Long> lastChunksByWorld = new ConcurrentHashMap<>();

    private volatile boolean listenersRegistered = false;
    private volatile boolean autoPausedByMspt = false;
    private volatile String activePregenWorld = null;
    private long lastTickStartNanos = 0L;
    private volatile double smoothedMspt = 0.0;
    private int tickCounter = 0;

    public boolean isChunkyLoaded() {
        return ModList.get().isLoaded("chunky");
    }

    public boolean isDistantHorizonsLoaded() {
        return ModList.get().isLoaded("distanthorizons");
    }

    public void onServerStarted() {
        listenersRegistered = false;
        autoPausedByMspt = false;
        activePregenWorld = null;
        ensureChunkyListeners();
    }

    public void onServerStopping() {
        if (activePregenWorld != null) {
            restoreDhWorldGen(activePregenWorld);
        }
        previousDhWorldGenState.clear();
        lastProgressByWorld.clear();
        lastChunksByWorld.clear();
        activePregenWorld = null;
        autoPausedByMspt = false;
        listenersRegistered = false;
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
            Method isRunning = api.getClass().getMethod("isRunning", String.class);
            boolean alreadyRunning = Boolean.TRUE.equals(isRunning.invoke(api, dimensionId));
            if (alreadyRunning) {
                return BridgeResult.error("Ya hay una pregeneracion activa en " + dimensionId + ". Usa /opt status o /opt stop.");
            }

            if (ServerOptConfig.COORDINATE_CHUNKY_DH.get()) {
                pauseDhWorldGen(dimensionId);
            }

            Method startTask = api.getClass().getMethod(
                    "startTask",
                    String.class, String.class,
                    double.class, double.class, double.class, double.class,
                    String.class
            );
            boolean started = Boolean.TRUE.equals(startTask.invoke(
                    api, dimensionId, "square",
                    centerX, centerZ, (double) radiusBlocks, (double) radiusBlocks,
                    "concentric"
            ));

            if (!started) {
                restoreDhWorldGen(dimensionId);
                return BridgeResult.error("Chunky rechazo la tarea para " + dimensionId + ".");
            }

            activePregenWorld = dimensionId;
            autoPausedByMspt = false;
            lastProgressByWorld.put(dimensionId, 0.0f);
            lastChunksByWorld.put(dimensionId, 0L);

            String dhNote = isDistantHorizonsLoaded() && ServerOptConfig.COORDINATE_CHUNKY_DH.get()
                    ? " (Distant Horizons pausado temporalmente para evitar huecos de LOD)"
                    : "";
            return BridgeResult.ok("Pregeneracion iniciada en " + dimensionId + " radio " + radiusBlocks + " bloques" + dhNote + ".");
        } catch (ReflectiveOperationException ex) {
            LOGGER.error("Error iniciando pregeneracion Chunky", ex);
            restoreDhWorldGen(dimensionId);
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
            Method pauseTask = api.getClass().getMethod("pauseTask", String.class);
            boolean paused = Boolean.TRUE.equals(pauseTask.invoke(api, dimensionId));
            autoPausedByMspt = false;
            if (paused) {
                restoreDhWorldGen(dimensionId);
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
            if (ServerOptConfig.COORDINATE_CHUNKY_DH.get()) {
                pauseDhWorldGen(dimensionId);
            }
            Method continueTask = api.getClass().getMethod("continueTask", String.class);
            boolean resumed = Boolean.TRUE.equals(continueTask.invoke(api, dimensionId));
            if (resumed) {
                activePregenWorld = dimensionId;
                autoPausedByMspt = false;
                return BridgeResult.ok("Pregeneracion reanudada en " + dimensionId + ".");
            }
            return BridgeResult.error("No hay tarea pausada para reanudar en " + dimensionId + ".");
        } catch (ReflectiveOperationException ex) {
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
            Method cancelTask = api.getClass().getMethod("cancelTask", String.class);
            boolean cancelled = Boolean.TRUE.equals(cancelTask.invoke(api, dimensionId));
            autoPausedByMspt = false;
            if (dimensionId.equals(activePregenWorld)) {
                activePregenWorld = null;
            }
            restoreDhWorldGen(dimensionId);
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
     * Supervisa cada 20 ticks el MSPT del servidor para frenar Chunky si hay picos de lag.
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
        if (!ServerOptConfig.AUTO_THROTTLE_PREGEN.get() || activePregenWorld == null || !isChunkyLoaded()) {
            return;
        }

        double mspt = smoothedMspt;
        Object api = getChunkyApi();
        if (api == null) {
            return;
        }

        try {
            if (!autoPausedByMspt && mspt > ServerOptConfig.PAUSE_MSPT_THRESHOLD.get()) {
                Method isRunning = api.getClass().getMethod("isRunning", String.class);
                if (Boolean.TRUE.equals(isRunning.invoke(api, activePregenWorld))) {
                    api.getClass().getMethod("pauseTask", String.class).invoke(api, activePregenWorld);
                    autoPausedByMspt = true;
                    LOGGER.info("Pregeneracion pausada automaticamente por MSPT alto ({} ms)", String.format("%.1f", mspt));
                }
            } else if (autoPausedByMspt && mspt < ServerOptConfig.RESUME_MSPT_THRESHOLD.get()) {
                api.getClass().getMethod("continueTask", String.class).invoke(api, activePregenWorld);
                autoPausedByMspt = false;
                LOGGER.info("Pregeneracion reanudada automaticamente tras estabilizar MSPT ({} ms)", String.format("%.1f", mspt));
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
                    chunkyRunning = Boolean.TRUE.equals(api.getClass().getMethod("isRunning", String.class).invoke(api, dimensionId));
                } catch (ReflectiveOperationException ignored) {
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
            Consumer<Object> onProgress = event -> {
                try {
                    String world = String.valueOf(event.getClass().getMethod("world").invoke(event));
                    float progress = ((Number) event.getClass().getMethod("progress").invoke(event)).floatValue();
                    long chunks = ((Number) event.getClass().getMethod("chunks").invoke(event)).longValue();
                    lastProgressByWorld.put(world, progress);
                    lastChunksByWorld.put(world, chunks);
                } catch (ReflectiveOperationException ignored) {
                }
            };
            Consumer<Object> onComplete = event -> {
                try {
                    String world = String.valueOf(event.getClass().getMethod("world").invoke(event));
                    lastProgressByWorld.put(world, 100.0f);
                    autoPausedByMspt = false;
                    if (world.equals(activePregenWorld)) {
                        activePregenWorld = null;
                    }
                    restoreDhWorldGen(world);
                    LOGGER.info("Pregeneracion de {} completada. Distant Horizons restaurado.", world);
                } catch (ReflectiveOperationException ignored) {
                }
            };

            api.getClass().getMethod("onGenerationProgress", Consumer.class).invoke(api, onProgress);
            api.getClass().getMethod("onGenerationComplete", Consumer.class).invoke(api, onComplete);
            listenersRegistered = true;
        } catch (ReflectiveOperationException ex) {
            LOGGER.warn("No se pudieron registrar listeners de ChunkyAPI", ex);
        }
    }

    private Object getChunkyApi() {
        try {
            Class<?> provider = Class.forName("org.popcraft.chunky.ChunkyProvider");
            Object chunky = provider.getMethod("get").invoke(null);
            return chunky.getClass().getMethod("getApi").invoke(chunky);
        } catch (Throwable t) {
            return null;
        }
    }

    private void pauseDhWorldGen(String dimensionId) {
        if (!isDistantHorizonsLoaded()) {
            return;
        }
        Object configValue = getDhWorldGenConfigValue();
        if (configValue == null) {
            return;
        }
        try {
            Object current = configValue.getClass().getMethod("getValue").invoke(configValue);
            boolean wasEnabled = Boolean.TRUE.equals(current);
            previousDhWorldGenState.putIfAbsent(dimensionId, wasEnabled);
            if (wasEnabled) {
                setDhConfigValue(configValue, Boolean.FALSE);
            }
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo pausar la generacion distante de DH", ex);
        }
    }

    private void restoreDhWorldGen(String dimensionId) {
        if (!isDistantHorizonsLoaded()) {
            return;
        }
        Boolean previous = previousDhWorldGenState.remove(dimensionId);
        if (previous == null) {
            return;
        }
        Object configValue = getDhWorldGenConfigValue();
        if (configValue == null) {
            return;
        }
        try {
            setDhConfigValue(configValue, previous);
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo restaurar la generacion distante de DH", ex);
        }
    }

    private static void setDhConfigValue(Object configValue, Object val) throws ReflectiveOperationException {
        try {
            configValue.getClass().getMethod("setValue", Object.class, String.class)
                    .invoke(configValue, val, "Optimizacion Server");
        } catch (NoSuchMethodException fallback) {
            configValue.getClass().getMethod("setValue", Object.class).invoke(configValue, val);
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
            return Boolean.TRUE.equals(configValue.getClass().getMethod("getValue").invoke(configValue));
        } catch (ReflectiveOperationException ex) {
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
            Object worldGen = configs.getClass().getMethod("worldGenerator").invoke(configs);
            return worldGen.getClass().getMethod("enableDistantWorldGeneration").invoke(worldGen);
        } catch (Throwable t) {
            return null;
        }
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
