# Optimizacion NeoForge 1.21.1 (`Cliente` + `Server`)

## [⬇️ Descargar la última versión](https://github.com/Oscar1016/neoforge-optimizacion-1.21.1/releases/latest)
Dentro hay solo 2 archivos: `optimizacion-cliente-…jar` (para jugar) y `optimizacion-server-…jar` (para el servidor dedicado).

Mod **todo-en-uno (`Plug & Play`)** para **Minecraft 1.21.1 (NeoForge)** pensado para instalar un solo archivo en `mods/` y jugar al instante con el máximo rendimiento posible, tanto en vanilla como en modpacks grandes con `Cobblemon`, `Pixelmon`, `Create`, mods de dimensiones o chat de voz.

> **¿Solo quieres instalarlo y jugar?** Ve directo a la [Guía rápida para jugadores y amigos](docs/GUIA_AMIGOS.md).  
> **¿Quieres entender cómo se organiza por dentro o qué protege?** Mira [Cómo funciona internamente](docs/ARQUITECTURA.md) y [Compatibilidad y exclusiones](docs/EXCLUSIONES.md).

---

## Cómo funciona cada parte del mod

### 1. Paquete todo-en-uno inteligente (`1 archivo en mods/`)
En lugar de tener 20 o 30 archivos sueltos en tu carpeta `mods/`, el proyecto se divide en dos archivos independientes que ya llevan todo lo necesario dentro:
* **`optimizacion-cliente` (`Mods` del jugador / Un jugador):** Incluye dentro **17 mods clave** de rendimiento y calidad de vida:
  * **Gráficos y FPS:** `Sodium`, `Iris`, `ImmediatelyFast`, `EntityCulling`, `BadOptimizations`, `Dynamic FPS`, `Borderless Window` y `LambDynamicLights` (luz dinámica: la antorcha en la mano ilumina).
  * **Horizonte lejano:** `Distant Horizons`.
  * **Lógica, RAM, XP y red:** `Lithium`, `FerriteCore`, `ModernFix`, `AllTheLeaks`, `Clumps` y `PacketFixer`.
  * **Modelos y conexión:** `ModelFix` y `Fast IP Ping`.
  * Además oculta el aviso "Chat messages can't be verified" al entrar en servidores (solo el aviso, el chat no cambia; se puede desactivar con `ocultarAvisoChatNoVerificado` en la config).
* **`optimizacion-server` (Servidor dedicado):** Incluye únicamente los **8 mods seguros para servidor** (`Distant Horizons`, `Lithium`, `FerriteCore`, `ModernFix`, `AllTheLeaks`, `Clumps`, `PacketFixer` y `spark`), sin ningún mod gráfico de cliente.

**Detección automática sin duplicados:**
- Si ya tienes en `mods/` alguno de los mods incluidos (por ejemplo una versión propia de `Sodium`) o una alternativa incompatible (como `Embeddium` u `Oculus`), el cargador interno **omite automáticamente** su copia interna para evitar crashes por mod duplicado y respeta el mod que hayas puesto tú.
- Si alguien coloca por error el archivo de cliente dentro de un servidor dedicado, el mod **desactiva la parte gráfica** automáticamente y deja funcionando solo los parches y mods de servidor.
- **No incluye `zfastnoise`** de forma intencional porque rompe generadores de terreno en mods de dimensiones personalizadas.

### 2. Distant Horizons y Chunky
- **Chunky ya no viene incluido** en ninguno de los dos archivos. Si lo instalas aparte, el mod lo respeta y **corrige el crash de arranque** entre `Distant Horizons` y `Chunky` al cargar el mundo.
- **Pregeneración:** el comando `/opt pregen` es solo de servidor dedicado y se describe en la sección de comandos más abajo. En Un jugador, Distant Horizons genera la vista lejana solo.

### 3. Protección de granjas y mods externos en servidor
- **Granjas intactas:** Utiliza `Lithium` sin alterar las mecánicas vanilla de redstone, tolvas, pistones, cultivos o spawners, y `Clumps` para agrupar orbes de experiencia y evitar lag en granjas de XP.
- **Ahorro seguro en entidades lejanas:** Reduce ticks innecesarios únicamente en mobs comunes de Minecraft vanilla inactivos lejos de cualquier jugador (a más de 64 bloques), protegiendo siempre:
  - Todos los jugadores, aldeanos, vendedores, golems de hierro/nieve, abejas, allays, shulkers, ranas, tortugas, armadillos, mascotas, jefes y mobs de raids.
  - Mobs cayendo en trampas, flotando en corrientes de agua/burbujas, en lava/fuego, usando portales, recibiendo daño, con nombre/etiqueta, en cría o crecimiento, o fijando un objetivo.
  - Todas las entidades de mods externos (`Cobblemon`, `Pixelmon`, `Create`, mods de dimensiones, jefes añadidos, etc.).
  - Si ya tienes otro gestor de ticks instalado (como `ServerCore` o similar), esta optimización se apaga sola para no duplicar trabajo.

### 4. Gráficos fluidos, Distant Horizons, Zoom y Controles limpios
- **Panel de optimización (tecla `º`):** tres filas de botones; la opción activa de cada fila sale en **verde** con una marca ✔ y todos los botones tienen un tooltip. **Gráficos:** Ligero · Equilibrado · Bonito · Ultra · **Auto**. **Luz dinámica** (solo si LambDynamicLights está cargado): Apagada · Rápida · Normal · Bonita. **Vista lejana** (Distant Horizons): Apagada · Corta · Media · Larga (cuestan FPS). Debajo, la lista de ajustes de cada mod.
- **Zoom clásico (`Z`):** Mantiene el zoom `4x` con cámara suave estilo OptiFine; si instalas un mod de zoom dedicado (`Zoomify`, `Ok Zoomer`, `WI Zoom`, etc.), el zoom integrado se desactiva solo.
- **Controles sin molestias:** Al arrancar por primera vez limpia únicamente teclas de depuración que nadie usa y resuelve colisiones, **conservando intactos** los controles de tus mods (`Cobblemon`, `Create`, `JEI/EMI/REI`, minimapas, chat de voz, `Iris`, etc.). Además añade un botón rápido en *Opciones → Controles → Asignación de teclas* para ocultar o mostrar las teclas sin asignar.
- **Ahorro al minimizar:** Reduce el consumo cuando el juego está en segundo plano mediante `Dynamic FPS` (o con su propio limitador de respaldo si quitas `Dynamic FPS`).

### 5. Ajuste automático
- **Primer arranque:** elige solo el **preset de gráficos** que aguanta tu gráfica (Ligero, Equilibrado, Bonito o Ultra: calidad, distancia, nubes, partículas, mipmaps…), activa la luz dinámica del preset y deja la vista lejana (Distant Horizons) **apagada** para el máximo de FPS. El panel `º` te deja cambiarlo todo con un clic.
- **Cambio de gráfica:** si cambias de gráfica (p. ej. de la integrada a la dedicada), recalcula la recomendación y vuelve a aplicar el preset salvo que lo hayas elegido tú a mano (en ese caso solo te avisa); no activa la vista lejana solo.
- **Tu configuración manda:** no toca nada si ya configuraste Distant Horizons a mano.
- **En servidor:** ajusta los hilos de Distant Horizons al procesador.

---

## Todos los comandos y para qué sirven

### Comandos de mundo y servidor (`/opt`)
`/opt pregen` y `/opt stop` funcionan solo en **servidor dedicado** (con permisos de operador). En **Un jugador** solo existe `/opt status`, porque Distant Horizons genera la vista lejana solo mientras juegas:

| Comando | Para qué sirve |
| :--- | :--- |
| `/opt pregen <radio>` | Pregenera solo la vista lejana alrededor de tu posición (radio en bloques entre `128` y `30000`). No guarda chunks reales ni mobs. |
| `/opt pregen <radio> reales` | Pregenera también los chunks reales (se guardan en el mundo). Es más lento. |
| `/opt stop` | Detiene la pregeneración en curso. |
| `/opt status` | Muestra el rendimiento actual (`TPS`, `MSPT`, RAM usada/máxima) y el progreso de la pregeneración de Distant Horizons. |

### Comandos de cliente (`/optc`)
Disponibles siempre para cada jugador en su propio cliente:

| Comando | Para qué sirve |
| :--- | :--- |
| `/optc controles limpiar` | Ejecuta una limpieza más profunda de teclas secundarias dejando lo esencial y los mods protegidos. |
| `/optc controles restaurar` | Devuelve todas las teclas a su configuración por defecto original. |
| `/optc controles ocultar on` | Oculta las teclas sin asignar dentro de la pantalla de Controles para ver el menú limpio. |
| `/optc controles ocultar off` | Vuelve a mostrar todas las teclas en el menú de Controles. |
| `/optc controles estado` | Indica cuántas teclas están activas, cuántas sin asignar y cómo está configurado el menú. |
| `/optc estado` | Muestra la lista de mods de optimización compatibles detectados y activos en tu juego. |

### Panel de optimización (tecla `º`)
Pulsa `º` para abrir el panel: arriba ves tu gráfica y el preset recomendado; elige **Gráficos** (Ligero · Equilibrado · Bonito · Ultra · **Auto**, que vuelve a todo automático), **Luz dinámica** (si está LambDynamicLights) y **Vista lejana** de Distant Horizons (Apagada · Corta · Media · Larga). La opción activa se marca en verde con ✔; abajo accedes a los ajustes de cada mod.

---

## Instalación rápida

1. Usa **Minecraft 1.21.1** con **NeoForge 21.1.262 o superior**.
2. Mete en la carpeta `mods/`:
   * **Jugadores / Un jugador:** solo `optimizacion-cliente-1.2.0.jar`.
   * **Servidor dedicado:** solo `optimizacion-server-1.2.0.jar`.
3. Asigna **entre 4 GB y 6 GB de RAM** (o más solo si juegas un modpack gigante).
4. Entra al mundo. Pulsa `º` para abrir el panel si quieres cambiar la calidad (no hace falta: la vista lejana viene apagada para máximo FPS).

---

## Mods descartados a propósito

Se probaron o valoraron y se dejaron fuera para no arriesgar compatibilidad ni estabilidad:
* **Chunky:** provoca huecos con Distant Horizons.
* **Sodium Extra:** exige exactamente Sodium 0.8.13; el paquete lleva 0.8.14, así que daría crash.
* **Noisium:** toca la generación de terreno; sin pruebas con Distant Horizons 3.3.3.
* **FastWorkbench / FastFurnace:** necesitan la librería Placebo en cliente y servidor; FastFurnace está en beta.
* **No Chat Reports:** cambia la firma del chat y puede bloquearlo en servidores que la exigen (por eso solo se oculta el aviso).
* **Ksyxis / Alternate Current / ServerCore / Let Me Despawn / AI Improvements:** cambian granjas, redstone, spawns o IA de mobs.
* **C2ME / Moonrise / ScalableLux:** en alfa o beta.
