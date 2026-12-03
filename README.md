# Optimizacion NeoForge 1.21.1 (`Cliente` + `Server`)

Mod **todo-en-uno (`Plug & Play`)** para **Minecraft 1.21.1 (NeoForge)** pensado para instalar un solo archivo en `mods/` y jugar al instante con el máximo rendimiento posible, tanto en vanilla como en modpacks grandes con `Cobblemon`, `Pixelmon`, `Create`, mods de dimensiones o chat de voz.

> **¿Solo quieres instalarlo y jugar?** Ve directo a la [Guía rápida para jugadores y amigos](docs/GUIA_AMIGOS.md).  
> **¿Quieres entender cómo se organiza por dentro o qué protege?** Mira [Cómo funciona internamente](docs/ARQUITECTURA.md) y [Compatibilidad y exclusiones](docs/EXCLUSIONES.md).

---

## Cómo funciona cada parte del mod

### 1. Paquete todo-en-uno inteligente (`1 archivo en mods/`)
En lugar de tener 20 o 30 archivos sueltos en tu carpeta `mods/`, el proyecto se divide en dos archivos independientes que ya llevan todo lo necesario dentro:
* **`optimizacion-cliente` (`Mods` del jugador / Un jugador):** Incluye dentro **15 mods clave** de rendimiento y calidad de vida:
  * **Gráficos y FPS:** `Sodium`, `Iris`, `ImmediatelyFast`, `EntityCulling`, `BadOptimizations`, `Dynamic FPS` y `Borderless Window`.
  * **Horizonte lejano y pregeneración:** `Distant Horizons` y `Chunky`.
  * **Lógica, RAM, XP y red:** `Lithium`, `FerriteCore`, `ModernFix`, `AllTheLeaks`, `Clumps` y `PacketFixer`.
* **`optimizacion-server` (Servidor dedicado):** Incluye únicamente los **8 mods seguros para servidor** (`Distant Horizons`, `Chunky`, `Lithium`, `FerriteCore`, `ModernFix`, `AllTheLeaks`, `Clumps` y `PacketFixer`), sin ningún mod gráfico de cliente.

**Detección automática sin duplicados:**
- Si ya tienes en `mods/` alguno de los mods incluidos (por ejemplo una versión propia de `Sodium` o `Chunky`) o una alternativa incompatible (como `Embeddium` u `Oculus`), el cargador interno **omite automáticamente** su copia interna para evitar crashes por mod duplicado y respeta el mod que hayas puesto tú.
- Si alguien coloca por error el archivo de cliente dentro de un servidor dedicado, el mod **desactiva la parte gráfica** automáticamente y deja funcionando solo los parches y mods de servidor.
- **No incluye `zfastnoise`** de forma intencional porque rompe generadores de terreno en mods de dimensiones personalizadas.

### 2. Coordinación automática Chunky ↔ Distant Horizons
- **Arranque sin crashes:** Corrige el fallo clásico entre `Distant Horizons` y `Chunky` al cargar el mundo cuando ambos están juntos.
- **Cero conflictos al pregenerar:** Cuando inicias una pregeneración con `/opt pregen` (o directamente con `/chunky start`), el mod **pausa automáticamente** la generación distante de Distant Horizons para que no compitan por la CPU ni dejen huecos, vigila los `MSPT` del servidor para frenar momentáneamente si la carga sube demasiado y **reanuda Distant Horizons** automáticamente al terminar.

### 3. Protección de granjas y mods externos en servidor
- **Granjas intactas:** Utiliza `Lithium` sin alterar las mecánicas vanilla de redstone, tolvas, pistones, cultivos o spawners, y `Clumps` para agrupar orbes de experiencia y evitar lag en granjas de XP.
- **Ahorro seguro en entidades lejanas:** Reduce ticks innecesarios únicamente en mobs comunes de Minecraft vanilla inactivos lejos de cualquier jugador (a más de 64 bloques), protegiendo siempre:
  - Todos los jugadores, aldeanos, vendedores, golems de hierro/nieve, abejas, allays, shulkers, ranas, tortugas, armadillos, mascotas, jefes y mobs de raids.
  - Mobs cayendo en trampas, flotando en corrientes de agua/burbujas, en lava/fuego, usando portales, recibiendo daño, con nombre/etiqueta, en cría o crecimiento, o fijando un objetivo.
  - Todas las entidades de mods externos (`Cobblemon`, `Pixelmon`, `Create`, mods de dimensiones, jefes añadidos, etc.).
  - Si ya tienes otro gestor de ticks instalado (como `ServerCore` o similar), esta optimización se apaga sola para no duplicar trabajo.

### 4. Gráficos fluidos, Perfiles DH, Zoom y Controles limpios
- **Perfiles rápidos de Distant Horizons (`/optc dh`):** Ajusta distancia y calidad en un segundo según la potencia de tu PC (`bajo`, `medio`, `alto`) o pausa/reanuda la generación distante sin perderte entre decenas de menús.
- **Zoom clásico (`Z`):** Mantiene el zoom `4x` con cámara suave estilo OptiFine; si instalas un mod de zoom dedicado (`Zoomify`, `Ok Zoomer`, `WI Zoom`, etc.), el zoom integrado se desactiva solo.
- **Controles sin molestias:** Al arrancar por primera vez limpia únicamente teclas de depuración que nadie usa y resuelve colisiones, **conservando intactos** los controles de tus mods (`Cobblemon`, `Create`, `JEI/EMI/REI`, minimapas, chat de voz, `Iris`, etc.). Además añade un botón rápido en *Opciones → Controles → Asignación de teclas* para ocultar o mostrar las teclas sin asignar.
- **Ahorro al minimizar:** Reduce el consumo cuando el juego está en segundo plano mediante `Dynamic FPS` (o con su propio limitador de respaldo si quitas `Dynamic FPS`).

---

## Todos los comandos y para qué sirven

### Comandos de mundo y servidor (`/opt`)
Funcionan en **servidor dedicado** (con permisos de operador) y automáticamente en **Un jugador** (para el dueño del mundo):

| Comando | Para qué sirve |
| :--- | :--- |
| `/opt pregen <radio>` | Pregenera el mundo con Chunky alrededor de tu posición (radio en bloques entre `128` y `30000`) y pausa automáticamente Distant Horizons hasta acabar. |
| `/opt pause` | Pausa la pregeneración en curso y reactiva Distant Horizons mientras tanto. |
| `/opt resume` | Reanuda una pregeneración pausada volviendo a pausar Distant Horizons. |
| `/opt stop` | Detiene por completo la pregeneración y restaura Distant Horizons. |
| `/opt status` | Muestra el rendimiento actual (`TPS`, `MSPT`, RAM usada/máxima), progreso de pregeneración y estado de Distant Horizons. |
| `/opt limpiar` | Solicita una limpieza de memoria libre para liberar RAM disponible al instante. |

### Comandos de cliente (`/optc`)
Disponibles siempre para cada jugador en su propio cliente:

| Comando | Para qué sirve |
| :--- | :--- |
| `/optc dh bajo` | Aplica el perfil ligero de Distant Horizons (distancia corta y 1 hilo, ideal para PCs modestos). |
| `/optc dh medio` | Aplica el perfil equilibrado de Distant Horizons (buena distancia y 2 hilos). |
| `/optc dh alto` | Aplica el perfil alto de Distant Horizons (máxima distancia y detalle, para PCs potentes). |
| `/optc dh pausar` | Pausa manualmente la generación de terreno lejano en Distant Horizons dentro de tu cliente. |
| `/optc dh reanudar` | Vuelve a activar la generación de terreno lejano en Distant Horizons. |
| `/optc controles limpiar` | Ejecuta una limpieza más profunda de teclas secundarias dejando lo esencial y los mods protegidos. |
| `/optc controles restaurar` | Devuelve todas las teclas a su configuración por defecto original. |
| `/optc controles ocultar on` | Oculta las teclas sin asignar dentro de la pantalla de Controles para ver el menú limpio. |
| `/optc controles ocultar off` | Vuelve a mostrar todas las teclas en el menú de Controles. |
| `/optc controles estado` | Indica cuántas teclas están activas, cuántas sin asignar y cómo está configurado el menú. |
| `/optc estado` | Muestra la lista de mods de optimización compatibles detectados y activos en tu juego. |

---

## Instalación rápida

1. Usa **Minecraft 1.21.1** con **NeoForge 21.1.262 o superior**.
2. Mete en la carpeta `mods/`:
   * **Jugadores / Un jugador:** solo `optimizacion-cliente-1.0.0.jar`.
   * **Servidor dedicado:** solo `optimizacion-server-1.0.0.jar`.
3. Asigna **entre 4 GB y 6 GB de RAM** (o más solo si juegas un modpack gigante).
4. Entra al mundo y, si quieres ajustar la vista lejana a tu PC en 2 segundos, escribe `/optc dh bajo`, `/optc dh medio` o `/optc dh alto`.
