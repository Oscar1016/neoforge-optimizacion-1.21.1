package com.optimizacion.cliente;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Zoom estilo OptiFine (tecla Z por defecto, aumento 4x y camara suave mientras se mantiene pulsada).
 * Se desactiva automaticamente si el usuario instala otro mod dedicado de zoom.
 */
public final class ZoomController {
    public static final KeyMapping ZOOM_KEY = new KeyMapping(
            "key.optimizacion_cliente.zoom",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_Z,
            "key.categories.optimizacion_cliente"
    );

    private static Boolean conflictingZoomModChecked = null;
    private static boolean wasZooming = false;
    private static boolean previousSmoothCamera = false;

    private ZoomController() {
    }

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ZOOM_KEY);
    }

    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (!isZoomActiveAllowed()) {
            restoreSmoothCameraIfNeeded();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean zoomingNow = mc.screen == null && ZOOM_KEY.isDown();

        if (zoomingNow) {
            if (!wasZooming) {
                if (ClientOptConfig.ZOOM_SMOOTH_CAMERA.get()) {
                    previousSmoothCamera = mc.options.smoothCamera;
                    mc.options.smoothCamera = true;
                }
                wasZooming = true;
            }
            event.setFOV(event.getFOV() / ClientOptConfig.ZOOM_DEFAULT_FACTOR.get());
        } else {
            restoreSmoothCameraIfNeeded();
        }
    }

    private static void restoreSmoothCameraIfNeeded() {
        if (wasZooming) {
            Minecraft mc = Minecraft.getInstance();
            if (ClientOptConfig.ZOOM_SMOOTH_CAMERA.get()) {
                mc.options.smoothCamera = previousSmoothCamera;
            }
            wasZooming = false;
        }
    }

    private static boolean isZoomActiveAllowed() {
        if (!ClientOptConfig.ENABLE_ZOOM.get()) {
            return false;
        }
        if (conflictingZoomModChecked == null) {
            conflictingZoomModChecked = false;
            for (String modId : ClientOptConfig.ZOOM_EXCLUDED_MODS.get()) {
                if (ModList.get().isLoaded(modId)) {
                    conflictingZoomModChecked = true;
                    break;
                }
            }
        }
        return !conflictingZoomModChecked;
    }
}
