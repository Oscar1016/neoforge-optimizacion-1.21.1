# Compatibilidad, exclusiones y protección de granjas

Este proyecto está pensado para ser **plug and play** incluso si lo mezclas con decenas o cientos de mods externos (`Cobblemon`, `Pixelmon`, `Create`, mods de dimensiones, magia o tecnología) y con todo tipo de granjas vanilla o técnicas.

---

## 1. Auto-detección de mods repetidos o alternativos

Al arrancar, el paquete comprueba tu carpeta `mods/` y aplica estas reglas automáticas:
* **Mod repetido en `mods/`:** Si añades manualmente una versión distinta de cualquier mod incluido (`Sodium`, `Iris`, `Distant Horizons`, `Lithium`, `FerriteCore`, `ModernFix`, etc.), se omite la versión integrada y se usa la tuya.
* **Alternativas gráficas (`Embeddium` / `Oculus`):** Si usas `Embeddium`, `Rubidium` u `Oculus`, el mod omite automáticamente `Sodium` e `Iris` para que no haya crash al iniciar.
* **Paquete de cliente puesto en servidor:** Si metes `optimizacion-cliente` en un servidor dedicado, omite los mods visuales de cliente y mantiene solo la parte segura para servidor.
* **`zfastnoise` excluido de serie:** Se dejó fuera del paquete todo-en-uno porque suele alterar o romper la generación de dimensiones personalizadas en otros mods.

---

## 2. Protección automática de granjas y mods en servidor

Toda la configuración de servidor puede ajustarse si lo necesitas en `<carpeta del mundo>/serverconfig/optimizacion_server-server.toml` (en un servidor dedicado, normalmente `world/serverconfig/optimizacion_server-server.toml`). Para que todos los mundos nuevos arranquen con tus ajustes, copia ese archivo también a `defaultconfigs/optimizacion_server-server.toml`:

### A. Granjas y mecánicas protegidas
* **Sin cambios en redstone ni bloques:** Tolvas, observadores, pistones, dispensadores, spawners, hornos, cultivos y vagonetas funcionan exactamente igual que en vanilla.
* **Mobs y granjas activas:** Los mobs a menos de **64 bloques** de cualquier jugador corren al 100% sin recortes. Además, incluso a mayor distancia, nunca se reducen ticks a:
  * Aldeanos, vendedores ambulantes, aldeanos zombi, golems de hierro/nieve, abejas, allays, shulkers, ranas, armadillos, tortugas, ajolotes, delfines, camellos, sniffers y jefes (`Dragón`, `Wither`, `Warden`, `Elder Guardian`).
  * Mobs de raids, animales criando o bebés creciendo, mascotas domesticadas, mobs con etiqueta/nombre o persistentes, mobs montados o en vehículos (`botes`, `vagonetas`), mobs recién aparecidos, en fuego/lava, recibiendo daño, fijando objetivo, **cayendo en el aire**, **en corrientes de agua/columnas de burbujas** o **entrando en portales**.
* **Granjas de XP (`Clumps`):** Agrupa orbes de experiencia cercanos para evitar bajones de FPS y lag en servidor sin perder experiencia.

### B. Protección automática de mods de contenido y otros optimizadores
* **Solo mobs vanilla por defecto:** Por defecto cualquier criatura o NPC añadido por otros mods (`Cobblemon`, `Pixelmon`, `Create`, `MineColonies`, `Twilight Forest`, `Aether`, `Alex's Mobs`, `Alex's Caves`, `Cataclysm`, `Ars Nouveau`, etc.) queda intacto automáticamente.
* **Otros gestores de rendimiento:** Si ya usas otro mod que regula ticks de entidades (`ServerCore`, `Performant`, `Immersive Optimization`, `Cobblemon Optimizer`, `Adaptive Performance Tweaks`), nuestro optimizador de mobs lejanos se apaga automáticamente.

---

## 3. Exclusiones automáticas en cliente (`config/optimizacion_cliente-client.toml`)

* **Controles y buscadores de teclas:** Si instalas `Controlling`, `Amecs`, `Keybind Search`, `Keybind Finder` o `Keyset`, el filtro visual del menú de Controles se apaga solo para no interferir con sus botones o buscadores.
* **Teclas de tus mods:** La limpieza inicial solo limpia teclas de depuración y colisiones reales; no borra controles de mods como `Cobblemon`, `Pixelmon`, `Create`, `JEI/EMI/REI`, mapas, mochilas, `Simple Voice Chat` o `Iris`. Si quieres proteger un prefijo extra al usar la limpieza agresiva, añádelo en `prefijosTeclasProtegidas`.
* **Zoom:** Si instalas `Ok Zoomer`, `Zoomify`, `WI Zoom`, `Just Zoom` o `Logical Zoom`, el zoom integrado (`Z`) se desactiva automáticamente.
* **Segundo plano:** Si mantienes `Dynamic FPS` o añades `FPS Reducer`, ellos controlan la limitación de FPS al minimizar la ventana.
* **Avisos innecesarios (`silenciarAvisosInnecesarios`):** Activado por defecto tanto en cliente como en servidor para ocultar avisos informativos/alarmistas redundantes (como `Chunky detected`, `G1 Garbage collector detected`, `Low memory detected`, `Insufficient memory detected`, `C2ME missing` en DH o avisos de umbral de heap en `AllTheLeaks`), conservando errores reales de renderizado o versión.
* **Aviso de chat no verificado (`ocultarAvisoChatNoVerificado`):** Activado por defecto en cliente; oculta solo el aviso "Chat messages can't be verified" al entrar en servidores, sin cambiar la firma ni el funcionamiento del chat.

---

## 4. Mods descartados a propósito

No se incluyen porque pueden dar fallos o cambiar mecánicas: `Chunky` (huecos con DH), `Sodium Extra` (exige exactamente Sodium 0.8.13 y el paquete lleva 0.8.14), `Noisium` (toca la generación de terreno), `FastWorkbench`/`FastFurnace` (necesitan Placebo; FastFurnace en beta), `No Chat Reports` (cambia la firma del chat), `Ksyxis`/`Alternate Current`/`ServerCore`/`Let Me Despawn`/`AI Improvements` (granjas, redstone, spawns o IA) y `C2ME`/`Moonrise`/`ScalableLux` (alfa/beta). Lista completa en el README.
