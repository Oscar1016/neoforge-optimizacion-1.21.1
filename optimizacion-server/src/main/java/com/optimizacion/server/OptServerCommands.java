package com.optimizacion.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.optimizacion.server.comun.dh.DhPregenBridge;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * Comandos simples en español bajo /opt que se apoyan en la pregeneracion de Distant Horizons.
 */
public final class OptServerCommands {
    private static final int MIN_RADIUS = 128;
    private static final int MAX_RADIUS = 30000;

    private OptServerCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, DhPregenBridge bridge) {
        dispatcher.register(Commands.literal("opt")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("pregen")
                        .then(Commands.argument("radio", IntegerArgumentType.integer(MIN_RADIUS, MAX_RADIUS))
                                .executes(ctx -> sendResult(ctx, bridge.iniciar(
                                        ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radio"), false)))
                                .then(Commands.literal("reales")
                                        .executes(ctx -> sendResult(ctx, bridge.iniciar(
                                                ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radio"), true))))))
                .then(Commands.literal("stop")
                        .executes(ctx -> sendResult(ctx, bridge.parar(ctx.getSource()))))
                .then(Commands.literal("status")
                        .executes(ctx -> {
                            bridge.estado(ctx.getSource());
                            return 1;
                        }))
        );
    }

    private static int sendResult(CommandContext<CommandSourceStack> ctx, DhPregenBridge.BridgeResult result) {
        if (result.ok()) {
            ctx.getSource().sendSuccess(() -> Component.literal("[Opt] " + result.mensaje()), true);
            return 1;
        }
        ctx.getSource().sendFailure(Component.literal("[Opt] " + result.mensaje()));
        return 0;
    }
}
