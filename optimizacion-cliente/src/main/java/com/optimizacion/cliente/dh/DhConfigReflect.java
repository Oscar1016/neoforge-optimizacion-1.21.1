package com.optimizacion.cliente.dh;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Acceso por reflexion (sin dependencia en compilacion) a la config interna de Distant Horizons.
 * Solo escribe con ConfigEntry.set(...) para que la UI de DH siga funcionando. Todo fallo es silencioso (debug).
 */
public final class DhConfigReflect {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String CONFIG_PREFIX = "com.seibel.distanthorizons.core.config.Config$";

    /** Marca para campos que no existen, asi no se repite la busqueda fallida. */
    private static final Object AUSENTE = new Object();

    private static final Map<String, Object> CAMPOS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> METODOS_SET = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> METODOS_GET = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> METODOS_DEFECTO = new ConcurrentHashMap<>();

    private DhConfigReflect() {
    }

    /** Devuelve la ConfigEntry indicada o null si no existe. */
    public static Object entrada(String claseAnidada, String campo) {
        String clave = claseAnidada + "#" + campo;
        Object cacheado = CAMPOS.get(clave);
        if (cacheado == AUSENTE) {
            return null;
        }
        try {
            Field field;
            if (cacheado instanceof Field f) {
                field = f;
            } else {
                Class<?> cls = Class.forName(CONFIG_PREFIX + claseAnidada);
                field = cls.getField(campo);
                CAMPOS.put(clave, field);
            }
            return field.get(null);
        } catch (Throwable t) {
            CAMPOS.put(clave, AUSENTE);
            LOGGER.debug("Config de DH no disponible: {}.{}", claseAnidada, campo, t);
            return null;
        }
    }

    /** Valor actual de la entrada o null. */
    public static Object obtener(String claseAnidada, String campo) {
        Object entrada = entrada(claseAnidada, campo);
        if (entrada == null) {
            return null;
        }
        try {
            return metodo(METODOS_GET, entrada.getClass(), "get", 0).invoke(entrada);
        } catch (Throwable t) {
            LOGGER.debug("No se pudo leer {}.{} de DH", claseAnidada, campo, t);
            return null;
        }
    }

    /** Escribe el valor con ConfigEntry.set (guarda en el toml de DH). true si se invoco set. */
    public static boolean poner(String claseAnidada, String campo, Object valor) {
        Object entrada = entrada(claseAnidada, campo);
        if (entrada == null) {
            return false;
        }
        try {
            metodo(METODOS_SET, entrada.getClass(), "set", 1).invoke(entrada, valor);
            return true;
        } catch (Throwable t) {
            LOGGER.debug("No se pudo escribir {}.{} en DH", claseAnidada, campo, t);
            return false;
        }
    }

    /** Escribe una constante de enum resolviendo la clase desde el valor por defecto de la entrada. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean ponerEnum(String claseAnidada, String campo, String nombreConstante) {
        Object entrada = entrada(claseAnidada, campo);
        if (entrada == null || nombreConstante == null) {
            return false;
        }
        try {
            Object defecto = metodo(METODOS_DEFECTO, entrada.getClass(), "getDefaultValue", 0).invoke(entrada);
            if (!(defecto instanceof Enum<?> e)) {
                return false;
            }
            Class cls = e.getDeclaringClass();
            return poner(claseAnidada, campo, Enum.valueOf(cls, nombreConstante));
        } catch (Throwable t) {
            LOGGER.debug("No se pudo escribir el enum {}.{}={}", claseAnidada, campo, nombreConstante, t);
            return false;
        }
    }

    /** true si el valor actual coincide con el por defecto; false si la entrada no existe. */
    public static boolean esPorDefecto(String claseAnidada, String campo) {
        Object entrada = entrada(claseAnidada, campo);
        if (entrada == null) {
            return false;
        }
        try {
            Object actual = metodo(METODOS_GET, entrada.getClass(), "get", 0).invoke(entrada);
            Object defecto = metodo(METODOS_DEFECTO, entrada.getClass(), "getDefaultValue", 0).invoke(entrada);
            return Objects.equals(actual, defecto);
        } catch (Throwable t) {
            LOGGER.debug("No se pudo comparar {}.{} con su valor por defecto", claseAnidada, campo, t);
            return false;
        }
    }

    private static Method metodo(Map<Class<?>, Method> cache, Class<?> cls, String nombre, int params)
            throws NoSuchMethodException {
        Method m = cache.get(cls);
        if (m != null) {
            return m;
        }
        for (Method candidato : cls.getMethods()) {
            if (candidato.getName().equals(nombre) && candidato.getParameterCount() == params) {
                cache.put(cls, candidato);
                return candidato;
            }
        }
        throw new NoSuchMethodException(cls.getName() + "." + nombre);
    }
}
