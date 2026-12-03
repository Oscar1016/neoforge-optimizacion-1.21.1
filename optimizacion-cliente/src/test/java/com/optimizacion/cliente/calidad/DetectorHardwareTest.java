package com.optimizacion.cliente.calidad;

import org.junit.jupiter.api.Test;

import static com.optimizacion.cliente.calidad.NivelCalidad.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DetectorHardwareTest {
    @Test
    void casosDelBrief() {
        assertEquals(BAJO, DetectorHardware.elegir("Intel(R) UHD Graphics", -1, 12, 4096));
        assertEquals(MINIMO, DetectorHardware.elegir("Intel(R) HD Graphics 620", -1, 8, 4096));
        assertEquals(MINIMO, DetectorHardware.elegir("Intel(R) UHD Graphics", -1, 4, 4096));
        assertEquals(ALTO, DetectorHardware.elegir("NVIDIA GeForce RTX 3060/PCIe/SSE2", 12288, 12, 6144));
        assertEquals(MEDIO, DetectorHardware.elegir("NVIDIA GeForce GTX 1650/PCIe/SSE2", 4096, 8, 4096));
        assertEquals(BAJO, DetectorHardware.elegir("AMD Radeon 780M Graphics", -1, 16, 6144));
        assertEquals(BAJO, DetectorHardware.elegir("AMD Radeon(TM) Graphics", -1, 12, 4096));
        assertEquals(MEDIO, DetectorHardware.elegir("Intel(R) Arc(TM) A750 Graphics", -1, 12, 6144));
        assertEquals(MINIMO, DetectorHardware.elegir("llvmpipe (LLVM 15.0.7, 256 bits)", -1, 8, 4096));
        assertEquals(MINIMO, DetectorHardware.elegir("", -1, 12, 4096));
        assertEquals(MINIMO, DetectorHardware.elegir(null, -1, 12, 4096));
        assertEquals(MINIMO, DetectorHardware.elegir("NVIDIA GeForce RTX 3060", 12288, 12, 2048));
    }

    @Test
    void arcSinModeloEsIntegrada() {
        assertEquals(BAJO, DetectorHardware.elegir("Intel(R) Arc(TM) Graphics", -1, 12, 6144));
        assertEquals(MEDIO, DetectorHardware.elegir("Intel(R) Arc(TM) A750 Graphics", -1, 12, 6144));
    }

    @Test
    void vramConocidaYDesconocida() {
        assertEquals(BAJO, DetectorHardware.elegir("NVIDIA GeForce GT 710", 1024, 8, 4096));
        assertEquals(BAJO, DetectorHardware.elegir("Cosa rara", -1, 8, 4096));
    }

    @Test
    void niveles() {
        assertEquals(MEDIO, ALTO.inferior());
        assertEquals(MINIMO, MINIMO.inferior());
        assertEquals(BAJO, desdeNombre("Bajo"));
        assertNull(desdeNombre("x"));
        assertNull(desdeNombre(null));
        assertEquals(-1, MINIMO.radioLod());
        assertNull(MINIMO.qualityPreset());
        assertEquals(256, ALTO.radioLod());
        assertEquals(-1, MINIMO.distanciaMax());
        assertEquals(-1, MINIMO.simulacionMax());
    }
}
