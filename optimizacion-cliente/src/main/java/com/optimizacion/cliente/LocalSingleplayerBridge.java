package com.optimizacion.cliente;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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
 * Puente local thread-safe Chunky <-> Distant Horizons para Singleplayer cuando optimizacion_server no esta instalado.
 */
public final class LocalSingleplayerBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MIN_RADIUS = 128;
    private static final int MAX_RADIUS = 30000;
    private static final double PAUSE_MSPT_THRESHOLD = 45.0;
    private static final double RESUME_MSPT_THRESHOLD = 32.0;

    private final Object stateLock = new Object();
    private final Set<String> activeChunkyWorlds = new HashSet<>();
    private final Map<String, Float> lastProgressByWorld = new ConcurrentHashMap<>();
    private final Map<String, Long> lastChunksByWorld = new ConcurrentHashMap<>();
    private final Map<String, Boolean> lastCompleteByWorld = new ConcurrentHashMap<>();

    private Boolean previousGlobalDhWorldGen = null;
    private volatile boolean listenersRegistered = false;
    private volatile boolean autoPausedByMspt = false;
    private volatile String autoPausedWorld = null;
    private long lastTickStartNanos = 0L;
    private volatile double smoothedMspt = 0.0;
    private int tickCounter = 0;

    private final BooleanSupplier chunkyLoadedCheck;
    private final BooleanSupplier dhLoadedCheck;
    private final BooleanSupplier optServerLoadedCheck;

    private volatile Method chunkyGetMethod;
    private volatile Method chunkyGetApiMethod;
    private volatile Method apiIsRunningMethod;
    private volatile Method apiStartTaskMethod;
    private volatile Method apiPauseTaskMethod;
    private volatile Method apiContinueTaskMethod;
    private volatile Method apiCancelTaskMethod;

    public LocalSingleplayerBridge() {
        this(() -> isModLoaded("chunky"), () -> isModLoaded("distanthorizons"), () -> isModLoaded("optimizacion_server"));
    }

    LocalSingleplayerBridge(BooleanSupplier chunkyLoadedCheck, BooleanSupplier dhLoadedCheck, BooleanSupplier optServerLoadedCheck) {
        this.chunkyLoadedCheck = chunkyLoadedCheck;
        this.dhLoadedCheck = dhLoadedCheck;
        this.optServerLoadedCheck = optServerLoadedCheck;
    }

    private static boolean isModLoaded(String modId) {
        ModList modList = ModList.get();
        return modList != null && modList.isLoaded(modId);
    }

    private boolean isChunkyLoaded() {
        return chunkyLoadedCheck.getAsBoolean();
    }

    private boolean isDistantHorizonsLoaded() {
        return dhLoadedCheck.getAsBoolean();
    }

    public boolean shouldHandleLocally() {
        return !optServerLoadedCheck.getAsBoolean();
    }

    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("opt")
                .requires(LocalSingleplayerBridge::canUseLocalOpt)
                .then(Commands.literal("pregen")
                        .then(Commands.argument("radio", IntegerArgumentType.integer(MIN_RADIUS, MAX_RADIUS))
                                .executes(ctx -> executePregen(ctx, IntegerArgumentType.getInteger(ctx, "radio")))))
                .then(Commands.literal("pause").executes(this::executePause))
                .then(Commands.literal("resume").executes(this::executeResume))
                .then(Commands.literal("stop").executes(this::executeStop))
                .then(Commands.literal("status").executes(this::executeStatus))
                .then(Commands.literal("limpiar").executes(this::executeCleanup))
        );
    }

    private static boolean canUseLocalOpt(CommandSourceStack source) {
        if (source.hasPermission(2)) {
            return true;
        }
        MinecraftServer server = source.getServer();
        ServerPlayer player = source.getPlayer();
        return server.isSingleplayer() && player != null && server.isSingleplayerOwner(player.getGameProfile());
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

    public void onServerTickPre() {
        lastTickStartNanos = System.nanoTime();
    }

    public void onServerTickPost() {
        if (lastTickStartNanos > 0L) {
            double tickMs = (System.nanoTime() - lastTickStartNanos) / 1_000_000.0;
            smoothedMspt = smoothedMspt == 0.0 ? tickMs : (smoothedMspt * 0.8 + tickMs * 0.2);
        }

        tickCounter++;
        if (tickCounter % 20 != 0) {
            return;
        }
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
            if (previousGlobalDhWorldGen == null) {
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

            if (!pausedSnapshot && runningWorld != null && mspt > PAUSE_MSPT_THRESHOLD) {
                synchronized (stateLock) {
                    autoPausedByMspt = true;
                    autoPausedWorld = runningWorld;
                }
                boolean paused = false;
                try {
                    paused = Boolean.TRUE.equals(apiPauseTaskMethod.invoke(api, runningWorld));
                    if (paused) {
                        LOGGER.info("Pregeneracion local en {} pausada automaticamente por MSPT alto ({} ms)", runningWorld, String.format("%.1f", mspt));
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
            } else if (pausedSnapshot && pausedWorldSnapshot != null && mspt < RESUME_MSPT_THRESHOLD) {
                if (!isChunkyRunning(api, pausedWorldSnapshot)) {
                    boolean resumed = Boolean.TRUE.equals(apiContinueTaskMethod.invoke(api, pausedWorldSnapshot));
                    synchronized (stateLock) {
                        if (pausedWorldSnapshot.equals(autoPausedWorld)) {
                            autoPausedByMspt = false;
                            autoPausedWorld = null;
                        }
                        if (!resumed) {
                            activeChunkyWorlds.remove(pausedWorldSnapshot);
                            if (activeChunkyWorlds.isEmpty()) {
                                restoreDhWorldGenLocked();
                            }
                        }
                    }
                    if (resumed) {
                        LOGGER.info("Pregeneracion local en {} reanudada automaticamente ({} ms)", pausedWorldSnapshot, String.format("%.1f", mspt));
                    }
                }
            }
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo regular pregeneracion local por MSPT", ex);
        }
    }

    private int executePregen(CommandContext<CommandSourceStack> ctx, int radius) {
        if (!isChunkyLoaded()) {
            ctx.getSource().sendFailure(Component.literal("[Opt] Chunky no esta instalado. Instalalo o usa la generacion integrada de DH."));
            return 0;
        }
        ensureChunkyListeners();
        Object api = getChunkyApi();
        if (api == null) {
            ctx.getSource().sendFailure(Component.literal("[Opt] No se pudo acceder a ChunkyAPI."));
            return 0;
        }

        String dim = getDimensionId(ctx);
        ServerLevel level = ctx.getSource().getLevel();
        Entity entity = ctx.getSource().getEntity();
        double cx;
        double cz;
        if (entity != null) {
            cx = entity.getX();
            cz = entity.getZ();
        } else {
            BlockPos spawn = level.getSharedSpawnPos();
            cx = spawn.getX();
            cz = spawn.getZ();
        }

        try {
            if (isChunkyRunning(api, dim)) {
                ctx.getSource().sendFailure(Component.literal("[Opt] Ya hay una pregeneracion activa en " + dim + "."));
                return 0;
            }
            synchronized (stateLock) {
                activeChunkyWorlds.add(dim);
                pauseDhWorldGenLocked();
            }
            boolean started = Boolean.TRUE.equals(apiStartTaskMethod.invoke(
                    api, dim, "square", cx, cz, (double) radius, (double) radius, "concentric"
            ));
            if (!started) {
                synchronized (stateLock) {
                    activeChunkyWorlds.remove(dim);
                    if (activeChunkyWorlds.isEmpty()) {
                        restoreDhWorldGenLocked();
                    }
                }
                ctx.getSource().sendFailure(Component.literal("[Opt] Chunky no pudo iniciar la tarea en " + dim + "."));
                return 0;
            }
            synchronized (stateLock) {
                autoPausedByMspt = false;
                autoPausedWorld = null;
            }
            lastProgressByWorld.put(dim, 0.0f);
            lastChunksByWorld.put(dim, 0L);
            lastCompleteByWorld.put(dim, Boolean.FALSE);
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "[Opt] Pregeneracion local iniciada en " + dim + " (" + radius + " bloques). DH pausado temporalmente."
            ), false);
            return 1;
        } catch (ReflectiveOperationException ex) {
            synchronized (stateLock) {
                activeChunkyWorlds.remove(dim);
                if (activeChunkyWorlds.isEmpty()) {
                    restoreDhWorldGenLocked();
                }
            }
            ctx.getSource().sendFailure(Component.literal("[Opt] Error iniciando Chunky: " + ex.getMessage()));
            return 0;
        }
    }

    private int executePause(CommandContext<CommandSourceStack> ctx) {
        Object api = getChunkyApi();
        if (api == null) {
            ctx.getSource().sendFailure(Component.literal("[Opt] ChunkyAPI no disponible."));
            return 0;
        }
        String dim = getDimensionId(ctx);
        try {
            boolean paused = Boolean.TRUE.equals(apiPauseTaskMethod.invoke(api, dim));
            synchronized (stateLock) {
                if (dim.equals(autoPausedWorld)) {
                    autoPausedByMspt = false;
                    autoPausedWorld = null;
                }
                if (paused) {
                    activeChunkyWorlds.remove(dim);
                    if (activeChunkyWorlds.isEmpty()) {
                        restoreDhWorldGenLocked();
                    }
                }
            }
            if (paused) {
                ctx.getSource().sendSuccess(() -> Component.literal("[Opt] Pregeneracion pausada."), false);
                return 1;
            }
            ctx.getSource().sendFailure(Component.literal("[Opt] No habia tarea activa para pausar."));
            return 0;
        } catch (ReflectiveOperationException ex) {
            ctx.getSource().sendFailure(Component.literal("[Opt] Error pausando: " + ex.getMessage()));
            return 0;
        }
    }

    private int executeResume(CommandContext<CommandSourceStack> ctx) {
        Object api = getChunkyApi();
        if (api == null) {
            ctx.getSource().sendFailure(Component.literal("[Opt] ChunkyAPI no disponible."));
            return 0;
        }
        String dim = getDimensionId(ctx);
        try {
            synchronized (stateLock) {
                activeChunkyWorlds.add(dim);
                pauseDhWorldGenLocked();
            }
            boolean resumed = Boolean.TRUE.equals(apiContinueTaskMethod.invoke(api, dim));
            if (resumed) {
                lastCompleteByWorld.put(dim, Boolean.FALSE);
                synchronized (stateLock) {
                    autoPausedByMspt = false;
                    autoPausedWorld = null;
                }
                ctx.getSource().sendSuccess(() -> Component.literal("[Opt] Pregeneracion reanudada."), false);
                return 1;
            }
            synchronized (stateLock) {
                activeChunkyWorlds.remove(dim);
                if (activeChunkyWorlds.isEmpty()) {
                    restoreDhWorldGenLocked();
                }
            }
            ctx.getSource().sendFailure(Component.literal("[Opt] No habia tarea pausada para reanudar."));
            return 0;
        } catch (ReflectiveOperationException ex) {
            synchronized (stateLock) {
                activeChunkyWorlds.remove(dim);
                if (activeChunkyWorlds.isEmpty()) {
                    restoreDhWorldGenLocked();
                }
            }
            ctx.getSource().sendFailure(Component.literal("[Opt] Error reanudando: " + ex.getMessage()));
            return 0;
        }
    }

    private int executeStop(CommandContext<CommandSourceStack> ctx) {
        Object api = getChunkyApi();
        if (api == null) {
            ctx.getSource().sendFailure(Component.literal("[Opt] ChunkyAPI no disponible."));
            return 0;
        }
        String dim = getDimensionId(ctx);
        try {
            boolean cancelled = Boolean.TRUE.equals(apiCancelTaskMethod.invoke(api, dim));
            synchronized (stateLock) {
                if (dim.equals(autoPausedWorld)) {
                    autoPausedByMspt = false;
                    autoPausedWorld = null;
                }
                activeChunkyWorlds.remove(dim);
                if (activeChunkyWorlds.isEmpty()) {
                    restoreDhWorldGenLocked();
                }
            }
            if (cancelled) {
                ctx.getSource().sendSuccess(() -> Component.literal("[Opt] Pregeneracion detenida y DH restaurado."), false);
                return 1;
            }
            ctx.getSource().sendFailure(Component.literal("[Opt] No habia tarea activa para detener."));
            return 0;
        } catch (ReflectiveOperationException ex) {
            ctx.getSource().sendFailure(Component.literal("[Opt] Error deteniendo: " + ex.getMessage()));
            return 0;
        }
    }

    private int executeStatus(CommandContext<CommandSourceStack> ctx) {
        String dim = getDimensionId(ctx);
        double mspt = smoothedMspt;
        double tps = mspt <= 0.0 ? 20.0 : Math.min(20.0, 1000.0 / mspt);
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);

        boolean chunkyRunning = false;
        Object api = getChunkyApi();
        if (api != null) {
            try {
                chunkyRunning = isChunkyRunning(api, dim);
            } catch (ReflectiveOperationException ex) {
                LOGGER.debug("No se pudo consultar el estado de Chunky en {}", dim, ex);
            }
        }
        float pct = lastProgressByWorld.getOrDefault(dim, 0.0f);
        long chunks = lastChunksByWorld.getOrDefault(dim, 0L);

        String pregen = chunkyRunning
                ? String.format("Activa (%.1f%% | %d chunks)", pct, chunks)
                : (autoPausedByMspt ? "Pausada automaticamente (MSPT alto)" : "Inactiva");
        ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                "[Opt Local] TPS: %.1f (%.1f mspt) | RAM: %d/%d MB | Pregen: %s",
                tps, mspt, usedMb, maxMb, pregen
        )), false);
        return 1;
    }

    private int executeCleanup(CommandContext<CommandSourceStack> ctx) {
        Runtime rt = Runtime.getRuntime();
        long beforeMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        System.gc();
        long afterMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long freed = Math.max(0L, beforeMb - afterMb);
        ctx.getSource().sendSuccess(
                () -> Component.literal("[Opt Local] Limpieza ejecutada. RAM: " + afterMb + " MB (liberados ~" + freed + " MB)."),
                false
        );
        return 1;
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
                    synchronized (stateLock) {
                        if (activeChunkyWorlds.add(world)) {
                            pauseDhWorldGenLocked();
                            LOGGER.info("Detectada tarea local de Chunky en {}; Distant Horizons pausado automaticamente.", world);
                        }
                    }
                } catch (ReflectiveOperationException ex) {
                    LOGGER.debug("Error leyendo evento local de progreso de Chunky", ex);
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
                        LOGGER.info("Pregeneracion local de {} completada. Distant Horizons restaurado.", world);
                    } else {
                        LOGGER.info("Pregeneracion local de {} detenida o pausada ({}). Distant Horizons restaurado.", world, reason);
                    }
                } catch (ReflectiveOperationException ex) {
                    LOGGER.debug("Error procesando evento local de finalizacion de Chunky", ex);
                }
            };
            apiIface.getMethod("onGenerationProgress", Consumer.class).invoke(api, onProgress);
            apiIface.getMethod("onGenerationComplete", Consumer.class).invoke(api, onComplete);
            listenersRegistered = true;
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudieron registrar listeners locales de Chunky", ex);
        }
    }

    private Object getChunkyApi() {
        if (!isChunkyLoaded()) {
            return null;
        }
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
            LOGGER.debug("No se pudo obtener ChunkyAPI local por reflexion", t);
            return null;
        }
    }

    private static boolean readEventComplete(Object event, float progress) {
        try {
            return Boolean.TRUE.equals(event.getClass().getMethod("complete").invoke(event));
        } catch (NoSuchMethodException ex) {
            return progress >= 100.0f;
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo leer complete() del evento local de Chunky", ex);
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
            LOGGER.debug("No se pudo leer reason() del evento local de Chunky", ex);
            return "UNKNOWN";
        }
    }

    private boolean isChunkyRunning(Object api, String dim) throws ReflectiveOperationException {
        return apiIsRunningMethod != null && Boolean.TRUE.equals(apiIsRunningMethod.invoke(api, dim));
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
                Class<?> iface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue");
                boolean wasEnabled = Boolean.TRUE.equals(iface.getMethod("getValue").invoke(configValue));
                previousGlobalDhWorldGen = wasEnabled;
                if (wasEnabled) {
                    setDhConfigValue(configValue, Boolean.FALSE);
                }
            }
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudo pausar la generacion distante de DH en local", ex);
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
            LOGGER.debug("No se pudo restaurar la generacion distante de DH en local", ex);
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

    private static boolean setDhConfigValue(Object configValue, Object val) throws ReflectiveOperationException {
        Class<?> iface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue");
        try {
            return Boolean.TRUE.equals(iface.getMethod("setValue", Object.class, String.class)
                    .invoke(configValue, val, "Optimizacion Cliente"));
        } catch (NoSuchMethodException fallback) {
            return Boolean.TRUE.equals(iface.getMethod("setValue", Object.class).invoke(configValue, val));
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
            LOGGER.debug("La configuracion API local de Distant Horizons aun no esta disponible", t);
            return null;
        }
    }

    private static String getDimensionId(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getLevel().dimension().location().toString();
    }
}
