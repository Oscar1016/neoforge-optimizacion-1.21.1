# Cómo funciona el proyecto por dentro (Visión general)

Este documento resume la arquitectura del paquete para entender por qué es seguro instalar un solo archivo, cómo evita incompatibilidades y cómo coordina los mods que incluye.

---

## 1. Dos módulos independientes según dónde se usen

El proyecto está separado en dos módulos limpios que no comparten paquetes entre sí para evitar errores de carga en NeoForge:

* **`optimizacion-cliente`:** Pensado para el jugador. Carga toda la parte gráfica (FPS, shaders, ocultación detrás de paredes, pantalla sin bordes, ahorro al minimizar), la mejora de memoria/red/física y las utilidades de cliente (panel `º` con presets de gráficos, luz dinámica (LambDynamicLights, acceso por reflexión) y vista lejana de Distant Horizons, ajuste automático del preset según tu gráfica con vista lejana apagada por defecto, zoom `Z`, menú de controles limpio y soporte local de `/opt status` cuando juegas en Un jugador; `/opt pregen` y `/opt stop` son solo de servidor dedicado).
* **`optimizacion-server`:** Pensado para servidores dedicados. Carga únicamente optimizaciones de lógica, RAM, red, XP y horizonte lejano, ajustando los hilos de Distant Horizons al procesador, vigilando la carga del servidor (`MSPT`) y protegiendo entidades/granjas.

Si alguien coloca por error `optimizacion-cliente` en un servidor dedicado, su cargador detecta el entorno de servidor, ignora todos los mods gráficos de cliente y carga únicamente la base compatible con servidor. Y si alguien tiene ambos `.jar` en Un jugador, `optimizacion-cliente` cede el control de `/opt` a `optimizacion-server` sin duplicar comandos.

---

## 2. Cargador inteligente sin duplicados

Ambos archivos empaquetan dentro sus mods de optimización en lugar de obligarte a tener decenas de archivos sueltos en `mods/`.

Antes de cargar cada mod interno, el cargador revisa qué hay ya en tu perfil:
1. **Si ya tienes ese mod instalado manualmente** en `mods/`, omite la copia integrada y deja funcionar la tuya.
2. **Si instalaste un sustituto incompatible** (por ejemplo `Embeddium` en lugar de `Sodium`, u `Oculus` en lugar de `Iris`), omite la parte que chocaría y mantiene funcionando el resto de optimizaciones.
3. **Respeto a dependencias mínimas:** Si otro mod de tu modpack pide una librería concreta o versión distinta, se evita cargar piezas que puedan generar conflicto.

---

## 3. Chunky aparte y avisos de Distant Horizons

`Chunky` ya no viene incluido en el paquete. Si lo instalas aparte, el mod lo respeta y corrige el crash de arranque que aparece al usarlo junto con `Distant Horizons`:
* **Arranque ordenado:** Retrasa el enlace entre Distant Horizons y Chunky hasta que Chunky termina de inicializar al abrir el mundo.
* **Avisos falsos silenciados:** El mod silencia en consola y chat los avisos alarmistas no fatales de Distant Horizons (`Chunky detected`, `G1 Garbage collector detected`, `Low memory detected`, `C2ME missing`, etc.), el aviso de umbral de RAM previo al GC de `AllTheLeaks` y el toast de *Social Interactions* cuando su tecla está desasignada, sin ocultar errores reales.

Tambien oculta el toast vanilla "Chat messages can't be verified" mediante un mixin propio (`ChatSinVerificarToastMixin`) que solo cancela ese aviso concreto; no se usa `No Chat Reports` porque cambia la firma del chat. El cliente suma `ModelFix` y `Fast IP Ping`, y el servidor suma `spark` (perfilador), todos con la misma deteccion de duplicados. Los mods descartados a proposito estan listados en el README.

---

## 4. Ahorro seguro de servidor y protección de granjas

El optimizador de entidades lejanas actúa únicamente en el servidor sobre mobs comunes de Minecraft vanilla inactivos lejos de todos los jugadores (más de 64 bloques por defecto). Nunca toca bloques técnicos (redstone, tolvas, pistones, hornos, spawners), ítems, orbes de XP, vagonetas, botes, mobs recién aparecidos ni entidades activas en granjas (cayendo, en corrientes de agua/burbujas, en lava/fuego, usando portales, en cría/crecimiento, recibiendo daño, con objetivo, aldeanos, golems, abejas, raids, shulkers, jefes o cualquier criatura de otros mods).

---

## 5. Controles, Zoom y ahorro en segundo plano sin romper otros mods

* **Limpieza no invasiva:** No reescribe menús con parches agresivos. Si instalas un mod dedicado para buscar teclas (como `Controlling`) o un mod de zoom propio (como `Zoomify` o `Ok Zoomer`), el módulo correspondiente se desactiva solo y cede el control.
* **Segundo plano:** Si `Dynamic FPS` está presente, gestiona el ahorro de frames cuando minimizas; si falta, el mod aplica su propio límite seguro sin sobrescribir permanentemente tus opciones de vídeo.
