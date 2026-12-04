package com.optimizacion.comun;

import net.neoforged.fml.ModList;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Ayudante comun: "hay algun mod de esta lista cargado?". El resultado se cachea por identidad de la lista
 * (las listas de config son inmutables hasta que se recargan, momento en que cambia el objeto), asi que en
 * caminos calientes no se consulta {@link ModList} salvo cuando la lista cambia.
 */
public final class ModsCargados {
    private static final int MAX_LISTAS = 32;
    private static final ConcurrentHashMap<Clave, Boolean> CACHE_GLOBAL = new ConcurrentHashMap<>();

    private ModsCargados() {
    }

    /** Cache por identidad de lista compartida por todos los llamadores. */
    public static boolean alguno(List<? extends String> modIds) {
        if (modIds == null) {
            return false;
        }
        Clave clave = new Clave(modIds);
        Boolean cacheado = CACHE_GLOBAL.get(clave);
        if (cacheado != null) {
            return cacheado;
        }
        boolean encontrado = Cache.buscar(modIds, ModsCargados::estaCargado, null);
        if (CACHE_GLOBAL.size() >= MAX_LISTAS) {
            CACHE_GLOBAL.clear();
        }
        CACHE_GLOBAL.put(clave, encontrado);
        return encontrado;
    }

    private static boolean estaCargado(String modId) {
        ModList lista = ModList.get();
        return lista != null && lista.isLoaded(modId);
    }

    private record Clave(List<? extends String> lista) {
        @Override
        public boolean equals(Object o) {
            return o instanceof Clave otra && otra.lista == lista;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(lista);
        }
    }

    /** Cache de una sola lista (la ultima consultada), para llamadores que quieren su propio estado. */
    public static final class Cache {
        private record Estado(List<? extends String> lista, boolean encontrado) {
        }

        private final Predicate<String> cargado;
        private volatile Estado estado = null;

        public Cache() {
            this(ModsCargados::estaCargado);
        }

        Cache(Predicate<String> cargado) {
            this.cargado = cargado;
        }

        public boolean alguno(List<? extends String> modIds) {
            return alguno(modIds, null);
        }

        /** alEncontrar se invoca con el primer mod encontrado, solo cuando la lista cambia (no en cada llamada). */
        public boolean alguno(List<? extends String> modIds, Consumer<String> alEncontrar) {
            if (modIds == null) {
                return false;
            }
            Estado actual = estado;
            if (actual != null && actual.lista == modIds) {
                return actual.encontrado;
            }
            boolean encontrado = buscar(modIds, cargado, alEncontrar);
            estado = new Estado(modIds, encontrado);
            return encontrado;
        }

        private static boolean buscar(List<? extends String> modIds, Predicate<String> cargado, Consumer<String> alEncontrar) {
            for (String modId : modIds) {
                if (cargado.test(modId)) {
                    if (alEncontrar != null) {
                        alEncontrar.accept(modId);
                    }
                    return true;
                }
            }
            return false;
        }
    }
}
