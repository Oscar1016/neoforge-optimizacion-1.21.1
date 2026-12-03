package com.optimizacion.cliente;

import com.mojang.logging.LogUtils;
import com.optimizacion.cliente.calidad.AutoAjusteCliente;
import com.optimizacion.cliente.calidad.CalibracionEventos;
import com.optimizacion.cliente.panel.PanelTecla;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(value = OptimizacionClienteMod.MOD_ID, dist = Dist.CLIENT)
public final class OptimizacionClienteMod {
    public static final String MOD_ID = "optimizacion_cliente";
    private static final Logger LOGGER = LogUtils.getLogger();

    private final LocalSingleplayerBridge localBridge = new LocalSingleplayerBridge();

    public OptimizacionClienteMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientOptConfig.SPEC);
        DhWarningSilencer.installLogFilterIfNeeded();

        modEventBus.addListener(this::onLoadComplete);
        modEventBus.addListener(ZoomController::onRegisterKeyMappings);
        modEventBus.addListener(PanelTecla::onRegisterKeyMappings);
        NeoForge.EVENT_BUS.addListener(PanelTecla::onClientTick);

        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(ControlsScreenCleaner::onScreenInitPost);
        NeoForge.EVENT_BUS.addListener(ClientPerformanceManager::onRenderFramePre);
        NeoForge.EVENT_BUS.addListener(KeybindSimplifier::onClientLoggingIn);
        NeoForge.EVENT_BUS.addListener(ZoomController::onComputeFov);
        NeoForge.EVENT_BUS.addListener(AutoAjusteCliente::onClientTick);
        NeoForge.EVENT_BUS.addListener(CalibracionEventos::onRenderFramePost);
        NeoForge.EVENT_BUS.addListener(CalibracionEventos::onTecla);
        NeoForge.EVENT_BUS.addListener(CalibracionEventos::onBotonRaton);
        NeoForge.EVENT_BUS.addListener(CalibracionEventos::onRueda);

        // Soporte automatico en Singleplayer cuando optimizacion_server no esta presente
        NeoForge.EVENT_BUS.addListener(this::onRegisterServerCommands);
        NeoForge.EVENT_BUS.addListener(this::onServerStarted);
        NeoForge.EVENT_BUS.addListener(this::onServerStopping);
        NeoForge.EVENT_BUS.addListener(this::onServerTickPre);
        NeoForge.EVENT_BUS.addListener(this::onServerTickPost);

        LOGGER.info(
                "Optimizacion Cliente cargado (Sodium={}, DynamicFPS={}, DH={}, OptServer={})",
                ModList.get().isLoaded("sodium"),
                ModList.get().isLoaded("dynamic_fps"),
                ModList.get().isLoaded("distanthorizons"),
                ModList.get().isLoaded("optimizacion_server")
        );
    }

    private void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(KeybindSimplifier::applyInitialCleanupIfNeeded);
    }

    private void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        OptClientCommands.register(event.getDispatcher());
    }

    private void onRegisterServerCommands(RegisterCommandsEvent event) {
        if (localBridge.shouldHandleLocally() && event.getCommandSelection() == Commands.CommandSelection.INTEGRATED) {
            localBridge.register(event.getDispatcher());
        }
    }

    private void onServerStarted(ServerStartedEvent event) {
        if (localBridge.shouldHandleLocally() && !event.getServer().isDedicatedServer()) {
            localBridge.onServerStarted();
        }
    }

    private void onServerStopping(ServerStoppingEvent event) {
        if (localBridge.shouldHandleLocally() && !event.getServer().isDedicatedServer()) {
            localBridge.onServerStopping();
        }
    }

    private void onServerTickPre(ServerTickEvent.Pre event) {
        if (localBridge.shouldHandleLocally() && !event.getServer().isDedicatedServer()) {
            localBridge.onServerTickPre();
        }
    }

    private void onServerTickPost(ServerTickEvent.Post event) {
        if (localBridge.shouldHandleLocally() && !event.getServer().isDedicatedServer()) {
            localBridge.onServerTickPost();
        }
    }
}
