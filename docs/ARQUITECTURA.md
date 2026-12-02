# Arquitectura técnica del proyecto

Este documento explica las decisiones técnicas tomadas para garantizar compatibilidad total con otros mods de **NeoForge 1.21.1** (JPMS, Mixins de terceros y cargas parciales).

---

## 1. Separación en 2 paquetes independientes (Sin split-package)

En NeoForge 1.21.1 el cargador usa módulos Java (JPMS / `SecureJarHandler`). Si dos `.jar` distintos comparten clases en el mismo paquete Java, el juego falla al arrancar por *split package*.

Por ello:
* `optimizacion-server` vive íntegramente en `com.optimizacion.server.*`.
* `optimizacion-cliente` vive íntegramente en `com.optimizacion.cliente.*`.

Gracias a esto:
* En **servidor dedicado** basta con `optimizacion-server`.
* En **cliente** basta con `optimizacion-cliente` (tanto para conectarse a un servidor como para jugar **Singleplayer**).
* Si un usuario coloca **ambos** `.jar` en `mods/` al jugar en solitario, `optimizacion-cliente` comprueba `ModList.get().isLoaded("optimizacion_server")` y cede el registro de `/opt` a `optimizacion-server` sin duplicar comandos ni provocar colisiones.

---

## 2. Integración por reflexión suave (Cero dependencias obligatorias)

Ni `optimizacion-server` ni `optimizacion-cliente` enlazan en tiempo de compilación con `Chunky` ni `DistantHorizons`, ni aplican Mixins invasivos sobre `Sodium`, `Lithium`, `FerriteCore` o `ModernFix`:

* **Chunky (`Chunky-NeoForge-1.4.23`):** acceso mediante `org.popcraft.chunky.ChunkyProvider.get().getApi()` y los records `GenerationProgressEvent` / `GenerationCompleteEvent`. Los nombres de dimensión usan el formato `ResourceLocation` de NeoForge (`minecraft:overworld`, etc.).
* **Distant Horizons (`3.3.3`):** acceso mediante `com.seibel.distanthorizons.api.DhApi$Delayed.configs` para leer/escribir `worldGenerator().enableDistantWorldGeneration()`, `graphics()`, `multiThreading()` y `debugging().debugKeybindings()`.
* **Ventaja:** si quitas Chunky, Distant Horizons o Dynamic FPS, ambos mods siguen arrancando sin `NoClassDefFoundError`.
* **Parche de arranque DH 3.3.3 + Chunky 1.4.23 (`DhChunkyStartupMixin`):** `AbstractChunkyAccessor.tryRunFirstTimeSetup()` en DH se dispara en el primer `ChunkEvent.Load` durante `createLevels()`, antes de que `ChunkyNeoForge` registre `ChunkyProvider` en `ServerStartingEvent`. Un `@Mixin` `@Pseudo` (habilitado mediante `IMixinConfigPlugin` únicamente si ambos mods están presentes, y desactivado en cliente si `optimizacion_server` ya está cargado) cancela el primer intento mientras `ChunkyProvider.get()` no esté listo, permitiendo que se enlace limpiamente en el siguiente chunk tras arrancar Chunky.

---

## 3. Control de MSPT y optimizaciones no destructivas

* **Medición directa de MSPT:** mediante `ServerTickEvent.Pre` y `ServerTickEvent.Post` con media móvil exponencial (`System.nanoTime()`), independiente de cambios menores de mappings en `MinecraftServer`. Si el servidor supera `umbralMsptPausa` (`45 ms`), pausa Chunky y lo reanuda automáticamente al bajar de `umbralMsptReanudar` (`32 ms`).
* **Ahorro en mobs lejanos (`DistantEntityOptimizer`):** cancela ticks redundantes en `EntityTickEvent.Pre` únicamente para `Mob` genéricos alejados de jugadores, protegiendo explícitamente jugadores, aldeanos (`AbstractVillager`), mascotas domesticadas (`TamableAnimal`), jefes (`EnderDragon`, `WitherBoss`), vehículos y entidades con nombre o persistencia.
* **Respaldo de FPS en segundo plano (`ClientPerformanceManager`):** solo actúa si `ModList.get().isLoaded("dynamic_fps")` es `false`.

---

## 4. Limpieza de controles sin Mixins invasivos

* `KeybindSimplifier` actúa sobre `Minecraft.getInstance().options.keyMappings` tras `FMLLoadCompleteEvent` (una sola vez mediante `limpiezaInicialAplicada` en config, o bajo demanda con `/optc controles limpiar`).
* `ControlsScreenCleaner` usa `ScreenEvent.Init.Post` sobre `KeyBindsScreen` para localizar `KeyBindsList` y filtrar entradas ocultando teclas sin asignar, guardando una copia por pantalla en un `WeakHashMap` para restaurar la vista al instante al pulsar el botón del menú.
