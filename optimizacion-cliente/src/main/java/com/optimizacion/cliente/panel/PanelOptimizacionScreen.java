package com.optimizacion.cliente.panel;

import com.mojang.logging.LogUtils;
import com.optimizacion.cliente.ClientOptConfig;
import com.optimizacion.cliente.calidad.AutoAjusteCliente;
import com.optimizacion.cliente.calidad.NivelCalidad;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Panel sencillo: nivel de calidad de DH y acceso a los ajustes de cada mod. */
public final class PanelOptimizacionScreen extends Screen {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String P = "optimizacion_cliente.panel.";
    private static final NivelCalidad[] NIVELES = NivelCalidad.values();

    private final Button[] botonesNivel = new Button[NIVELES.length];
    private Button botonAuto;
    private ListaMods lista;
    private final Map<String, String> nombres = new HashMap<>();
    private List<String> ids = List.of();
    private Component textoNivel = Component.empty();

    public PanelOptimizacionScreen() {
        super(Component.translatable(P + "titulo"));
    }

    @Override
    protected void init() {
        int anchoBoton = Math.max(30, Math.min(60, (this.width - 20 - 4 * 4) / 5));
        int total = anchoBoton * 5 + 4 * 4;
        int x0 = (this.width - total) / 2;
        int yFila = 34;
        boolean sinDh = !ModList.get().isLoaded("distanthorizons");

        for (int i = 0; i < NIVELES.length; i++) {
            NivelCalidad n = NIVELES[i];
            Button b = Button.builder(Component.translatable(P + n.name().toLowerCase(java.util.Locale.ROOT)), btn -> {
                AutoAjusteCliente.elegirManual(n);
                refrescar();
            }).bounds(x0 + i * (anchoBoton + 4), yFila, anchoBoton, 20).build();
            if (sinDh) {
                b.setTooltip(Tooltip.create(Component.translatable(P + "sin_dh")));
            }
            botonesNivel[i] = this.addRenderableWidget(b);
        }
        botonAuto = this.addRenderableWidget(Button.builder(Component.translatable(P + "auto"), btn -> {
            AutoAjusteCliente.volverAAuto();
            refrescar();
        }).bounds(x0 + 4 * (anchoBoton + 4), yFila, anchoBoton, 20).build());
        if (sinDh) {
            botonAuto.setTooltip(Tooltip.create(Component.translatable(P + "sin_dh")));
        }

        construirListaMods();
        int yLista = 72;
        int altoLista = Math.max(20, this.height - 32 - yLista);
        lista = new ListaMods(this.minecraft, this.width, altoLista, yLista);
        for (String id : ids) {
            lista.anadir(id, nombres.get(id));
        }
        this.addRenderableWidget(lista);

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                .bounds(this.width / 2 - 100, this.height - 26, 200, 20).build());
        refrescar();
    }

    private void construirListaMods() {
        nombres.clear();
        List<String> conPantalla = new java.util.ArrayList<>();
        for (IModInfo info : ModList.get().getMods()) {
            String id = info.getModId();
            boolean tiene = ModList.get().getModContainerById(id)
                    .flatMap(c -> c.getCustomExtension(IConfigScreenFactory.class)).isPresent();
            if (tiene) {
                conPantalla.add(id);
                nombres.put(id, info.getDisplayName());
            }
        }
        ids = ListaPantallasMods.ordenar(conPantalla, id -> nombres.getOrDefault(id, id));
    }

    private void refrescar() {
        boolean cargada = ClientOptConfig.SPEC.isLoaded();
        boolean manual = cargada && ClientOptConfig.NIVEL_MANUAL.get();
        String nombreNivel = cargada ? ClientOptConfig.NIVEL_ACTUAL.get() : "";
        NivelCalidad actual = NivelCalidad.desdeNombre(nombreNivel);
        for (int i = 0; i < NIVELES.length; i++) {
            botonesNivel[i].active = !(manual && NIVELES[i] == actual);
        }
        botonAuto.active = manual;
        Component nombre = actual == null ? Component.literal("-")
                : Component.translatable(P + actual.name().toLowerCase(java.util.Locale.ROOT));
        textoNivel = Component.translatable(P + "nivel_actual", nombre,
                Component.translatable(P + (manual ? "modo_manual" : "modo_auto")));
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
            if (pantalla != null) {
                this.minecraft.setScreen(pantalla);
            }
        } catch (Throwable t) {
            LOGGER.debug("No se pudo abrir la pantalla de ajustes de {}", id, t);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(this.font, this.title, this.width / 2, 8, 0xFFFFFF);
        g.drawCenteredString(this.font, textoNivel, this.width / 2, 22, 0xFFFFFF);
        g.drawCenteredString(this.font, Component.translatable(P + "mods"), this.width / 2, 60, 0xAAAAAA);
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
