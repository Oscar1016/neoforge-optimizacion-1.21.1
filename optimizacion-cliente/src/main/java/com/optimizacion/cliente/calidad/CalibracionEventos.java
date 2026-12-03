package com.optimizacion.cliente.calidad;

import com.mojang.logging.LogUtils;
import com.optimizacion.cliente.ClientOptConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.slf4j.Logger;

/** Calibracion: baja el nivel de calidad si los FPS reales quedan por debajo del objetivo. */
public final class CalibracionEventos {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final long SEGUNDO_NS = 1_000_000_000L;
    private static final long CALENTAMIENTO_NS = 60L * SEGUNDO_NS;
    private static final long VENTANA_NS = 30L * SEGUNDO_NS;

    private static final CalibradorFps CALIBRADOR = new CalibradorFps();

    private static boolean activo;
    private static long ultimaLecturaConfig;
    private static long inicioCalentamiento;
    private static long ultimoFrame;
    private static long tiempoValido;
    private static long frames;

    private static final long INACTIVIDAD_NS = 30L * SEGUNDO_NS;

    private static volatile long ultimaEntradaNs = System.nanoTime();
    private static double ultimoRatonX;
    private static double ultimoRatonY;

    private CalibracionEventos() {
    }

    public static void onTecla(InputEvent.Key event) {
        ultimaEntradaNs = System.nanoTime();
    }

    public static void onBotonRaton(InputEvent.MouseButton.Pre event) {
        ultimaEntradaNs = System.nanoTime();
    }

    public static void onRueda(InputEvent.MouseScrollingEvent event) {
        ultimaEntradaNs = System.nanoTime();
    }

    public static void onRenderFramePost(RenderFrameEvent.Post event) {
        try {
            long ahora = System.nanoTime();
            if (ahora - ultimaLecturaConfig >= SEGUNDO_NS || ultimaLecturaConfig == 0) {
                ultimaLecturaConfig = ahora;
                activo = ClientOptConfig.SPEC.isLoaded()
                        && ClientOptConfig.CALIBRANDO.get() && !ClientOptConfig.NIVEL_MANUAL.get();
            }
            if (!activo) {
                reiniciarContadores();
                return;
            }

            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                reiniciarContadores();
                return;
            }
            if (inicioCalentamiento == 0) {
                inicioCalentamiento = ahora;
            }
            if (ahora - inicioCalentamiento < CALENTAMIENTO_NS) {
                return;
            }
            double mx = mc.mouseHandler.xpos();
            double my = mc.mouseHandler.ypos();
            if (mx != ultimoRatonX || my != ultimoRatonY) {
                ultimoRatonX = mx;
                ultimoRatonY = my;
                ultimaEntradaNs = ahora;
            }
            // Dynamic FPS baja los FPS con el jugador inactivo: esos frames no cuentan
            if (!mc.isWindowActive() || mc.screen != null || mc.isPaused()
                    || ahora - ultimaEntradaNs > INACTIVIDAD_NS) {
                ultimoFrame = 0;
                return;
            }
            if (ultimoFrame != 0) {
                long dt = ahora - ultimoFrame;
                if (dt <= SEGUNDO_NS) {
                    tiempoValido += dt;
                    frames++;
                }
            }
            ultimoFrame = ahora;

            if (tiempoValido >= VENTANA_NS) {
                double fpsMedio = frames / (tiempoValido / (double) SEGUNDO_NS);
                tiempoValido = 0;
                frames = 0;
                cerrarVentana(mc, fpsMedio, ahora);
            }
        } catch (Throwable t) {
            LOGGER.debug("Calibracion de calidad fallida", t);
        }
    }

    private static void reiniciarContadores() {
        inicioCalentamiento = 0;
        ultimoFrame = 0;
        tiempoValido = 0;
        frames = 0;
        CALIBRADOR.reiniciar();
    }

    private static void cerrarVentana(Minecraft mc, double fpsMedio, long ahora) {
        // Releer la config real (no la cache): el jugador pudo cambiar el nivel desde el panel
        if (!ClientOptConfig.CALIBRANDO.get() || ClientOptConfig.NIVEL_MANUAL.get()) {
            activo = false;
            return;
        }
        NivelCalidad actual = NivelCalidad.desdeNombre(ClientOptConfig.NIVEL_ACTUAL.get());
        if (actual == null || !AutoAjusteCliente.dhSinTocar(actual)) {
            // DH tocado a mano (o nivel desconocido): dejar de calibrar
            ClientOptConfig.CALIBRANDO.set(false);
            ClientOptConfig.saveIfLoaded();
            activo = false;
            return;
        }
        int objetivo = CalibradorFps.objetivoFps(mc.options.framerateLimit().get(), mc.options.enableVsync().get());
        switch (CALIBRADOR.evaluarVentana(fpsMedio, objetivo, actual)) {
            case BAJAR -> {
                NivelCalidad inferior = actual.inferior();
                AplicadorCalidad.aplicarDh(inferior);
                AplicadorCalidad.aplicarVanilla(inferior, mc.options);
                ClientOptConfig.NIVEL_ACTUAL.set(inferior.name());
                ClientOptConfig.saveIfLoaded();
                if (mc.player != null) {
                    String texto = inferior == NivelCalidad.MINIMO
                            ? "[OptCliente] Tu PC va justo: vista lejana desactivada para ganar FPS. Pulsa º para cambiarlo."
                            : "[OptCliente] Rendimiento bajo: calidad reducida a nivel " + inferior.name() + ".";
                    mc.player.displayClientMessage(Component.literal(texto), false);
                }
                // DH recarga los LODs tras el cambio: nuevo calentamiento
                inicioCalentamiento = ahora;
                ultimoFrame = 0;
            }
            case TERMINAR -> {
                ClientOptConfig.CALIBRANDO.set(false);
                ClientOptConfig.saveIfLoaded();
                CALIBRADOR.reiniciar();
                activo = false;
            }
            case SEGUIR -> {
            }
        }
    }
}
