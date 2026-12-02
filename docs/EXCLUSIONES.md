# Listas de exclusión y prevención de conflictos

Ambos mods (`optimizacion-server` y `optimizacion-cliente`) incluyen **listas de exclusión automáticas y editables** basadas en los conflictos más comunes de Minecraft **NeoForge 1.21.1** con mods de contenido, granjas y utilidades de interfaz.

---

## 1. Exclusiones de Servidor (`optimizacion_server-server.toml`)

### A. Mods gestores de ticks excluidos (`modsGestoresTicksExcluidos`)
Si detecta cualquiera de estos mods, nuestro ahorro de ticks en mobs lejanos se **apaga automáticamente** para no duplicar ni romper su lógica:
* `servercore`
* `performant`
* `immersive_optimization`
* `cobblemonoptimizer`
* `adaptive_performance_tweaks`
* `adaptive_performance_tweaks_spawn`

### B. Mobs y namespaces protegidos (`soloMobsVanilla`, `modsEntidadesExcluidos`, `entidadesExcluidas`)
* **Por defecto (`soloMobsVanilla = true`):** Solo optimiza mobs genéricos del namespace `minecraft:`. Quedan protegidos automáticamente todos los mods externos, incluyendo:
  * `pixelmon`, `cobblemon`
  * `minecolonies`, `create`
  * `twilightforest`, `aether`, `blue_skies`
  * `alexsmobs`, `alexscaves`, `iceandfire`, `cataclysm`, `mowziesmobs`, `born_in_chaos_v1`, `bosses_of_mass_destruction`
  * `ars_nouveau`, `guardvillagers`, `easy_villagers`, `touhou_little_maid`
* **Entidades Vanilla excluidas por romper granjas o mecánicas si pierden ticks:**
  * `minecraft:villager`, `minecraft:wandering_trader`, `minecraft:zombie_villager` *(granjas de hierro, aldeas y trading halls)*
  * `minecraft:iron_golem`, `minecraft:snow_golem` *(defensa y granjas)*
  * `minecraft:bee` *(colmenas y polinización)*
  * `minecraft:allay` *(recolección en granjas)*
  * `minecraft:warden`, `minecraft:elder_guardian`, `minecraft:ravager`, `minecraft:evoker`, `minecraft:vindicator` *(jefes y raids)*
  * `minecraft:axolotl`, `minecraft:dolphin`, `minecraft:sniffer`, `minecraft:camel`, `minecraft:trader_llama`
  * Además, cualquier mob montado o dentro de un bote/vagoneta (`isPassenger` / `isVehicle`), con nombre (`etiqueta`), domesticado (`TamableAnimal`) o persistente queda protegido automáticamente (por ejemplo, zombis en granjas de hierro).

---

## 2. Exclusiones de Cliente (`optimizacion_cliente-client.toml`)

### A. Mods excluidos del filtro visual de Controles (`modsExcluidosMenuControles`)
Estos mods modifican o reescriben la pantalla `KeyBindsScreen`. Si detecta alguno, `ControlsScreenCleaner` se desactiva automáticamente para no solapar botones ni romper su buscador:
* `controlling` *(Controlling + Searchables)*
* `amecs`, `amecsapi` *(Amecs)*
* `keybind_search`, `keybindfinder` *(Keybind Search / Finder)*
* `keyset` *(Keyset)*

### B. Mods excluidos de FPS en segundo plano (`modsExcluidosFpsSegundoPlano`)
Si cualquiera de estos mods está instalado, nuestro límite de FPS cuando minimizas la ventana se desactiva automáticamente:
* `dynamic_fps`
* `fpsreducer`

### C. Mods excluidos de Zoom (`modsZoomExcluidos`)
Si instalas cualquiera de estos mods dedicados de zoom, nuestro zoom integrado (`C`) se desactiva automáticamente para no duplicar zoom ni chocar con teclas:
* `ok_zoomer`
* `zoomify`
* `wi_zoom`
* `justzoom`
* `logical_zoom`

### D. Teclas protegidas (`teclasEsenciales` y `prefijosTeclasProtegidas`)
* Conserva automáticamente la tecla de **Zoom** (`key.optimizacion_cliente.zoom`), los controles básicos de Vanilla, las teclas de shaders de **Iris**, **Simple Voice Chat** (`key.push_to_talk`, `key.mute_microphone`, `key.voice_chat`) y **Pixelmon/Cobblemon** (`throwpartypokemon`, `send_out`, cambiar Pokémon).
* Si en el futuro instalas un mod del que quieras conservar **todas** sus teclas intactas (por ejemplo un minimapa), basta con añadir su prefijo (ej. `"key.xaero"`) en `prefijosTeclasProtegidas` dentro del archivo `config/optimizacion_cliente-client.toml`.
