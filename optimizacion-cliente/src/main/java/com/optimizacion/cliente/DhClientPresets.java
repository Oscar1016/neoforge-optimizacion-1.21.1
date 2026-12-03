package com.optimizacion.cliente;

import net.neoforged.fml.ModList;

/**
 * Presets simplificados para Distant Horizons pensados para cualquier PC.
 */
public final class DhClientPresets {

    private DhClientPresets() {
    }

    public static String applyPreset(String presetName) {
        if (!ModList.get().isLoaded("distanthorizons")) {
            return "Distant Horizons no esta instalado en el cliente.";
        }

        try {
            Class<?> delayed = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
            Object configs = delayed.getField("configs").get(null);
            if (configs == null) {
                return "La configuracion de Distant Horizons aun no esta inicializada.";
            }

            Class<?> configIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig");
            Class<?> graphicsIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.client.IDhApiGraphicsConfig");
            Class<?> threadIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.client.IDhApiMultiThreadingConfig");
            Class<?> worldGenIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.both.IDhApiWorldGenerationConfig");

            Object graphics = configIface.getMethod("graphics").invoke(configs);
            Object threading = configIface.getMethod("multiThreading").invoke(configs);
            Object worldGen = configIface.getMethod("worldGenerator").invoke(configs);

            return switch (presetName.toLowerCase()) {
                case "bajo" -> {
                    boolean ok = setConfigValue(graphicsIface, graphics, "chunkRenderDistance", 64)
                            & setEnumConfigValue(graphicsIface, graphics, "verticalQuality",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiVerticalQuality", "LOW")
                            & setEnumConfigValue(graphicsIface, graphics, "horizontalQuality",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality", "LOW")
                            & setEnumConfigValue(graphicsIface, graphics, "maxHorizontalResolution",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiMaxHorizontalResolution", "TWO_BLOCKS")
                            & setConfigValue(threadIface, threading, "threadCount", 1)
                            & setConfigValue(threadIface, threading, "threadRuntimeRatio", 0.25d);
                    yield ok
                            ? "Preset DH [BAJO] aplicado (distancia 64, calidad baja, 1 hilo para PC humilde)."
                            : "Preset DH [BAJO] aplicado parcialmente (revisa si bloqueaste overrides de API en DH).";
                }
                case "medio" -> {
                    boolean ok = setConfigValue(graphicsIface, graphics, "chunkRenderDistance", 128)
                            & setEnumConfigValue(graphicsIface, graphics, "verticalQuality",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiVerticalQuality", "MEDIUM")
                            & setEnumConfigValue(graphicsIface, graphics, "horizontalQuality",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality", "MEDIUM")
                            & setEnumConfigValue(graphicsIface, graphics, "maxHorizontalResolution",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiMaxHorizontalResolution", "BLOCK")
                            & setConfigValue(threadIface, threading, "threadCount", 2)
                            & setConfigValue(threadIface, threading, "threadRuntimeRatio", 0.50d);
                    yield ok
                            ? "Preset DH [MEDIO] aplicado (distancia 128, equilibrado)."
                            : "Preset DH [MEDIO] aplicado parcialmente (revisa si bloqueaste overrides de API en DH).";
                }
                case "alto" -> {
                    boolean ok = setConfigValue(graphicsIface, graphics, "chunkRenderDistance", 256)
                            & setEnumConfigValue(graphicsIface, graphics, "verticalQuality",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiVerticalQuality", "HIGH")
                            & setEnumConfigValue(graphicsIface, graphics, "horizontalQuality",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality", "HIGH")
                            & setEnumConfigValue(graphicsIface, graphics, "maxHorizontalResolution",
                                    "com.seibel.distanthorizons.api.enums.config.EDhApiMaxHorizontalResolution", "BLOCK")
                            & setConfigValue(threadIface, threading, "threadCount", 4)
                            & setConfigValue(threadIface, threading, "threadRuntimeRatio", 0.75d);
                    yield ok
                            ? "Preset DH [ALTO] aplicado (distancia 256, alta calidad)."
                            : "Preset DH [ALTO] aplicado parcialmente (revisa si bloqueaste overrides de API en DH).";
                }
                case "pausar" -> setConfigValue(worldGenIface, worldGen, "enableDistantWorldGeneration", Boolean.FALSE)
                        ? "Generacion distante de Distant Horizons pausada."
                        : "Distant Horizons rechazo pausar la generacion distante (revisa overrides de API).";
                case "reanudar" -> setConfigValue(worldGenIface, worldGen, "enableDistantWorldGeneration", Boolean.TRUE)
                        ? "Generacion distante de Distant Horizons reanudada."
                        : "Distant Horizons rechazo reanudar la generacion distante (revisa overrides de API).";
                default -> "Preset desconocido. Usa: bajo, medio, alto, pausar o reanudar.";
            };
        } catch (Throwable t) {
            return "No se pudo aplicar el preset de Distant Horizons: " + t.getMessage();
        }
    }

    private static boolean setConfigValue(Class<?> groupIface, Object group, String getterName, Object value)
            throws ReflectiveOperationException {
        Object configVal = groupIface.getMethod(getterName).invoke(group);
        Class<?> valIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue");
        try {
            return Boolean.TRUE.equals(valIface.getMethod("setValue", Object.class, String.class)
                    .invoke(configVal, value, "Optimizacion Cliente"));
        } catch (NoSuchMethodException fallback) {
            return Boolean.TRUE.equals(valIface.getMethod("setValue", Object.class).invoke(configVal, value));
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static boolean setEnumConfigValue(Class<?> groupIface, Object group, String getterName, String enumClassName, String enumConst)
            throws ReflectiveOperationException {
        Class<? extends Enum> enumClass = (Class<? extends Enum>) Class.forName(enumClassName);
        Object enumVal = Enum.valueOf(enumClass, enumConst);
        return setConfigValue(groupIface, group, getterName, enumVal);
    }
}
