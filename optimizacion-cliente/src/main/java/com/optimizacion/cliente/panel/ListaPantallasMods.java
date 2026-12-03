package com.optimizacion.cliente.panel;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/** Orden de los mods con pantalla de ajustes en el panel. Logica pura. */
public final class ListaPantallasMods {
    public static final List<String> PRIORITARIOS = List.of(
            "sodium", "iris", "distanthorizons", "dynamic_fps", "entityculling", "immediatelyfast",
            "badoptimizations", "borderlesswindow", "modernfix", "ferritecore", "lithium",
            "alltheleaks", "clumps", "packetfixer");

    private static final Set<String> EXCLUIDOS = Set.of("optimizacion_cliente", "minecraft", "neoforge");

    /** Mods cuya "pantalla de ajustes" no es una pantalla real (abre un archivo). */
    public static final Set<String> SIN_PANTALLA_REAL = Set.of("badoptimizations");

    private ListaPantallasMods() {
    }

    /** Prioritarios presentes (en su orden), despues el resto por nombre visible sin distinguir mayusculas. */
    public static List<String> ordenar(Collection<String> modIdsConPantalla, Function<String, String> nombreVisible) {
        List<String> resultado = new ArrayList<>();
        for (String id : PRIORITARIOS) {
            if (modIdsConPantalla.contains(id) && !EXCLUIDOS.contains(id) && !SIN_PANTALLA_REAL.contains(id)) {
                resultado.add(id);
            }
        }
        List<String> resto = new ArrayList<>();
        for (String id : modIdsConPantalla) {
            if (!EXCLUIDOS.contains(id) && !SIN_PANTALLA_REAL.contains(id) && !PRIORITARIOS.contains(id)) {
                resto.add(id);
            }
        }
        resto.sort(Comparator.comparing((String id) -> nombreVisible.apply(id).toLowerCase(Locale.ROOT))
                .thenComparing(Comparator.naturalOrder()));
        resultado.addAll(resto);
        return resultado;
    }
}
