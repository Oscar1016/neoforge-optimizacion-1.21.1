# Diseño: Distant Horizons sin Chunky + configuración automática por hardware

Fecha: 2026-12-03 · Estado: borrador para aprobación

## 1. Intención (el porqué)

El mod se vende como "plug and play de optimización", pero hoy **empeora el rendimiento**:

| Prueba del usuario (portátil i5-1334U, gráfica integrada Intel UHD) | FPS |
|---|---|
| Cliente sin el mod, mundo local | 70–90 |
| Cliente sin el mod, servidor de la NAS | 170–250 |
| Cliente con el mod, mundo local | 40–50 |
| Cliente con el mod, servidor de la NAS | 40–50 |

Además, en el servidor (NAS UGREEN DXP2800, Intel N100, 8 GB para Minecraft) la vista lejana se ve mal (huecos, terreno a medias) y Chunky + DH "se buguea" aunque se optimicen.

El usuario quiere: **instalar un solo jar y que funcione bien sin tocar nada**, ver muy lejos, y que el servidor pueda tener el mundo pre-generado para no atascarse al moverse rápido.

### Diagnóstico (evidencia)
- Los FPS son iguales en local y en servidor (40–50) ⇒ el cuello es **renderizado en GPU**, no generación.
- Sin el mod no hay DH en el cliente ⇒ no se dibujan LODs ⇒ 170–250 FPS. El coste es DH.
- `DistantHorizons.toml` del usuario usa los valores por defecto de DH, pensados para gráficas dedicadas: `lodChunkRenderDistanceRadius = 256` (~4 km), `maxHorizontalResolution = BLOCK`, `enableSsao = true`, `enableAntiAliasing = true`, `vanillaFadeMode = DOUBLE_PASS`, `transparency = COMPLETE`, `lodBiomeBlending = 3`, `numberOfThreads = 6`; más distancia vanilla 12. Inasumible en una iGPU.
- Chunky + DH a la vez: la wiki oficial de DH avisa que deja huecos y recomienda su propio `/dh pregen`. Nuestro puente actual apaga/enciende la generación de DH mientras Chunky trabaja: evita el choque pero deja los LODs sin hacer.
- DH 3.3.3 (el que empaquetamos) incluye `PregenCommand`/`PregenManager`: `/dh pregen start|stop|status <dim> <x> <z> <radio en chunks>`. Con `chunkGeneratorMode = FEATURES` genera solo LODs (no guarda chunks, no hay mobs); con `INTERNAL_SERVER` además guarda chunks reales en las regiones (sustituye a Chunky).

## 2. Objetivos
1. **Con el mod, nunca peor que sin él**: en el portátil del usuario, ≥ 60 FPS estables en mundo local y en servidor con DH activo (objetivo orientativo; la verificación final la hace el usuario en su PC).
2. **Configuración automática al primer arranque** según el hardware, sin que el jugador lea nada.
3. **Respetar al jugador**: lo que cambie a mano después no se vuelve a pisar.
4. **Vista lejana coherente en servidor**: quitar Chunky; pregeneración con el pregenerador de DH envuelta en `/opt pregen`.
5. Tests compilando y pasando (hoy no compilan: faltan stubs de DH en `src/test`).

## 3. No-objetivos
- Escribir un sistema LOD propio o cambiar a Voxy.
- Ajuste dinámico de calidad según FPS en tiempo real (posible fase 2).
- Refactor general de la duplicación cliente/servidor (solo se elimina lo que sobra al quitar Chunky).
- Cambiar shaders, packs de recursos u opciones no relacionadas con rendimiento.

## 4. Anti-objetivos (sería un fracaso aunque "funcione")
- Que el jugador no pueda cambiar los ajustes de DH desde su menú (p. ej. usar `setApiValue`, que bloquea la opción en la UI).
- Sobrescribir en cada arranque lo que el jugador ajustó.
- Romper mundos o datos LOD existentes, o generar chunks reales sin que nadie lo pida.
- Que el servidor deje de ir fluido mientras se juega por culpa de la pregeneración.

## 5. Restricciones
- NeoForge 1.21.1, Java 21. DH solo por reflexión (sin dependencia en compilación), como el resto del proyecto.
- Debe funcionar igual si el jugador trae su propio DH en `mods/` (el locator omite el nuestro): los nombres de clase/campo se resuelven por reflexión y si algo falla se registra en `debug` y no se toca nada.
- Servidor: CPU débil (N100, 4 núcleos), 8 GB.

## 6. Enfoques considerados
| Enfoque | Pros | Contras | Decisión |
|---|---|---|---|
| **A. Ajuste único al primer arranque escribiendo la config real de DH** (`ConfigEntry.set`, se guarda en el toml) por niveles de hardware | Persistente, visible y editable en el menú de DH, sencillo | Si el hardware cambia hay que detectarlo | **Elegido** |
| B. Forzar valores en cada arranque vía API (`setApiValue`) | Siempre "correcto" | Bloquea la opción en la UI de DH; viola anti-objetivo | Descartado |
| C. Ajuste dinámico por FPS medidos | Se adapta a cada escena | Complejo, oscila, difícil de probar | Fase 2 |

Para el servidor: el usuario eligió **"solo DH, sin Chunky"** frente a Voxy (port no oficial, beta).

## 7. Diseño

### 7.1 Cliente — configuración automática (`optimizacion-cliente`)
**Cuándo**: en el primer arranque con esta versión del mod (marca en nuestra config, p. ej. `autoConfigVersion` + `huellaHardware`). Se vuelve a aplicar solo si cambia la huella de hardware (renderer GL distinto) o si el jugador lo pide con `/optc auto`.

**Detección de nivel** (con el contexto GL ya creado, en el hilo de render):
- `GL_RENDERER`/`GL_VENDOR`. VRAM con `GL_NVX_gpu_memory_info` (NVIDIA) o `GL_ATI_meminfo` (AMD) si existen.
- **BAJO**: gráficas integradas (Intel HD/UHD/Iris, AMD "Radeon(TM) Graphics"/Vega APU), o VRAM < 3 GB, o detección fallida.
- **MEDIO**: dedicada con 3–7 GB.
- **ALTO**: dedicada con ≥ 8 GB.
- También se lee nº de núcleos (`Runtime.availableProcessors`) para los hilos de DH.

**Qué se ajusta** (escribiendo la config real de DH con `ConfigEntry.set`, que guarda en `DistantHorizons.toml`; y opciones vanilla con `Options`):

| Ajuste | BAJO | MEDIO | ALTO |
|---|---|---|---|
| DH `qualityPresetSetting` | LOW | MEDIUM | HIGH |
| DH `lodChunkRenderDistanceRadius` | 64 | 128 | 256 |
| DH `threadPresetSetting` | LOW_IMPACT | BALANCED | BALANCED |
| Distancia vanilla (solo si es mayor) | 8 | 10 | 12 |
| Distancia de simulación (solo si es mayor) | 8 | 10 | 12 |

SSAO, antialiasing y `vanillaFadeMode` los decide el preset de calidad de DH (DH los reaplica al cambiar de preset, por eso no se escriben a mano).

Los valores exactos que fija cada `qualityPreset` de DH los aplica DH; nosotros solo sobrescribimos lo de la tabla. Las cifras son el punto de partida y se calibran con las pruebas del usuario (ver §9).

**Mensaje**: un único aviso en el chat al entrar al primer mundo tras aplicar: "Calidad ajustada a tu PC (nivel BAJO). Cambiar: /optc dh bajo|medio|alto". Sin manuales.

**`/optc dh bajo|medio|alto`**: se reescribe para usar la misma tabla (hoy usa la API `setValue`, que deja valores bloqueados) y para que sus valores coincidan con los del auto-ajuste.

**Respeto al jugador**: tras aplicar, guardamos la huella; no volvemos a tocar nada salvo cambio de hardware o `/optc auto`. Si el jugador trajo su propio `DistantHorizons.toml` con valores distintos a los por defecto de DH en `lodChunkRenderDistanceRadius`, no se aplica el auto-ajuste de DH (se asume configuración deliberada) y se registra en el log.

### 7.2 Servidor — DH sin Chunky (`optimizacion-server` y puente local del cliente)
- **Quitar Chunky del paquete** de ambos jars (`build.gradle`, locators). Si el jugador instala Chunky por su cuenta, se respeta: el mixin `DhChunkyStartupMixin` se mantiene (solo se activa con DH + Chunky presentes) y no hay coordinación automática.
- **Eliminar** el puente Chunky↔DH (`ChunkyDhBridge` y la parte Chunky de `LocalSingleplayerBridge`), la regulación por MSPT propia (DH ya trae `limitIfServerUnhealthy`) y sus opciones de config.
- **`/opt pregen <radioBloques>`**: lanza `/dh pregen start <dimension> <x> <z> <radioBloques/16>` en la dimensión y posición del que ejecuta (o el spawn desde consola), con `FEATURES` (solo LODs). Rango 128–30000 bloques como hoy.
- **`/opt pregen <radioBloques> reales`**: igual, pero pone temporalmente `chunkGeneratorMode = INTERNAL_SERVER` para que también se guarden chunks reales (reemplaza a Chunky); al terminar/parar se restaura el valor previo, también si el servidor se apaga.
- **`/opt stop`** → `/dh pregen stop`; **`/opt status`** → TPS/MSPT/RAM + estado de `/dh pregen status`. `/opt pause`/`resume` se eliminan si DH no los soporta (se documenta).
- Mientras hay pregeneración y no hay jugadores conectados, `threadPresetSetting` puede subirse a AGGRESSIVE y volver al valor previo cuando entra un jugador o termina (decisión del builder si DH lo permite sin reinicio).
- **Ajuste del servidor al primer arranque** (misma mecánica de marca): `threadPresetSetting` según núcleos (≤ 4 núcleos ⇒ LOW_IMPACT), `limitIfServerUnhealthy = true`, `generatorPlan` sin cambiar (SURFACE_THEN_CHUNKS).
- `/opt limpiar` (System.gc en el hilo principal) se elimina.

### 7.3 Tests
- Añadir los stubs que faltan en `src/test` (`IDhApiConfig`, `IDhApiConfigValue`, `IDhApiWorldGenerationConfig`, `core.config.Config`, y los que necesite el nuevo código) para que compilen.
- Tests de la lógica pura: elección de nivel a partir de (renderer, VRAM, núcleos); "no reaplicar si ya aplicado y misma huella"; construcción del comando `/dh pregen`; restauración de `chunkGeneratorMode`.
- Eliminar los tests del puente Chunky.

### 7.4 Documentación
README, `docs/ARQUITECTURA.md`, `docs/EXCLUSIONES.md`, `docs/GUIA_AMIGOS.md`: quitar Chunky, explicar el auto-ajuste en una línea y los nuevos `/opt pregen`.

## 8. Lo que decide el builder
- Hilo y evento exactos para detectar la GPU y aplicar (p. ej. primer `ClientTickEvent`/`ScreenEvent` con contexto GL), siempre después de que DH haya cargado su config.
- Cómo invocar `/dh pregen` (despachar el comando con una fuente con permisos vs. reflexión sobre `PregenManager`); preferible el comando por estabilidad entre versiones.
- Nombres de las nuevas claves de config y textos de mensajes (español, mismo estilo).

## 8b. Decisiones tomadas tras la revisión (decisiones del diseñador, revisables)
1. **Servidor, cuándo se ajusta**: DH carga su config al iniciar el mod, antes de que arranque el servidor. El ajuste del servidor se aplica en `ServerStartedEvent` con `ConfigEntry.set` (persiste en el toml del servidor), con la misma marca de "ya aplicado" en `ServerOptConfig`. En servidor no hay GL ni `Options`: solo hilos (`threadPresetSetting` por núcleos) y `limitIfServerUnhealthy`.
2. **Un jugador**: el puente local del cliente también pierde Chunky. `/opt pregen`, `/opt pregen ... reales`, `/opt stop` y `/opt status` se mantienen en Un jugador apuntando a `/dh pregen`, con la misma lógica que el servidor (sigue activándose solo si no está `optimizacion_server`). `LocalSingleplayerBridgeTest` se reescribe para la nueva lógica.
3. **Pregen no disponible o fallo**: si no existe `/dh pregen` (DH ausente o versión sin `PregenCommand`), `/opt pregen` responde con un error claro en el chat ("Tu Distant Horizons no tiene pregeneración; actualízalo") y no cambia nada. **Detectar el final**: `PregenManager` (DH 3.3.3) expone `getRunningPregen()` → `CompletableFuture<Void>`; se engancha `whenComplete` por reflexión para restaurar `chunkGeneratorMode`. Respaldo: `/opt stop` y `ServerStoppingEvent` también restauran. **Persistencia ante crash**: antes de poner `INTERNAL_SERVER` se guarda el valor previo en `ServerOptConfig` (`modoGeneracionPrevio`); al arrancar el servidor, si existe, se restaura y se borra.
4. **Niveles de hardware**: lista cerrada de patrones sobre `GL_RENDERER` (sin distinguir mayúsculas). Integrada ⇒ BAJO: `intel(r) (uhd|hd|iris)`, `radeon(tm) graphics`, `radeon vega`, `radeon 6[0-9]0m|7[0-9]0m|8[0-9]0m`, `mesa intel`, `llvmpipe`. `intel arc` = dedicada. Si no hay extensión de VRAM: dedicada NVIDIA/AMD conocida ⇒ MEDIO; resto ⇒ BAJO. **Prioridad FPS sobre distancia**: si con BAJO no se alcanzan 60 FPS en las pruebas, se puede bajar a radio 32 y calidad MINIMUM; nunca se desactiva DH automáticamente.
5. **Respeto al jugador / cuándo aplicar**: se aplica si no existe nuestra marca **y** los ajustes clave de DH (`lodChunkRenderDistanceRadius`, `qualityPresetSetting`, `threadPresetSetting`) están en sus valores por defecto (se compara con `getDefaultValue()`), o si DH aún no había generado su toml. El usuario actual (256 = por defecto) recibe el ajuste. Si alguno de esos tres fue cambiado a mano, no se toca DH (sí la marca) y se registra en el log.
6. **`/opt pause` y `/opt resume`**: DH 3.3.3 solo tiene `start`, `stop` y `status` ⇒ se eliminan.
7. **Config antigua**: las claves eliminadas del puente/MSPT se ignoran; NeoForge corrige el archivo solo al cargarlo. Sin migración.

## 8c. Cambios tras la aprobación del usuario (2026-12-03)
El usuario aprueba con una condición: **"imaginemos un portátil aún peor que este: tiene que ir mejor que si no tuviese este mod"**. Las pruebas en su portátil son el caso medio-bajo, no el peor. Con esa regla, el único coste real del mod (renderizar DH) no puede quedar activo si ese PC no puede pagarlo. Esto sustituye a la decisión 4 de §8b ("nunca se desactiva DH automáticamente") y adelanta el ajuste dinámico, que estaba en los no-objetivos, en una versión limitada que solo baja de nivel.

1. **Nuevo nivel MÍNIMO** (por debajo de BAJO): gráficas integradas antiguas (`intel(r) hd graphics` sin UHD/Iris, p. ej. HD 4000/520/620; `llvmpipe`/render por software), **o** ≤ 4 hilos de CPU, **o** heap máximo de Java < 3 GB. En este nivel el **renderizado y la generación de DH en el cliente se desactivan** (`quickEnableRendering = false`, `generatorPlan = DISABLED` en el cliente), con distancia vanilla 6 y simulación 6 (solo si son mayores). El jugador conserva todo lo demás del paquete (Sodium, etc.), que solo suma FPS. Mensaje: "Tu PC va justo: vista lejana desactivada para ganar FPS. Actívala con /optc dh bajo".
2. **Red de seguridad: bajada automática de nivel.** Tras un auto-ajuste, el cliente entra en "calibración":
   - Mide los FPS medios en ventanas de 30 s, solo con la ventana enfocada, dentro de un mundo, sin menú abierto y después de los primeros 60 s tras entrar (carga inicial).
   - Objetivo = `min(60, limite de FPS del jugador - 5)`. Si una ventana queda por debajo del 85 % del objetivo, baja un nivel (ALTO→MEDIO→BAJO→MÍNIMO), aplica, guarda y avisa una vez en el chat.
   - **Solo baja, nunca sube** (no oscila). Termina cuando hay 2 ventanas seguidas sobre el objetivo o se llega a MÍNIMO. Se detiene para siempre si el jugador elige nivel a mano (`/optc dh ...`) o cambia los ajustes clave de DH.
   - Coste: un contador por frame, sin asignaciones (camino caliente).
3. La tabla de §7.1 queda: MÍNIMO (DH apagado) · BAJO (64, LOW) · MEDIO (128, MEDIUM) · ALTO (256, HIGH). Los umbrales de detección dudosos caen al nivel **inferior**: mejor empezar bajo y no subir que empezar alto.
4. Tests añadidos: selección de MÍNIMO por cada criterio; lógica de calibración (baja con ventanas lentas, se detiene con 2 buenas, no sube, respeta el límite de FPS del jugador y la elección manual).
5. Verificación añadida (§9): en el portátil del usuario, simular el peor caso forzando MÍNIMO (`/optc dh minimo`) y comprobar FPS ≥ sin mod.

## 8d. Panel en vez de comandos (petición del usuario, 2026-12-03)
"Que los comandos de cambiar gráficos no sean comandos sino un botón `º` que abra un panel y desde ahí se puedan configurar todos los mods."
- Tecla nueva `key.optimizacion_cliente.panel`, por defecto la tecla `º` del teclado español (posición GLFW `GLFW_KEY_GRAVE_ACCENT`), categoría del mod, incluida en las teclas esenciales. Solo abre si no hay otra pantalla abierta.
- **Panel "Optimizacion"** (`Screen` propia, textos en `lang/es_es.json` y `en_us.json`):
  - Arriba: "Calidad" con botones Minimo · Bajo · Medio · Alto · Auto, y una línea "Nivel actual: X (automatico|elegido por ti)". Pulsar un nivel hace lo mismo que el antiguo `/optc dh <nivel>` (nivel manual, detiene la calibración); "Auto" vuelve a detectar.
  - Debajo: "Ajustes de cada mod": lista con scroll, un botón por cada mod cargado que tenga pantalla de configuración (extensión `IConfigScreenFactory` de NeoForge). Primero los incluidos en el paquete (Sodium, Iris, Distant Horizons, Dynamic FPS, EntityCulling, ImmediatelyFast, BadOptimizations, Borderless Window, ModernFix…), luego el resto por orden alfabético. Al pulsar se abre la pantalla de ese mod y al cerrarla se vuelve al panel. Los mods sin pantalla no aparecen.
  - Botón "Hecho".
- Se eliminan los subcomandos `/optc dh ...`. Los mensajes del auto-ajuste dicen "Pulsa º para cambiarla" en vez de citar comandos.

## 9. Verificación
1. `./gradlew build` en verde con todos los tests.
2. Usuario, en su portátil: mundo local y servidor, medir FPS con el jar nuevo vs. sin mod. Criterio: con mod ≥ sin mod en local y ≥ 60 FPS en servidor con DH activo. Si no se alcanza, se ajusta la tabla de §7.1.
3. Servidor NAS: `/opt pregen 3000` completa sin huecos visibles; `/opt pregen 1000 reales` guarda regiones y restaura `chunkGeneratorMode`.
