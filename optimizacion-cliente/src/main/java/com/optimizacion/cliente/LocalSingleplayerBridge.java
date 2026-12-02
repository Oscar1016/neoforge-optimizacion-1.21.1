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
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Puente local Chunky <-> Distant Horizons para Singleplayer cuando optimizacion_server no esta instalado.
 */
public final class LocalSingleplayerBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MIN_RADIUS = 128;
    private static final int MAX_RADIUS = 20000;

    private final Map<String, Boolean> previousDhWorldGenState = new ConcurrentHashMap<>();
    private final Map<String, Float> lastProgressByWorld = new ConcurrentHashMap<>();
    private final Map<String, Long> lastChunksByWorld = new ConcurrentHashMap<>();

    private volatile boolean listenersRegistered = false;
    private volatile String activePregenWorld = null;
    private long lastTickStartNanos = 0L;
    private volatile double smoothedMspt = 0.0;

    public boolean shouldHandleLocally() {
        return !ModList.get().isLoaded("optimizacion_server");
    }

    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("opt")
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

    public void onServerStarted() {
        listenersRegistered = false;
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
        listenersRegistered = false;
    }

    public void onServerTickPre() {
        lastTickStartNanos = System.nanoTime();
    }

    public void onServerTickPost() {
        if (lastTickStartNanos > 0L) {
            double tickMs = (System.nanoTime() - lastTickStartNanos) / 1_000_000.0;
            smoothedMspt = smoothedMspt == 0.0 ? tickMs : (smoothedMspt * 0.8 + tickMs * 0.2);
        }
    }

    private int executePregen(CommandContext<CommandSourceStack> ctx, int radius) {
        if (!ModList.get().isLoaded("chunky")) {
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
            if (Boolean.TRUE.equals(api.getClass().getMethod("isRunning", String.class).invoke(api, dim))) {
                ctx.getSource().sendFailure(Component.literal("[Opt] Ya hay una pregeneracion activa en " + dim + "."));
                return 0;
            }
            pauseDhWorldGen(dim);
            Method startTask = api.getClass().getMethod(
                    "startTask",
                    String.class, String.class,
                    double.class, double.class, double.class, double.class,
                    String.class
            );
            boolean started = Boolean.TRUE.equals(startTask.invoke(
                    api, dim, "square", cx, cz, (double) radius, (double) radius, "concentric"
            ));
            if (!started) {
                restoreDhWorldGen(dim);
                ctx.getSource().sendFailure(Component.literal("[Opt] Chunky no pudo iniciar la tarea en " + dim + "."));
                return 0;
            }
            activePregenWorld = dim;
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "[Opt] Pregeneracion local iniciada en " + dim + " (" + radius + " bloques). DH pausado temporalmente."
            ), false);
            return 1;
        } catch (ReflectiveOperationException ex) {
            restoreDhWorldGen(dim);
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
            boolean paused = Boolean.TRUE.equals(api.getClass().getMethod("pauseTask", String.class).invoke(api, dim));
            if (paused) {
                restoreDhWorldGen(dim);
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
            pauseDhWorldGen(dim);
            boolean resumed = Boolean.TRUE.equals(api.getClass().getMethod("continueTask", String.class).invoke(api, dim));
            if (resumed) {
                activePregenWorld = dim;
                ctx.getSource().sendSuccess(() -> Component.literal("[Opt] Pregeneracion reanudada."), false);
                return 1;
            }
            restoreDhWorldGen(dim);
            ctx.getSource().sendFailure(Component.literal("[Opt] No habia tarea pausada para reanudar."));
            return 0;
        } catch (ReflectiveOperationException ex) {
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
            boolean cancelled = Boolean.TRUE.equals(api.getClass().getMethod("cancelTask", String.class).invoke(api, dim));
            if (dim.equals(activePregenWorld)) {
                activePregenWorld = null;
            }
            restoreDhWorldGen(dim);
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
                chunkyRunning = Boolean.TRUE.equals(api.getClass().getMethod("isRunning", String.class).invoke(api, dim));
            } catch (ReflectiveOperationException ignored) {
            }
        }
        float pct = lastProgressByWorld.getOrDefault(dim, 0.0f);
        long chunks = lastChunksByWorld.getOrDefault(dim, 0L);

        String pregen = chunkyRunning
                ? String.format("Activa (%.1f%% | %d chunks)", pct, chunks)
                : "Inactiva";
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
        if (listenersRegistered || !ModList.get().isLoaded("chunky")) {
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
                    if (world.equals(activePregenWorld)) {
                        activePregenWorld = null;
                    }
                    restoreDhWorldGen(world);
                } catch (ReflectiveOperationException ignored) {
                }
            };
            api.getClass().getMethod("onGenerationProgress", Consumer.class).invoke(api, onProgress);
            api.getClass().getMethod("onGenerationComplete", Consumer.class).invoke(api, onComplete);
            listenersRegistered = true;
        } catch (ReflectiveOperationException ex) {
            LOGGER.debug("No se pudieron registrar listeners locales de Chunky", ex);
        }
    }

    private Object getChunkyApi() {
        if (!ModList.get().isLoaded("chunky")) {
            return null;
        }
        try {
            Class<?> provider = Class.forName("org.popcraft.chunky.ChunkyProvider");
            Object chunky = provider.getMethod("get").invoke(null);
            return chunky.getClass().getMethod("getApi").invoke(chunky);
        } catch (Throwable t) {
            return null;
        }
    }

    private void pauseDhWorldGen(String dim) {
        if (!ModList.get().isLoaded("distanthorizons")) {
            return;
        }
        Object configValue = getDhWorldGenConfigValue();
        if (configValue == null) {
            return;
        }
        try {
            boolean wasEnabled = Boolean.TRUE.equals(configValue.getClass().getMethod("getValue").invoke(configValue));
            previousDhWorldGenState.putIfAbsent(dim, wasEnabled);
            if (wasEnabled) {
                setDhConfigValue(configValue, Boolean.FALSE);
            }
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private void restoreDhWorldGen(String dim) {
        if (!ModList.get().isLoaded("distanthorizons")) {
            return;
        }
        Boolean previous = previousDhWorldGenState.remove(dim);
        if (previous == null) {
            return;
        }
        Object configValue = getDhWorldGenConfigValue();
        if (configValue == null) {
            return;
        }
        try {
            setDhConfigValue(configValue, previous);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    private static void setDhConfigValue(Object configValue, Object val) throws ReflectiveOperationException {
        try {
            configValue.getClass().getMethod("setValue", Object.class, String.class)
                    .invoke(configValue, val, "Optimizacion Cliente");
        } catch (NoSuchMethodException fallback) {
            configValue.getClass().getMethod("setValue", Object.class).invoke(configValue, val);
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

    private static String getDimensionId(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getLevel().dimension().location().toString();
    }
}
