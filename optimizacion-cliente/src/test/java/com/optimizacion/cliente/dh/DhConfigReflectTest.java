package com.optimizacion.cliente.dh;

import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.core.config.Config;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DhConfigReflectTest {
    private static final String CALIDAD = "Client$Advanced$Graphics$Quality";
    private static final String RADIO = "lodChunkRenderDistanceRadius";

    @BeforeEach
    void reset() {
        Config.resetAll();
    }

    @Test
    void ponerEscribeYGuarda() {
        assertTrue(DhConfigReflect.poner(CALIDAD, RADIO, 64));
        assertEquals(64, Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.value);
        assertEquals(1, Config.Client.Advanced.Graphics.Quality.lodChunkRenderDistanceRadius.saveCount);
    }

    @Test
    void ponerEnumPorNombre() {
        assertTrue(DhConfigReflect.ponerEnum("Common$WorldGenerator", "chunkGeneratorMode", "INTERNAL_SERVER"));
        assertEquals(EDhApiDistantGeneratorMode.INTERNAL_SERVER, Config.Common.WorldGenerator.chunkGeneratorMode.value);
    }

    @Test
    void campoOClaseInexistenteNoLanza() {
        assertFalse(DhConfigReflect.poner("Common$NoExiste", "x", 1));
        assertFalse(DhConfigReflect.poner("Client", "noExiste", 1));
        assertNull(DhConfigReflect.obtener("Common$NoExiste", "x"));
        assertNull(DhConfigReflect.obtener("Client", "noExiste"));
    }

    @Test
    void esPorDefecto() {
        assertTrue(DhConfigReflect.esPorDefecto(CALIDAD, RADIO));
        DhConfigReflect.poner(CALIDAD, RADIO, 64);
        assertFalse(DhConfigReflect.esPorDefecto(CALIDAD, RADIO));
        assertFalse(DhConfigReflect.esPorDefecto("Client", "noExiste"));
    }
}
