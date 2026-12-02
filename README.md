# Optimizacion NeoForge 1.21.1 (`server` + `cliente`)

## Idea general

Este proyecto nace con un objetivo simple: **optimizar tu Minecraft 1.21.1 (NeoForge) sin tener que estar buscando decenas de mods por internet, probando compatibilidades a ciegas ni peleándote con crashes y 200 teclas duplicadas en Controles**.

En lugar de complicarte, el mod se divide en dos piezas pensadas para funcionar juntas o por separado (`optimizacion-server` y `optimizacion-cliente`):
* **Ahorra tiempo y errores:** ya viene preparado para convivir sin conflictos con los mejores mods de rendimiento (`Sodium`, `Iris`, `Distant Horizons`, `Chunky`, `Lithium`, `FerriteCore`, `ModernFix`, etc.) y con mods grandes que añadas después (`Pixelmon`, `Cobblemon`, dimensiones, `Simple Voice Chat`, `Create`, etc.).
* **Arregla y unifica lo que suele romperse:** evita el crash de arranque entre `Distant Horizons + Chunky`, coordina la pregeneración con un comando simple (`/opt`), ofrece perfiles rápidos según tu PC (`/optc dh bajo|medio|alto`), añade **zoom clásico (`Z`)** y limpia la pantalla de **Controles** dejando solo lo indispensable.

> **¿Eres amigo y solo quieres instalar y jugar?** Lee primero la [Guía rápida para amigos](docs/GUIA_AMIGOS.md).  
> **¿Quieres entender cómo funciona o qué mods se excluyen automáticamente?** Mira [Arquitectura técnica](docs/ARQUITECTURA.md) y [Listas de exclusión](docs/EXCLUSIONES.md).

---

## Estructura del proyecto

| Módulo | Mod ID | Dónde se instala | Qué hace |
| :--- | :--- | :--- | :--- |
| **`optimizacion-server`** | `optimizacion_server` | Servidor dedicado *(opcional en Singleplayer)* | Coordina Chunky ↔ Distant Horizons, frena pregeneración por MSPT alto, optimiza ticks de mobs lejanos y añade `/opt`. |
| **`optimizacion-cliente`** | `optimizacion_cliente` | Cliente *(sirve para entrar al server y para jugar solo)* | Limpia teclas inútiles/en conflicto, simplifica el menú de Controles, añade presets `/optc dh`, limita FPS en segundo plano si falta Dynamic FPS y activa `/opt` en Singleplayer si no está `optimizacion-server`. |

---

## Lista de mods probada y compatibilidad

Estos dos mods están diseñados para convivir sin conflictos con los mods de optimización modernos de **NeoForge 1.21.1**:

| Mod | Versión revisada | Dónde va | Función principal |
| :--- | :--- | :--- | :--- |
| **Sodium** | `0.8.14-beta.3+mc1.21.1` | Solo Cliente | Motor de renderizado principal (FPS). *Requiere NeoForge ≥ 21.1.262.* |
| **Iris** | `1.8.14-beta.1+mc1.21.1` | Solo Cliente | Soporte de Shaders (compatible con Sodium 0.8). *(Nota: revisar si tu launcher exige versión estable para `1.21.1`).* |
| **ImmediatelyFast** | `1.6.15+1.21.1` | Solo Cliente | Optimiza texto, GUI y render inmediato. |
| **Dynamic FPS** | `3.11.4` | Solo Cliente | Reduce FPS/consumo cuando minimizas el juego. |
| **Borderless Window** | `1.7.5_1` | Solo Cliente | Ventana sin bordes *(opcional)*. |
| **EntityCulling** | `1.12.2-mc1.21.1` | Cliente *(seguro omitir en dedicado)* | Oculta entidades/bloques detrás de paredes. |
| **BadOptimizations** | `3.0.1` | Cliente / Ambos | Micro-optimizaciones de lógica de cliente (lightmap, cielo, etc.). |
| **Distant Horizons** | `3.3.3` | Servidor + Cliente | Horizonte lejano con LODs. |
| **Chunky** | `NeoForge-1.4.23` | Servidor + Cliente | Pregeneración de chunks reales sin tirones al explorar. |
| **Lithium** | `0.15.4+mc1.21.1` | Servidor + Cliente | Optimiza físicas, IA y ticks del juego. |
| **FerriteCore** | `7.0.3` | Servidor + Cliente | Reduce drásticamente el consumo de RAM. |
| **ModernFix** | `5.28.0+mc1.21.1` | Servidor + Cliente | Acelera arranque y corrige fugas/ineficiencias. |
| **AllTheLeaks** | `1.1.16` | Servidor + Cliente | Previene fugas de memoria en partidas largas. |
| **Clumps** | `19.0.0.1` | Servidor + Cliente | Agrupa orbes de experiencia para evitar lag en granjas. |
| **Fast Noise (`zfastnoise`)** | `1.0.13+1.21.1` | Servidor + Cliente | Acelera el cálculo de ruido de generación de mundo. *(Incompatible con Moonrise/AntiXray).* |
| **PacketFixer** | `3.3.1` | Servidor + Cliente | Evita errores de paquetes de red en modpacks grandes *(opcional)*. |

---

## Comandos simplificados

### 1. Puente seguro Chunky ↔ Distant Horizons + Comandos simples (`/opt`)
* **Corrección real de arranque DH + Chunky:** En NeoForge 1.21.1, `Distant Horizons 3.3.3` intenta enlazar `ChunkyProvider.get()` al cargar los primeros chunks del mundo antes de que `Chunky 1.4.23` termine de registrarse en `ServerStartingEvent`, provocando `IllegalStateException: Chunky is not loaded`. Ambos módulos incluyen un Mixin seguro (`DhChunkyStartupMixin`) que retrasa ese enlace hasta que Chunky está listo.

### Comandos de mundo y servidor (`/opt`)
Disponibles en servidor con `optimizacion-server`, y automáticamente en **Un jugador** con `optimizacion-cliente`:

* `/opt pregen <radio>` — Inicia Chunky centrado en ti (o en el spawn) en un radio de bloques y **pausa automáticamente** la generación distante conflictiva de Distant Horizons. Al finalizar, la restaura.
* `/opt pause` — Pausa la pregeneración y restaura Distant Horizons.
* `/opt resume` — Reanuda la pregeneración coordinada.
* `/opt stop` — Detiene por completo la tarea y restaura Distant Horizons.
* `/opt status` — Muestra TPS, MSPT, RAM usada/máxima, progreso de Chunky y estado de DH.
* `/opt limpiar` — Solicita limpieza de memoria libre en el servidor.

### Comandos de cliente (`/optc`)
* `/optc dh bajo` — Preset para **PC humilde** (distancia LOD 64, calidad baja, 1 hilo).
* `/optc dh medio` — Preset **equilibrado** (distancia LOD 128, calidad media, 2 hilos).
* `/optc dh alto` — Preset **alto** (distancia LOD 256, calidad alta, 4 hilos).
* `/optc dh pausar` / `/optc dh reanudar` — Pausa o reanuda la generación distante de DH.
* `/optc controles limpiar` — Desasigna teclas inútiles/debug y resuelve colisiones dejando lo indispensable.
* `/optc controles restaurar` — Devuelve todas las teclas a su valor por defecto.
* `/optc controles ocultar on|off` — Oculta o muestra teclas sin asignar dentro del menú de Controles.
* `/optc controles estado` — Resume cuántas teclas activas y desasignadas hay.
* `/optc estado` — Muestra qué mods de optimización compatibles están cargados.

---

### 2. Simplificación de Controles y Zoom integrado (`optimizacion-cliente`)

Al iniciar por primera vez con `optimizacion-cliente`:
1. **Zoom integrado (estilo OptiFine):** Mantén **`Z`** para hacer el zoom clásico de OptiFine (`4x` con cámara suavizada al instante; se desactiva automáticamente si instalas `Ok Zoomer`, `Zoomify`, `WI Zoom`, `Just Zoom` o `Logical Zoom`).
2. **Limpieza automática de teclas:** Conserva únicamente los controles indispensables y deja en **`Sin asignar`** todas las teclas secundarias o de debug de otros mods (como `F6/F7/F8` de DH, ModernFix, Dynamic FPS, EntityCulling o futuras colisiones).
3. **Menú de Controles limpio:** Añade el botón **`Controles: Solo esenciales`** / **`Controles: Ver todos`** en *Opciones → Controles → Asignación de teclas* (se desactiva automáticamente si instalas `Controlling`, `Amecs`, `Keybind Search`, `Keybind Finder` o `Keyset`).

#### Lista completa de teclas conservadas por defecto

| Grupo | Identificador interno (`KeyMapping`) | Tecla por defecto | Notas |
| :--- | :--- | :--- | :--- |
| **Zoom del mod** | `key.optimizacion_cliente.zoom` | **`Z`** | Zoom 4x estilo OptiFine con cámara suave. |
| **Movimiento** | `key.forward`, `key.back`, `key.left`, `key.right` | `W`, `S`, `A`, `D` | Movimiento básico. |
| **Acción movimiento** | `key.jump`, `key.sneak`, `key.sprint` | `Espacio`, `Shift`, `Ctrl` | Saltar, agacharse, correr. |
| **Combate / Uso** | `key.attack`, `key.use`, `key.pickItem` | `Clic Izq.`, `Clic Der.`, `Botón Central` | Picar/atacar, usar/poner bloque, copiar bloque. |
| **Inventario y barra** | `key.inventory`, `key.drop`, `key.swapOffhand`, `key.hotbar.1`–`9` | `E`, `Q`, `F`, `1`–`9` | Inventario, soltar ítem, mano secundaria y hotbar. |
| **Chat y vista** | `key.chat`, `key.command`, `key.playerlist`, `key.togglePerspective`, `key.fullscreen`, `key.screenshot` | `T`, `/`, `Tab`, `F5`, `F11`, `F2` | Chat, comandos, lista de jugadores, cámara, pantalla completa y captura. |
| **Iris (si está)** | `iris.keybind.toggleShaders`, `iris.keybind.shaderPackSelection` | `K`, `O` *(según Iris)* | Activar/desactivar shaders y selector. |
| **Voz (si está)** | `key.push_to_talk`, `key.mute_microphone`, `key.voice_chat` | Según Simple Voice Chat | Hablar, silenciar micro y menú de voz. |
| **Pokémon (si está)** | `key.cobblemon.*` (`throwpartypokemon`, `upshiftparty`, `downshiftparty`), `key.pixelmon.*` (`send_out`, `next_pokemon`, `prev_pokemon`) | Según Cobblemon / Pixelmon | Sacar Pokémon y rotar equipo. |

---

### 3. Cómo funciona el mod internamente (resumen rápido)

* **Sin chocar con otros mods de FPS/RAM:** No reescribe lo que ya hacen `Sodium`, `Lithium`, `FerriteCore`, `ModernFix` o `AllTheLeaks`. Actúa como capa coordinadora y cubre lo que falta (puente DH+Chunky, ahorro de mobs lejanos seguro para granjas/mods, limpieza de controles, presets y zoom).
* **Singleplayer y Servidor:**
  * En **servidor dedicado**, instala `optimizacion-server` + mods compartidos.
  * En **cliente**, instala `optimizacion-cliente` + mods de cliente/compartidos; si juegas **en solitario** sin `optimizacion-server`, `optimizacion-cliente` activa `/opt` y el puente Chunky+DH automáticamente.
  * Si tienes **ambos `.jar`** en `mods/` jugando solo, no se duplican ni chocan.

---

## Compatibilidad con mods grandes (Pixelmon, Cobblemon, Dimensiones, Chat de Voz)

Tanto `optimizacion-server` como `optimizacion-cliente` están diseñados para **no interferir con mods de contenido**:
- El ahorro de ticks de servidor solo afecta a mobs genéricos de Vanilla (`minecraft:*`); **nunca** toca entidades de `Pixelmon`, `Cobblemon`, jefes o NPCs de mods de dimensiones.
- El limpiador de Controles conserva automáticamente teclas clave si instalas **Simple Voice Chat** (`hablar` / `silenciar`) o **Pixelmon/Cobblemon** (`sacar/cambiar Pokémon`), además de poder restaurar o ver todo con un clic en Controles.

### Qué mods externos vigilar si metes Pixelmon o Dimensiones
Si añades mods muy pesados de criaturas o dimensiones nuevas, los que suelen ser más sensibles (para quitar o ajustar primero si algo falla) son:
1. **`zfastnoise`** — Si un mod de dimensiones usa generadores propios y da terreno raro o error al entrar, quita `zfastnoise`.
2. **`Lithium`** — Con Pixelmon/Cobblemon muy complejos, en algunos casos hay que desactivar su mixin de tracking/IA o quitarlo si aparece un crash de entidades.
3. **`ModernFix` + `Distant Horizons`** — En modpacks pesados, si el mundo se queda congelado cargando al ~51%, prueba quitar `ModernFix` o ajustar sus hilos.
4. **`EntityCulling`** — Si algún Pokémon/criatura grande parpadea o desaparece tras la hierba, añádelo a excepciones en la config de `EntityCulling` o quítalo.
5. **`Iris` (`1.8.14-beta.1`)** — Si el launcher da error de versión o un shader falla con dimensiones oscuras, usa versión estable o quita `Iris` si no necesitas shaders.

---

## Compilación desde el código fuente

Requiere **JDK 21** y **Gradle** (con conexión a internet la primera vez para descargar NeoForge `21.1.262`):

```bash
git clone <URL_DE_TU_REPO>
cd neoforge-optimizacion
./gradlew build
```

Los `.jar` generados aparecerán en:
* `optimizacion-server/build/libs/`
* `optimizacion-cliente/build/libs/`
