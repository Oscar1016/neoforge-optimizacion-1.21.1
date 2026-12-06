package com.optimizacion.cliente.calidad;

import com.mojang.logging.LogUtils;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.slf4j.Logger;

/** Aplica un PresetGraficos a las opciones vanilla (nunca FABULOUS, iluminacion suave siempre activada). */
public final class AplicadorGraficos {
    private static final Logger LOGGER = LogUtils.getLogger();

    private AplicadorGraficos() {
    }

    /** Fija todo lo del preset (distancia exacta, arriba o abajo), guarda y recarga el render si cambio la calidad. */
    public static void aplicar(PresetGraficos p, Options o) {
        try {
            GraphicsStatus anterior = o.graphicsMode().get();
            o.graphicsMode().set(p.calidad());
            o.renderDistance().set(p.distancia());
            o.simulationDistance().set(p.simulacion());
            o.cloudStatus().set(p.nubes());
            o.particles().set(p.particulas());
            o.entityShadows().set(p.sombrasEntidades());
            o.biomeBlendRadius().set(p.mezclaBiomas());
            o.mipmapLevels().set(p.mipmaps());
            o.ambientOcclusion().set(true);
            o.save();
            if (anterior != p.calidad()) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.levelRenderer != null) {
                    mc.levelRenderer.allChanged();
                }
            }
        } catch (Throwable t) {
            LOGGER.debug("No se pudo aplicar el preset de graficos {}", p, t);
        }
    }
}
