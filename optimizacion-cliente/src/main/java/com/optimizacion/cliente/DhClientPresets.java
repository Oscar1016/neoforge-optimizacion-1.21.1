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

            Object graphics = configs.getClass().getMethod("graphics").invoke(configs);
            Object threading = configs.getClass().getMethod("multiThreading").invoke(configs);
            Object worldGen = configs.getClass().getMethod("worldGenerator").invoke(configs);

            return switch (presetName.toLowerCase()) {
                case "bajo" -> {
                    setConfigValue(graphics, "chunkRenderDistance", 64);
                    setEnumConfigValue(graphics, "verticalQuality",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiVerticalQuality", "LOW");
                    setEnumConfigValue(graphics, "horizontalQuality",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality", "LOW");
                    setEnumConfigValue(graphics, "maxHorizontalResolution",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiMaxHorizontalResolution", "TWO_BLOCKS");
                    setConfigValue(threading, "threadCount", 1);
                    setConfigValue(threading, "threadRuntimeRatio", 0.25d);
                    yield "Preset DH [BAJO] aplicado (distancia 64, calidad baja, 1 hilo para PC humilde).";
                }
                case "medio" -> {
                    setConfigValue(graphics, "chunkRenderDistance", 128);
                    setEnumConfigValue(graphics, "verticalQuality",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiVerticalQuality", "MEDIUM");
                    setEnumConfigValue(graphics, "horizontalQuality",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality", "MEDIUM");
                    setEnumConfigValue(graphics, "maxHorizontalResolution",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiMaxHorizontalResolution", "BLOCK");
                    setConfigValue(threading, "threadCount", 2);
                    setConfigValue(threading, "threadRuntimeRatio", 0.50d);
                    yield "Preset DH [MEDIO] aplicado (distancia 128, equilibrado).";
                }
                case "alto" -> {
                    setConfigValue(graphics, "chunkRenderDistance", 256);
                    setEnumConfigValue(graphics, "verticalQuality",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiVerticalQuality", "HIGH");
                    setEnumConfigValue(graphics, "horizontalQuality",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality", "HIGH");
                    setEnumConfigValue(graphics, "maxHorizontalResolution",
                            "com.seibel.distanthorizons.api.enums.config.EDhApiMaxHorizontalResolution", "BLOCK");
                    setConfigValue(threading, "threadCount", 4);
                    setConfigValue(threading, "threadRuntimeRatio", 0.75d);
                    yield "Preset DH [ALTO] aplicado (distancia 256, alta calidad).";
                }
                case "pausar" -> {
                    setConfigValue(worldGen, "enableDistantWorldGeneration", Boolean.FALSE);
                    yield "Generacion distante de Distant Horizons pausada.";
                }
                case "reanudar" -> {
                    setConfigValue(worldGen, "enableDistantWorldGeneration", Boolean.TRUE);
                    yield "Generacion distante de Distant Horizons reanudada.";
                }
                default -> "Preset desconocido. Usa: bajo, medio, alto, pausar o reanudar.";
            };
        } catch (Throwable t) {
            return "No se pudo aplicar el preset de Distant Horizons: " + t.getMessage();
        }
    }

    private static void setConfigValue(Object group, String getterName, Object value) throws ReflectiveOperationException {
        Object configVal = group.getClass().getMethod(getterName).invoke(group);
        try {
            configVal.getClass().getMethod("setValue", Object.class, String.class)
                    .invoke(configVal, value, "Optimizacion Cliente");
        } catch (NoSuchMethodException fallback) {
            configVal.getClass().getMethod("setValue", Object.class).invoke(configVal, value);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setEnumConfigValue(Object group, String getterName, String enumClassName, String enumConst)
            throws ReflectiveOperationException {
        Class<? extends Enum> enumClass = (Class<? extends Enum>) Class.forName(enumClassName);
        Object enumVal = Enum.valueOf(enumClass, enumConst);
        setConfigValue(group, getterName, enumVal);
    }
}
