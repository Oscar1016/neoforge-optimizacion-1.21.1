package com.optimizacion.server;

import com.mojang.logging.LogUtils;
import com.optimizacion.server.comun.DhWarningSilencer;
import com.optimizacion.server.dh.AutoAjusteServidor;
import com.optimizacion.server.comun.dh.DhPregenBridge;
import com.optimizacion.server.comun.dh.MedidorMspt;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(OptimizacionServerMod.MOD_ID)
public final class OptimizacionServerMod {
    public static final String MOD_ID = "optimizacion_server";
    private static final Logger LOGGER = LogUtils.getLogger();

    private final MedidorMspt medidor = new MedidorMspt();
    private final DhPregenBridge bridge = new DhPregenBridge(medidor, "[Opt]",
            OptimizacionServerMod::leerModoPrevio, OptimizacionServerMod::guardarModoPrevio);

    public OptimizacionServerMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerOptConfig.SPEC);
        DhWarningSilencer.configurar(ServerOptConfig::shouldSilenceWarnings);
        DhWarningSilencer.installLogFilterIfNeeded();

        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onServerStopping);
        NeoForge.EVENT_BUS.addListener(this::onServerTickPre);
        NeoForge.EVENT_BUS.addListener(this::onServerTickPost);
        NeoForge.EVENT_BUS.addListener(DistantEntityOptimizer::onEntityTickPre);

        LOGGER.info(
                "Optimizacion Server cargado (Chunky={}, DH={}, Lithium={})",
                ModList.get().isLoaded("chunky"),
                ModList.get().isLoaded("distanthorizons"),
                ModList.get().isLoaded("lithium")
        );
    }

    private static String leerModoPrevio() {
        if (!ServerOptConfig.SPEC.isLoaded()) {
            return "";
        }
        return ServerOptConfig.GENERATION_MODE_PREVIOUS.get();
    }

    private static void guardarModoPrevio(String valor) {
        if (!ServerOptConfig.SPEC.isLoaded()) {
            return;
        }
        ServerOptConfig.GENERATION_MODE_PREVIOUS.set(valor);
        ServerOptConfig.SPEC.save();
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        OptServerCommands.register(event.getDispatcher(), bridge);
    }

    private void onServerStarted(ServerStartedEvent event) {
        bridge.alArrancarServidor();
        if (event.getServer().isDedicatedServer() && ServerOptConfig.SPEC.isLoaded()) {
            int hilosCpu = Runtime.getRuntime().availableProcessors();
            if (AutoAjusteServidor.aplicarSiProcede(ServerOptConfig.AUTO_AJUSTE_APLICADO.get(), hilosCpu)) {
                ServerOptConfig.AUTO_AJUSTE_APLICADO.set(true);
                ServerOptConfig.SPEC.save();
                LOGGER.info("Ajuste automatico de DH aplicado (hilos CPU={}, hilos DH={})",
                        hilosCpu, AutoAjusteServidor.hilosDh(hilosCpu));
            }
        }
    }

    private void onServerStopping(ServerStoppingEvent event) {
        bridge.alPararServidor();
    }

    private void onServerTickPre(ServerTickEvent.Pre event) {
        medidor.preTick();
    }

    private void onServerTickPost(ServerTickEvent.Post event) {
        medidor.postTick();
    }
}
