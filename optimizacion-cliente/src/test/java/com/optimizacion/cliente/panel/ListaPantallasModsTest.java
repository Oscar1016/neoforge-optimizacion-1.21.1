package com.optimizacion.cliente.panel;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ListaPantallasModsTest {
    @Test
    void prioritariosPrimeroYExcluidos() {
        assertEquals(List.of("sodium", "iris", "alpha", "zeta"),
                ListaPantallasMods.ordenar(Set.of("zeta", "sodium", "iris", "alpha", "optimizacion_cliente", "minecraft"),
                        id -> id));
    }

    @Test
    void excluyeBadoptimizations() {
        assertEquals(List.of("sodium"), ListaPantallasMods.ordenar(Set.of("sodium", "badoptimizations"), id -> id));
    }

    @Test
    void vacia() {
        assertTrue(ListaPantallasMods.ordenar(Set.of(), id -> id).isEmpty());
    }

    @Test
    void ordenSinDistinguirMayusculas() {
        assertEquals(List.of("alpha2", "Beta"), ListaPantallasMods.ordenar(Set.of("Beta", "alpha2"), id -> id));
    }
}
