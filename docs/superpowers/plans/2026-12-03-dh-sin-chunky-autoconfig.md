# DH sin Chunky + auto-ajuste por hardware — Plan de implementación

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Que el mod nunca rinda peor que sin él (auto-ajuste de DH por hardware + bajada automática de nivel) y sustituir Chunky por el pregenerador propio de Distant Horizons.

**Architecture:** Toda interacción con DH es por reflexión sobre `com.seibel.distanthorizons.core.config.Config` (campos `static ConfigEntry`, método `set(Object)` que guarda en el toml) y sobre `SharedApi`/`PregenManager`. La lógica de decisión (nivel, cuándo aplicar, calibración, comandos) va en clases puras testeables con JUnit; las clases de eventos solo cablean. Cliente y servidor siguen sin compartir código (patrón existente): las piezas comunes se copian en cada módulo.

**Tech Stack:** Java 21, NeoForge 21.1.262+, Minecraft 1.21.1, Gradle (ModDevGradle 2.0.142), JUnit 5, DH 3.3.3 (empaquetado).

**Spec:** `docs/superpowers/specs/2026-12-03-dh-sin-chunky-autoconfig-design.md` (leer §7, §8b y §8c: §8c manda sobre lo anterior).

## Global Constraints
- Sin dependencia en compilación a DH/Chunky: solo reflexión; cualquier fallo de reflexión ⇒ `LOGGER.debug` y no tocar nada (salvo en comandos, donde se informa al jugador).
- Escribir config de DH solo con `ConfigEntry.set(Object)`; **nunca** `setApiValue` ni la API `IDhApiConfigValue.setValue` (bloquean la UI de DH).
- Enums de DH: resolver la clase desde `entry.getDefaultValue().getClass()` y `Enum.valueOf(cls, "NOMBRE")`; no codificar nombres de clases de enums.
- Código y mensajes en español sin tildes (estilo del proyecto); claves de config en camelCase español.
- Los agentes **no** hacen commits: cada tarea termina con `./gradlew build` en verde, Opus revisa `git diff` y es Opus quien hace un commit por tarea en `feat/dh-sin-chunky-autoconfig` y `git push`.
- Spec §8d: no hay subcomandos `/optc dh`; el cambio de calidad se hace desde el panel (tecla `º`).
- Ejecutar Gradle desde `neoforge-optimizacion/` (Git Bash: `./gradlew ...`), en segundo plano si tarda > 2 min.
- Tabla de niveles (spec §7.1 + §8c), valores exactos:

| Nivel | DH render | radio LOD | qualityPreset | threadPreset | SSAO | AA | vanillaFadeMode | dist. vanilla máx | simulación máx | generatorPlan cliente |
|---|---|---|---|---|---|---|---|---|---|---|
| MINIMO | false | (no se toca) | (no se toca) | MINIMAL_IMPACT | false | false | (no se toca) | 6 | 6 | DISABLED |
| BAJO | true | 64 | LOW | LOW_IMPACT | false | false | SINGLE_PASS | 8 | 8 | SURFACE_THEN_CHUNKS |
| MEDIO | true | 128 | MEDIUM | BALANCED | true | false | SINGLE_PASS | 10 | 10 | SURFACE_THEN_CHUNKS |
| ALTO | true | 256 | HIGH | BALANCED | true | true | DOUBLE_PASS | 12 | 12 | SURFACE_THEN_CHUNKS |

"dist. vanilla máx": solo se baja si la actual es mayor; nunca se sube.

Rutas de campos DH (clase anidada → campo): `Config$Client` → `quickEnableRendering`, `qualityPresetSetting`, `threadPresetSetting`; `Config$Client$Advanced$Graphics` → `enableSsao`, `enableAntiAliasing`; `Config$Client$Advanced$Graphics$Quality` → `lodChunkRenderDistanceRadius`, `vanillaFadeMode`; `Config$Common$WorldGenerator` → `generatorPlan`, `chunkGeneratorMode`, `limitIfServerUnhealthy`.

## Review Focus
1. **DH ausente o de otra versión** (el jugador trae su propio DH sin alguno de esos campos): el juego arranca, no se lanza excepción, se registra en `debug`, y `/opt pregen` responde "Tu Distant Horizons no tiene pregeneracion; actualizalo". → tests en Tareas 2 y 6 (`DhConfigReflect` con clase/campo inexistente devuelve `false`/`null`).
2. **El jugador ya tocó DH a mano** (radio, quality o thread preset distintos del valor por defecto): el auto-ajuste no pisa nada y solo pone la marca. → test en Tarea 6.
3. **Crash/apagado a mitad de `/opt pregen ... reales`**: al siguiente arranque `chunkGeneratorMode` vuelve al valor guardado y la marca se borra. → test en Tarea 2.
4. **Límite de FPS del jugador bajo** (p. ej. `maxFps` 30 o vsync a 60): la calibración no confunde el límite con lentitud ni baja de nivel por ello. → test en Tarea 7.
5. **Gráficas ambiguas** (Intel Arc dedicada, Radeon 780M integrada, render por software `llvmpipe`, renderer vacío): nivel correcto o el inferior. → tests en Tarea 5.

---

### Task 1: Tests compilando (stubs de DH) — agente `mod-programador`

**Files:**
- Delete: `optimizacion-server/src/test/java/com/optimizacion/server/ChunkyDhBridgeTest.java`, `optimizacion-cliente/src/test/java/com/optimizacion/cliente/LocalSingleplayerBridgeTest.java`, `*/src/test/java/com/seibel/distanthorizons/api/DhApi.java` (ambos módulos)
- Create (en **cada** módulo, `src/test/java/`): `com/seibel/distanthorizons/core/config/types/ConfigEntry.java`, `com/seibel/distanthorizons/core/config/Config.java`, enums `com/seibel/distanthorizons/api/enums/config/quickOptions/EDhApiQualityPreset.java` (CUSTOM MINIMUM LOW MEDIUM HIGH EXTREME), `.../quickOptions/EDhApiThreadPreset.java` (CUSTOM MINIMAL_IMPACT LOW_IMPACT BALANCED AGGRESSIVE I_PAID_FOR_THE_WHOLE_CPU), `com/seibel/distanthorizons/api/enums/config/EDhApiMcRenderingFadeMode.java` (NONE SINGLE_PASS DOUBLE_PASS), `com/seibel/distanthorizons/api/enums/worldGeneration/EDhApiGeneratorPlan.java` (SURFACE_THEN_CHUNKS SURFACE_ONLY CHUNKS_ONLY DISABLED), `.../worldGeneration/EDhApiDistantGeneratorMode.java` (PRE_EXISTING_ONLY FEATURES INTERNAL_SERVER)

**Interfaces:**
- Produces: stub `ConfigEntry<T>` con `public T value`, `public int saveCount`, constructor `ConfigEntry(T defaultValue)`, `get()`, `getDefaultValue()`, `set(T)` (asigna y `saveCount++`), `setWithoutSaving(T)`. Stub `Config` con las clases anidadas y campos de "Rutas de campos DH" (valores por defecto reales de DH: radio 256, quality MEDIUM, thread BALANCED, ssao true, aa true, fade DOUBLE_PASS, render true, plan SURFACE_THEN_CHUNKS, mode FEATURES, limit true) + `Config$Common$Logging$Warning` con los 11 campos actuales; método estático `Config.resetAll()` que devuelve todo a su valor por defecto (sustituye a `resetAllTrue()`).

- [ ] **Step 1:** Crear stubs y borrar los archivos listados; adaptar `DhWarningSilencerTest` (ambos módulos) a `Config.resetAll()`.
- [ ] **Step 2:** Run `./gradlew test` — Expected: BUILD SUCCESSFUL; pasan `DhWarningSilencerTest`, `DhChunkyStartupMixinTest`, `*BundleLocatorTest`.
- [ ] **Step 3:** Parar e informar (sin commit).

### Task 2: Servidor — DH sin Chunky y `/opt pregen` sobre `/dh pregen` — agente `mod-programador`

**Files:**
- Modify: `optimizacion-server/build.gradle` (quitar `chunky` de `bundledMods` y del `nameMap`), `optimizacion-server/src/locator/.../OptServerBundleLocator.java` (quitar `tryLoad` de chunky), `ServerOptConfig.java` (quitar `coordinarChunkyYDH`, `autoRegularPregenPorMspt`, `umbralMsptPausa`, `umbralMsptReanudar`; añadir en `[puente_dh]`: `modoGeneracionPrevio` String `""` con comentario "Uso interno"), `OptServerCommands.java`, `OptimizacionServerMod.java`, `docs` no (Tarea 8)
- Delete: `ChunkyDhBridge.java`
- Create: `optimizacion-server/src/main/java/com/optimizacion/server/dh/DhConfigReflect.java`, `.../dh/DhPregenBridge.java`, `.../dh/MedidorMspt.java`
- Test: `optimizacion-server/src/test/java/com/optimizacion/server/dh/DhConfigReflectTest.java`, `DhPregenBridgeTest.java`
- Keep: `mixin/DhChunkyStartupMixin.java` (sigue activándose si el usuario instala Chunky por su cuenta)

**Interfaces:**
- Produces `DhConfigReflect` (final, estático):
  - `static Object entrada(String claseAnidada, String campo)` → la `ConfigEntry` o `null` (`claseAnidada` p. ej. `"Common$WorldGenerator"`, se antepone `com.seibel.distanthorizons.core.config.Config$`). Cachear `Field` por clave.
  - `static Object obtener(String claseAnidada, String campo)` → valor o `null`.
  - `static boolean poner(String claseAnidada, String campo, Object valor)` → `true` si invocó `set`.
  - `static boolean ponerEnum(String claseAnidada, String campo, String nombreConstante)`.
  - `static boolean esPorDefecto(String claseAnidada, String campo)` → `Objects.equals(get(), getDefaultValue())`; `false` si no existe.
- Produces `DhPregenBridge`:
  - `static String comandoInicio(String dimension, int x, int z, int radioBloques)` → `"dh pregen start " + dimension + " " + x + " " + z + " " + ceil(radioBloques/16.0)`.
  - `BridgeResult iniciar(CommandSourceStack source, int radioBloques, boolean reales)`; `BridgeResult parar(CommandSourceStack source)`; `void estado(CommandSourceStack source)` (envía TPS/MSPT/RAM y despacha `dh pregen status`); `void alArrancarServidor()` (restaura `modoGeneracionPrevio` si no vacío y lo vacía); `void alPararServidor()` (restaura si hay modo previo). `record BridgeResult(boolean ok, String mensaje)`.
  - Restauración pura testeable: `static String restaurarModo(String previoGuardado)` → aplica `ponerEnum("Common$WorldGenerator","chunkGeneratorMode", previo)` si no vacío y devuelve `""` (nuevo valor a guardar).
- Produces `MedidorMspt`: `void preTick()`, `void postTick()`, `double msptSuavizado()`, `double tps()` (lógica actual de `ChunkyDhBridge`, media 0.8/0.2).

- [ ] **Step 1: Tests que fallan**
  - `DhConfigReflectTest.ponerEscribeYGuarda`: `poner("Client$Advanced$Graphics$Quality","lodChunkRenderDistanceRadius",64)` ⇒ `true`, stub `value==64`, `saveCount==1`.
  - `DhConfigReflectTest.ponerEnumPorNombre`: `ponerEnum("Common$WorldGenerator","chunkGeneratorMode","INTERNAL_SERVER")` ⇒ `true` y valor `EDhApiDistantGeneratorMode.INTERNAL_SERVER`.
  - `DhConfigReflectTest.campoOClaseInexistenteNoLanza`: `poner("Common$NoExiste","x",1)` y `poner("Client","noExiste",1)` ⇒ `false`; `obtener(...)` ⇒ `null`.
  - `DhConfigReflectTest.esPorDefecto`: tras `Config.resetAll()` ⇒ `true`; tras `poner(...radius, 64)` ⇒ `false`.
  - `DhPregenBridgeTest.comandoInicioRedondeaHaciaArriba`: `comandoInicio("minecraft:overworld", -200, 35, 3000)` ⇒ `"dh pregen start minecraft:overworld -200 35 188"`; radio 128 ⇒ `8`.
  - `DhPregenBridgeTest.restaurarModoTrasCrash`: con stub en `INTERNAL_SERVER`, `restaurarModo("FEATURES")` ⇒ devuelve `""` y stub en `FEATURES`; `restaurarModo("")` no cambia nada.
- [ ] **Step 2:** Run `./gradlew :optimizacion-server:test` — Expected: FAIL (clases no existen).
- [ ] **Step 3: Implementar.** Detalles que el código no deduce solo:
  - Existencia del comando: `server.getCommands().getDispatcher().getRoot().getChild("dh")` y su hijo `"pregen"`; si falta ⇒ `BridgeResult(false, "Tu Distant Horizons no tiene pregeneracion; actualizalo.")`.
  - Despacho: `server.getCommands().performPrefixedCommand(source.withPermission(4), cmd)` (permite al dueño en Un jugador sin trucos).
  - Centro: posición de la entidad que ejecuta o `getSharedSpawnPos()` desde consola; dimensión `source.getLevel().dimension().location()`. Rango de radio 128–30000.
  - Modo `reales`: guardar en `modoGeneracionPrevio` el `name()` actual de `chunkGeneratorMode` **antes** de `ponerEnum(..., "INTERNAL_SERVER")`; guardar la config de NeoForge (`ServerOptConfig.SPEC.save()`).
  - Fin de la pregeneración: tras despachar, por reflexión `SharedApi.getAbstractDhWorld()` (`com.seibel.distanthorizons.core.api.internal.SharedApi`, estático) → si es `DhServerWorld`, `getPregenManager()` → `getRunningPregen()` (`CompletableFuture<Void>`); `whenComplete` ⇒ `server.execute(() -> restaurar)`. Si algo falla en la reflexión, solo queda la restauración por `/opt stop` y por arranque/parada.
  - `/opt stop` ⇒ despacha `dh pregen stop` y restaura.
- [ ] **Step 4:** `OptServerCommands`: `/opt pregen <radio>`, `/opt pregen <radio> reales`, `/opt stop`, `/opt status`; quitar `pause`, `resume`, `limpiar`. `OptimizacionServerMod`: cablear `MedidorMspt` (tick Pre/Post), `alArrancarServidor` en `ServerStartedEvent`, `alPararServidor` en `ServerStoppingEvent`; quitar todo lo de `ChunkyDhBridge`.
- [ ] **Step 5:** Run `./gradlew :optimizacion-server:build` — Expected: BUILD SUCCESSFUL, todos los tests pasan, y `unzip -l optimizacion-server/build/libs/optimizacion-server-1.0.0.jar | grep chunky` no muestra nada.
- [ ] **Step 6:** Parar e informar.

### Task 3: Servidor — ajuste de hilos de DH al primer arranque — agente `mod-programador`

**Files:**
- Create: `optimizacion-server/src/main/java/com/optimizacion/server/dh/AutoAjusteServidor.java`
- Modify: `ServerOptConfig.java` (añadir `autoAjusteAplicado` boolean `false`, comentario "Uso interno: el ajuste automatico de DH ya se aplico"), `OptimizacionServerMod.java`
- Test: `optimizacion-server/src/test/java/com/optimizacion/server/dh/AutoAjusteServidorTest.java`

**Interfaces:**
- Consumes: `DhConfigReflect` (Tarea 2).
- Produces: `static String presetHilos(int hilosCpu)` → `hilosCpu <= 4 ? "LOW_IMPACT" : "BALANCED"`; `static boolean aplicarSiProcede(boolean yaAplicado, int hilosCpu)` → si `!yaAplicado` y `esPorDefecto("Client","threadPresetSetting")` pone el preset y `limitIfServerUnhealthy=true`; devuelve `true` si hay que guardar la marca (siempre que `!yaAplicado`, aunque no haya tocado DH porque el usuario lo cambió).

- [ ] **Step 1: Tests:** `presetHilos(4)=="LOW_IMPACT"`, `presetHilos(8)=="BALANCED"`; `aplicarSiProcede(false,4)` con stub por defecto ⇒ thread `LOW_IMPACT`, limit `true`, devuelve `true`; con thread cambiado a mano (`AGGRESSIVE`) ⇒ no cambia, devuelve `true`; `aplicarSiProcede(true,4)` ⇒ no cambia nada, devuelve `false`.
- [ ] **Step 2:** Run `./gradlew :optimizacion-server:test` — Expected: FAIL.
- [ ] **Step 3:** Implementar y llamar en `ServerStartedEvent` con `Runtime.getRuntime().availableProcessors()`; si devuelve `true`, `AUTO_AJUSTE_APLICADO.set(true)` y guardar.
- [ ] **Step 4:** Run `./gradlew :optimizacion-server:build` — Expected: PASS.
- [ ] **Step 5:** Parar e informar.

### Task 4: Cliente — quitar Chunky y puente local sobre `/dh pregen` — agente `mod-programador`

**Files:**
- Modify: `optimizacion-cliente/build.gradle` (quitar chunky de `bundledMods` y `nameMap`), `OptClientBundleLocator.java` (quitar chunky), `LocalSingleplayerBridge.java` (reescribir), `OptimizacionClienteMod.java`
- Create: `optimizacion-cliente/src/main/java/com/optimizacion/cliente/dh/DhConfigReflect.java` y `.../dh/DhPregenBridge.java` y `.../dh/MedidorMspt.java` — **copias** de las de la Tarea 2 con paquete `com.optimizacion.cliente.dh`; `modoGeneracionPrevio` se guarda en `ClientOptConfig` (nueva clave `[puente_dh] modoGeneracionPrevio` `""`).
- Test: copias de `DhConfigReflectTest` y `DhPregenBridgeTest` en `optimizacion-cliente/src/test/java/com/optimizacion/cliente/dh/`; nuevo `LocalSingleplayerBridgeTest.soloSiNoHayOptServer` (`shouldHandleLocally()` true/false según el `BooleanSupplier`).

**Interfaces:**
- Produces: `LocalSingleplayerBridge` conserva `shouldHandleLocally()`, `register(dispatcher)`, `onServerStarted()`, `onServerStopping()`, `onServerTickPre()`, `onServerTickPost()`; internamente delega en `DhPregenBridge`. Mismos subcomandos que la Tarea 2; permiso: el `canUseLocalOpt` actual.

- [ ] **Step 1:** Copiar tests de la Tarea 2 al paquete cliente + `soloSiNoHayOptServer`. Run `./gradlew :optimizacion-cliente:test` — Expected: FAIL.
- [ ] **Step 2:** Implementar.
- [ ] **Step 3:** Run `./gradlew :optimizacion-cliente:build` — Expected: PASS y el jar sin `chunky.jar` en `META-INF/bundled`.
- [ ] **Step 4:** Parar e informar.

### Task 5: Cliente — niveles y detección de hardware (lógica pura) — agente `mod-programador`

**Files:**
- Create: `optimizacion-cliente/src/main/java/com/optimizacion/cliente/calidad/NivelCalidad.java`, `.../calidad/DetectorHardware.java`
- Test: `optimizacion-cliente/src/test/java/com/optimizacion/cliente/calidad/DetectorHardwareTest.java`

**Interfaces:**
- Produces `enum NivelCalidad { MINIMO, BAJO, MEDIO, ALTO }` con `NivelCalidad inferior()` (MINIMO→MINIMO) y `static NivelCalidad desdeNombre(String)` (insensible a mayúsculas, acepta "minimo|bajo|medio|alto", inválido ⇒ `null`). Cada constante expone los valores de la tabla de Global Constraints: `boolean dhRender()`, `int radioLod()` (-1 = no tocar), `String qualityPreset()` (null = no tocar), `String threadPreset()`, `boolean ssao()`, `boolean antialiasing()`, `String fadeMode()` (null = no tocar), `int distanciaMax()`, `int simulacionMax()`, `String generatorPlan()`.
- Produces `DetectorHardware`: `static NivelCalidad elegir(String glRenderer, long vramMb, int hilosCpu, long heapMaxMb)` (`vramMb = -1` desconocida).

Algoritmo (orden de evaluación):
1. `hilosCpu <= 4` o `heapMaxMb < 3072` ⇒ MINIMO.
2. `r = glRenderer == null ? "" : glRenderer.toLowerCase(Locale.ROOT)`. Vacío, `llvmpipe`, `softpipe`, `microsoft basic render` ⇒ MINIMO.
3. `intel(r) hd graphics` o `intel hd graphics` (sin "uhd") ⇒ MINIMO.
4. Integradas ⇒ BAJO: contiene `uhd graphics`, `iris`, `mesa intel` (salvo `arc`), `radeon(tm) graphics`, `radeon graphics`, `radeon vega`, `vega 8`, `vega 11`, o regex `radeon\s*(?:\(tm\)\s*)?[678]\d0m`.
5. Dedicadas: si `vramMb >= 8192` ⇒ ALTO; `vramMb >= 3072` ⇒ MEDIO; `0 <= vramMb < 3072` ⇒ BAJO; `vramMb == -1`: contiene `geforce|rtx|gtx|quadro|radeon rx|radeon pro|intel(r) arc|intel arc` ⇒ MEDIO; cualquier otro ⇒ BAJO.

- [ ] **Step 1: Tests (`elegir(...)` ⇒ esperado):**
  - `("Intel(R) UHD Graphics", -1, 12, 4096)` ⇒ BAJO (portátil del usuario)
  - `("Intel(R) HD Graphics 620", -1, 8, 4096)` ⇒ MINIMO
  - `("Intel(R) UHD Graphics", -1, 4, 4096)` ⇒ MINIMO (pocos hilos)
  - `("NVIDIA GeForce RTX 3060/PCIe/SSE2", 12288, 12, 6144)` ⇒ ALTO
  - `("NVIDIA GeForce GTX 1650/PCIe/SSE2", 4096, 8, 4096)` ⇒ MEDIO
  - `("AMD Radeon 780M Graphics", -1, 16, 6144)` ⇒ BAJO
  - `("AMD Radeon(TM) Graphics", -1, 12, 4096)` ⇒ BAJO
  - `("Intel(R) Arc(TM) A750 Graphics", -1, 12, 6144)` ⇒ MEDIO
  - `("llvmpipe (LLVM 15.0.7, 256 bits)", -1, 8, 4096)` ⇒ MINIMO
  - `("", -1, 12, 4096)` y `(null, -1, 12, 4096)` ⇒ MINIMO
  - `("NVIDIA GeForce RTX 3060", 12288, 12, 2048)` ⇒ MINIMO (heap pequeño)
  - `NivelCalidad.ALTO.inferior()==MEDIO`, `MINIMO.inferior()==MINIMO`, `desdeNombre("Bajo")==BAJO`, `desdeNombre("x")==null`.
- [ ] **Step 2:** Run `./gradlew :optimizacion-cliente:test` — Expected: FAIL.
- [ ] **Step 3:** Implementar.
- [ ] **Step 4:** Run `./gradlew :optimizacion-cliente:test` — Expected: PASS.
- [ ] **Step 5:** Parar e informar.

### Task 6: Cliente — aplicar nivel, auto-ajuste al primer arranque y quitar `/optc dh` — agente `mod-programador`

**Files:**
- Create: `optimizacion-cliente/src/main/java/com/optimizacion/cliente/calidad/AplicadorCalidad.java`, `.../calidad/AutoAjusteCliente.java`, `.../calidad/InfoGpu.java`
- Modify: `ClientOptConfig.java` (nueva sección `[calidad_automatica]`: `autoAjusteVersion` int 0, `huellaHardware` String "", `nivelActual` String "", `calibrando` boolean false, `nivelManual` boolean false — todas con comentario "Uso interno"), `DhClientPresets.java` (borrar; su uso pasa a `AplicadorCalidad`), `OptClientCommands.java`, `OptimizacionClienteMod.java`
- Test: `optimizacion-cliente/src/test/java/com/optimizacion/cliente/calidad/AutoAjusteClienteTest.java`, `AplicadorCalidadTest.java`

**Interfaces:**
- Consumes: `DhConfigReflect` (Tarea 4), `NivelCalidad`, `DetectorHardware` (Tarea 5).
- Produces:
  - `AplicadorCalidad.aplicarDh(NivelCalidad n)` → `boolean` (al menos un `poner` correcto). Campos según tabla; "no tocar" se respeta.
  - `AplicadorCalidad.aplicarVanilla(NivelCalidad n, Options o)` → baja `renderDistance`/`simulationDistance` a `distanciaMax()`/`simulacionMax()` solo si son mayores; `o.save()`.
  - `AutoAjusteCliente.CLAVES_DH` = radio, qualityPreset, threadPreset (rutas de Global Constraints).
  - `static boolean debeAplicar(int versionAplicada, int versionActual, String huellaGuardada, String huellaActual)` → `versionAplicada < versionActual || !huellaGuardada.equals(huellaActual)`. `versionActual = 1` (constante `VERSION_AUTO_AJUSTE`).
  - `static boolean dhSinTocar()` → las 3 `CLAVES_DH` `esPorDefecto`, **o** coinciden exactamente con los valores de `nivelActual` guardado (si se ajustó antes con este mod; los campos que ese nivel marca como "no tocar" cuentan como coincidentes).
  - `InfoGpu`: `static String renderer()` (`GlUtil.getRenderer()`), `static long vramMb()` (`GL.getCapabilities().GL_NVX_gpu_memory_info` ⇒ `glGetInteger(0x9048)/1024`; `GL_ATI_meminfo` ⇒ `glGetIntegerv(0x87FC, int[4])[0]/1024`; si no ⇒ -1). Solo llamar en el hilo de render.
- **Cambio de gráfica (petición del usuario, 2026-12-03):** portátiles con gráfica dedicada que arrancan Minecraft por error en la integrada y luego lo corrigen (o al revés). La huella `GL_RENDERER` cambia ⇒ hay que volver a detectar, **también hacia arriba** (la calibración solo baja, pero un cambio de hardware reinicia todo). Decisión pura:
  - `enum Accion { APLICAR, AVISAR, NADA }`
  - `static Accion decidir(boolean primeraVez, boolean hardwareCambio, boolean dhSinTocar)`: `hardwareCambio` ⇒ (`dhSinTocar` ? APLICAR : AVISAR); si no, `primeraVez` ⇒ (`dhSinTocar` ? APLICAR : NADA); si no ⇒ NADA. (`primeraVez` = `versionAplicada < VERSION_AUTO_AJUSTE`; `hardwareCambio` = huella guardada no vacía y distinta de la actual.)
  - APLICAR tras cambio de hardware también pone `nivelManual = false` y `calibrando = true`; mensaje: `"[OptCliente] Grafica nueva detectada (" + renderer + "): calidad ajustada a nivel " + NOMBRE + ". Pulsa º para cambiarla."`.
  - AVISAR (el jugador tocó DH a mano): no cambia DH; mensaje `"[OptCliente] Grafica nueva detectada (" + renderer + "). Pulsa º y elige Auto para ajustar la calidad."`; guarda la nueva huella.
  - Nota: un nivel elegido a mano en el panel cuenta como `dhSinTocar` (sus valores coinciden con `nivelActual`), así que al cambiar de gráfica se re-detecta.
  - Tests (`AutoAjusteClienteTest`): `decidir(true,false,true)==APLICAR`, `decidir(true,false,false)==NADA`, `decidir(false,true,true)==APLICAR`, `decidir(false,true,false)==AVISAR`, `decidir(false,false,true)==NADA`; y la secuencia integrada→dedicada: tras aplicar BAJO con huella "Intel(R) UHD Graphics", con huella "NVIDIA GeForce RTX 3060" y vram 12288 se aplica ALTO (radio 256 en el stub) aunque `calibrando` hubiese bajado antes a MINIMO.
- Flujo (`AutoAjusteCliente.alPrimerTickConMundo()`, en el primer `ClientTickEvent.Post` con `mc.level != null`, una vez por sesión de juego; el paso 1 usa `decidir(...)`):
  1. `huella = renderer()`. Si `!debeAplicar(...)` ⇒ salir.
  2. `nivel = DetectorHardware.elegir(huella, vramMb(), availableProcessors(), maxMemory()/1MiB)`.
  3. Si `dhSinTocar()`: `aplicarDh(nivel)`, `aplicarVanilla(nivel, options)`, `nivelActual = nivel`, `calibrando = true`, `nivelManual = false`; mensaje al jugador: `"[OptCliente] Calidad ajustada a tu PC (nivel " + NOMBRE + "). Pulsa º para cambiarla."`; para MINIMO: `"[OptCliente] Tu PC va justo: vista lejana desactivada para ganar FPS. Pulsa º para cambiarlo."`. Si no: log `info` "DH configurado a mano; auto-ajuste omitido".
  4. Guardar `autoAjusteVersion = 1`, `huellaHardware = huella`.
- Produces para el panel (Tarea 6b): `static void elegirManual(NivelCalidad n)` → `aplicarDh` + `aplicarVanilla`, `nivelActual = n`, `nivelManual = true`, `calibrando = false`, guardar. `static void volverAAuto()` → `autoAjusteVersion = 0`, `nivelManual = false` y ejecuta el flujo ya (ignora `dhSinTocar`).
- `OptClientCommands`: se elimina el subcomando `dh` entero (incluidos `pausar`/`reanudar`, que usaban la API que bloquea la UI de DH). Se mantienen `controles` y `estado`.

- [ ] **Step 1: Tests:** `debeAplicar(0,1,"","Intel UHD")==true`; `debeAplicar(1,1,"Intel UHD","Intel UHD")==false`; `debeAplicar(1,1,"Intel UHD","NVIDIA RTX")==true`. `AplicadorCalidadTest`: tras `aplicarDh(BAJO)` el stub tiene radio 64, quality LOW, thread LOW_IMPACT, ssao false, aa false, fade SINGLE_PASS, render true, plan SURFACE_THEN_CHUNKS; tras `aplicarDh(MINIMO)` render false, plan DISABLED, thread MINIMAL_IMPACT y radio/quality sin cambios. `dhSinTocar()` ⇒ `true` con stub por defecto; `false` con radio 96; `true` con los valores de BAJO y `nivelActual="BAJO"`.
- [ ] **Step 2:** Run `./gradlew :optimizacion-cliente:test` — Expected: FAIL.
- [ ] **Step 3:** Implementar y cablear en `OptimizacionClienteMod`.
- [ ] **Step 4:** Run `./gradlew :optimizacion-cliente:build` — Expected: PASS.
- [ ] **Step 5:** Parar e informar.

### Task 6b: Cliente — panel "Optimizacion" con la tecla `º` — agente `mod-programador`

**Files:**
- Create: `optimizacion-cliente/src/main/java/com/optimizacion/cliente/panel/PanelOptimizacionScreen.java`, `.../panel/ListaPantallasMods.java`, `.../panel/PanelTecla.java`
- Modify: `ClientOptConfig.java` (añadir `"key.optimizacion_cliente.panel"` a `DEFAULT_ESSENTIAL_KEYS`), `OptimizacionClienteMod.java`, `lang/es_es.json`, `lang/en_us.json`
- Test: `optimizacion-cliente/src/test/java/com/optimizacion/cliente/panel/ListaPantallasModsTest.java`

**Interfaces:**
- Consumes: `AutoAjusteCliente.elegirManual(NivelCalidad)`, `AutoAjusteCliente.volverAAuto()`, claves `nivelActual`/`nivelManual` (Tarea 6).
- Produces:
  - `PanelTecla.PANEL_KEY = new KeyMapping("key.optimizacion_cliente.panel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_GRAVE_ACCENT, "key.categories.optimizacion_cliente")`; registro en `RegisterKeyMappingsEvent`; en `ClientTickEvent.Post`, `while (PANEL_KEY.consumeClick())` abre el panel si `mc.screen == null`.
  - `ListaPantallasMods.PRIORITARIOS = List.of("sodium","iris","distanthorizons","dynamic_fps","entityculling","immediatelyfast","badoptimizations","borderlesswindow","modernfix","ferritecore","lithium","alltheleaks","clumps","packetfixer")`.
  - `static List<String> ordenar(Collection<String> modIdsConPantalla, Function<String,String> nombreVisible)` → primero los de `PRIORITARIOS` en ese orden (solo los presentes), luego el resto por nombre visible sin distinguir mayúsculas; excluye `"optimizacion_cliente"`, `"minecraft"` y `"neoforge"`.
  - Descubrimiento (no testeable): `ModList.get().getMods()` → `getModContainerById(id)` → `getCustomExtension(IConfigScreenFactory.class)`; abrir con `factory.createScreen(container, panel)`.
- Pantalla: título `optimizacion_cliente.panel.titulo` = "Optimizacion"; fila de 5 botones (`...panel.minimo|bajo|medio|alto|auto`) y texto `...panel.nivel_actual` = "Nivel actual: %s (%s)" con `...panel.modo_auto` = "automatico" / `...panel.modo_manual` = "elegido por ti"; debajo, subtítulo `...panel.mods` = "Ajustes de cada mod" y un `ObjectSelectionList`/`ContainerObjectSelectionList` con scroll de botones (nombre visible del mod); abajo botón "Hecho" (`gui.done`). Al pulsar un nivel se refresca el texto sin cerrar el panel. Si DH no está cargado, los botones de nivel siguen funcionando pero muestran un tooltip `...panel.sin_dh` = "Distant Horizons no esta instalado: solo se ajusta la distancia normal".
- Traducción `en_us.json`: Optimization, Minimum, Low, Medium, High, Auto, "Current level: %s (%s)", automatic, chosen by you, "Mod settings", "Distant Horizons is not installed: only the normal render distance is adjusted", y `key.optimizacion_cliente.panel` = "Optimization panel" / es: "Panel de optimizacion".

- [ ] **Step 1: Tests:** `ordenar(Set.of("zeta","sodium","iris","alpha","optimizacion_cliente","minecraft"), id -> id)` ⇒ `["sodium","iris","alpha","zeta"]`; `ordenar(Set.of(), id->id)` ⇒ vacía; nombres visibles con mayúsculas mezcladas se ordenan sin distinguirlas (`"Beta"` antes que `"alpha2"`? no: `"alpha2"` antes que `"Beta"`).
- [ ] **Step 2:** Run `./gradlew :optimizacion-cliente:test` — Expected: FAIL.
- [ ] **Step 3:** Implementar pantalla, tecla, lang y cableado.
- [ ] **Step 4:** Run `./gradlew :optimizacion-cliente:build` — Expected: PASS.
- [ ] **Step 5:** Parar e informar.

### Task 7: Cliente — calibración (bajada automática de nivel) — agente `mod-programador`

**Files:**
- Create: `optimizacion-cliente/src/main/java/com/optimizacion/cliente/calidad/CalibradorFps.java`, `.../calidad/CalibracionEventos.java`
- Modify: `OptimizacionClienteMod.java`
- Test: `optimizacion-cliente/src/test/java/com/optimizacion/cliente/calidad/CalibradorFpsTest.java`

**Interfaces:**
- Consumes: `NivelCalidad`, `AplicadorCalidad`, claves de `ClientOptConfig` (Tarea 6).
- Produces `CalibradorFps` (puro, sin Minecraft):
  - `static int objetivoFps(int maxFpsJugador, boolean vsync)` → `maxFpsJugador >= 260 && !vsync ? 60 : max(20, min(60, (vsync ? min(maxFpsJugador, 60) : maxFpsJugador) - 5))`.
  - `enum Decision { SEGUIR, BAJAR, TERMINAR }`
  - `Decision evaluarVentana(double fpsMedio, int objetivo, NivelCalidad actual)`: `fpsMedio < 0.85 * objetivo` ⇒ (`actual == MINIMO` ? `TERMINAR` : `BAJAR`, y reinicia el contador de buenas); si no, `buenasSeguidas++`, con 2 ⇒ `TERMINAR`, si no `SEGUIR`.
- `CalibracionEventos`: con `calibrando && !nivelManual`, en `RenderFrameEvent.Post` cuenta frames solo si `mc.isWindowActive() && mc.level != null && mc.screen == null && !mc.isPaused()` y han pasado 60 s desde que se entró al mundo; cierra ventana cada 30 s de tiempo válido acumulado. `BAJAR` ⇒ `aplicarDh(inferior)` + `aplicarVanilla`, guardar `nivelActual`, mensaje `"[OptCliente] Rendimiento bajo: calidad reducida a nivel " + NOMBRE + "."`. `TERMINAR` ⇒ `calibrando = false`. Sin asignaciones por frame (contadores primitivos).

- [ ] **Step 1: Tests:** `objetivoFps(260,false)==60`; `objetivoFps(30,false)==25`; `objetivoFps(260,true)==55`; `objetivoFps(10,false)==20`. Secuencia BAJO: `evaluarVentana(40,60,BAJO)==BAJAR`; `evaluarVentana(52,60,..)==SEGUIR` (52 ≥ 51); luego otra `52` ⇒ `TERMINAR`. Una lenta entre dos buenas reinicia: `buena, lenta(BAJAR), buena ⇒ SEGUIR`. `evaluarVentana(10,60,MINIMO)==TERMINAR`. Límite del jugador a 30 FPS: `evaluarVentana(29, objetivoFps(30,false), BAJO)` ⇒ no `BAJAR`.
- [ ] **Step 2:** Run `./gradlew :optimizacion-cliente:test` — Expected: FAIL.
- [ ] **Step 3:** Implementar y cablear.
- [ ] **Step 4:** Run `./gradlew build` — Expected: BUILD SUCCESSFUL en ambos módulos.
- [ ] **Step 5:** Parar e informar.

### Task 8: Documentación — agente `mod-tareas`

**Files:**
- Modify: `README.md`, `docs/ARQUITECTURA.md`, `docs/EXCLUSIONES.md`, `docs/GUIA_AMIGOS.md`, `optimizacion-cliente/src/main/resources/META-INF/neoforge.mods.toml` y `optimizacion-server/.../neoforge.mods.toml` (descripciones)

Contenido exacto a reflejar (instrucciones literales al agente):
- Chunky ya no viene incluido (cliente: 14 mods; servidor: 7). Si el jugador lo instala aparte, se respeta y se corrige el crash de arranque con DH.
- Tabla de comandos `/opt`: `pregen <radio>` (solo vista lejana, sin chunks reales ni mobs), `pregen <radio> reales` (también guarda chunks reales; más lento), `stop`, `status`. Quitar `pause`, `resume`, `limpiar`.
- Quitar la tabla `/optc dh` entera. Añadir "Panel de optimización (tecla `º`)": elegir calidad Mínimo (vista lejana apagada, máximo FPS) · Bajo · Medio · Alto · Auto (volver a detectar), y abrir los ajustes de cada mod desde un solo sitio.
- Una sección corta "Ajuste automático": al primer arranque elige calidad según la gráfica y, si el juego va lento, la baja sola; no toca nada si ya configuraste DH a mano.
- Quitar menciones a la regulación por MSPT de Chunky.

- [ ] **Step 1:** Editar los archivos.
- [ ] **Step 2:** `grep -rn -i "chunky" README.md docs/*.md` — Expected: solo apariciones que dicen que ya no está incluido o que se respeta si se instala aparte.
- [ ] **Step 3:** Parar e informar.

### Task 9: Verificación final — Opus + usuario
- [ ] `./gradlew build` en verde (agente `mod-tareas` lo ejecuta y resume).
- [ ] Opus revisa `git diff main` completo contra el Checklist de `CLAUDE.md`.
- [ ] Copiar `optimizacion-cliente-1.0.0.jar` a `mods/` de la instancia de Prism del usuario (sustituyendo el actual, con copia de seguridad `.bak`) y entregar `optimizacion-server-1.0.0.jar` para la NAS.
- [ ] El usuario mide FPS (sin mod / con mod) en local y en servidor, y prueba el nivel Mínimo desde el panel (`º`). Criterio: con mod ≥ sin mod en todos los casos.
