package com.optimizacion.cliente;

import com.mojang.brigadier.CommandDispatcher;
import com.optimizacion.cliente.comun.dh.DhPregenBridge;
import com.optimizacion.cliente.comun.dh.MedidorMspt;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.util.function.BooleanSupplier;

/**
 * Puente local para Un jugador cuando optimizacion_server no esta instalado: /opt sobre la pregeneracion de DH.
 */
public final class LocalSingleplayerBridge {
    private final BooleanSupplier optServerLoadedCheck;
    private final MedidorMspt medidor = new MedidorMspt();
    private final DhPregenBridge pregen = new DhPregenBridge(medidor, "[Opt Local]",
            LocalSingleplayerBridge::leerModoPrevio, LocalSingleplayerBridge::guardarModoPrevio);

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

    private static String leerModoPrevio() {
        if (!ClientOptConfig.SPEC.isLoaded()) {
            return "";
        }
        return ClientOptConfig.GENERATION_MODE_PREVIOUS.get();
    }

    private static void guardarModoPrevio(String valor) {
        if (!ClientOptConfig.SPEC.isLoaded()) {
            return;
        }
        ClientOptConfig.GENERATION_MODE_PREVIOUS.set(valor);
        ClientOptConfig.saveIfLoaded();
    }

    public boolean shouldHandleLocally() {
        return !optServerLoadedCheck.getAsBoolean();
    }

    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("opt")
                .requires(LocalSingleplayerBridge::canUseLocalOpt)
                // En Un jugador DH no tiene /dh pregen: solo se ofrece /opt status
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
}
