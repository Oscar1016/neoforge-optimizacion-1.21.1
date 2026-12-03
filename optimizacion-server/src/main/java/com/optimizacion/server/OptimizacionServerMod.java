package com.optimizacion.server;

import com.mojang.logging.LogUtils;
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

    private final ChunkyDhBridge bridge = new ChunkyDhBridge();

    public OptimizacionServerMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerOptConfig.SPEC);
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

    private void onRegisterCommands(RegisterCommandsEvent event) {
        OptServerCommands.register(event.getDispatcher(), bridge);
    }

    private void onServerStarted(ServerStartedEvent event) {
        bridge.onServerStarted();
    }

    private void onServerStopping(ServerStoppingEvent event) {
        bridge.onServerStopping();
    }

    private void onServerTickPre(ServerTickEvent.Pre event) {
        bridge.onServerTickPre();
    }

    private void onServerTickPost(ServerTickEvent.Post event) {
        bridge.onServerTick(event.getServer());
    }
}
