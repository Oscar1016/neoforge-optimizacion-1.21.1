package com.optimizacion.cliente.calidad;

import com.seibel.distanthorizons.api.enums.config.EDhApiMcRenderingFadeMode;
import com.seibel.distanthorizons.api.enums.config.quickOptions.EDhApiQualityPreset;
import com.seibel.distanthorizons.api.enums.config.quickOptions.EDhApiThreadPreset;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.core.config.Config;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AplicadorCalidadTest {
    @BeforeEach
    void reset() {
        Config.resetAll();
    }

    @Test
    void aplicarBajo() {
        assertTrue(AplicadorCalidad.aplicarDh(NivelCalidad.BAJO));
        assertEquals(64, Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.get());
        assertEquals(EDhApiQualityPreset.LOW, Config.Client.qualityPresetSetting.get());
        assertEquals(EDhApiThreadPreset.LOW_IMPACT, Config.Client.threadPresetSetting.get());
        assertFalse(Config.Client.Advanced.Graphics.enableSsao.get());
        assertFalse(Config.Client.Advanced.Graphics.enableAntiAliasing.get());
        assertEquals(EDhApiMcRenderingFadeMode.SINGLE_PASS, Config.Client.Advanced.Graphics.Quality.vanillaFadeMode.get());
        assertTrue(Config.Client.quickEnableRendering.get());
        assertEquals(EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS, Config.Common.WorldGenerator.generatorPlan.get());
    }

    @Test
    void aplicarMinimoNoTocaRadioNiQuality() {
        assertTrue(AplicadorCalidad.aplicarDh(NivelCalidad.MINIMO));
        assertFalse(Config.Client.quickEnableRendering.get());
        assertEquals(EDhApiGeneratorPlan.DISABLED, Config.Common.WorldGenerator.generatorPlan.get());
        assertEquals(EDhApiThreadPreset.MINIMAL_IMPACT, Config.Client.threadPresetSetting.get());
        assertEquals(256, Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.get());
        assertEquals(EDhApiQualityPreset.MEDIUM, Config.Client.qualityPresetSetting.get());
    }

    @Test
    void dhSinTocarSegunEstado() {
        assertTrue(AutoAjusteCliente.dhSinTocar(null));

        Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.set(96);
        assertFalse(AutoAjusteCliente.dhSinTocar(null));

        Config.resetAll();
        AplicadorCalidad.aplicarDh(NivelCalidad.BAJO);
        assertFalse(AutoAjusteCliente.dhSinTocar(null));
        assertTrue(AutoAjusteCliente.dhSinTocar(NivelCalidad.BAJO));
    }

}
