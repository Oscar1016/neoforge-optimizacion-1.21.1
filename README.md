# Optimizacion NeoForge 1.21.1 (`server` + `cliente`)

Suite ligera de **dos mods independientes para Minecraft 1.21.1 (NeoForge `>= 21.1.262`)** diseñada para optimizar tanto servidores como partidas en solitario, coordinar **Chunky + Distant Horizons** sin romper los LODs y simplificar al máximo los comandos y la pantalla de **Controles**.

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

## Simplificación automática de Controles

Al iniciar por primera vez con `optimizacion-cliente`:
1. Conserva únicamente los controles esenciales (movimiento, inventario, combate, barra `1-9`, chat, perspectiva, captura y, si usas Iris, las teclas de shaders).
2. Deja en **`Sin asignar`** las teclas secundarias o de depuración que añaden los mods (como teclas de debug de Distant Horizons `F6/F7/F8`, ModernFix, Dynamic FPS, EntityCulling, etc.) y resuelve cualquier choque de teclas.
3. Añade un botón arriba a la derecha en **Opciones → Controles → Asignación de teclas**: **`Controles: Solo esenciales`** / **`Controles: Ver todos`** para que no tengas que buscar entre 200 teclas nunca más.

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
