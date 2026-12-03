package com.optimizacion.cliente.calidad;

import java.util.Locale;

/**
 * Niveles de calidad de Distant Horizons segun la potencia del equipo.
 * Logica pura (sin Minecraft). Valores segun la tabla de niveles del diseno.
 * radioLod -1 y Strings null significan "no tocar".
 */
public enum NivelCalidad {
    MINIMO(false, -1, null, "MINIMAL_IMPACT", false, false, null, 6, 6, "DISABLED"),
    BAJO(true, 64, "LOW", "LOW_IMPACT", false, false, "SINGLE_PASS", 8, 8, "SURFACE_THEN_CHUNKS"),
    MEDIO(true, 128, "MEDIUM", "BALANCED", true, false, "SINGLE_PASS", 10, 10, "SURFACE_THEN_CHUNKS"),
    ALTO(true, 256, "HIGH", "BALANCED", true, true, "DOUBLE_PASS", 12, 12, "SURFACE_THEN_CHUNKS");

    private final boolean dhRender;
    private final int radioLod;
    private final String qualityPreset;
    private final String threadPreset;
    private final boolean ssao;
    private final boolean antialiasing;
    private final String fadeMode;
    private final int distanciaMax;
    private final int simulacionMax;
    private final String generatorPlan;

    NivelCalidad(boolean dhRender, int radioLod, String qualityPreset, String threadPreset,
                 boolean ssao, boolean antialiasing, String fadeMode,
                 int distanciaMax, int simulacionMax, String generatorPlan) {
        this.dhRender = dhRender;
        this.radioLod = radioLod;
        this.qualityPreset = qualityPreset;
        this.threadPreset = threadPreset;
        this.ssao = ssao;
        this.antialiasing = antialiasing;
        this.fadeMode = fadeMode;
        this.distanciaMax = distanciaMax;
        this.simulacionMax = simulacionMax;
        this.generatorPlan = generatorPlan;
    }

    public boolean dhRender() { return dhRender; }
    /** -1 = no tocar. */
    public int radioLod() { return radioLod; }
    /** null = no tocar. */
    public String qualityPreset() { return qualityPreset; }
    public String threadPreset() { return threadPreset; }
    public boolean ssao() { return ssao; }
    public boolean antialiasing() { return antialiasing; }
    /** null = no tocar. */
    public String fadeMode() { return fadeMode; }
    public int distanciaMax() { return distanciaMax; }
    public int simulacionMax() { return simulacionMax; }
    public String generatorPlan() { return generatorPlan; }

    /** Nivel inmediatamente inferior (MINIMO se queda en MINIMO). */
    public NivelCalidad inferior() {
        return this == MINIMO ? MINIMO : values()[ordinal() - 1];
    }

    /** Nombre insensible a mayusculas; invalido o null devuelve null. */
    public static NivelCalidad desdeNombre(String nombre) {
        if (nombre == null) return null;
        return switch (nombre.trim().toLowerCase(Locale.ROOT)) {
            case "minimo" -> MINIMO;
            case "bajo" -> BAJO;
            case "medio" -> MEDIO;
            case "alto" -> ALTO;
            default -> null;
        };
    }
}
