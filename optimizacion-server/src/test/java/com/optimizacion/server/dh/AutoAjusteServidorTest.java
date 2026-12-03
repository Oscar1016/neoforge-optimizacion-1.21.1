package com.optimizacion.server.dh;

import com.seibel.distanthorizons.core.config.Config;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoAjusteServidorTest {
    @BeforeEach
    void reset() {
        Config.resetAll();
    }

    @Test
    void hilosDhAcotados() {
        assertEquals(1, AutoAjusteServidor.hilosDh(1));
        assertEquals(1, AutoAjusteServidor.hilosDh(2));
        assertEquals(2, AutoAjusteServidor.hilosDh(4));
        assertEquals(4, AutoAjusteServidor.hilosDh(8));
        assertEquals(4, AutoAjusteServidor.hilosDh(16));
    }

    @Test
    void aplicaConValoresPorDefecto() {
        Config.Common.WorldGenerator.limitIfServerUnhealthy.setWithoutSaving(false);
        assertTrue(AutoAjusteServidor.aplicarSiProcede(false, 4));
        assertEquals(2, Config.Common.MultiThreading.numberOfThreads.value);
        assertTrue(Config.Common.WorldGenerator.limitIfServerUnhealthy.value);
    }

    @Test
    void respetaCambioManual() {
        Config.Common.MultiThreading.numberOfThreads.setWithoutSaving(7);
        assertTrue(AutoAjusteServidor.aplicarSiProcede(false, 4));
        assertEquals(7, Config.Common.MultiThreading.numberOfThreads.value);
    }

    @Test
    void yaAplicadoNoTocaNada() {
        assertFalse(AutoAjusteServidor.aplicarSiProcede(true, 4));
        assertEquals(6, Config.Common.MultiThreading.numberOfThreads.value);
        assertEquals(0, Config.Common.MultiThreading.numberOfThreads.saveCount);
    }
}
