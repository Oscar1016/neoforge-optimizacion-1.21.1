package com.optimizacion.cliente;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Limpia teclas secundarias/debug, respeta KeyModifier y contextos de conflicto (GUI vs IN_GAME)
 * y conserva intactas las teclas de mods de gameplay (Cobblemon, Create, mapas, etc.).
 */
public final class KeybindSimplifier {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<String> DEBUG_OR_NOISY_PREFIXES = Set.of(
            "key.narrator",
            "key.socialInteractions",
            "key.saveToolbarActivator",
            "key.loadToolbarActivator",
            "key.dh.",
            "key.distanthorizons.",
            "key.modernfix.",
            "key.entityculling.",
            "key.dynamic_fps.",
            "key.sodium."
    );

    private static volatile boolean dhDebugKeysAttemptedAfterLogin = false;

    private KeybindSimplifier() {
    }

    public static void applyInitialCleanupIfNeeded() {
        if (!ClientOptConfig.SPEC.isLoaded()) {
            return;
        }
        if (!ClientOptConfig.AUTO_CLEAN_CONTROLS.get() || ClientOptConfig.CONTROLS_CLEAN_ALREADY_APPLIED.get()) {
            return;
        }
        if (hasDedicatedControlsMod()) {
            ClientOptConfig.CONTROLS_CLEAN_ALREADY_APPLIED.set(true);
            ClientOptConfig.saveIfLoaded();
            LOGGER.info("Limpieza inicial de teclas omitida por compatibilidad con mod de controles dedicado.");
            return;
        }

        CleanSummary summary = ClientOptConfig.CLEAN_ONLY_DEBUG_AND_CONFLICTS.get()
                ? cleanDebugAndConflictingKeybinds()
                : cleanNonEssentialKeybinds();
        ClientOptConfig.CONTROLS_CLEAN_ALREADY_APPLIED.set(true);
        ClientOptConfig.saveIfLoaded();
        LOGGER.info("Limpieza inicial de controles completada: {} desasignadas, {} conservadas.",
                summary.unboundCount(), summary.keptCount());
    }

    public static void onClientLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        if (!dhDebugKeysAttemptedAfterLogin && ClientOptConfig.SPEC.isLoaded() && ClientOptConfig.AUTO_CLEAN_CONTROLS.get()) {
            dhDebugKeysAttemptedAfterLogin = true;
            disableDistantHorizonsDebugKeys();
        }
        Options options = Minecraft.getInstance().options;
        if (suppressUnboundSocialInteractionsToast(options)) {
            options.save();
        }
    }

    /**
     * Limpieza segura al iniciar: conserva las teclas de mods de gameplay (Cobblemon, Create, mapas, etc.)
     * y solo desasigna teclas debug/ruido o teclas que choquen en el mismo contexto y modificador con esenciales.
     */
    public static CleanSummary cleanDebugAndConflictingKeybinds() {
        Minecraft mc = Minecraft.getInstance();
        Options options = mc.options;
        Set<String> essentials = new HashSet<>(ClientOptConfig.ESSENTIAL_KEYS.get());
        boolean zoomDisabledOrReplaced = !ClientOptConfig.ENABLE_ZOOM.get() || ZoomController.isExternalZoomModLoaded();
        if (zoomDisabledOrReplaced) {
            essentials.remove(ZoomController.ZOOM_KEY.getName());
        }

        List<KeyMapping> activeEssentialMappings = new ArrayList<>();
        int kept = 0;
        int unbound = 0;

        for (KeyMapping mapping : options.keyMappings) {
            if (ZoomController.ZOOM_KEY.getName().equals(mapping.getName()) && zoomDisabledOrReplaced) {
                if (!mapping.isUnbound()) {
                    mapping.setKey(InputConstants.UNKNOWN);
                    unbound++;
                }
                continue;
            }
            if (isEssentialOrProtected(mapping, essentials)) {
                if (mapping.isUnbound() && essentials.contains(mapping.getName())) {
                    mapping.setKey(mapping.getDefaultKey());
                }
                if (!mapping.isUnbound()) {
                    activeEssentialMappings.add(mapping);
                }
                kept++;
            }
        }

        for (KeyMapping mapping : options.keyMappings) {
            if (isEssentialOrProtected(mapping, essentials)) {
                continue;
            }
            if (ZoomController.ZOOM_KEY.getName().equals(mapping.getName()) && zoomDisabledOrReplaced) {
                continue;
            }
            boolean conflict = !mapping.isUnbound() && conflictsWithAny(mapping, activeEssentialMappings);
            if (isDebugOrNoisyKey(mapping.getName()) || conflict) {
                if (!mapping.isUnbound()) {
                    mapping.setKey(InputConstants.UNKNOWN);
                    unbound++;
                }
            } else if (!mapping.isUnbound()) {
                kept++;
            }
        }

        disableDistantHorizonsDebugKeys();
        suppressUnboundSocialInteractionsToast(options);
        KeyMapping.resetMapping();
        options.save();

        return new CleanSummary(kept, unbound);
    }

    public static CleanSummary cleanNonEssentialKeybinds() {
        Minecraft mc = Minecraft.getInstance();
        Options options = mc.options;
        Set<String> essentials = new HashSet<>(ClientOptConfig.ESSENTIAL_KEYS.get());
        boolean zoomDisabledOrReplaced = !ClientOptConfig.ENABLE_ZOOM.get() || ZoomController.isExternalZoomModLoaded();
        if (zoomDisabledOrReplaced) {
            essentials.remove(ZoomController.ZOOM_KEY.getName());
        }

        List<KeyMapping> keptMappings = new ArrayList<>();
        int kept = 0;
        int unbound = 0;

        for (KeyMapping mapping : options.keyMappings) {
            if (ZoomController.ZOOM_KEY.getName().equals(mapping.getName()) && zoomDisabledOrReplaced) {
                if (!mapping.isUnbound()) {
                    mapping.setKey(InputConstants.UNKNOWN);
                    unbound++;
                }
                continue;
            }
            if (isEssentialOrProtected(mapping, essentials)) {
                if (mapping.isUnbound() && essentials.contains(mapping.getName())) {
                    mapping.setKey(mapping.getDefaultKey());
                }
                if (mapping.isUnbound()) {
                    continue;
                }
                if (conflictsWithAny(mapping, keptMappings)) {
                    mapping.setKey(InputConstants.UNKNOWN);
                    unbound++;
                } else {
                    keptMappings.add(mapping);
                    kept++;
                }
            }
        }

        for (KeyMapping mapping : options.keyMappings) {
            if (!isEssentialOrProtected(mapping, essentials)) {
                if (!mapping.isUnbound()) {
                    mapping.setKey(InputConstants.UNKNOWN);
                    unbound++;
                }
            }
        }

        disableDistantHorizonsDebugKeys();
        suppressUnboundSocialInteractionsToast(options);
        KeyMapping.resetMapping();
        options.save();

        return new CleanSummary(kept, unbound);
    }

    public static int restoreDefaultKeybinds() {
        Minecraft mc = Minecraft.getInstance();
        Options options = mc.options;
        int restored = 0;
        for (KeyMapping mapping : options.keyMappings) {
            mapping.setKeyModifierAndCode(mapping.getDefaultKeyModifier(), mapping.getDefaultKey());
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

    private static boolean suppressUnboundSocialInteractionsToast(Options options) {
        if (options.keySocialInteractions.isUnbound() && !options.joinedFirstServer) {
            options.joinedFirstServer = true;
            return true;
        }
        return false;
    }

    private static boolean conflictsWithAny(KeyMapping candidate, List<KeyMapping> existing) {
        if (candidate.isUnbound()) {
            return false;
        }
        InputConstants.Key key = candidate.getKey();
        KeyModifier mod = candidate.getKeyModifier();
        IKeyConflictContext ctx = candidate.getKeyConflictContext();
        for (KeyMapping other : existing) {
            if (other.isUnbound()) {
                continue;
            }
            if (other.getKey().equals(key)
                    && other.getKeyModifier() == mod
                    && ctx.conflicts(other.getKeyConflictContext())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasDedicatedControlsMod() {
        for (String modId : ClientOptConfig.CONTROLS_SCREEN_EXCLUDED_MODS.get()) {
            if (ModList.get().isLoaded(modId)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isDebugOrNoisyKey(String name) {
        for (String prefix : DEBUG_OR_NOISY_PREFIXES) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isEssentialOrProtected(KeyMapping mapping, Set<String> essentials) {
        String name = mapping.getName();
        if (name.startsWith("key.optimizacion_cliente.") || essentials.contains(name)) {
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
            Class<?> configIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig");
            Object debugging = configIface.getMethod("debugging").invoke(configs);
            Class<?> debugIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.client.IDhApiDebuggingConfig");
            Object debugKeys = debugIface.getMethod("debugKeybindings").invoke(debugging);
            Class<?> valIface = Class.forName("com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue");
            try {
                valIface.getMethod("setValue", Object.class, String.class)
                        .invoke(debugKeys, Boolean.FALSE, "Optimizacion Cliente");
            } catch (NoSuchMethodException fallback) {
                valIface.getMethod("setValue", Object.class).invoke(debugKeys, Boolean.FALSE);
            }
        } catch (Throwable ignored) {
        }
    }

    public record CleanSummary(int keptCount, int unboundCount) {
    }
}
