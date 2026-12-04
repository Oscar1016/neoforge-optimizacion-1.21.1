# Guía rápida para jugadores y amigos (Instalar y jugar)

Esta guía resume lo único que necesitas para empezar a jugar con el mod en **Minecraft 1.21.1 (NeoForge)** sin complicaciones.

---

## 1. Cómo se instala (`Plug & Play`)

1. Instala **NeoForge `21.1.262` o superior** para Minecraft **1.21.1**.
2. Asigna **entre 4 GB y 6 GB de RAM** en tu launcher (si metes muchos mods de contenido extra, puedes subir a 6–8 GB).
3. Descarga el archivo desde **[⬇️ Descargar la última versión](https://github.com/Oscar1016/neoforge-optimizacion-1.21.1/releases/latest)** y cópialo en tu carpeta `mods/`:
   * **Para jugar (Un jugador o entrar a un servidor):** coloca **`optimizacion-cliente-1.2.0.jar`**.
   * **Solo para el servidor dedicado:** coloca **`optimizacion-server-1.2.0.jar`**.

No hace falta descargar aparte Sodium, Iris, Distant Horizons, Lithium ni nada de eso: **ya vienen dentro del mismo archivo**. Chunky ya no viene incluido; si quieres usarlo, instálalo aparte y el mod lo respeta y corrige el crash de arranque con Distant Horizons. Y si tú ya tienes alguno de los mods incluidos en `mods/` (o usas otros como `Embeddium`/`Oculus`), el mod los detecta al arrancar y omite su copia interna para no provocar errores ni crashes.

---

## 2. Vista lejana (Distant Horizons)

Al primer arranque el mod elige solo los **gráficos** que aguanta tu PC (y activa la luz dinámica: la antorcha en la mano ilumina). La vista lejana viene **apagada** por defecto para que vayas al máximo de FPS en cualquier PC; si quieres verla, la activas tú sabiendo que cuesta FPS. Si cambias de gráfica (por ejemplo, de la integrada a la dedicada), el mod vuelve a elegir los gráficos recomendados (salvo que los hayas elegido tú a mano) y te avisa, sin activar la vista lejana. Si ya configuraste Distant Horizons a mano, no toca nada.

Si quieres cambiarla tú, pulsa **`º`** para abrir el panel de optimización:

* **Gráficos:** Ligero · Equilibrado · Bonito · Ultra, o **Auto** para volver a todo lo automático.
* **Luz dinámica:** Apagada · Rápida · Normal · Bonita.
* **Vista lejana:** Apagada · Corta · Media · Larga (activarla cuesta FPS).

La opción activa de cada fila se ve en **verde** con una marca ✔.

Desde ese mismo panel también abres los ajustes de cada mod.

---

## 3. Controles cómodos y Zoom integrado

* **Zoom (`Z`):** Mantén pulsada la tecla **`Z`** para acercar la vista estilo OptiFine (si añades otro mod de zoom dedicado, este se desactiva solo).
* **Controles ordenados:** Al iniciar por primera vez se limpian únicamente las teclas de depuración que molestan o chocan, manteniendo intactos los controles de juego y los de mods como `Cobblemon`, `Create`, `JEI/EMI`, mapas o chat de voz.
* En **Opciones → Controles → Asignación de teclas**, tienes arriba el botón **`Controles: Solo esenciales` / `Controles: Ver todos`** para ocultar o ver las teclas sin asignar.
* Si en algún momento quieres volver a las teclas originales de fábrica, usa `/optc controles restaurar`.

---

## 4. Pregenerar el mundo sin romper nada

Esto es solo para **servidor dedicado**: en Un jugador no hace falta ni existe, porque Distant Horizons genera la vista lejana solo mientras juegas. Si quieres dejar cargado un radio alrededor de tu base para explorar luego sin tirones (siendo operador del servidor), ejecuta:

```text
/opt pregen 1500
```

Esto pregenera solo la vista lejana alrededor de tu posición. Si quieres guardar también los chunks reales (más lento), usa `/opt pregen 1500 reales`. Puedes revisar cómo va en todo momento con `/opt status` o detenerlo con `/opt stop`.

---

## 5. Resumen rápido de comandos

* **En servidor dedicado:** `/opt pregen <radio>`, `/opt pregen <radio> reales`, `/opt stop`, `/opt status`.
* **En Un jugador:** solo `/opt status`.
* **En tu cliente:** `/optc controles <limpiar|restaurar|ocultar on|ocultar off|estado>`, `/optc estado`.
* **Panel de optimización:** tecla `º` (gráficos, luz dinámica, vista lejana y ajustes de cada mod).
