# Guía rápida para jugadores y amigos (Instalar y jugar)

Esta guía resume lo único que necesitas para empezar a jugar con el mod en **Minecraft 1.21.1 (NeoForge)** sin complicaciones.

---

## 1. Cómo se instala (`Plug & Play`)

1. Instala **NeoForge `21.1.262` o superior** para Minecraft **1.21.1**.
2. Asigna **entre 4 GB y 6 GB de RAM** en tu launcher (si metes muchos mods de contenido extra, puedes subir a 6–8 GB).
3. Copia el archivo en tu carpeta `mods/`:
   * **Para jugar (Un jugador o entrar a un servidor):** coloca **`optimizacion-cliente-1.0.0.jar`**.
   * **Solo para el servidor dedicado:** coloca **`optimizacion-server-1.0.0.jar`**.

No hace falta descargar aparte Sodium, Iris, Distant Horizons, Chunky, Lithium ni nada de eso: **ya vienen dentro del mismo archivo**. Y si tú ya tienes alguno de esos mods en `mods/` (o usas otros como `Embeddium`/`Oculus`), el mod los detecta al arrancar y omite su copia interna para no provocar errores ni crashes.

---

## 2. Ajustar Distant Horizons a tu PC

Nada más entrar a tu mundo o servidor, abre el chat (`T`) y elige el perfil que mejor encaje con tu ordenador:

* **PC modesto o portátil:**
  ```text
  /optc dh bajo
  ```
* **PC normal / equilibrado:**
  ```text
  /optc dh medio
  ```
* **PC potente:**
  ```text
  /optc dh alto
  ```

Si ves que te consume demasiados recursos mientras haces otra cosa, puedes pararlo con `/optc dh pausar` y volverlo a activar con `/optc dh reanudar`.

---

## 3. Controles cómodos y Zoom integrado

* **Zoom (`Z`):** Mantén pulsada la tecla **`Z`** para acercar la vista estilo OptiFine (si añades otro mod de zoom dedicado, este se desactiva solo).
* **Controles ordenados:** Al iniciar por primera vez se limpian únicamente las teclas de depuración que molestan o chocan, manteniendo intactos los controles de juego y los de mods como `Cobblemon`, `Create`, `JEI/EMI`, mapas o chat de voz.
* En **Opciones → Controles → Asignación de teclas**, tienes arriba el botón **`Controles: Solo esenciales` / `Controles: Ver todos`** para ocultar o ver las teclas sin asignar.
* Si en algún momento quieres volver a las teclas originales de fábrica, usa `/optc controles restaurar`.

---

## 4. Pregenerar el mundo sin romper nada

Si quieres dejar cargado un radio alrededor de tu base para explorar luego sin tirones (en Un jugador o siendo operador del servidor), ejecuta:

```text
/opt pregen 1500
```

Esto genera los chunks reales con Chunky mientras pausa temporalmente Distant Horizons para que no se pisen ni aparezcan agujeros en el horizonte, y vuelve a encender Distant Horizons al acabar. Puedes revisar cómo va en todo momento con `/opt status`, pausarlo con `/opt pause` o detenerlo con `/opt stop`.

---

## 5. Resumen rápido de comandos

* **En servidor / Un jugador:** `/opt pregen <radio>`, `/opt pause`, `/opt resume`, `/opt stop`, `/opt status`, `/opt limpiar`.
* **En tu cliente:** `/optc dh <bajo|medio|alto|pausar|reanudar>`, `/optc controles <limpiar|restaurar|ocultar on|ocultar off|estado>`, `/optc estado`.
