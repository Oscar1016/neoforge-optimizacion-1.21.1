package com.optimizacion.cliente.panel;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** Tecla (º por defecto) que abre el panel de optimizacion. */
public final class PanelTecla {
    public static final KeyMapping PANEL_KEY = new KeyMapping(
            "key.optimizacion_cliente.panel",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_GRAVE_ACCENT,
            "key.categories.optimizacion_cliente"
    );

    private PanelTecla() {
    }

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(PANEL_KEY);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        while (PANEL_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                mc.setScreen(new PanelOptimizacionScreen());
            }
        }
    }
}
