package com.optimizacion.cliente.calidad;

import com.optimizacion.cliente.calidad.LuzDinamica.ModoLuz;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.ParticleStatus;

import java.util.Locale;

/**
 * Presets de graficos vanilla (independientes de la vista lejana de DH). Se elige uno solo segun el nivel
 * recomendado para el hardware. Nunca FABULOUS (choca con Sodium/Iris). Valores segun la tabla del diseno.
 */
public enum PresetGraficos {
    LIGERO(GraphicsStatus.FAST, 8, 6, CloudStatus.OFF, ParticleStatus.DECREASED, false, 0, 2, ModoLuz.RAPIDA),
    EQUILIBRADO(GraphicsStatus.FANCY, 8, 8, CloudStatus.FAST, ParticleStatus.DECREASED, true, 1, 4, ModoLuz.NORMAL),
    BONITO(GraphicsStatus.FANCY, 12, 10, CloudStatus.FANCY, ParticleStatus.ALL, true, 2, 4, ModoLuz.BONITA),
    ULTRA(GraphicsStatus.FANCY, 16, 12, CloudStatus.FANCY, ParticleStatus.ALL, true, 3, 4, ModoLuz.BONITA);

    private final GraphicsStatus calidad;
    private final int distancia;
    private final int simulacion;
    private final CloudStatus nubes;
    private final ParticleStatus particulas;
    private final boolean sombrasEntidades;
    private final int mezclaBiomas;
    private final int mipmaps;
    private final ModoLuz modoLuz;

    PresetGraficos(GraphicsStatus calidad, int distancia, int simulacion, CloudStatus nubes, ParticleStatus particulas,
                   boolean sombrasEntidades, int mezclaBiomas, int mipmaps, ModoLuz modoLuz) {
        this.calidad = calidad;
        this.distancia = distancia;
        this.simulacion = simulacion;
        this.nubes = nubes;
        this.particulas = particulas;
        this.sombrasEntidades = sombrasEntidades;
        this.mezclaBiomas = mezclaBiomas;
        this.mipmaps = mipmaps;
        this.modoLuz = modoLuz;
    }

    public GraphicsStatus calidad() { return calidad; }
    public int distancia() { return distancia; }
    public int simulacion() { return simulacion; }
    public CloudStatus nubes() { return nubes; }
    public ParticleStatus particulas() { return particulas; }
    public boolean sombrasEntidades() { return sombrasEntidades; }
    public int mezclaBiomas() { return mezclaBiomas; }
    public int mipmaps() { return mipmaps; }
    public ModoLuz modoLuz() { return modoLuz; }

    /** MINIMO -> LIGERO, BAJO -> EQUILIBRADO, MEDIO -> BONITO, ALTO -> ULTRA. */
    public static PresetGraficos paraNivelRecomendado(NivelCalidad n) {
        if (n == null) {
            return EQUILIBRADO;
        }
        return switch (n) {
            case MINIMO -> LIGERO;
            case BAJO -> EQUILIBRADO;
            case MEDIO -> BONITO;
            case ALTO -> ULTRA;
        };
    }

    /** Nombre insensible a mayusculas; invalido o null devuelve null. */
    public static PresetGraficos desdeNombre(String nombre) {
        if (nombre == null) {
            return null;
        }
        String n = nombre.trim().toUpperCase(Locale.ROOT);
        for (PresetGraficos p : values()) {
            if (p.name().equals(n)) {
                return p;
            }
        }
        return null;
    }
}
