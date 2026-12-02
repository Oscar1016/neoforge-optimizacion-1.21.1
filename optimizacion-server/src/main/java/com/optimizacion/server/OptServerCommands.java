package com.optimizacion.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * Comandos simples en español bajo /opt para gestionar pregeneracion, estado y limpieza.
 */
public final class OptServerCommands {
    private static final int MIN_RADIUS = 128;
    private static final int MAX_RADIUS = 30000;

    private OptServerCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, ChunkyDhBridge bridge) {
        dispatcher.register(Commands.literal("opt")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("pregen")
                        .then(Commands.argument("radio", IntegerArgumentType.integer(MIN_RADIUS, MAX_RADIUS))
                                .executes(ctx -> executePregen(ctx, bridge, IntegerArgumentType.getInteger(ctx, "radio")))))
                .then(Commands.literal("pause")
                        .executes(ctx -> sendResult(ctx, bridge.pausePregen(getDimensionId(ctx)))))
                .then(Commands.literal("resume")
                        .executes(ctx -> sendResult(ctx, bridge.resumePregen(getDimensionId(ctx)))))
                .then(Commands.literal("stop")
                        .executes(ctx -> sendResult(ctx, bridge.stopPregen(getDimensionId(ctx)))))
                .then(Commands.literal("status")
                        .executes(ctx -> executeStatus(ctx, bridge)))
                .then(Commands.literal("limpiar")
                        .executes(OptServerCommands::executeCleanup))
        );
    }

    private static int executePregen(CommandContext<CommandSourceStack> ctx, ChunkyDhBridge bridge, int radius) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        Entity entity = source.getEntity();
        double centerX;
        double centerZ;
        if (entity != null) {
            centerX = entity.getX();
            centerZ = entity.getZ();
        } else {
            BlockPos spawn = level.getSharedSpawnPos();
            centerX = spawn.getX();
            centerZ = spawn.getZ();
        }
        return sendResult(ctx, bridge.startPregen(getDimensionId(ctx), centerX, centerZ, radius));
    }

    private static int executeStatus(CommandContext<CommandSourceStack> ctx, ChunkyDhBridge bridge) {
        CommandSourceStack source = ctx.getSource();
        String dim = getDimensionId(ctx);
        ChunkyDhBridge.StatusSnapshot status = bridge.getStatus(source.getServer(), dim);

        String pregenState = status.chunkyRunning()
                ? String.format("Activa (%.1f%% | %d chunks)", status.progressPercent(), status.generatedChunks())
                : (status.autoPaused() ? "Pausada automaticamente (MSPT alto)" : "Inactiva");

        String dhState = status.dhWorldGenEnabled() == null
                ? "No detectado"
                : (status.dhWorldGenEnabled() ? "Activa" : "Pausada");

        String msg = String.format(
                "[Opt] TPS: %.1f (%.1f mspt) | RAM: %d/%d MB | Pregen (%s): %s | DH Gen: %s",
                status.tps(),
                status.mspt(),
                status.usedRamMb(),
                status.maxRamMb(),
                dim,
                pregenState,
                dhState
        );
        source.sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    private static int executeCleanup(CommandContext<CommandSourceStack> ctx) {
        Runtime rt = Runtime.getRuntime();
        long beforeMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        System.gc();
        long afterMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long freed = Math.max(0L, beforeMb - afterMb);
        ctx.getSource().sendSuccess(
                () -> Component.literal("[Opt] Limpieza ejecutada. RAM: " + afterMb + " MB (liberados ~" + freed + " MB)."),
                false
        );
        return 1;
    }

    private static int sendResult(CommandContext<CommandSourceStack> ctx, ChunkyDhBridge.BridgeResult result) {
        if (result.success()) {
            ctx.getSource().sendSuccess(() -> Component.literal("[Opt] " + result.message()), true);
            return 1;
        }
        ctx.getSource().sendFailure(Component.literal("[Opt] " + result.message()));
        return 0;
    }

    private static String getDimensionId(CommandContext<CommandSourceStack> ctx) {
        return ctx.getSource().getLevel().dimension().location().toString();
    }
}
