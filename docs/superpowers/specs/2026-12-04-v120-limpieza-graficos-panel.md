# Diseño v1.2.0 (segunda parte): limpieza, gráficos automáticos, luz dinámica y panel intuitivo

Fecha: 2026-12-04 · Petición del usuario: "antes de publicar, limpia el código duplicado / espagueti; haz que se ajusten automáticamente los gráficos (Sodium y compañía) según el PC, con iluminación dinámica (luz con la antorcha en la mano), para no tener que configurarlo después; en el menú º el modo activo en otro color (p. ej. verde); que sea un menú bastante intuitivo". Regla permanente: si algo puede dar fallos, no se mete.

## 1. Limpieza de código duplicado (sin cambiar el comportamiento)

**Problema:** `DhConfigReflect`, `DhPregenBridge`, `MedidorMspt`, `DhWarningSilencer` y los mixins `DhChunkyStartupMixin`, `DhStartupWarningsMixin`, `AllTheLeaksMemoryWarningMixin` están copiados en `optimizacion-cliente` y `optimizacion-server`, con paquetes distintos (`com.optimizacion.cliente…` / `com.optimizacion.server…`).

**Restricción:** los dos jars pueden cargarse juntos (Un jugador con ambos), así que **no pueden compartir paquetes** (paquete partido ⇒ crash del sistema de módulos de NeoForge). Por eso no vale incluir el mismo código fuente tal cual en los dos módulos.

**Enfoque elegido — fuente única con paquete reescrito al compilar:**
- Carpeta nueva `comun/src/main/java/com/optimizacion/comun/...` con una única copia de ese código (y `comun/src/test/java/...` con sus tests únicos).
- Cada módulo tiene una tarea Gradle `generarComun` (Copy) que copia `comun/src` a `build/generated/comun/<main|test>` sustituyendo el texto `com.optimizacion.comun` por `com.optimizacion.cliente.comun` o `com.optimizacion.server.comun`; esa carpeta se añade como `srcDir` de `main`/`test`, y `compileJava`/`compileTestJava` dependen de ella. En tiempo de ejecución el resultado es idéntico al de ahora: dos copias en paquetes distintos.
- El código común no puede referirse a `ClientOptConfig`/`ServerOptConfig`: recibe lo que necesita por parámetros (`BooleanSupplier silenciarAvisos`, `Supplier<String>`/`Consumer<String>` para `modoGeneracionPrevio`, prefijo de mensajes "[Opt]" / "[Opt Local]").
- Los mixins comunes se generan igual; cada `mixins.json` y `*MixinPlugin` sigue apuntando a su paquete (`...cliente.comun.mixin` / `...server.comun.mixin`).

Enfoques descartados: (a) un tercer mod "optimizacion_comun" empaquetado en ambos jars: si se cargan los dos jars, dos locators podrían montar el mismo modId ⇒ riesgo de crash; (b) dejar las copias: es lo que el usuario pide quitar.

**Otro espagueti:** el patrón "¿hay algún mod de esta lista cargado? (con caché por identidad de lista)" está repetido en `DistantEntityOptimizer`, `ControlsScreenCleaner`, `ZoomController`, `ClientPerformanceManager` y `KeybindSimplifier`: se sustituye por un ayudante común `ModsCargados.alguno(List<? extends String>)` (en `comun`, con la misma caché).

## 2. Gráficos automáticos según el PC + luz dinámica

**Mod nuevo (cliente):** LambDynamicLights 4.8.11+1.21.1 (Modrinth `ksaGCvSu`, release 2026-08-31). Verificado: en NeoForge trae dentro su API, SpruceUI, Yumi y PrideLib (jar-in-jar), no necesita Fabric API ni exige versión de Sodium; incompatible solo con Sodium Dynamic Lights y RyoamicLights (no los incluimos). Riesgo pendiente: que el jar-in-jar anidado se cargue bien desde nuestro locator ⇒ se comprueba arrancando el juego antes de publicar; si falla, se quita.

**Preset de gráficos** (nuevo, independiente de la vista lejana). Se elige solo con el nivel recomendado para el hardware (`DetectorHardware`):

| Preset (botón) | Para | Calidad | Distancia / simulación | Nubes | Partículas | Sombras entidades | Mezcla biomas | Mipmaps | Luz dinámica |
|---|---|---|---|---|---|---|---|---|---|
| **Ligero** | recomendado MINIMO | FAST | 8 / 6 | OFF | DECREASED | no | 0 | 2 | Rápida (FASTEST) |
| **Equilibrado** | recomendado BAJO | FANCY | 8 / 8 | FAST | DECREASED | sí | 1 | 4 | Normal (FAST) |
| **Bonito** | recomendado MEDIO | FANCY | 12 / 10 | FANCY | ALL | sí | 2 | 4 | Bonita (FANCY) |
| **Ultra** | recomendado ALTO | FANCY | 16 / 12 | FANCY | ALL | sí | 3 | 4 | Bonita (FANCY) |

- Iluminación suave siempre activada; nunca "Fabulous" (choca con Sodium/Iris).
- Sodium: sus opciones de calidad están en "DEFAULT", que siguen a la calidad vanilla (FAST/FANCY), así que no se toca su archivo.
- Se aplica (junto con la vista lejana apagada) al primer arranque de esta versión (`VERSION_AUTO_AJUSTE = 3`), al cambiar de gráfica si el preset no lo eligió el jugador, y con "Auto". Si el jugador elige preset a mano, se respeta.
- Si la vista lejana está encendida, su nivel sigue pudiendo bajar la distancia normal (DH cubre lo lejano).

## 3. Panel º intuitivo

```
                 Optimizacion
   Tu PC: Intel(R) UHD Graphics · recomendado: Equilibrado

  GRAFICOS                                   (?)
  [ Ligero ] [✔ Equilibrado ] [ Bonito ] [ Ultra ]   [ Auto ]
  LUZ DINAMICA (antorcha en la mano)
  [ Apagada ] [ Rapida ] [✔ Normal ] [ Bonita ]
  VISTA LEJANA (Distant Horizons · cuesta FPS)
  [✔ Apagada ] [ Corta ] [ Media ] [ Larga ]

  AJUSTES DE CADA MOD
  ┌──────────────────────────────┐
  │ Sodium                       │  (lista con scroll)
  │ Iris                         │
  └──────────────────────────────┘
                 [ Hecho ]
```
- La opción activa de cada fila: texto **verde** con "✔" delante; las demás en blanco. Los botones nunca se ven grises (todos clicables).
- Cada botón tiene tooltip de una línea explicando qué hace y cuánto cuesta.
- "Auto" (en la fila de gráficos) vuelve a todo lo automático: preset recomendado, luz dinámica del preset, vista lejana apagada.
- Vista lejana: Apagada = nivel MINIMO, Corta = BAJO, Media = MEDIO, Larga = ALTO (mismos valores de DH que ahora).
- Luz dinámica: fila solo visible si LambDynamicLights está cargado.
- Textos en `lang/es_es.json` y `en_us.json`.
