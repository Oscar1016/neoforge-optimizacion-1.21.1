package com.optimizacion.cliente.calidad;

import com.mojang.logging.LogUtils;
import com.optimizacion.cliente.ClientOptConfig;
import com.optimizacion.cliente.dh.DhConfigReflect;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;

import java.util.List;

/** Auto-ajuste de calidad de DH al primer arranque y al cambiar de grafica. */
public final class AutoAjusteCliente {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final int VERSION_AUTO_AJUSTE = 1;

    /** Claves de DH que decide el auto-ajuste (clase anidada, campo). */
    public static final List<String[]> CLAVES_DH = List.of(
            new String[]{AplicadorCalidad.CALIDAD, "lodChunkRenderDistanceRadius"},
            new String[]{AplicadorCalidad.CLIENT, "qualityPresetSetting"},
            new String[]{AplicadorCalidad.CLIENT, "threadPresetSetting"});

    public enum Accion { APLICAR, AVISAR, NADA }

    private static volatile boolean hecho;

    private AutoAjusteCliente() {
    }

    /**
     * Quita los detalles de driver del GL_RENDERER (desde el primer " (" y el primer "/") para que
     * una actualizacion de drivers no se tome como cambio de grafica.
     */
    public static String normalizarHuella(String renderer) {
        if (renderer == null) {
            return "";
        }
        String r = renderer;
        int i = r.indexOf(" (");
        if (i >= 0) {
            r = r.substring(0, i);
        }
        i = r.indexOf('/');
        if (i >= 0) {
            r = r.substring(0, i);
        }
        return r.trim();
    }

    /** Decision pura. */
    public static Accion decidir(boolean primeraVez, boolean hardwareCambio, boolean dhSinTocar) {
        if (hardwareCambio) {
            return dhSinTocar ? Accion.APLICAR : Accion.AVISAR;
        }
        if (primeraVez) {
            return dhSinTocar ? Accion.APLICAR : Accion.NADA;
        }
        return Accion.NADA;
    }

    /**
     * true si las 3 claves siguen por defecto, o coinciden con los valores del nivel guardado
     * (los campos que ese nivel marca como "no tocar" cuentan como coincidentes).
     */
    public static boolean dhSinTocar(NivelCalidad nivelGuardado) {
        boolean todasDefecto = true;
        for (String[] c : CLAVES_DH) {
            if (!DhConfigReflect.esPorDefecto(c[0], c[1])) {
                todasDefecto = false;
                break;
            }
        }
        if (todasDefecto) {
            return true;
        }
        if (nivelGuardado == null) {
            return false;
        }
        Object radio = nivelGuardado.radioLod() < 0 ? null : (Object) nivelGuardado.radioLod();
        return coincide(AplicadorCalidad.CALIDAD, "lodChunkRenderDistanceRadius", radio)
                && coincideCalidad(nivelGuardado.qualityPreset())
                && coincide(AplicadorCalidad.CLIENT, "threadPresetSetting", nivelGuardado.threadPreset());
    }

    /**
     * El preset de calidad coincide si es el del nivel o CUSTOM: DH lo pasa a CUSTOM solo al
     * escribir a mano ssao/antialiasing/fade, asi que no indica que el jugador lo tocara.
     */
    private static boolean coincideCalidad(String esperado) {
        if (esperado == null) {
            return true;
        }
        Object actual = DhConfigReflect.obtener(AplicadorCalidad.CLIENT, "qualityPresetSetting");
        return actual instanceof Enum<?> e && (e.name().equals(esperado) || e.name().equals("CUSTOM"));
    }

    /** esperado null = no tocar = coincide siempre. */
    private static boolean coincide(String clase, String campo, Object esperado) {
        if (esperado == null) {
            return true;
        }
        Object actual = DhConfigReflect.obtener(clase, campo);
        if (actual == null) {
            return false;
        }
        if (actual instanceof Enum<?> e) {
            return e.name().equals(esperado);
        }
        return actual.equals(esperado);
    }

    // ---- Integracion con el juego ----

    /** Handler de ClientTickEvent.Post: una vez por sesion, en el primer tick con mundo. */
    public static void onClientTick(ClientTickEvent.Post event) {
        if (hecho) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !ClientOptConfig.SPEC.isLoaded()) {
            return;
        }
        hecho = true;
        try {
            ejecutar(mc, false);
        } catch (Throwable t) {
            LOGGER.debug("Auto-ajuste de calidad fallido", t);
        }
    }

    /** Primer tick con mundo: decide y aplica segun la huella de hardware. */
    public static void alPrimerTickConMundo() {
        ejecutar(Minecraft.getInstance(), false);
    }

    private static void ejecutar(Minecraft mc, boolean forzar) {
        String renderer = InfoGpu.renderer();
        String huella = normalizarHuella(renderer);
        // La huella guardada tambien se normaliza (compatibilidad con valores antiguos)
        String guardada = normalizarHuella(ClientOptConfig.HUELLA_HARDWARE.get());
        boolean primeraVez = ClientOptConfig.AUTO_AJUSTE_VERSION.get() < VERSION_AUTO_AJUSTE;
        boolean hardwareCambio = !guardada.isEmpty() && !guardada.equals(huella);
        if (!forzar && !primeraVez && !hardwareCambio) {
            return;
        }

        NivelCalidad nivelGuardado = NivelCalidad.desdeNombre(ClientOptConfig.NIVEL_ACTUAL.get());
        Accion accion = forzar ? Accion.APLICAR : decidir(primeraVez, hardwareCambio, dhSinTocar(nivelGuardado));

        switch (accion) {
            case APLICAR -> {
                NivelCalidad nivel = DetectorHardware.elegir(renderer,InfoGpu.vramMb(),
                        Runtime.getRuntime().availableProcessors(),
                        Runtime.getRuntime().maxMemory() / (1024L * 1024L));
                AplicadorCalidad.aplicarDh(nivel);
                AplicadorCalidad.aplicarVanilla(nivel, mc.options);
                ClientOptConfig.NIVEL_ACTUAL.set(nivel.name());
                ClientOptConfig.CALIBRANDO.set(true);
                ClientOptConfig.NIVEL_MANUAL.set(false);
                if (hardwareCambio) {
                    mensaje(mc, "[OptCliente] Grafica nueva detectada (" + huella
                            + "): calidad ajustada a nivel " + nivel.name() + ". Pulsa º para cambiarla.");
                } else if (nivel == NivelCalidad.MINIMO) {
                    mensaje(mc, "[OptCliente] Tu PC va justo: vista lejana desactivada para ganar FPS. Pulsa º para cambiarlo.");
                } else {
                    mensaje(mc, "[OptCliente] Calidad ajustada a tu PC (nivel " + nivel.name()
                            + "). Pulsa º para cambiarla.");
                }
            }
            case AVISAR -> mensaje(mc, "[OptCliente] Grafica nueva detectada (" + huella
                    + "). Pulsa º y elige Auto para ajustar la calidad.");
            case NADA -> LOGGER.info("DH configurado a mano; auto-ajuste omitido");
        }

        ClientOptConfig.AUTO_AJUSTE_VERSION.set(VERSION_AUTO_AJUSTE);
        ClientOptConfig.HUELLA_HARDWARE.set(huella);
        ClientOptConfig.saveIfLoaded();
    }

    /** Para el panel: nivel elegido a mano. */
    public static void elegirManual(NivelCalidad n) {
        Minecraft mc = Minecraft.getInstance();
        AplicadorCalidad.aplicarDh(n);
        AplicadorCalidad.aplicarVanilla(n, mc.options);
        ClientOptConfig.NIVEL_ACTUAL.set(n.name());
        ClientOptConfig.NIVEL_MANUAL.set(true);
        ClientOptConfig.CALIBRANDO.set(false);
        ClientOptConfig.saveIfLoaded();
    }

    /** Para el panel: vuelve a Auto y ejecuta el flujo ya, ignorando dhSinTocar. */
    public static void volverAAuto() {
        ClientOptConfig.AUTO_AJUSTE_VERSION.set(0);
        ClientOptConfig.NIVEL_MANUAL.set(false);
        try {
            ejecutar(Minecraft.getInstance(), true);
        } catch (Throwable t) {
            LOGGER.debug("No se pudo volver a Auto", t);
        }
    }

    private static void mensaje(Minecraft mc, String texto) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(texto), false);
        }
    }
}
