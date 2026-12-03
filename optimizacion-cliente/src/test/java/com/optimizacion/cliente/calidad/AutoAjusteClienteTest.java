package com.optimizacion.cliente.calidad;

import com.optimizacion.cliente.calidad.AutoAjusteCliente.Accion;
import com.seibel.distanthorizons.api.enums.config.quickOptions.EDhApiQualityPreset;
import com.seibel.distanthorizons.api.enums.config.quickOptions.EDhApiThreadPreset;
import com.seibel.distanthorizons.core.config.Config;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoAjusteClienteTest {
    @BeforeEach
    void reset() {
        Config.resetAll();
    }

    @Test
    void decidirCubreTodosLosCasos() {
        assertEquals(Accion.APLICAR, AutoAjusteCliente.decidir(true, false, true));
        assertEquals(Accion.NADA, AutoAjusteCliente.decidir(true, false, false));
        assertEquals(Accion.APLICAR, AutoAjusteCliente.decidir(false, true, true));
        assertEquals(Accion.AVISAR, AutoAjusteCliente.decidir(false, true, false));
        assertEquals(Accion.NADA, AutoAjusteCliente.decidir(false, false, true));
        assertEquals(Accion.NADA, AutoAjusteCliente.decidir(false, false, false));
    }

    @Test
    void secuenciaIntegradaADedicada() {
        int hilos = 12;
        long heap = 6144;
        // Primer arranque en la integrada: BAJO
        assertTrue(AutoAjusteCliente.dhSinTocar(null));
        NivelCalidad n1 = DetectorHardware.elegir("Intel(R) UHD Graphics", -1, hilos, heap);
        assertEquals(NivelCalidad.BAJO, n1);
        assertEquals(Accion.APLICAR, AutoAjusteCliente.decidir(true, false, true));
        assertTrue(AplicadorCalidad.aplicarDh(n1));
        assertEquals(64, Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.get());

        // Nivel automatico MINIMO (no toca radio ni quality)
        AplicadorCalidad.aplicarDh(NivelCalidad.MINIMO);

        // Cambio a la dedicada: sigue "sin tocar" con el nivel guardado MINIMO
        assertTrue(AutoAjusteCliente.dhSinTocar(NivelCalidad.MINIMO));
        NivelCalidad n2 = DetectorHardware.elegir("NVIDIA GeForce RTX 3060", 12288, hilos, heap);
        assertEquals(NivelCalidad.ALTO, n2);
        assertEquals(Accion.APLICAR, AutoAjusteCliente.decidir(false, true, true));
        AplicadorCalidad.aplicarDh(n2);
        assertEquals(256, Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.get());
        assertTrue(Config.Client.quickEnableRendering.get());
    }

    @Test
    void nivelAutomaticoEsMinimo() {
        assertEquals(NivelCalidad.MINIMO, AutoAjusteCliente.nivelAutomatico());
    }

    @Test
    void mensajes() {
        assertEquals("[OptCliente] Vista lejana desactivada para maximo FPS.",
                AutoAjusteCliente.mensajePrimerArranque(NivelCalidad.MINIMO));
        assertEquals("[OptCliente] Vista lejana desactivada para maximo FPS. Tu PC puede con el nivel BAJO: pulsa º para activarla.",
                AutoAjusteCliente.mensajePrimerArranque(NivelCalidad.BAJO));
    }

    @Test
    void presetCustomTrasAplicarCuentaComoSinTocar() {
        AplicadorCalidad.aplicarDh(NivelCalidad.BAJO);
        Config.Client.qualityPresetSetting.set(EDhApiQualityPreset.CUSTOM);
        assertTrue(AutoAjusteCliente.dhSinTocar(NivelCalidad.BAJO));

        Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.set(96);
        assertFalse(AutoAjusteCliente.dhSinTocar(NivelCalidad.BAJO));

        Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.set(64);
        Config.Client.threadPresetSetting.set(EDhApiThreadPreset.AGGRESSIVE);
        assertFalse(AutoAjusteCliente.dhSinTocar(NivelCalidad.BAJO));
    }

    @Test
    void normalizarHuellaQuitaDetallesDeDriver() {
        assertEquals("AMD Radeon RX 6600", AutoAjusteCliente.normalizarHuella(
                "AMD Radeon RX 6600 (radeonsi, navi23, LLVM 15.0.7, DRM 3.49, 6.1.0)"));
        assertEquals("NVIDIA GeForce RTX 3060", AutoAjusteCliente.normalizarHuella("NVIDIA GeForce RTX 3060/PCIe/SSE2"));
        assertEquals("Intel(R) UHD Graphics", AutoAjusteCliente.normalizarHuella("Intel(R) UHD Graphics"));
        assertEquals("", AutoAjusteCliente.normalizarHuella(null));
    }

    @Test
    void ajusteManualDelUsuarioSeRespeta() {
        Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.set(96);
        assertFalse(AutoAjusteCliente.dhSinTocar(NivelCalidad.BAJO));
        assertEquals(Accion.AVISAR, AutoAjusteCliente.decidir(false, true, AutoAjusteCliente.dhSinTocar(NivelCalidad.BAJO)));
    }
}
