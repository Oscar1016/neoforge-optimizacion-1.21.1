package com.optimizacion.cliente.calidad;

import com.optimizacion.cliente.calidad.CalibradorFps.Decision;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class CalibradorFpsTest {
    @Test
    void objetivo() {
        assertEquals(60, CalibradorFps.objetivoFps(260, false));
        assertEquals(25, CalibradorFps.objetivoFps(30, false));
        assertEquals(55, CalibradorFps.objetivoFps(260, true));
        assertEquals(20, CalibradorFps.objetivoFps(10, false));
    }

    @Test
    void secuenciaBuenas() {
        CalibradorFps c = new CalibradorFps();
        assertEquals(Decision.BAJAR, c.evaluarVentana(40, 60, NivelCalidad.BAJO));
        assertEquals(Decision.SEGUIR, c.evaluarVentana(52, 60, NivelCalidad.BAJO));
        assertEquals(Decision.TERMINAR, c.evaluarVentana(52, 60, NivelCalidad.BAJO));
    }

    @Test
    void lentaReiniciaLasBuenas() {
        CalibradorFps c = new CalibradorFps();
        assertEquals(Decision.SEGUIR, c.evaluarVentana(60, 60, NivelCalidad.MEDIO));
        assertEquals(Decision.BAJAR, c.evaluarVentana(10, 60, NivelCalidad.MEDIO));
        assertEquals(Decision.SEGUIR, c.evaluarVentana(60, 60, NivelCalidad.BAJO));
    }

    @Test
    void minimoTermina() {
        assertEquals(Decision.TERMINAR, new CalibradorFps().evaluarVentana(10, 60, NivelCalidad.MINIMO));
    }

    @Test
    void limiteDelJugadorA30Fps() {
        assertNotEquals(Decision.BAJAR,
                new CalibradorFps().evaluarVentana(29, CalibradorFps.objetivoFps(30, false), NivelCalidad.BAJO));
    }

    @Test
    void reiniciarPoneBuenasACero() {
        CalibradorFps c = new CalibradorFps();
        c.evaluarVentana(60, 60, NivelCalidad.BAJO);
        assertEquals(1, c.buenasSeguidas());
        c.reiniciar();
        assertEquals(0, c.buenasSeguidas());
    }
}
