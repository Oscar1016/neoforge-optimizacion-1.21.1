package com.optimizacion.comun;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ModsCargadosTest {

    @Test
    void devuelveTrueSoloSiAlgunModEstaCargado() {
        ModsCargados.Cache cache = new ModsCargados.Cache(id -> Set.of("sodium").contains(id));
        assertTrue(cache.alguno(List.of("iris", "sodium")));
        assertFalse(cache.alguno(List.of("iris", "otro")));
        assertFalse(cache.alguno(List.of()));
        assertFalse(cache.alguno(null));
    }

    @Test
    void cacheaPorIdentidadDeLista() {
        AtomicInteger consultas = new AtomicInteger();
        ModsCargados.Cache cache = new ModsCargados.Cache(id -> {
            consultas.incrementAndGet();
            return false;
        });
        List<String> lista = List.of("a", "b");
        assertFalse(cache.alguno(lista));
        assertFalse(cache.alguno(lista));
        assertEquals(2, consultas.get(), "la segunda llamada con la misma lista no debe consultar");

        // Una lista distinta (aunque igual en contenido) se vuelve a evaluar.
        assertFalse(cache.alguno(new ArrayList<>(lista)));
        assertEquals(4, consultas.get());
    }

    @Test
    void avisaDelPrimerModEncontradoSoloAlCalcular() {
        ModsCargados.Cache cache = new ModsCargados.Cache(id -> id.equals("b"));
        List<String> encontrados = new ArrayList<>();
        List<String> lista = List.of("a", "b", "c");
        assertTrue(cache.alguno(lista, encontrados::add));
        assertTrue(cache.alguno(lista, encontrados::add));
        assertEquals(List.of("b"), encontrados);
    }

    @Test
    void listaVaciaNoEncuentraNada() {
        assertFalse(new ModsCargados.Cache(id -> true).alguno(List.of()));
    }
}
