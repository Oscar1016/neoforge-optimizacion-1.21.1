package com.optimizacion.cliente;

import com.mojang.blaze3d.systems.RenderSystem;
import com.optimizacion.cliente.comun.ModsCargados;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * Optimizaciones adaptativas de cliente que solo actuan si no existe ya un mod dedicado.
 * Usa RenderSystem.limitDisplayFPS sin modificar options.txt ni framerateLimit de usuario.
 */
public final class ClientPerformanceManager {
    private static final ModsCargados.Cache CONFLICTING_FPS_MODS = new ModsCargados.Cache();

    private ClientPerformanceManager() {
    }

    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        if (!ClientOptConfig.SPEC.isLoaded()
                || !ClientOptConfig.ENABLE_UNFOCUSED_FPS_FALLBACK.get()
                || hasConflictingFpsMod()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (!mc.isWindowActive()) {
            int limit = Math.min(mc.options.framerateLimit().get(), ClientOptConfig.UNFOCUSED_FPS_LIMIT.get());
            RenderSystem.limitDisplayFPS(limit);
        }
    }

    private static boolean hasConflictingFpsMod() {
        return CONFLICTING_FPS_MODS.alguno(ClientOptConfig.UNFOCUSED_FPS_EXCLUDED_MODS.get());
    }
}
