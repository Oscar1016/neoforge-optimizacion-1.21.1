package com.optimizacion.cliente;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.List;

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

    private static volatile List<? extends String> lastZoomExcludedList = null;
    private static volatile boolean conflictingZoomModPresent = false;
    private static boolean wasZooming = false;
    private static boolean modifiedSmoothCamera = false;
    private static boolean previousSmoothCamera = false;

    private ZoomController() {
    }

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ZOOM_KEY);
    }

    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) {
            return;
        }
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
                    modifiedSmoothCamera = true;
                }
                wasZooming = true;
            }
            event.setFOV(event.getFOV() / ClientOptConfig.ZOOM_DEFAULT_FACTOR.get());
        } else {
            restoreSmoothCameraIfNeeded();
        }
    }

    public static boolean isExternalZoomModLoaded() {
        List<? extends String> current = ClientOptConfig.ZOOM_EXCLUDED_MODS.get();
        if (current != lastZoomExcludedList) {
            boolean found = false;
            for (String modId : current) {
                if (ModList.get().isLoaded(modId)) {
                    found = true;
                    break;
                }
            }
            conflictingZoomModPresent = found;
            lastZoomExcludedList = current;
        }
        return conflictingZoomModPresent;
    }

    private static void restoreSmoothCameraIfNeeded() {
        if (wasZooming) {
            if (modifiedSmoothCamera) {
                Minecraft.getInstance().options.smoothCamera = previousSmoothCamera;
                modifiedSmoothCamera = false;
            }
            wasZooming = false;
        }
    }

    private static boolean isZoomActiveAllowed() {
        return ClientOptConfig.SPEC.isLoaded()
                && ClientOptConfig.ENABLE_ZOOM.get()
                && !isExternalZoomModLoaded();
    }
}
