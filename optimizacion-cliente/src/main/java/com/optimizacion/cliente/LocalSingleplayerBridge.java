package com.optimizacion.cliente;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.optimizacion.cliente.dh.DhPregenBridge;
import com.optimizacion.cliente.dh.MedidorMspt;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.util.function.BooleanSupplier;

/**
 * Puente local para Un jugador cuando optimizacion_server no esta instalado: /opt sobre la pregeneracion de DH.
 */
public final class LocalSingleplayerBridge {
    private static final int MIN_RADIUS = 128;
    private static final int MAX_RADIUS = 30000;

    private final BooleanSupplier optServerLoadedCheck;
    private final MedidorMspt medidor = new MedidorMspt();
    private final DhPregenBridge pregen = new DhPregenBridge(medidor);

    public LocalSingleplayerBridge() {
        this(() -> isModLoaded("optimizacion_server"));
    }

    LocalSingleplayerBridge(BooleanSupplier optServerLoadedCheck) {
        this.optServerLoadedCheck = optServerLoadedCheck;
    }

    private static boolean isModLoaded(String modId) {
        ModList modList = ModList.get();
        return modList != null && modList.isLoaded(modId);
    }

    public boolean shouldHandleLocally() {
        return !optServerLoadedCheck.getAsBoolean();
    }

    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("opt")
                .requires(LocalSingleplayerBridge::canUseLocalOpt)
                .then(Commands.literal("pregen")
                        .then(Commands.argument("radio", IntegerArgumentType.integer(MIN_RADIUS, MAX_RADIUS))
                                .executes(ctx -> sendResult(ctx, pregen.iniciar(
                                        ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radio"), false)))
                                .then(Commands.literal("reales")
                                        .executes(ctx -> sendResult(ctx, pregen.iniciar(
                                                ctx.getSource(), IntegerArgumentType.getInteger(ctx, "radio"), true))))))
                .then(Commands.literal("stop")
                        .executes(ctx -> sendResult(ctx, pregen.parar(ctx.getSource()))))
                .then(Commands.literal("status")
                        .executes(ctx -> {
                            pregen.estado(ctx.getSource());
                            return 1;
                        }))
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
        pregen.alArrancarServidor();
    }

    public void onServerStopping() {
        pregen.alPararServidor();
    }

    public void onServerTickPre() {
        medidor.preTick();
    }

    public void onServerTickPost() {
        medidor.postTick();
    }

    private static int sendResult(CommandContext<CommandSourceStack> ctx, DhPregenBridge.BridgeResult result) {
        if (result.ok()) {
            ctx.getSource().sendSuccess(() -> Component.literal("[Opt Local] " + result.mensaje()), false);
            return 1;
        }
        ctx.getSource().sendFailure(Component.literal("[Opt Local] " + result.mensaje()));
        return 0;
    }
}
