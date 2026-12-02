# Guía rápida para amigos (Instalar y jugar sin líos)

Esta guía resume lo único que necesitas para jugar con este pack de optimización en **Minecraft 1.21.1** con **NeoForge**.

---

## 1. Qué necesitas instalar

1. Instala **NeoForge `21.1.262` o superior** para Minecraft **1.21.1**.
2. Asigna **entre 4 GB y 6 GB de RAM** en tu launcher (no hace falta poner toda la RAM de tu PC; demasiada RAM provoca tirones al limpiar memoria).
3. Copia en tu carpeta `mods/`:
   * `optimizacion-cliente-1.0.0.jar`
   * Todos los mods de cliente/compartidos de la carpeta del pack.
   * **Nota si montas un servidor dedicado:** en el servidor solo pon `optimizacion-server-1.0.0.jar` y los mods marcados como *Servidor + Cliente* en el [README principal](../README.md). Nunca metas `Sodium`, `Iris`, `ImmediatelyFast`, `Dynamic FPS` o `Borderless` en un servidor dedicado.

---

## 2. Primer ajuste recomendado según tu PC

Nada más entrar a un mundo o al servidor, abre el chat (`T`) y elige un perfil para Distant Horizons:

* **PC humilde / portátil sin gráfica dedicada:**
  ```text
  /optc dh bajo
  ```
* **PC normal / gama media:**
  ```text
  /optc dh medio
  ```
* **PC potente:**
  ```text
  /optc dh alto
  ```

---

## 3. Controles limpios y Zoom integrado (sin 200 teclas)

* **Zoom integrado:** Mantén pulsada la tecla **`C`** para hacer zoom y gira la **rueda del ratón** para acercar o alejar más.
* Al arrancar, **`optimizacion-cliente`** limpia las teclas de depuración que nadie usa y deja solo lo indispensable para jugar:
  * **Zoom:** `C` (+ rueda del ratón)
  * **Básico:** `WASD`, `Espacio` (saltar), `Shift` (agacharse), `Ctrl` (correr), `Clic Izq/Der/Central`, `E` (inventario), `Q` (soltar), `F` (otra mano), `1-9` (barra), `T` / `/` (chat y comandos), `Tab` (jugadores), `F5` (cámara), `F11` (pantalla completa), `F2` (captura).
  * **Opcionales si están instalados:** Shaders (`Iris`), Hablar/Silenciar (`Simple Voice Chat`) y Sacar/Cambiar Pokémon (`Pixelmon`/`Cobblemon`).
* Si entras a **Opciones → Controles → Asignación de teclas**, verás arriba a la derecha el botón **`Controles: Solo esenciales`**.
* Si algún día instalas un mod extra (por ejemplo un mapa) y quieres ver todas sus teclas, pulsa ese botón para cambiar a **`Controles: Ver todos`**, asigna tu tecla y vuelve a ocultarlo.
* Si prefieres volver a las teclas originales de todos los mods, escribe en el chat:
  ```text
  /optc controles restaurar
  ```

---

## 4. Cómo pregenerar un mundo sin que se rompa Distant Horizons

Si estás en **Un jugador** (o tienes permisos de admin en el servidor) y quieres pregenerar chunks antes de explorar:

```text
/opt pregen 1500
```

* Eso pregenerará un radio de `1500` bloques alrededor de tu posición usando Chunky, pausando automáticamente la generación conflictiva de Distant Horizons para que no aparezcan huecos raros en el horizonte.
* Puedes consultar cómo va en cualquier momento con `/opt status`, pausarlo con `/opt pause` o cancelarlo con `/opt stop`.
