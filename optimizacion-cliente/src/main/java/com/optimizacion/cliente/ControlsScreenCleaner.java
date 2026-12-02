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
 * Limpia visualmente la pantalla de Controles ocultando teclas sin asignar o secundarias,
 * dejando un boton rapido para mostrar todas cuando el jugador lo necesite.
 */
public final class ControlsScreenCleaner {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<KeyBindsScreen, List<KeyBindsList.Entry>> ORIGINAL_ENTRIES = new WeakHashMap<>();
    private static Field keyEntryField;
    private static boolean keyFieldLookupAttempted = false;
    private static Boolean conflictingControlsModChecked = null;

    private ControlsScreenCleaner() {
    }

    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        if (hasConflictingControlsMod()) {
            return;
        }
        if (!(event.getScreen() instanceof KeyBindsScreen screen)) {
            return;
        }

        KeyBindsList list = findKeyBindsList(screen);
        if (list == null) {
            return;
        }

        ORIGINAL_ENTRIES.computeIfAbsent(screen, s -> new ArrayList<>(list.children()));
        applyFilter(screen, list);

        int btnWidth = 148;
        int btnX = screen.width - btnWidth - 8;
        int btnY = 8;

        Button toggleButton = Button.builder(getToggleLabel(), btn -> {
            boolean next = !ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.get();
            ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.set(next);
            ClientOptConfig.saveIfLoaded();
            btn.setMessage(getToggleLabel());
            applyFilter(screen, list);
        }).bounds(btnX, btnY, btnWidth, 20).build();

        event.addListener(toggleButton);
    }

    private static Component getToggleLabel() {
        boolean hidden = ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.get();
        return Component.literal(hidden ? "Controles: Solo esenciales" : "Controles: Ver todos");
    }

    private static void applyFilter(KeyBindsScreen screen, KeyBindsList list) {
        List<KeyBindsList.Entry> snapshot = ORIGINAL_ENTRIES.get(screen);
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
                filtered.add(entry);
            }
        }

        children.addAll(filtered);
        list.setScrollAmount(0.0);
    }

    private static boolean hasConflictingControlsMod() {
        if (conflictingControlsModChecked != null) {
            return conflictingControlsModChecked;
        }
        for (String modId : ClientOptConfig.CONTROLS_SCREEN_EXCLUDED_MODS.get()) {
            if (ModList.get().isLoaded(modId)) {
                conflictingControlsModChecked = true;
                LOGGER.info("ControlsScreenCleaner desactivado por compatibilidad con '{}'.", modId);
                return true;
            }
        }
        conflictingControlsModChecked = false;
        return false;
    }

    private static boolean shouldDisplayKey(KeyBindsList.KeyEntry entry) {
        KeyMapping mapping = extractKeyMapping(entry);
        if (mapping == null) {
            return true;
        }
        return !mapping.isUnbound() || ClientOptConfig.ESSENTIAL_KEYS.get().contains(mapping.getName());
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
