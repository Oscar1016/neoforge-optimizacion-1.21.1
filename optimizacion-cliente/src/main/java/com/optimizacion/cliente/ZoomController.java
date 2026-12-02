package com.optimizacion.cliente;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Zoom suave integrado (tecla C por defecto + rueda del raton para ajustar aumento).
 * Se desactiva automaticamente si el usuario instala otro mod dedicado de zoom.
 */
public final class ZoomController {
    public static final KeyMapping ZOOM_KEY = new KeyMapping(
            "key.optimizacion_cliente.zoom",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_C,
            "key.categories.optimizacion_cliente"
    );

    private static final double MIN_ZOOM = 1.5;
    private static final double MAX_ZOOM = 12.0;

    private static Boolean conflictingZoomModChecked = null;
    private static double targetFactor = 4.0;
    private static double currentFactor = 1.0;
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
            currentFactor = 1.0;
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean zoomingNow = mc.screen == null && ZOOM_KEY.isDown();

        if (zoomingNow) {
            if (!wasZooming) {
                targetFactor = ClientOptConfig.ZOOM_DEFAULT_FACTOR.get();
                if (ClientOptConfig.ZOOM_SMOOTH_CAMERA.get()) {
                    previousSmoothCamera = mc.options.smoothCamera;
                    mc.options.smoothCamera = true;
                }
                wasZooming = true;
            }
            currentFactor += (targetFactor - currentFactor) * 0.25;
        } else {
            restoreSmoothCameraIfNeeded();
            currentFactor += (1.0 - currentFactor) * 0.30;
            if (Math.abs(currentFactor - 1.0) < 0.01) {
                currentFactor = 1.0;
            }
        }

        if (currentFactor > 1.01) {
            event.setFOV(event.getFOV() / currentFactor);
        }
    }

    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!wasZooming || !isZoomActiveAllowed()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !ZOOM_KEY.isDown()) {
            return;
        }

        double delta = event.getScrollDeltaY();
        if (delta != 0.0) {
            double step = delta > 0.0 ? 1.15 : (1.0 / 1.15);
            targetFactor = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetFactor * step));
            event.setCanceled(true);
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
