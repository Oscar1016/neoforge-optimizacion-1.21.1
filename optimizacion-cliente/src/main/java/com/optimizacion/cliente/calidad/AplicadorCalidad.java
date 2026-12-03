package com.optimizacion.cliente.calidad;

import com.optimizacion.cliente.dh.DhConfigReflect;
import net.minecraft.client.Options;

/** Aplica un NivelCalidad a la config de Distant Horizons (por reflexion) y a las opciones vanilla. */
public final class AplicadorCalidad {
    public static final String CLIENT = "Client";
    public static final String GRAFICOS = "Client$Advanced$Graphics";
    public static final String CALIDAD = "Client$Advanced$Graphics$Quality";
    public static final String GENERADOR = "Common$WorldGenerator";

    private AplicadorCalidad() {
    }

    /** true si al menos un valor se escribio correctamente. */
    public static boolean aplicarDh(NivelCalidad n) {
        boolean ok = false;
        ok |= DhConfigReflect.poner(CLIENT, "quickEnableRendering", n.dhRender());
        if (n.radioLod() >= 0) {
            ok |= DhConfigReflect.poner(CALIDAD, "lodChunkRenderDistanceRadius", n.radioLod());
        }
        if (n.qualityPreset() != null) {
            ok |= DhConfigReflect.ponerEnum(CLIENT, "qualityPresetSetting", n.qualityPreset());
        }
        ok |= DhConfigReflect.ponerEnum(CLIENT, "threadPresetSetting", n.threadPreset());
        ok |= DhConfigReflect.poner(GRAFICOS, "enableSsao", n.ssao());
        ok |= DhConfigReflect.poner(GRAFICOS, "enableAntiAliasing", n.antialiasing());
        if (n.fadeMode() != null) {
            ok |= DhConfigReflect.ponerEnum(CALIDAD, "vanillaFadeMode", n.fadeMode());
        }
        ok |= DhConfigReflect.ponerEnum(GENERADOR, "generatorPlan", n.generatorPlan());
        return ok;
    }

    /** Baja distancia de render y de simulacion solo si son mayores que el maximo del nivel. */
    public static void aplicarVanilla(NivelCalidad n, Options o) {
        try {
            boolean cambio = false;
            if (o.renderDistance().get() > n.distanciaMax()) {
                o.renderDistance().set(n.distanciaMax());
                cambio = true;
            }
            if (o.simulationDistance().get() > n.simulacionMax()) {
                o.simulationDistance().set(n.simulacionMax());
                cambio = true;
            }
            if (cambio) {
                o.save();
            }
        } catch (Throwable ignorado) {
            // opciones no disponibles: no tocar nada
        }
    }
}
