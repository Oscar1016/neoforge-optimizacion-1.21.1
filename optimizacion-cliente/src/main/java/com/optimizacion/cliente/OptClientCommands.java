package com.optimizacion.cliente;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

import java.util.List;

/**
 * Comandos de cliente (/optc) para presets de DH, limpieza de controles y diagnostico rapido.
 */
public final class OptClientCommands {
    private static final List<String> KNOWN_OPTIMIZATION_MODS = List.of(
            "sodium",
            "iris",
            "distanthorizons",
            "chunky",
            "immediatelyfast",
            "dynamic_fps",
            "ferritecore",
            "modernfix",
            "lithium",
            "alltheleaks",
            "clumps",
            "entityculling",
            "badoptimizations",
            "zfastnoise",
            "packetfixer",
            "borderlesswindow",
            "optimizacion_server"
    );

    private OptClientCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("optc")
                .then(Commands.literal("dh")
                        .then(Commands.literal("bajo").executes(ctx -> send(ctx.getSource(), DhClientPresets.applyPreset("bajo"))))
                        .then(Commands.literal("medio").executes(ctx -> send(ctx.getSource(), DhClientPresets.applyPreset("medio"))))
                        .then(Commands.literal("alto").executes(ctx -> send(ctx.getSource(), DhClientPresets.applyPreset("alto"))))
                        .then(Commands.literal("pausar").executes(ctx -> send(ctx.getSource(), DhClientPresets.applyPreset("pausar"))))
                        .then(Commands.literal("reanudar").executes(ctx -> send(ctx.getSource(), DhClientPresets.applyPreset("reanudar")))))
                .then(Commands.literal("controles")
                        .then(Commands.literal("limpiar").executes(ctx -> {
                            KeybindSimplifier.CleanSummary summary = KeybindSimplifier.cleanNonEssentialKeybinds();
                            return send(ctx.getSource(), "Controles simplificados: " + summary.keptCount()
                                    + " esenciales activas, " + summary.unboundCount() + " secundarias desasignadas.");
                        }))
                        .then(Commands.literal("restaurar").executes(ctx -> {
                            int count = KeybindSimplifier.restoreDefaultKeybinds();
                            return send(ctx.getSource(), "Se restauraron los valores por defecto de " + count + " teclas.");
                        }))
                        .then(Commands.literal("ocultar")
                                .then(Commands.literal("on").executes(ctx -> setHideUnbound(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> setHideUnbound(ctx.getSource(), false))))
                        .then(Commands.literal("estado").executes(ctx -> {
                            KeybindSimplifier.CleanSummary summary = KeybindSimplifier.getSummary();
                            boolean hiddenInUi = ClientOptConfig.SPEC.isLoaded() && ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.get();
                            return send(ctx.getSource(), "Teclas activas: " + summary.keptCount()
                                    + " | Sin asignar: " + summary.unboundCount()
                                    + " | Ocultas en menu: " + (hiddenInUi ? "SI" : "NO"));
                        })))
                .then(Commands.literal("estado").executes(ctx -> {
                    StringBuilder detected = new StringBuilder();
                    for (String id : KNOWN_OPTIMIZATION_MODS) {
                        if (ModList.get().isLoaded(id)) {
                            if (!detected.isEmpty()) {
                                detected.append(", ");
                            }
                            detected.append(id);
                        }
                    }
                    return send(ctx.getSource(), "Mods detectados y compatibles: "
                            + (detected.isEmpty() ? "ninguno externo" : detected.toString()));
                }))
        );
    }

    private static int setHideUnbound(CommandSourceStack source, boolean hide) {
        if (!ClientOptConfig.SPEC.isLoaded()) {
            return send(source, "La configuracion del cliente aun no esta cargada.");
        }
        ClientOptConfig.HIDE_UNBOUND_CONTROLS_IN_UI.set(hide);
        ClientOptConfig.saveIfLoaded();
        return send(source, hide
                ? "Menu de Controles simplificado (solo se muestran teclas esenciales/asignadas)."
                : "Menu de Controles completo (se muestran todas las teclas).");
    }

    private static int send(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal("[OptCliente] " + text), false);
        return 1;
    }
}
