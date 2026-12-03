package com.optimizacion.cliente;

import com.mojang.logging.LogUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Limpia visualmente la pantalla de Controles ocultando teclas sin asignar,
 * dejando un boton rapido para alternar entre esenciales y todas.
 */
public final class ControlsScreenCleaner {
    private static final Logger LOGGER = LogUtils.getLogger();
    // Clave por instancia de KeyBindsList (no por Screen) para evitar entradas obsoletas al redimensionar la ventana.
    private static final Map<KeyBindsList, List<KeyBindsList.Entry>> ORIGINAL_ENTRIES = new WeakHashMap<>();
    private static Field keyEntryField;
    private static boolean keyFieldLookupAttempted = false;
    private static volatile List<? extends String> lastControlsExcludedList = null;
    private static volatile boolean conflictingControlsModPresent = false;

    private ControlsScreenCleaner() {
    }

    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        if (!ClientOptConfig.SPEC.isLoaded() || hasConflictingControlsMod()) {
            return;
        }
        if (!(event.getScreen() instanceof KeyBindsScreen screen)) {
            return;
        }

        KeyBindsList list = findKeyBindsList(screen);
        if (list == null) {
            return;
        }

        ORIGINAL_ENTRIES.computeIfAbsent(list, l -> new ArrayList<>(l.children()));
        applyFilter(list);

        int btnWidth = 104;
        int btnX = Math.max(8, screen.width - btnWidth - 8);
        int btnY = 6;

        Button toggleButton = Button.builder(getToggleLabel(), btn -> {
            boolean next = !ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.get();
            ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.set(next);
            ClientOptConfig.saveIfLoaded();
            btn.setMessage(getToggleLabel());
            applyFilter(list);
        }).bounds(btnX, btnY, btnWidth, 20).build();

        event.addListener(toggleButton);
    }

    private static Component getToggleLabel() {
        boolean hidden = ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.get();
        return Component.literal(hidden ? "Solo esenciales" : "Ver todos");
    }

    private static void applyFilter(KeyBindsList list) {
        List<KeyBindsList.Entry> snapshot = ORIGINAL_ENTRIES.get(list);
        if (snapshot == null) {
            return;
        }

        List<KeyBindsList.Entry> children = list.children();
        children.clear();

        if (!ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.get()) {
            children.addAll(snapshot);
            list.setScrollAmount(0.0);
            return;
        }

        List<KeyBindsList.Entry> filtered = new ArrayList<>();
        KeyBindsList.Entry pendingCategory = null;

        for (KeyBindsList.Entry entry : snapshot) {
            if (entry instanceof KeyBindsList.CategoryEntry) {
                pendingCategory = entry;
            } else if (entry instanceof KeyBindsList.KeyEntry keyEntry) {
                if (shouldDisplayKey(keyEntry)) {
                    if (pendingCategory != null) {
                        filtered.add(pendingCategory);
                        pendingCategory = null;
                    }
                    filtered.add(keyEntry);
                }
            } else {
                if (pendingCategory != null) {
                    filtered.add(pendingCategory);
                    pendingCategory = null;
                }
                filtered.add(entry);
            }
        }

        children.addAll(filtered);
        list.setScrollAmount(0.0);
    }

    private static boolean hasConflictingControlsMod() {
        List<? extends String> current = ClientOptConfig.CONTROLS_SCREEN_EXCLUDED_MODS.get();
        if (current != lastControlsExcludedList) {
            boolean found = false;
            for (String modId : current) {
                if (ModList.get().isLoaded(modId)) {
                    found = true;
                    LOGGER.info("ControlsScreenCleaner desactivado por compatibilidad con '{}'.", modId);
                    break;
                }
            }
            conflictingControlsModPresent = found;
            lastControlsExcludedList = current;
        }
        return conflictingControlsModPresent;
    }

    private static boolean shouldDisplayKey(KeyBindsList.KeyEntry entry) {
        KeyMapping mapping = extractKeyMapping(entry);
        if (mapping == null) {
            return true;
        }
        String name = mapping.getName();
        if (!mapping.isUnbound() || ClientOptConfig.ESSENTIAL_KEYS.get().contains(name)) {
            return true;
        }
        for (String prefix : ClientOptConfig.PROTECTED_KEY_PREFIXES.get()) {
            if (!prefix.isEmpty() && name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private static KeyBindsList findKeyBindsList(KeyBindsScreen screen) {
        for (var child : screen.children()) {
            if (child instanceof KeyBindsList list) {
                return list;
            }
        }
        return null;
    }

    private static KeyMapping extractKeyMapping(KeyBindsList.KeyEntry entry) {
        if (!keyFieldLookupAttempted) {
            keyFieldLookupAttempted = true;
            for (Field field : KeyBindsList.KeyEntry.class.getDeclaredFields()) {
                if (KeyMapping.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true);
                    keyEntryField = field;
                    break;
                }
            }
        }
        if (keyEntryField == null) {
            return null;
        }
        try {
            return (KeyMapping) keyEntryField.get(entry);
        } catch (IllegalAccessException ex) {
            LOGGER.debug("No se pudo leer KeyMapping de KeyEntry", ex);
            return null;
        }
    }
}
