package com.optimizacion.cliente.calidad;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.lang.reflect.Method;

/**
 * Acceso por reflexion a la luz dinamica de LambDynamicLights (sin dependencia en compilacion).
 * Clases/metodos usados (4.8.11+1.21.1):
 * dev.lambdaurora.lambdynlights.LambDynLights#get() (static) y campo publico final "config" (DynamicLightsConfig);
 * DynamicLightsConfig#getDynamicLightsMode(), #setDynamicLightsMode(DynamicLightsMode), #save();
 * enum dev.lambdaurora.lambdynlights.DynamicLightsMode {OFF, FASTEST, FAST, FANCY}.
 * Si algo no existe, disponible() es false y no se toca nada.
 */
public final class LuzDinamica {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String CLASE_MOD = "dev.lambdaurora.lambdynlights.LambDynLights";

    private static final Object LOCK = new Object();
    private static volatile boolean resuelto;
    private static volatile boolean ok;
    private static Method obtenerInstancia;
    private static java.lang.reflect.Field campoConfig;
    private static Method getModo;
    private static Method setModo;
    private static Method guardar;
    private static Method valueOfModo;

    private LuzDinamica() {
    }

    /** Modos de luz dinamica y su nombre en LambDynamicLights (enum DynamicLightsMode). */
    public enum ModoLuz {
        APAGADA("OFF"),
        RAPIDA("FASTEST"),
        NORMAL("FAST"),
        BONITA("FANCY");

        private final String nombreLdl;

        ModoLuz(String nombreLdl) {
            this.nombreLdl = nombreLdl;
        }

        /** Nombre del valor equivalente en el enum DynamicLightsMode de LambDynamicLights. */
        public String nombreLdl() {
            return nombreLdl;
        }

        /** Inverso de nombreLdl(); desconocido o null devuelve null. */
        public static ModoLuz desdeNombreLdl(String nombre) {
            if (nombre == null) {
                return null;
            }
            for (ModoLuz m : values()) {
                if (m.nombreLdl.equals(nombre)) {
                    return m;
                }
            }
            return null;
        }
    }

    public static boolean disponible() {
        return resolver();
    }

    /** Modo actual, o null si no esta disponible o es desconocido. */
    public static ModoLuz actual() {
        if (!resolver()) {
            return null;
        }
        try {
            Object config = config();
            if (config == null) {
                return null;
            }
            Object modo = getModo.invoke(config);
            return modo instanceof Enum<?> e ? ModoLuz.desdeNombreLdl(e.name()) : null;
        } catch (Throwable t) {
            LOGGER.debug("No se pudo leer el modo de luz dinamica", t);
            return null;
        }
    }

    /** true si se cambio el modo (y se guardo la config de LambDynamicLights). */
    public static boolean poner(ModoLuz modo) {
        if (modo == null || !resolver()) {
            return false;
        }
        try {
            Object config = config();
            if (config == null) {
                return false;
            }
            Object valor = valueOfModo.invoke(null, modo.nombreLdl());
            setModo.invoke(config, valor);
            guardar.invoke(config);
            return true;
        } catch (Throwable t) {
            LOGGER.debug("No se pudo poner el modo de luz dinamica {}", modo, t);
            return false;
        }
    }

    private static Object config() throws ReflectiveOperationException {
        Object instancia = obtenerInstancia.invoke(null);
        return instancia == null ? null : campoConfig.get(instancia);
    }

    private static boolean resolver() {
        if (resuelto) {
            return ok;
        }
        synchronized (LOCK) {
            if (resuelto) {
                return ok;
            }
            try {
                Class<?> mod = Class.forName(CLASE_MOD);
                Class<?> cfg = Class.forName("dev.lambdaurora.lambdynlights.DynamicLightsConfig");
                Class<?> enumModo = Class.forName("dev.lambdaurora.lambdynlights.DynamicLightsMode");
                obtenerInstancia = mod.getMethod("get");
                campoConfig = mod.getField("config");
                getModo = cfg.getMethod("getDynamicLightsMode");
                setModo = cfg.getMethod("setDynamicLightsMode", enumModo);
                guardar = cfg.getMethod("save");
                valueOfModo = enumModo.getMethod("valueOf", String.class);
                ok = true;
                resuelto = true;
            } catch (ClassNotFoundException | NoClassDefFoundError e) {
                // No instalado: resultado definitivo.
                LOGGER.debug("LambDynamicLights no esta disponible");
                ok = false;
                resuelto = true;
            } catch (Throwable t) {
                // API distinta de la esperada: tampoco se vuelve a intentar.
                LOGGER.debug("La API de LambDynamicLights no coincide con la esperada", t);
                ok = false;
                resuelto = true;
            }
            return ok;
        }
    }
}
