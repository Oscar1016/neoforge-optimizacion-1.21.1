package com.optimizacion.cliente.calidad;

import com.optimizacion.cliente.calidad.LuzDinamica.ModoLuz;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.ParticleStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PresetGraficosTest {

    @Test
    void presetRecomendadoPorNivel() {
        assertEquals(PresetGraficos.LIGERO, PresetGraficos.paraNivelRecomendado(NivelCalidad.MINIMO));
        assertEquals(PresetGraficos.EQUILIBRADO, PresetGraficos.paraNivelRecomendado(NivelCalidad.BAJO));
        assertEquals(PresetGraficos.BONITO, PresetGraficos.paraNivelRecomendado(NivelCalidad.MEDIO));
        assertEquals(PresetGraficos.ULTRA, PresetGraficos.paraNivelRecomendado(NivelCalidad.ALTO));
    }

    @Test
    void valoresDeLaTabla() {
        comprobar(PresetGraficos.LIGERO, GraphicsStatus.FAST, 8, 6, CloudStatus.OFF, ParticleStatus.DECREASED,
                false, 0, 2, ModoLuz.RAPIDA);
        comprobar(PresetGraficos.EQUILIBRADO, GraphicsStatus.FANCY, 8, 8, CloudStatus.FAST, ParticleStatus.DECREASED,
                true, 1, 4, ModoLuz.NORMAL);
        comprobar(PresetGraficos.BONITO, GraphicsStatus.FANCY, 12, 10, CloudStatus.FANCY, ParticleStatus.ALL,
                true, 2, 4, ModoLuz.BONITA);
        comprobar(PresetGraficos.ULTRA, GraphicsStatus.FANCY, 16, 12, CloudStatus.FANCY, ParticleStatus.ALL,
                true, 3, 4, ModoLuz.BONITA);
    }

    @Test
    void nuncaFabulous() {
        for (PresetGraficos p : PresetGraficos.values()) {
            assertNotEquals(GraphicsStatus.FABULOUS, p.calidad());
        }
    }

    @Test
    void desdeNombre() {
        assertEquals(PresetGraficos.BONITO, PresetGraficos.desdeNombre("bonito"));
        assertEquals(PresetGraficos.ULTRA, PresetGraficos.desdeNombre(" ULTRA "));
        assertNull(PresetGraficos.desdeNombre("nada"));
        assertNull(PresetGraficos.desdeNombre(""));
        assertNull(PresetGraficos.desdeNombre(null));
    }

    @Test
    void modoLuzSeMapeaAlEnumDeLambDynamicLights() {
        assertEquals("OFF", ModoLuz.APAGADA.nombreLdl());
        assertEquals("FASTEST", ModoLuz.RAPIDA.nombreLdl());
        assertEquals("FAST", ModoLuz.NORMAL.nombreLdl());
        assertEquals("FANCY", ModoLuz.BONITA.nombreLdl());
        for (ModoLuz m : ModoLuz.values()) {
            assertEquals(m, ModoLuz.desdeNombreLdl(m.nombreLdl()));
        }
        assertNull(ModoLuz.desdeNombreLdl("OTRO"));
        assertNull(ModoLuz.desdeNombreLdl(null));
    }

    @Test
    void luzDinamicaNoDisponibleSinElMod() {
        assertFalse(LuzDinamica.disponible());
        assertNull(LuzDinamica.actual());
        assertFalse(LuzDinamica.poner(ModoLuz.NORMAL));
    }

    private static void comprobar(PresetGraficos p, GraphicsStatus calidad, int dist, int sim, CloudStatus nubes,
                                  ParticleStatus particulas, boolean sombras, int mezcla, int mipmaps, ModoLuz luz) {
        assertEquals(calidad, p.calidad());
        assertEquals(dist, p.distancia());
        assertEquals(sim, p.simulacion());
        assertEquals(nubes, p.nubes());
        assertEquals(particulas, p.particulas());
        assertEquals(sombras, p.sombrasEntidades());
        assertEquals(mezcla, p.mezclaBiomas());
        assertEquals(mipmaps, p.mipmaps());
        assertEquals(luz, p.modoLuz());
    }
}
