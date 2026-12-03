package com.optimizacion.cliente.dh;

/**
 * Mide el MSPT del servidor (media suavizada 0.8/0.2) para informar en /opt status.
 */
public final class MedidorMspt {
    private long inicioTickNanos = 0L;
    private volatile double msptSuavizado = 0.0;

    public void preTick() {
        inicioTickNanos = System.nanoTime();
    }

    public void postTick() {
        if (inicioTickNanos > 0L) {
            double tickMs = (System.nanoTime() - inicioTickNanos) / 1_000_000.0;
            double previo = msptSuavizado;
            msptSuavizado = previo == 0.0 ? tickMs : (previo * 0.8 + tickMs * 0.2);
        }
    }

    public double msptSuavizado() {
        return msptSuavizado;
    }

    public double tps() {
        double mspt = msptSuavizado;
        return mspt <= 0.0 ? 20.0 : Math.min(20.0, 1000.0 / mspt);
    }
}
