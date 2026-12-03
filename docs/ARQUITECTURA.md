# Cómo funciona el proyecto por dentro (Visión general)

Este documento resume la arquitectura del paquete para entender por qué es seguro instalar un solo archivo, cómo evita incompatibilidades y cómo coordina los mods que incluye.

---

## 1. Dos módulos independientes según dónde se usen

El proyecto está separado en dos módulos limpios que no comparten paquetes entre sí para evitar errores de carga en NeoForge:

* **`optimizacion-cliente`:** Pensado para el jugador. Carga toda la parte gráfica (FPS, shaders, ocultación detrás de paredes, pantalla sin bordes, ahorro al minimizar), la mejora de memoria/red/física y las utilidades de cliente (perfiles rápidos de Distant Horizons, zoom `Z`, menú de controles limpio y soporte local de `/opt` cuando juegas en Un jugador).
* **`optimizacion-server`:** Pensado para servidores dedicados. Carga únicamente optimizaciones de lógica, RAM, red, XP y pregeneración, coordinando Chunky ↔ Distant Horizons, vigilando la carga del servidor (`MSPT`) y protegiendo entidades/granjas.

Si alguien coloca por error `optimizacion-cliente` en un servidor dedicado, su cargador detecta el entorno de servidor, ignora todos los mods gráficos de cliente y carga únicamente la base compatible con servidor. Y si alguien tiene ambos `.jar` en Un jugador, `optimizacion-cliente` cede el control de `/opt` a `optimizacion-server` sin duplicar comandos.

---

## 2. Cargador inteligente sin duplicados

Ambos archivos empaquetan dentro sus mods de optimización en lugar de obligarte a tener decenas de archivos sueltos en `mods/`.

Antes de cargar cada mod interno, el cargador revisa qué hay ya en tu perfil:
1. **Si ya tienes ese mod instalado manualmente** en `mods/`, omite la copia integrada y deja funcionar la tuya.
2. **Si instalaste un sustituto incompatible** (por ejemplo `Embeddium` en lugar de `Sodium`, u `Oculus` en lugar de `Iris`), omite la parte que chocaría y mantiene funcionando el resto de optimizaciones.
3. **Respeto a dependencias mínimas:** Si otro mod de tu modpack pide una librería concreta o versión distinta, se evita cargar piezas que puedan generar conflicto.

---

## 3. Puente seguro Chunky ↔ Distant Horizons

Usar `Chunky` junto con `Distant Horizons` suele dar dos problemas típicos: errores al iniciar el mundo por orden de carga y saturación o huecos en el horizonte cuando ambos generan terreno a la vez.

El mod lo resuelve en tres pasos:
* **Arranque ordenado:** Retrasa el enlace entre Distant Horizons y Chunky justo hasta que Chunky termina de inicializar al abrir el mundo.
* **Pausa y reanudación automática:** Tanto si lanzas `/opt pregen` como si usas el comando nativo `/chunky start`, el puente detecta la tarea activa, pausa la generación distante de Distant Horizons mientras Chunky trabaja y la restaura al acabar o cancelar.
* **Protección por rendimiento (`MSPT`):** Si durante una pregeneración el servidor supera el umbral seguro de tiempo por tick, Chunky se pausa unos segundos y se reanuda solo cuando el servidor vuelve a ir fluido.
* **Avisos falsos silenciados:** Como Chunky y DH ya están coordinados, el mod silencia en consola y chat los avisos alarmistas no fatales de Distant Horizons (`Chunky detected`, `G1 Garbage collector detected`, `Low memory detected`, `C2ME missing`, etc.), el aviso de umbral de RAM previo al GC de `AllTheLeaks` y el toast de *Social Interactions* cuando su tecla está desasignada, sin ocultar errores reales.

---

## 4. Ahorro seguro de servidor y protección de granjas

El optimizador de entidades lejanas actúa únicamente en el servidor sobre mobs comunes de Minecraft vanilla inactivos lejos de todos los jugadores (más de 64 bloques por defecto). Nunca toca bloques técnicos (redstone, tolvas, pistones, hornos, spawners), ítems, orbes de XP, vagonetas, botes, mobs recién aparecidos ni entidades activas en granjas (cayendo, en corrientes de agua/burbujas, en lava/fuego, usando portales, en cría/crecimiento, recibiendo daño, con objetivo, aldeanos, golems, abejas, raids, shulkers, jefes o cualquier criatura de otros mods).

---

## 5. Controles, Zoom y ahorro en segundo plano sin romper otros mods

* **Limpieza no invasiva:** No reescribe menús con parches agresivos. Si instalas un mod dedicado para buscar teclas (como `Controlling`) o un mod de zoom propio (como `Zoomify` o `Ok Zoomer`), el módulo correspondiente se desactiva solo y cede el control.
* **Segundo plano:** Si `Dynamic FPS` está presente, gestiona el ahorro de frames cuando minimizas; si falta, el mod aplica su propio límite seguro sin sobrescribir permanentemente tus opciones de vídeo.
