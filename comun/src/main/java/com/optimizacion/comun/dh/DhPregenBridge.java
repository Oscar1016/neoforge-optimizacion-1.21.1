package com.optimizacion.comun.dh;

import com.mojang.brigadier.tree.CommandNode;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Puente sobre la pregeneracion propia de Distant Horizons (/dh pregen ...). Sin dependencias en
 * compilacion: el comando se despacha por texto y el estado interno de DH se lee por reflexion.
 */
public final class DhPregenBridge {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String WORLD_GEN = "Common$WorldGenerator";
    private static final String CAMPO_MODO = "chunkGeneratorMode";
    private static final String SOLO_DEDICADO = "La pregeneracion de Distant Horizons solo funciona en servidor dedicado. "
            + "En Un jugador DH genera la vista lejana solo mientras juegas.";
    private static final int RADIO_MIN = 128;
    private static final int RADIO_MAX = 30000;

    private final MedidorMspt medidor;
    private final String prefijo;
    private final Supplier<String> leerModoPrevio;
    private final Consumer<String> guardarModoPrevio;
    private final Object stateLock = new Object();

    private volatile Method sharedApiGetWorld;

    /**
     * @param prefijo texto que antecede los mensajes de estado ("[Opt]", "[Opt Local]")
     * @param leerModoPrevio devuelve el modo de generacion guardado (vacio si no hay o la config no esta cargada)
     * @param guardarModoPrevio persiste el modo de generacion previo (no hace nada si la config no esta cargada)
     */
    public DhPregenBridge(MedidorMspt medidor, String prefijo, Supplier<String> leerModoPrevio,
                          Consumer<String> guardarModoPrevio) {
        this.medidor = medidor;
        this.prefijo = prefijo;
        this.leerModoPrevio = leerModoPrevio;
        this.guardarModoPrevio = guardarModoPrevio;
    }

    public record BridgeResult(boolean ok, String mensaje) {
    }

    public static String comandoInicio(String dimension, int x, int z, int radioBloques) {
        int chunks = (int) Math.ceil(radioBloques / 16.0);
        return "dh pregen start " + dimension + " " + x + " " + z + " " + chunks;
    }

    /** Restaura el modo de generacion guardado (si hay) y devuelve el nuevo valor a guardar (vacio). */
    public static String restaurarModo(String previoGuardado) {
        if (previoGuardado != null && !previoGuardado.isEmpty()) {
            DhConfigReflect.ponerEnum(WORLD_GEN, CAMPO_MODO, previoGuardado);
        }
        return "";
    }

    public BridgeResult iniciar(CommandSourceStack source, int radioBloques, boolean reales) {
        MinecraftServer server = source.getServer();
        if (!server.isDedicatedServer()) {
            return new BridgeResult(false, SOLO_DEDICADO);
        }
        if (!existeComandoPregen(server)) {
            return new BridgeResult(false, "Tu Distant Horizons no tiene pregeneracion; actualizalo.");
        }
        if (radioBloques < RADIO_MIN || radioBloques > RADIO_MAX) {
            return new BridgeResult(false, "El radio debe estar entre " + RADIO_MIN + " y " + RADIO_MAX + " bloques.");
        }

        BlockPos centro = source.getEntity() != null
                ? source.getEntity().blockPosition()
                : source.getLevel().getSharedSpawnPos();
        String dimension = source.getLevel().dimension().location().toString();

        if (reales) {
            synchronized (stateLock) {
                // Solo se guarda el modo original una vez: si ya hay uno guardado, una pregen anterior sigue pendiente.
                if (guardado().isEmpty()) {
                    Object actual = DhConfigReflect.obtener(WORLD_GEN, CAMPO_MODO);
                    if (actual instanceof Enum<?> e) {
                        guardar(e.name());
                    }
                }
                DhConfigReflect.ponerEnum(WORLD_GEN, CAMPO_MODO, "INTERNAL_SERVER");
            }
        }

        String cmd = comandoInicio(dimension, centro.getX(), centro.getZ(), radioBloques);
        server.getCommands().performPrefixedCommand(source.withPermission(4), cmd);

        if (reales) {
            vigilarFin(server, true);
        }
        String modo = reales ? " con generacion de chunks reales" : "";
        return new BridgeResult(true, "Pregeneracion de DH solicitada en " + dimension + " radio " + radioBloques
                + " bloques" + modo + ".");
    }

    public BridgeResult parar(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        if (!server.isDedicatedServer()) {
            return new BridgeResult(false, SOLO_DEDICADO);
        }
        if (!existeComandoPregen(server)) {
            return new BridgeResult(false, "Tu Distant Horizons no tiene pregeneracion; actualizalo.");
        }
        server.getCommands().performPrefixedCommand(source.withPermission(4), "dh pregen stop");
        restaurarGuardado();
        return new BridgeResult(true, "Pregeneracion de DH detenida.");
    }

    public void estado(CommandSourceStack source) {
        Runtime rt = Runtime.getRuntime();
        long usadaMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);
        String msg = String.format(prefijo + " TPS: %.1f (%.1f mspt) | RAM: %d/%d MB",
                medidor.tps(), medidor.msptSuavizado(), usadaMb, maxMb);
        source.sendSuccess(() -> Component.literal(msg), false);
        MinecraftServer server = source.getServer();
        if (!server.isDedicatedServer()) {
            return;
        }
        if (existeComandoPregen(server)) {
            server.getCommands().performPrefixedCommand(source.withPermission(4), "dh pregen status");
        } else {
            source.sendFailure(Component.literal(prefijo + " Tu Distant Horizons no tiene pregeneracion; actualizalo."));
        }
    }

    /** Si el servidor se cerro a media pregeneracion, restaura el modo guardado al arrancar. */
    public void alArrancarServidor() {
        restaurarGuardado();
    }

    public void alPararServidor() {
        restaurarGuardado();
    }

    private static boolean existeComandoPregen(MinecraftServer server) {
        CommandNode<CommandSourceStack> dh = server.getCommands().getDispatcher().getRoot().getChild("dh");
        return dh != null && dh.getChild("pregen") != null;
    }

    private void restaurarGuardado() {
        synchronized (stateLock) {
            String previo = guardado();
            if (previo.isEmpty()) {
                return;
            }
            guardar(restaurarModo(previo));
        }
    }

    private String guardado() {
        String v = leerModoPrevio.get();
        return v == null ? "" : v;
    }

    private void guardar(String valor) {
        guardarModoPrevio.accept(valor);
    }

    /** Engancha la restauracion al fin de la pregeneracion; reintenta una vez en el siguiente tick si aun no hay futuro. */
    private void vigilarFin(MinecraftServer server, boolean reintentar) {
        CompletableFuture<?> futuro = obtenerPregenEnCurso();
        if (futuro == null) {
            if (reintentar) {
                server.execute(() -> vigilarFin(server, false));
            } else {
                // Sin futuro tras el reintento: no dejar INTERNAL_SERVER activo
                restaurarGuardado();
            }
            return;
        }
        futuro.whenComplete((r, e) -> server.execute(this::restaurarGuardado));
    }

    private CompletableFuture<?> obtenerPregenEnCurso() {
        try {
            Method m = sharedApiGetWorld;
            if (m == null) {
                m = Class.forName("com.seibel.distanthorizons.core.api.internal.SharedApi")
                        .getMethod("getAbstractDhWorld");
                sharedApiGetWorld = m;
            }
            Object mundo = m.invoke(null);
            if (mundo == null || !mundo.getClass().getName().endsWith("DhServerWorld")) {
                return null;
            }
            Object manager = mundo.getClass().getMethod("getPregenManager").invoke(mundo);
            if (manager == null) {
                return null;
            }
            Object futuro = manager.getClass().getMethod("getRunningPregen").invoke(manager);
            return futuro instanceof CompletableFuture<?> cf ? cf : null;
        } catch (Throwable t) {
            LOGGER.debug("No se pudo consultar el pregen en curso de DH", t);
            return null;
        }
    }
}
