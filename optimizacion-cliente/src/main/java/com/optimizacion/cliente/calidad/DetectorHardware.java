package com.optimizacion.cliente.calidad;

import java.util.Locale;
import java.util.regex.Pattern;

/** Elige el nivel de calidad inicial segun grafica, VRAM, hilos y memoria. Logica pura. */
public final class DetectorHardware {
    private static final Pattern RADEON_MOVIL = Pattern.compile("radeon\\s*(?:\\(tm\\)\\s*)?[678]\\d0m");

    private static final Pattern ARC_DEDICADA = Pattern.compile("arc(?:\\(tm\\))?\\s+[ab]\\d{3}");

    private DetectorHardware() {}

    /** Intel Arc sin modelo dedicado (Core Ultra) es una integrada. */
    private static boolean arcIntegrada(String r) {
        return (r.contains("arc(tm) graphics") || r.contains("arc graphics"))
                && !ARC_DEDICADA.matcher(r).find();
    }

    /** vramMb = -1 si es desconocida. */
    public static NivelCalidad elegir(String glRenderer, long vramMb, int hilosCpu, long heapMaxMb) {
        if (hilosCpu <= 4 || heapMaxMb < 3072) return NivelCalidad.MINIMO;

        String r = glRenderer == null ? "" : glRenderer.toLowerCase(Locale.ROOT);
        if (r.isEmpty() || r.contains("llvmpipe") || r.contains("softpipe")
                || r.contains("microsoft basic render")) {
            return NivelCalidad.MINIMO;
        }

        if ((r.contains("intel(r) hd graphics") || r.contains("intel hd graphics")) && !r.contains("uhd")) {
            return NivelCalidad.MINIMO;
        }

        if (r.contains("uhd graphics") || r.contains("iris")
                || (r.contains("mesa intel") && !r.contains("arc"))
                || r.contains("radeon(tm) graphics") || r.contains("radeon graphics")
                || r.contains("radeon vega") || r.contains("vega 8") || r.contains("vega 11")
                || RADEON_MOVIL.matcher(r).find()
                || arcIntegrada(r)) {
            return NivelCalidad.BAJO;
        }

        if (vramMb >= 8192) return NivelCalidad.ALTO;
        if (vramMb >= 3072) return NivelCalidad.MEDIO;
        if (vramMb >= 0) return NivelCalidad.BAJO;

        if (r.contains("geforce") || r.contains("rtx") || r.contains("gtx") || r.contains("quadro")
                || r.contains("radeon rx") || r.contains("radeon pro")
                || r.contains("intel(r) arc") || r.contains("intel arc")) {
            return NivelCalidad.MEDIO;
        }
        return NivelCalidad.BAJO;
    }
}
