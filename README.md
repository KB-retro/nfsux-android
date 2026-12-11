<div align="center">

<img src="assets/branding/underground-banner.jpg" alt="Underground" width="100%">

# Underground

### Recompilación estática de Xbox para Android

La versión original de Xbox (NTSC-U) de *Need for Speed: Underground*,
traducida instrucción a instrucción a C y ejecutada de forma nativa en Android,
sin emulador.

</div>

> **Underground** es un proyecto de fans sin relación con Electronic Arts.
> *Need for Speed* y *Need for Speed: Underground* son marcas de Electronic Arts.
> El repositorio no incluye datos ni ejecutables del juego: necesitas tu propia
> copia original de Xbox (NTSC-U).

## Funciones

### Lanzador

- Ilustración a pantalla completa (versión 16:9 en pantallas panorámicas y 4:3
  en el resto), con lluvia animada.
- **Jugar**, Opciones, Partidas, Carpeta, Ayuda y Salir; se maneja entero con
  el mando (Ⓐ sobre un ajuste para cambiarlo con ◀ ▶, L1 / R1 cambian de
  sección).
- Opciones por secciones, guardadas al momento:
  - **Juego**: idioma (español por defecto, o inglés, francés, alemán o
    italiano), formato de imagen (automático, panorámico 16:9 o clásico 4:3),
    contador de FPS, volumen, controles e inicio automático.
  - **Imagen**: perfiles Ligero / Equilibrado / Alto / Máximo, escala de
    resolución, 30 o 60 FPS, FXAA o **FSR 1.0** con nitidez ajustable, filtro
    anisotrópico, reflejos, desenfoque y píxeles cuadrados.
  - **Rendimiento**: núcleos rápidos, ayuda de rendimiento de Android (ADPF),
    modo de rendimiento sostenido y valores recomendados para tu dispositivo.
  - **Partidas**: exporta e importa perfiles, progreso y opciones en un `.zip`.
  - **Créditos**.
- «Restablecer esta sección» en cada apartado.
- Si la app se cerró por un error, lo enseña al volver a abrirla; y puedes
  guardar el registro técnico en un archivo para enviarlo.

### En partida

- **Menú rápido** (botón ☰ en pantalla, Atrás o Select + Start): pausa la
  carrera, y desde él cambias gráficos, FSR, volumen, contador de FPS,
  vibración y controles táctiles al momento. También hace **capturas de
  pantalla**, muestra batería, hora y temperatura, y vuelve al lanzador o sale.
- **Trucos** del juego original: todas las pistas, física de drift, mejoras de
  rendimiento y visuales, y coches (Skyline, Supra, RSX, 350Z… y los de Rob
  Zombie, Mystikal, Petey Pablo y Lost Prophets). Eliges uno en el menú
  principal y la app pulsa la combinación por ti (Ⓑ la cancela).
- **Botón ☰ flotante** para jugar sin mando: se puede arrastrar y se esconde
  solo al conectar un mando.
- Controles táctiles personalizables (tamaño, posición, opacidad, plantillas),
  vibración al tocarlos y vibración del juego en el teléfono.
- Compatible con mandos; el menú rápido y el lanzador se manejan con ellos.
- Renderizado Vulkan con panorámico adaptado a la pantalla, reflejos en los
  coches, mipmaps, FXAA y FSR, y salida pre-rotada para gastar menos GPU.
- Aviso claro si la carpeta tiene otra versión del juego (por ejemplo PAL).

Detalles técnicos (en inglés) en [android/README.md](android/README.md).

## Créditos

- Port para Android: [cherepavel](https://github.com/cherepavel) —
  [nfsu1-android](https://github.com/cherepavel/nfsu1-android).
- Basado en el port para Nintendo Switch de
  [antoxa2584x](https://github.com/antoxa2584x) —
  [nfsu1-sw](https://github.com/antoxa2584x/nfsu1-sw).
- Toolkit de recompilación: [xboxrecomp](xboxrecomp/).
- Underground: [KB-retro](https://github.com/KB-retro).

## Instalación

1. Necesitas un móvil o consola Android **ARM64** con **Android 11 o superior**.
2. Descarga la APK (la compila el flujo **Android APK** de la pestaña
   *Actions* de este repositorio) e instálala. Si Android lo pide, permite instalar apps de origen desconocido.
3. Copia en el móvil la carpeta del juego **extraída** de tu disco original de
   Xbox **NTSC-U (USA)**: debe contener `default.xbe`, `CARS`, `FRONTEND`,
   `GLOBAL`, `LANGUAGES`, `MOVIES`, `SOUND` y `TRACKS`. Puede estar en la
   memoria interna, una tarjeta SD o un USB. No se admite la ISO sin extraer.
4. Abre **Underground**, pulsa **Elegir carpeta**, elige esa carpeta y
   concede el acceso de lectura.
5. Pulsa **Jugar**. En **Opciones** puedes cambiar gráficos, sonido, idioma,
   controles y rendimiento, y en **Partidas** hacer copias de seguridad.

La carpeta del juego se lee directamente y no se copia dentro de la app:
mantenla disponible mientras juegas. Las partidas, ajustes y registros se
guardan en `Android/data/org.nfsu.android/files/`.

Al actualizar a una APK nueva, normalmente se instala encima. Si Android no lo
permite (la firma puede cambiar entre compilaciones), exporta antes las
partidas en **Partidas → Exportar partidas**, desinstala, instala la nueva e
impórtalas.

## Licencia

Copyright (C) 2026 cherepavel. Modificaciones de Underground (C) 2026
KB-retro.

El código de este proyecto se distribuye bajo la **Licencia Pública General de
GNU, versión 3 o (a tu elección) cualquier versión posterior**
(`SPDX-License-Identifier: GPL-3.0-or-later`). Consulta [LICENSE](LICENSE)
para los términos completos. Este software se ofrece sin ninguna garantía.

El código de terceros conserva sus avisos de copyright y licencia. En
particular, consulta [xboxrecomp/LICENSE](xboxrecomp/LICENSE),
[xboxrecomp/NOTICE](xboxrecomp/NOTICE) y los archivos de licencia de los
submódulos SDL y glslang.

La licencia GPL cubre el código del proyecto, no el ejecutable original del
juego, sus datos, logotipos, ilustraciones ni marcas. Estos siguen sujetos a
los derechos de sus respectivos propietarios; mencionarlos aquí no concede
ninguna licencia sobre ellos.
