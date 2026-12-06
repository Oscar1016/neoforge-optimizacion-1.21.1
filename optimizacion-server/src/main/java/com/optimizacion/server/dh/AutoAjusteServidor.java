package com.optimizacion.server.dh;

import com.optimizacion.server.comun.dh.DhConfigReflect;

/**
 * Ajuste unico de los hilos de DH en el primer arranque, solo si el usuario no los toco.
 */
public final class AutoAjusteServidor {
    private static final String MULTI_HILO = "Common$MultiThreading";
    private static final String CAMPO_HILOS = "numberOfThreads";

    private AutoAjusteServidor() {
    }

    /** Hilos de DH: la mitad de los de la CPU, entre 1 y 4. */
    public static int hilosDh(int hilosCpu) {
        return Math.max(1, Math.min(4, hilosCpu / 2));
    }

    /** Devuelve true si hay que guardar la marca de ajuste aplicado (siempre que no estuviera aplicado). */
    public static boolean aplicarSiProcede(boolean yaAplicado, int hilosCpu) {
        if (yaAplicado || DhConfigReflect.entrada(MULTI_HILO, CAMPO_HILOS) == null) {
            // Sin DH (o version sin esa opcion) no se marca: se reintenta en el siguiente arranque.
            return false;
        }
        if (DhConfigReflect.esPorDefecto(MULTI_HILO, CAMPO_HILOS)) {
            DhConfigReflect.poner(MULTI_HILO, CAMPO_HILOS, hilosDh(hilosCpu));
            DhConfigReflect.poner("Common$WorldGenerator", "limitIfServerUnhealthy", Boolean.TRUE);
        }
        return true;
    }
}
