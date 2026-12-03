package com.optimizacion.cliente;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.List;

/**
 * Optimizaciones adaptativas de cliente que solo actuan si no existe ya un mod dedicado.
 * Usa RenderSystem.limitDisplayFPS sin modificar options.txt ni framerateLimit de usuario.
 */
public final class ClientPerformanceManager {
    private static volatile List<? extends String> lastExcludedFpsList = null;
    private static volatile boolean conflictingFpsModPresent = false;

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
        List<? extends String> current = ClientOptConfig.UNFOCUSED_FPS_EXCLUDED_MODS.get();
        if (current != lastExcludedFpsList) {
            boolean found = false;
            for (String modId : current) {
                if (ModList.get().isLoaded(modId)) {
                    found = true;
                    break;
                }
            }
            conflictingFpsModPresent = found;
            lastExcludedFpsList = current;
        }
        return conflictingFpsModPresent;
    }
}
