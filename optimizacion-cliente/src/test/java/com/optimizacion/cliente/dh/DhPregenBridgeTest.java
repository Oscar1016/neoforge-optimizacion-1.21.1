package com.optimizacion.cliente.dh;

import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.core.config.Config;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DhPregenBridgeTest {
    @BeforeEach
    void reset() {
        Config.resetAll();
    }

    @Test
    void comandoInicioRedondeaHaciaArriba() {
        assertEquals("dh pregen start minecraft:overworld -200 35 188",
                DhPregenBridge.comandoInicio("minecraft:overworld", -200, 35, 3000));
        assertEquals("dh pregen start minecraft:overworld 0 0 8",
                DhPregenBridge.comandoInicio("minecraft:overworld", 0, 0, 128));
    }

    @Test
    void restaurarModoTrasCrash() {
        Config.Common.WorldGenerator.chunkGeneratorMode.setWithoutSaving(EDhApiDistantGeneratorMode.INTERNAL_SERVER);
        assertEquals("", DhPregenBridge.restaurarModo("FEATURES"));
        assertEquals(EDhApiDistantGeneratorMode.FEATURES, Config.Common.WorldGenerator.chunkGeneratorMode.value);

        Config.Common.WorldGenerator.chunkGeneratorMode.setWithoutSaving(EDhApiDistantGeneratorMode.INTERNAL_SERVER);
        assertEquals("", DhPregenBridge.restaurarModo(""));
        assertEquals(EDhApiDistantGeneratorMode.INTERNAL_SERVER, Config.Common.WorldGenerator.chunkGeneratorMode.value);
    }
}
