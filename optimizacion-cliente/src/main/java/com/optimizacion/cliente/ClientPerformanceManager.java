package com.optimizacion.cliente;

import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Optimizaciones adaptativas de cliente que solo actuan si no existe ya un mod dedicado.
 */
public final class ClientPerformanceManager {
    private static Integer savedFramerateLimit = null;
    private static Boolean conflictingFpsModChecked = null;

    private ClientPerformanceManager() {
    }

    public static void onClientTickPost(ClientTickEvent.Post event) {
        if (!ClientOptConfig.ENABLE_UNFOCUSED_FPS_FALLBACK.get()) {
            restoreFpsIfNeeded();
            return;
        }
        // Si Dynamic FPS o FPS Reducer estan instalados, cedemos el control por completo para evitar conflictos.
        if (hasConflictingFpsMod()) {
            restoreFpsIfNeeded();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (!mc.isWindowActive()) {
            if (savedFramerateLimit == null) {
                savedFramerateLimit = mc.options.framerateLimit().get();
                int target = Math.min(savedFramerateLimit, ClientOptConfig.UNFOCUSED_FPS_LIMIT.get());
                mc.options.framerateLimit().set(target);
            }
        } else {
            restoreFpsIfNeeded();
        }
    }

    private static boolean hasConflictingFpsMod() {
        if (conflictingFpsModChecked != null) {
            return conflictingFpsModChecked;
        }
        for (String modId : ClientOptConfig.UNFOCUSED_FPS_EXCLUDED_MODS.get()) {
            if (ModList.get().isLoaded(modId)) {
                conflictingFpsModChecked = true;
                return true;
            }
        }
        conflictingFpsModChecked = false;
        return false;
    }

    private static void restoreFpsIfNeeded() {
        if (savedFramerateLimit != null) {
            Minecraft.getInstance().options.framerateLimit().set(savedFramerateLimit);
            savedFramerateLimit = null;
        }
    }
}
