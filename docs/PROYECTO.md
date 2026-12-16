# Underground: estado del proyecto

Resumen a 16-12-2026 (rama `main`, commit `a23791d`).

## 1. Qué es

- **Underground** es un port para Android de *Need for Speed: Underground* (Xbox NTSC-U,
  título 0x45410047). No es un emulador: el juego está recompilado estáticamente a C con
  xboxrecomp.
- Repositorio: https://github.com/KB-retro/nfsux-android (público).
- Es un fork de [cherepavel/nfsu1-android](https://github.com/cherepavel/nfsu1-android), que a
  su vez viene de la recompilación NFSU1 Xbox (Linux/Switch). Se mantienen sus créditos y su
  licencia GPL.
- Hace falta una copia propia del juego: carpeta del disco descomprimido y `default.xbe`.

## 2. Arquitectura

```
Lanzador (proceso principal)              Juego (proceso :game)
LauncherActivity ──Intent──▶ GameActivity (SDLActivity)
   │                            │  ├─ QuickMenuDialog (menú rápido)
   │                            │  ├─ RaceControlsView (controles táctiles + editor)
   │                            │  └─ JNI ─▶ libmain.so (C)
   └─ SharedPreferences "game" (MODE_MULTI_PROCESS, compartidas)
                                     ├─ código del juego recompilado (gen/, no se sube)
                                     ├─ src/recomp_manual.c   overrides + JNI del port
                                     ├─ src/android_input.c   mando, táctil, trucos
                                     ├─ src/android_host.c    ventana, ciclo de vida
                                     ├─ src/feng_touch*.c     táctil en los menús del juego
                                     └─ xboxrecomp/           runtime: kernel, NV2A→Vulkan, APU
```

### Java (`android/app/src/main/java/org/nfsu/android/`)

| Archivo | Función |
|---|---|
| `LauncherActivity` | Lanzador construido en código: portada con zoom y lluvia (`Lluvia`), Jugar, opciones por secciones, partidas, carpeta y ayuda. Se maneja con mando. |
| `LauncherSettings` | Preferencias y variables de entorno del juego (`RECOMP_*`). `prefs()` usa MULTI_PROCESS. |
| `Estilo` | Estilo común: marco de selección, modo edición de selectores, `hayMando()`, vibración, textos ES/EN (`t()`). |
| `GameActivity` | Actividad del juego (SDL): menú rápido, botón ☰ flotante, editor táctil, FPS, vibración. Declara los métodos nativos. |
| `QuickMenuDialog` | Menú rápido con selección propia (sin foco de Android, para que no salga el halo blanco). |
| `Trucos` | Lista de trucos de Xbox, duraciones, avisos e inyección. |
| `RaceControlsView`, `TouchLayout*`, `TouchPreset*`, `TouchControlArtwork` | Controles táctiles de carrera, editor (tamaño, posición, opacidad), perfiles XML. |
| `GameRumble` | Vibración del juego en el móvil, por niveles. |
| `Rendimiento` | Núcleos rápidos, ADPF y modo sostenido. |
| `SaveBackup`, `SafAccess` | Copia, exportación e importación de partidas; acceso a la carpeta elegida (SAF). |
| `CrashLog`, `PortCreditsDialog` | Errores al siguiente arranque, log técnico y créditos. |

### Nativo: puntos JNI propios (en `src/recomp_manual.c`)

- `nativeCheat(seq, delay)`: mete un truco.
  - Devuelve -1 en carrera o cargando, -2 en otra pantalla del menú, y si no, el número de pasos.
- `nativeCheatPlace()`: dice dónde se pueden meter trucos (0 menú principal, -1 carrera o
  cargando, -2 otro menú).
- `nativeCheatState()`: estado del truco (1 metiéndose, 2 terminado, 3 cancelado con B).
- `nativePauseRace()`: pulsa Start si se está en carrera (estado 6).
- `nativeSetVolume(int)`: volumen general en vivo (`xa2_set_master_volume`).

### Datos del juego que usamos

- Estado del flujo del juego en `0x283434`: 3 = menús, 4 = cargando, 6 = carrera.
- Pantalla de menú activa: `touch_active_screen()`. Su `+0` es el vtable y su `+0xC` el nombre
  del `.fng`.
- Orden de botones analógicos de Xbox: A, B, X, Y, Black, White, LT, RT.
  - En los trucos: K = Black, W = White, LT/RT = gatillos.
  - En el mando: L1 → Black, R1 → White.

### Compilación y publicación

- GitHub Actions, workflow **Android APK** (`.github/workflows/android.yml`), **solo
  manual**:
  ```
  gh workflow run android.yml -R KB-retro/nfsux-android --ref main
  ```
- Secretos: `NFSU_XBE_URL` (enlace al `default.xbe`), `NFSU_KEYSTORE_B64` y
  `NFSU_KEYSTORE_PASSWORD` (firma estable).
- Versión automática `0.1.<número de ejecución>`.
- El artefacto se llama `Underground-<sha>` y es privado: la APK no se publica.
- Comprobación local sin SDK completo: `javac` contra `android-all.jar` con stubs de R y
  BuildConfig, y `clang -fsyntax-only` para el C.

## 3. Decisiones técnicas

1. **Fuera los parches nuevos de cherepavel.**
   - El merge `d3cbd78` (optimizaciones Vulkan, NEON, ejecutor, filtro de audio NEON,
     pre-rotación, panorámico adaptativo, proveedor de partidas) se revirtió en `924ebe5` porque
     el sonido se cortaba.
   - El motor del juego queda como estaba en nuestro fork antes del merge (`d4bc340`).
2. **De cherepavel solo el editor táctil**: opacidad de los botones y botón "Recolocar coche"
   (Back de Xbox). No toca el motor.
3. **Nada de panorámico adaptativo.** Estiraba la imagen. Se queda el formato de imagen
   automático / 16:9 / 4:3.
4. **Menú rápido sin foco de Android.**
   - El foco de Android dibujaba un halo blanco y empezaba en la fila de FPS.
   - Se usa una cuadrícula de selección propia y la ventana bloquea el foco.
5. **El mando en el lanzador:** Ⓐ entra a cambiar un ajuste, ◀ ▶ lo cambian, y a la izquierda
   sin editar se vuelve a las secciones.
6. **Atrás en el menú rápido actúa al soltar**, y hay una espera de 400 ms para que el juego no
   lo vuelva a abrir.
7. **Trucos inyectados en el mando del jugador 1.**
   - 210 ms por botón (100 ms pulsado).
   - El mando del jugador se ignora mientras se mete el truco, y su Ⓑ lo cancela.
   - Solo en el menú principal: se bloquean en carrera, cargando y en las pantallas de menú
     conocidas que no son el principal (lista de vtables). Buscar el nombre `MainMenu` no
     funcionaba.
8. **Pausa al abrir el menú rápido** pulsando Start por el jugador (solo en carrera; se puede
   desactivar).
9. **Volumen por defecto al 50 %**, igual que el runtime.
10. **Nada de captura de pantalla**: descuadraba los botones del menú rápido.

## 4. Lo que tiene la app (resumen)

- **Juego:** idioma elegible (español por defecto), 60 FPS, FSR y anti-aliasing, formato de
  imagen, núcleos rápidos y modo sostenido.
- **Lanzador:** portada animada, opciones por secciones con perfiles de calidad, copias de las
  partidas, manejo con mando.
- **Menú rápido:** se abre con Atrás, Select + Start o el botón ☰. Pausa la carrera. Cambia en
  el momento volumen, vibración, FPS, idioma y formato. Muestra batería, hora y temperatura.
- **Controles:** vibración por niveles; editor táctil con tamaño, posición, opacidad, perfiles y
  botón de recolocar coche.
- **Trucos de Xbox:**
  - Todas las pistas.
  - Todas las mejoras y coches (≈ 40 s).
  - Física de drift.
  - Piezas de rendimiento 1 y 2.
  - Piezas visuales 2.

## 5. Pendiente

### Por comprobar en el móvil (nada de lo de hoy está probado en un dispositivo)
- [ ] El sonido ya no se corta sin los parches de cherepavel.
- [ ] Los trucos funcionan en el menú principal y se bloquean en el resto. Si falla, sacar del
      log técnico la línea `[cheat] screen … type …` y ajustar la lista de vtables o añadir el del
      menú principal.
- [ ] El truco "todas las mejoras y coches" se completa (algún aviso del juego podría comerse
      pulsaciones).
- [ ] La pausa al abrir el menú rápido no quita una pausa del propio juego.
- [ ] Ya no sale el halo blanco en el menú rápido.
- [ ] Opacidad y botón "Recolocar coche" del editor táctil.

### Ideas propuestas, sin hacer
- Pausar la carrera si se desconecta el mando.
- Pausar al salir de la app o al bloquear la pantalla.
- Copia automática de las partidas al abrir el juego (guardar las 3 últimas).
- Botón táctil de "mirar atrás".
- Arreglos táctiles de cherepavel del selector de pintura y del cambio de coche. Habría que
  adaptarlos: dependen de su panorámico adaptativo.
- Traer optimizaciones de rendimiento de cherepavel de una en una, con interruptor y probando
  cada una.

### Conocido
- No existe un código de Xbox para "piezas visuales nivel 1".
- La descripción y los temas del repositorio en GitHub hay que ponerlos a mano (el proxy no
  deja cambiarlos):
  - Descripción: *Underground: recompilación estática de Need for Speed: Underground (Xbox
    NTSC-U) para Android, nativa y sin emulador. Necesitas tu propia copia del juego.*
  - Temas: android, static-recompilation, xbox, need-for-speed, vulkan, fsr.

## 6. Reglas del proyecto

- No subir nunca datos del juego (`default.xbe`, disco), el código generado (`gen/`), la APK, el
  keystore ni sus contraseñas.
- Mantener los créditos y la licencia de cherepavel.
- Commits como `microbiops`, con mensajes y changelogs sencillos.
- El workflow de la APK es manual; la APK no se publica.
