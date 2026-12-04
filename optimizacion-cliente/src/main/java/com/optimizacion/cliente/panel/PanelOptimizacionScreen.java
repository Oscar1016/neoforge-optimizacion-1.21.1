package com.optimizacion.cliente.panel;

import com.mojang.logging.LogUtils;
import com.optimizacion.cliente.ClientOptConfig;
import com.optimizacion.cliente.calidad.AutoAjusteCliente;
import com.optimizacion.cliente.calidad.InfoGpu;
import com.optimizacion.cliente.calidad.LuzDinamica;
import com.optimizacion.cliente.calidad.LuzDinamica.ModoLuz;
import com.optimizacion.cliente.calidad.NivelCalidad;
import com.optimizacion.cliente.calidad.PresetGraficos;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforgespi.language.IModInfo;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Panel intuitivo: preset de graficos, luz dinamica, vista lejana de DH y acceso a los ajustes de cada mod. */
public final class PanelOptimizacionScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String P = "optimizacion_cliente.panel.";
    private static final NivelCalidad[] NIVELES = NivelCalidad.values();
    private static final PresetGraficos[] PRESETS = PresetGraficos.values();
    private static final ModoLuz[] LUCES = ModoLuz.values();
    private static final int ALTO_BOTON = 20;
    private static final int SEPARACION = 4;
    private static final int ALTO_FILA_LISTA = 24;
    private static final int GRIS_CLARO = 0xAAAAAA;

    /** Un boton de opcion: su texto base y si esta activa (se muestra en verde con una marca). */
    private record Opcion(Button boton, Component nombre, BooleanSupplier activa) {
    }

    private final List<Opcion> opciones = new ArrayList<>();
    private ListaMods lista;
    private final Map<String, String> nombres = new HashMap<>();
    private List<String> ids = List.of();
    private Component textoPc = Component.empty();
    private boolean sinDh;
    private boolean hayLuz;
    private int yRotuloGraficos;
    private int yRotuloLuz;
    private int yRotuloVista;
    private int yRotuloMods;
    /** Mods cuya pantalla resulto no existir o ser el propio panel: no se vuelven a mostrar en esta sesion. */
    private static final java.util.Set<String> SIN_PANTALLA = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public PanelOptimizacionScreen() {
        super(Component.translatable(P + "titulo"));
    }

    @Override
    protected void init() {
        opciones.clear();
        sinDh = !ModList.get().isLoaded("distanthorizons");
        hayLuz = LuzDinamica.disponible();
        boolean cargada = ClientOptConfig.SPEC.isLoaded();
        NivelCalidad recomendado = cargada ? NivelCalidad.desdeNombre(ClientOptConfig.NIVEL_RECOMENDADO.get()) : null;
        PresetGraficos presetRecomendado = recomendado == null ? null : PresetGraficos.paraNivelRecomendado(recomendado);

        String gpu = AutoAjusteCliente.normalizarHuella(InfoGpu.renderer());
        textoPc = Component.translatable(P + "tu_pc", gpu.isEmpty() ? "?" : gpu,
                presetRecomendado == null ? Component.literal("-")
                        : Component.translatable(P + "preset_" + clave(presetRecomendado)));

        // Distribucion vertical calculada desde el alto: la lista de mods se encoge (minimo 2 filas).
        int secciones = hayLuz ? 3 : 2;
        int arriba = 30;
        int paso = 32;
        int minimoLista = 2 * ALTO_FILA_LISTA;
        int fijoAbajo = 12 + 32;
        if (arriba + secciones * paso + fijoAbajo + minimoLista > this.height) {
            paso = 30;
        }
        int y = arriba;
        yRotuloGraficos = y;
        y += paso;
        if (hayLuz) {
            yRotuloLuz = y;
            y += paso;
        }
        yRotuloVista = y;
        y += paso;
        yRotuloMods = y;
        int yLista = y + 11;

        int ancho = Math.max(24, Math.min(90, (anchoUtil() - 4 * SEPARACION) / 5));

        // GRAFICOS: 4 presets + Auto
        int x0 = inicioFila(5, ancho);
        for (int i = 0; i < PRESETS.length; i++) {
            PresetGraficos p = PRESETS[i];
            Component tip = Component.translatable(P + "tip_preset_" + clave(p));
            if (p == presetRecomendado) {
                tip = Component.empty().append(Component.translatable(P + "recomendado_tooltip")).append(" - ").append(tip);
            }
            anadirOpcion(x0 + i * (ancho + SEPARACION), yRotuloGraficos + 10, ancho,
                    Component.translatable(P + "preset_" + clave(p)), tip,
                    () -> {
                        AutoAjusteCliente.elegirPreset(p);
                        // El preset trae su luz si el jugador no eligio una a mano
                        if (hayLuz && !ClientOptConfig.LUZ_MANUAL.get()) {
                            LuzDinamica.poner(p.modoLuz());
                        }
                    },
                    () -> cargada && p.name().equals(ClientOptConfig.PRESET_GRAFICOS.get()));
        }
        anadirOpcion(x0 + 4 * (ancho + SEPARACION), yRotuloGraficos + 10, ancho,
                Component.translatable(P + "auto"), Component.translatable(P + "tip_auto"),
                AutoAjusteCliente::volverAAuto,
                () -> cargada && !ClientOptConfig.PRESET_MANUAL.get() && !ClientOptConfig.LUZ_MANUAL.get()
                        && !ClientOptConfig.NIVEL_MANUAL.get());

        // LUZ DINAMICA (solo si LambDynamicLights esta cargado)
        if (hayLuz) {
            int xl = inicioFila(LUCES.length, ancho);
            for (int i = 0; i < LUCES.length; i++) {
                ModoLuz m = LUCES[i];
                anadirOpcion(xl + i * (ancho + SEPARACION), yRotuloLuz + 10, ancho,
                        Component.translatable(P + "luz_" + clave(m)),
                        Component.translatable(P + "tip_luz_" + clave(m)),
                        () -> AutoAjusteCliente.elegirLuz(m),
                        () -> LuzDinamica.actual() == m);
            }
        }

        // VISTA LEJANA (Distant Horizons)
        int xv = inicioFila(NIVELES.length, ancho);
        for (int i = 0; i < NIVELES.length; i++) {
            NivelCalidad n = NIVELES[i];
            Component tip = sinDh ? Component.translatable(P + "sin_dh")
                    : Component.translatable(P + "tip_vista_" + clave(n));
            anadirOpcion(xv + i * (ancho + SEPARACION), yRotuloVista + 10, ancho,
                    Component.translatable(P + "vista_" + clave(n)), tip,
                    () -> AutoAjusteCliente.elegirVistaLejana(n),
                    () -> cargada && n == NivelCalidad.desdeNombre(ClientOptConfig.NIVEL_ACTUAL.get()));
        }

        construirListaMods();
        int altoLista = Math.max(minimoLista, this.height - 32 - yLista);
        lista = new ListaMods(this.minecraft, this.width, altoLista, yLista);
        for (String id : ids) {
            lista.anadir(id, nombres.get(id));
        }
        this.addRenderableWidget(lista);

        int anchoHecho = Math.min(200, this.width - 20);
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                .bounds(this.width / 2 - anchoHecho / 2, this.height - 26, anchoHecho, ALTO_BOTON).build());
        refrescar();
    }

    private int anchoUtil() {
        return Math.min(this.width - 20, 460);
    }

    private int inicioFila(int cantidad, int ancho) {
        int total = ancho * cantidad + SEPARACION * (cantidad - 1);
        return (this.width - total) / 2;
    }

    /** Todos los botones quedan siempre activos (nunca grises); la opcion elegida se marca en verde. */
    private void anadirOpcion(int x, int y, int ancho, Component nombre, Component tip, Runnable accion,
                              BooleanSupplier activa) {
        Button b = Button.builder(nombre, btn -> {
            try {
                accion.run();
            } catch (Throwable t) {
                LOGGER.debug("Fallo al aplicar la opcion del panel", t);
            }
            refrescar();
        }).bounds(x, y, ancho, ALTO_BOTON).tooltip(Tooltip.create(tip)).build();
        opciones.add(new Opcion(this.addRenderableWidget(b), nombre, activa));
    }

    private static String clave(Enum<?> e) {
        return e.name().toLowerCase(java.util.Locale.ROOT);
    }

    private void construirListaMods() {
        nombres.clear();
        List<String> conPantalla = new java.util.ArrayList<>();
        for (IModInfo info : ModList.get().getMods()) {
            String id = info.getModId();
            boolean tiene = ModList.get().getModContainerById(id)
                    .flatMap(c -> c.getCustomExtension(IConfigScreenFactory.class)).isPresent();
            if (tiene && !SIN_PANTALLA.contains(id)) {
                conPantalla.add(id);
                nombres.put(id, info.getDisplayName());
            }
        }
        ids = ListaPantallasMods.ordenar(conPantalla, id -> nombres.getOrDefault(id, id));
    }

    private void refrescar() {
        for (Opcion o : opciones) {
            boolean activa = false;
            try {
                activa = o.activa().getAsBoolean();
            } catch (Throwable t) {
                LOGGER.debug("No se pudo leer el estado de una opcion del panel", t);
            }
            o.boton().setMessage(activa
                    ? Component.literal("✔ ").append(o.nombre()).withStyle(ChatFormatting.GREEN)
                    : o.nombre());
            o.boton().active = true;
        }
    }

    private void abrirPantallaMod(String id) {
        try {
            ModContainer container = ModList.get().getModContainerById(id).orElse(null);
            if (container == null) {
                return;
            }
            IConfigScreenFactory factory = container.getCustomExtension(IConfigScreenFactory.class).orElse(null);
            if (factory == null) {
                return;
            }
            Screen pantalla = factory.createScreen(container, this);
            if (pantalla == null || pantalla == this) {
                SIN_PANTALLA.add(id);
                this.rebuildWidgets();
                return;
            }
            this.minecraft.setScreen(pantalla);
        } catch (Throwable t) {
            LOGGER.debug("No se pudo abrir la pantalla de ajustes de {}", id, t);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(this.font, this.title, this.width / 2, 6, 0xFFFFFF);
        g.drawCenteredString(this.font, textoPc, this.width / 2, 18, GRIS_CLARO);
        int x = (this.width - anchoUtil()) / 2;
        g.drawString(this.font, Component.translatable(P + "rotulo_graficos"), x, yRotuloGraficos, GRIS_CLARO);
        if (hayLuz) {
            g.drawString(this.font, Component.translatable(P + "rotulo_luz"), x, yRotuloLuz, GRIS_CLARO);
        }
        g.drawString(this.font, Component.translatable(P + (sinDh ? "rotulo_vista_sin_dh" : "rotulo_vista")), x,
                yRotuloVista, GRIS_CLARO);
        g.drawString(this.font, Component.translatable(P + "rotulo_mods"), x, yRotuloMods, GRIS_CLARO);
    }

    private final class ListaMods extends ContainerObjectSelectionList<EntradaMod> {
        ListaMods(Minecraft mc, int ancho, int alto, int y) {
            super(mc, ancho, alto, y, 24);
        }

        void anadir(String id, String nombre) {
            this.addEntry(new EntradaMod(id, nombre));
        }

        @Override
        public int getRowWidth() {
            return Math.min(260, this.width - 30);
        }
    }

    private final class EntradaMod extends ContainerObjectSelectionList.Entry<EntradaMod> {
        private final Button boton;

        EntradaMod(String id, String nombre) {
            this.boton = Button.builder(Component.literal(nombre == null ? id : nombre),
                    b -> abrirPantallaMod(id)).bounds(0, 0, 200, 20).build();
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovered, float partialTick) {
            boton.setX(left);
            boton.setY(top);
            boton.setWidth(width);
            boton.render(g, mouseX, mouseY, partialTick);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(boton);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(boton);
        }
    }
}
