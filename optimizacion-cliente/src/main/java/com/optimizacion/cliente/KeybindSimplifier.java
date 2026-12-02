package com.optimizacion.cliente;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;

import java.util.HashSet;
import java.util.Set;

/**
 * Limpia teclas secundarias, elimina conflictos entre mods y conserva solo lo indispensable.
 */
public final class KeybindSimplifier {
    private static final Logger LOGGER = LogUtils.getLogger();

    private KeybindSimplifier() {
    }

    public static void applyInitialCleanupIfNeeded() {
        if (!ClientOptConfig.AUTO_CLEAN_CONTROLS.get() || ClientOptConfig.CONTROLS_CLEAN_ALREADY_APPLIED.get()) {
            return;
        }
        CleanSummary summary = cleanNonEssentialKeybinds();
        ClientOptConfig.CONTROLS_CLEAN_ALREADY_APPLIED.set(true);
        ClientOptConfig.saveIfLoaded();
        LOGGER.info("Limpieza inicial de controles completada: {} desasignadas, {} conservadas.",
                summary.unboundCount(), summary.keptCount());
    }

    public static CleanSummary cleanNonEssentialKeybinds() {
        Minecraft mc = Minecraft.getInstance();
        Options options = mc.options;
        Set<String> essentials = new HashSet<>(ClientOptConfig.ESSENTIAL_KEYS.get());
        Set<String> usedInputCodes = new HashSet<>();

        int kept = 0;
        int unbound = 0;

        // Primera pasada: conservar esenciales/protegidas y registrar sus teclas fisicas para evitar choques
        for (KeyMapping mapping : options.keyMappings) {
            if (isEssentialOrProtected(mapping, essentials)) {
                if (mapping.isUnbound()) {
                    mapping.setKey(mapping.getDefaultKey());
                }
                String code = mapping.getKey().getName();
                if (!usedInputCodes.add(code)) {
                    // Si dos esenciales chocan por defecto, prioriza la primera y desasigna la duplicada
                    mapping.setKey(InputConstants.UNKNOWN);
                    unbound++;
                } else {
                    kept++;
                }
            }
        }

        // Segunda pasada: desasignar cualquier otra tecla secundaria o de relleno de mods
        for (KeyMapping mapping : options.keyMappings) {
            if (!isEssentialOrProtected(mapping, essentials)) {
                if (!mapping.isUnbound()) {
                    mapping.setKey(InputConstants.UNKNOWN);
                    unbound++;
                }
            }
        }

        disableDistantHorizonsDebugKeys();
        KeyMapping.resetMapping();
        options.save();

        return new CleanSummary(kept, unbound);
    }

    public static int restoreDefaultKeybinds() {
        Minecraft mc = Minecraft.getInstance();
        Options options = mc.options;
        int restored = 0;
        for (KeyMapping mapping : options.keyMappings) {
            mapping.setKey(mapping.getDefaultKey());
            restored++;
        }
        KeyMapping.resetMapping();
        options.save();
        return restored;
    }

    public static CleanSummary getSummary() {
        Options options = Minecraft.getInstance().options;
        int active = 0;
        int unbound = 0;
        for (KeyMapping mapping : options.keyMappings) {
            if (mapping.isUnbound()) {
                unbound++;
            } else {
                active++;
            }
        }
        return new CleanSummary(active, unbound);
    }

    private static boolean isEssentialOrProtected(KeyMapping mapping, Set<String> essentials) {
        String name = mapping.getName();
        if (essentials.contains(name)) {
            return true;
        }
        for (String prefix : ClientOptConfig.PROTECTED_KEY_PREFIXES.get()) {
            if (!prefix.isEmpty() && name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static void disableDistantHorizonsDebugKeys() {
        if (!ModList.get().isLoaded("distanthorizons")) {
            return;
        }
        try {
            Class<?> delayed = Class.forName("com.seibel.distanthorizons.api.DhApi$Delayed");
            Object configs = delayed.getField("configs").get(null);
            if (configs == null) {
                return;
            }
            Object debugging = configs.getClass().getMethod("debugging").invoke(configs);
            Object debugKeys = debugging.getClass().getMethod("debugKeybindings").invoke(debugging);
            try {
                debugKeys.getClass().getMethod("setValue", Object.class, String.class)
                        .invoke(debugKeys, Boolean.FALSE, "Optimizacion Cliente");
            } catch (NoSuchMethodException fallback) {
                debugKeys.getClass().getMethod("setValue", Object.class).invoke(debugKeys, Boolean.FALSE);
            }
        } catch (Throwable ignored) {
        }
    }

    public record CleanSummary(int keptCount, int unboundCount) {
    }
}
