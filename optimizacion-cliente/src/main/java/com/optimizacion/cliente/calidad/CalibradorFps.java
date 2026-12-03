package com.optimizacion.cliente.calidad;

/** Decide si hay que bajar de nivel segun los FPS medios de una ventana. Logica pura. */
public final class CalibradorFps {
    public enum Decision { SEGUIR, BAJAR, TERMINAR }

    private int buenasSeguidas;

    /** FPS que se esperan segun el limite del jugador (260 = ilimitado) y vsync. */
    public static int objetivoFps(int maxFpsJugador, boolean vsync) {
        if (maxFpsJugador >= 260 && !vsync) {
            return 60;
        }
        int tope = vsync ? Math.min(maxFpsJugador, 60) : maxFpsJugador;
        return Math.max(20, Math.min(60, tope - 5));
    }

    public Decision evaluarVentana(double fpsMedio, int objetivo, NivelCalidad actual) {
        if (fpsMedio < 0.85 * objetivo) {
            buenasSeguidas = 0;
            return actual == NivelCalidad.MINIMO ? Decision.TERMINAR : Decision.BAJAR;
        }
        buenasSeguidas++;
        return buenasSeguidas >= 2 ? Decision.TERMINAR : Decision.SEGUIR;
    }

    public void reiniciar() {
        buenasSeguidas = 0;
    }

    int buenasSeguidas() {
        return buenasSeguidas;
    }
}
