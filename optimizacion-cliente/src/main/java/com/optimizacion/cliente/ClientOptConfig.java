package com.optimizacion.cliente;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * Configuracion de cliente: limpieza de controles, presets de DH y ahorro en segundo plano.
 */
public final class ClientOptConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue AUTO_CLEAN_CONTROLS;
    public static final ModConfigSpec.BooleanValue CLEAN_ONLY_DEBUG_AND_CONFLICTS;
    public static final ModConfigSpec.BooleanValue CONTROLS_CLEAN_ALREADY_APPLIED;
    public static final ModConfigSpec.BooleanValue HIDE_UNBOUND_CONTROLS_IN_UI;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ESSENTIAL_KEYS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> PROTECTED_KEY_PREFIXES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CONTROLS_SCREEN_EXCLUDED_MODS;

    public static final ModConfigSpec.BooleanValue ENABLE_UNFOCUSED_FPS_FALLBACK;
    public static final ModConfigSpec.IntValue UNFOCUSED_FPS_LIMIT;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> UNFOCUSED_FPS_EXCLUDED_MODS;
    public static final ModConfigSpec.BooleanValue SILENCE_UNNECESSARY_WARNINGS;
    public static final ModConfigSpec.BooleanValue HIDE_UNVERIFIED_CHAT_WARNING;

    public static final ModConfigSpec.ConfigValue<String> GENERATION_MODE_PREVIOUS;

    public static final ModConfigSpec.IntValue AUTO_AJUSTE_VERSION;
    public static final ModConfigSpec.ConfigValue<String> HUELLA_HARDWARE;
    public static final ModConfigSpec.ConfigValue<String> NIVEL_ACTUAL;
    public static final ModConfigSpec.ConfigValue<String> NIVEL_RECOMENDADO;
    public static final ModConfigSpec.BooleanValue NIVEL_MANUAL;
    public static final ModConfigSpec.ConfigValue<String> PRESET_GRAFICOS;
    public static final ModConfigSpec.BooleanValue PRESET_MANUAL;
    public static final ModConfigSpec.BooleanValue LUZ_MANUAL;

    public static final ModConfigSpec.BooleanValue ENABLE_ZOOM;
    public static final ModConfigSpec.DoubleValue ZOOM_DEFAULT_FACTOR;
    public static final ModConfigSpec.BooleanValue ZOOM_SMOOTH_CAMERA;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ZOOM_EXCLUDED_MODS;

    public static final List<String> DEFAULT_ZOOM_EXCLUDED_MODS = List.of(
            "ok_zoomer",
            "zoomify",
            "wi_zoom",
            "justzoom",
            "logical_zoom"
    );

    public static final List<String> DEFAULT_CONTROLS_EXCLUDED_MODS = List.of(
            "controlling",
            "amecs",
            "amecsapi",
            "keybind_search",
            "keybindfinder",
            "keyset"
    );

    public static final List<String> DEFAULT_UNFOCUSED_FPS_EXCLUDED_MODS = List.of(
            "dynamic_fps",
            "fpsreducer"
    );

    public static final List<String> DEFAULT_PROTECTED_KEY_PREFIXES = List.of(
            "key.cobblemon",
            "key.pixelmon",
            "iris.keybind",
            "key.voice_chat",
            "key.push_to_talk",
            "key.mute_microphone",
            "key.xaero",
            "xaero_",
            "key.journeymap",
            "key.jei",
            "jei.",
            "key.emi",
            "key.rei",
            "key.waystones",
            "key.create",
            "create.",
            "key.jade",
            "jade.",
            "key.curios",
            "key.ftb",
            "key.sophisticatedbackpacks",
            "key.carry",
            "key.sit",
            "key.ok_zoomer",
            "key.zoomify",
            "key.wi_zoom",
            "key.justzoom",
            "key.logical_zoom"
    );

    public static final List<String> DEFAULT_ESSENTIAL_KEYS = List.of(
            "key.forward",
            "key.back",
            "key.left",
            "key.right",
            "key.jump",
            "key.sneak",
            "key.sprint",
            "key.attack",
            "key.use",
            "key.pickItem",
            "key.drop",
            "key.swapOffhand",
            "key.inventory",
            "key.chat",
            "key.command",
            "key.playerlist",
            "key.togglePerspective",
            "key.fullscreen",
            "key.screenshot",
            "key.hotbar.1",
            "key.hotbar.2",
            "key.hotbar.3",
            "key.hotbar.4",
            "key.hotbar.5",
            "key.hotbar.6",
            "key.hotbar.7",
            "key.hotbar.8",
            "key.hotbar.9",
            "key.optimizacion_cliente.zoom",
            "key.optimizacion_cliente.panel",
            "iris.keybind.toggleShaders",
            "iris.keybind.shaderPackSelection",
            "key.push_to_talk",
            "key.mute_microphone",
            "key.voice_chat",
            "key.cobblemon.throwpartypokemon",
            "key.cobblemon.upshiftparty",
            "key.cobblemon.downshiftparty",
            "key.pixelmon.send_out",
            "key.pixelmon.next_pokemon",
            "key.pixelmon.prev_pokemon"
    );

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("controles_simplificados");
        AUTO_CLEAN_CONTROLS = builder
                .comment("Limpia automaticamente teclas de debug y conflictos la primera vez que arranca el mod.")
                .define("limpiarControlesAlIniciar", true);
        CLEAN_ONLY_DEBUG_AND_CONFLICTS = builder
                .comment("Si es true, al iniciar solo desasigna teclas debug/ruido y conflictos sin borrar teclas de mods de gameplay (Cobblemon, Create, mapas, etc.).")
                .define("soloLimpiarTeclasDebugYConflictos", true);
        CONTROLS_CLEAN_ALREADY_APPLIED = builder
                .comment("Marca interna para no sobrescribir tus cambios manuales tras la primera limpieza.")
                .define("limpiezaInicialAplicada", false);
        HIDE_UNBOUND_CONTROLS_IN_UI = builder
                .comment("Oculta en la pantalla de Controles las teclas sin asignar para dejar solo lo indispensable.")
                .define("ocultarTeclasSinAsignarEnMenu", true);
        ESSENTIAL_KEYS = builder
                .comment("Lista blanca de identificadores de teclas (KeyMapping.getName) que se conservan asignadas.")
                .defineListAllowEmpty("teclasEsenciales", DEFAULT_ESSENTIAL_KEYS, () -> "", obj -> obj instanceof String);
        PROTECTED_KEY_PREFIXES = builder
                .comment("Prefijos de teclas que nunca se desasignan para no romper mods de gameplay (Cobblemon, Pixelmon, mapas, JEI, etc.).")
                .defineListAllowEmpty("prefijosTeclasProtegidas", DEFAULT_PROTECTED_KEY_PREFIXES, () -> "", obj -> obj instanceof String);
        CONTROLS_SCREEN_EXCLUDED_MODS = builder
                .comment("Mods que modifican el menu de Controles; si hay alguno presente, nuestro filtro visual se desactiva para evitar choques.")
                .defineListAllowEmpty("modsExcluidosMenuControles", DEFAULT_CONTROLS_EXCLUDED_MODS, () -> "", obj -> obj instanceof String);
        builder.pop();

        builder.push("rendimiento_cliente");
        ENABLE_UNFOCUSED_FPS_FALLBACK = builder
                .comment("Limita FPS cuando Minecraft esta en segundo plano (se desactiva solo si hay un mod dedicado instalado).")
                .define("limitarFpsSegundoPlano", true);
        UNFOCUSED_FPS_LIMIT = builder
                .comment("FPS maximos cuando la ventana no esta enfocada (si no usas Dynamic FPS ni FPS Reducer).")
                .defineInRange("fpsSegundoPlano", 15, 5, 60);
        UNFOCUSED_FPS_EXCLUDED_MODS = builder
                .comment("Mods de ahorro de FPS en segundo plano que desactivan automaticamente nuestro limite alternativo.")
                .defineListAllowEmpty("modsExcluidosFpsSegundoPlano", DEFAULT_UNFOCUSED_FPS_EXCLUDED_MODS, () -> "", obj -> obj instanceof String);
        SILENCE_UNNECESSARY_WARNINGS = builder
                .comment("Oculta avisos informativos o alarmistas innecesarios (Chunky detectado en DH, G1GC, memoria baja, C2ME faltante, etc.) manteniendo errores reales.")
                .define("silenciarAvisosInnecesarios", true);
        HIDE_UNVERIFIED_CHAT_WARNING = builder
                .comment("Oculta el aviso 'Chat messages can't be verified' al entrar en servidores (solo el aviso; no cambia el chat).")
                .define("ocultarAvisoChatNoVerificado", true);
        builder.pop();

        builder.push("puente_dh");
        GENERATION_MODE_PREVIOUS = builder
                .comment("Uso interno")
                .define("modoGeneracionPrevio", "");
        builder.pop();

        builder.push("calidad_automatica");
        AUTO_AJUSTE_VERSION = builder
                .comment("Uso interno")
                .defineInRange("autoAjusteVersion", 0, 0, Integer.MAX_VALUE);
        HUELLA_HARDWARE = builder
                .comment("Uso interno")
                .define("huellaHardware", "");
        NIVEL_ACTUAL = builder
                .comment("Uso interno")
                .define("nivelActual", "");
        NIVEL_RECOMENDADO = builder
                .comment("Uso interno")
                .define("nivelRecomendado", "");
        NIVEL_MANUAL = builder
                .comment("Uso interno")
                .define("nivelManual", false);
        PRESET_GRAFICOS = builder
                .comment("Uso interno")
                .define("presetGraficos", "");
        PRESET_MANUAL = builder
                .comment("Uso interno")
                .define("presetManual", false);
        LUZ_MANUAL = builder
                .comment("Uso interno")
                .define("luzManual", false);
        builder.pop();

        builder.push("zoom");
        ENABLE_ZOOM = builder
                .comment("Activa el zoom estilo OptiFine (tecla Z por defecto, aumento 4x con camara suave).")
                .define("activarZoom", true);
        ZOOM_DEFAULT_FACTOR = builder
                .comment("Nivel de aumento inicial del zoom (4.0 = 4x).")
                .defineInRange("factorZoomInicial", 4.0, 1.5, 12.0);
        ZOOM_SMOOTH_CAMERA = builder
                .comment("Suaviza la camara automaticamente mientras mantienes pulsada la tecla de zoom.")
                .define("camaraSuaveEnZoom", true);
        ZOOM_EXCLUDED_MODS = builder
                .comment("Si hay otro mod de zoom instalado, el nuestro se desactiva para evitar conflictos.")
                .defineListAllowEmpty("modsZoomExcluidos", DEFAULT_ZOOM_EXCLUDED_MODS, () -> "", obj -> obj instanceof String);
        builder.pop();

        SPEC = builder.build();
    }

    private ClientOptConfig() {
    }

    public static void saveIfLoaded() {
        if (SPEC.isLoaded()) {
            SPEC.save();
        }
    }

    public static boolean shouldHideUnverifiedChatWarning() {
        return !SPEC.isLoaded() || HIDE_UNVERIFIED_CHAT_WARNING.get();
    }

    public static boolean shouldSilenceWarnings() {
        return !SPEC.isLoaded() || SILENCE_UNNECESSARY_WARNINGS.get();
    }
}
