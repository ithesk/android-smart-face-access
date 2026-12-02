# Android: construcción y verificación en el Redmi

**2026-11-27. Fases 0/1; laboratorio.** Directorio `~/android-smart-face-access/android`; APK `dist/pad-lab.apk`; paquete `lab.pad`, actividad `lab.pad/.Main`. Versión instalada 0.1 (1), minSdk 26, targetSdk 34, ABI arm64-v8a. No hay Gradle/Maven en la ruta de construcción. Se comprobó en el Redmi `25028RN03L`, API 35, páginas de 4096 bytes; no se afirma compatibilidad con dispositivos de páginas de 16 KiB.

## Herramientas, fuentes y reproducción

`src/` contiene UI, estados, CSV y puente Java; `vendor/` contiene licencia, fuentes C++ de `engine`, assets y bibliotecas ARM64 del commit MiniVision `83329c97ba1153e2bbdd374dee1b5d33a7367dc7`. Se compilan los JNI con Clang del NDK y `libncnn.a`; se empaquetan `libengine.so`, `libopencv_core.so` y `libopencv_imgproc.so` sin símbolos de depuración. No se incluyen `libopencv_imgcodecs.so`, el JPEG de demostración ni la clave de ejemplo. Detalles legales en `../MODEL_LICENSES.md`.

El host macOS tiene JDK 21 de Homebrew. Para reconstruir aquí, no se requieren red ni descargas:

```sh
cd ~/android-smart-face-access/android
./build.sh
adb -d install --no-incremental -r dist/pad-lab.apk
adb -d shell am start -W -n lab.pad/.Main  # solo abre la pantalla detenida
bash tests/device-smoke.sh                  # instala prueba auxiliar, la ejecuta y desinstala
adb -d shell dumpsys package lab.pad | rg 'targetSdk|CAMERA: granted'
adb -d shell cmd appops get lab.pad CAMERA
adb -d shell am force-stop lab.pad
```

Para un nuevo host macOS, descargar de `https://dl.google.com/android/repository/` y descomprimir en `android/.toolchain/` estos tres archivos. SHA-1 oficiales del índice de Google comprobados en las copias locales:

| Archivo | SHA-1 | Carpeta extraída |
|---|---|---|
| `platform-35_r02.zip` | `0bb560a90a7a2cbd0dd8348224d518b638fe7949` | `android-35/` |
| `build-tools_r35_macosx.zip` | `93ab8ce91230e067b5add4bfa79919c52b27f072` | `android-15/` |
| `android-ndk-r25c-darwin.zip` | `75717f3473973c3630e772ec916de380157a593a` | `android-ndk-r25c/` |

`build.sh` usa Java 21, D8, aapt, zipalign y apksigner. Firma con clave de laboratorio generada localmente en `.signing/`, excluida del repositorio. No compartir clave ni contraseña. Un host con otra clave no podrá actualizar el APK instalado sin desinstalarlo (la desinstalación borra los intentos).

## Evidencia observada

- Rojo: `javac tests/LabTest.java` falló por ausencia de `Lab`; el contrato de paquete falló con `AssertionError: falta APK`. Verde: `./build.sh` emitió `PASS: gating, continuity, scores and CSV` y `PASS: paquete sin imágenes, tres pesos, JNI ARM64 y solo CAMERA`. Firma v2/v3 válida, un firmante.
- `adb -d install -r dist/pad-lab.apk`: `Success`. `am start -W`: `Status: ok`, `LaunchState: COLD`, `Activity: lab.pad/.Main`, `TotalTime: 981` ms en el primer arranque. No es latencia de inferencia.
- `shasum -a 256 dist/pad-lab.apk` y `adb -d shell sha256sum` de la ruta devuelta por `pm path lab.pad`: ambos `e2dd0bfeea0d2db903faf3cdfbda72adeff061e9a71775be042e7b81d74dbc4a`.
- Prueba instrumental en el propio Redmi, sin abrir cámara: se cargaron ambos modelos PAD y el detector; el búfer NV21 gris uniforme no detectó caras; la prueba forzó un rectángulo geométrico SOLO para ejercitar los dos clasificadores. Resultado: `PASS synthetic NV21: faces=0; forced geometric ROI finite score=0.46045193; no camera`, código `-1` (RESULT_OK). Este número **no** evalúa personas ni eficacia; la aplicación normal no clasifica un cuadro sin una cara. Prueba auxiliar retirada; paquete principal instalado y detenido.
- Permiso `android.permission.CAMERA: granted=false`; appops `CAMERA: ignore`; no existía directorio privado `files/` ni CSV real después del smoke. No se tomó fotografía ni se abrió sesión con un participante. Sin permiso INTERNET ni almacenamiento externo. No hay reconocimiento, entrenamiento ni control de acceso.

## Uso supervisado y datos

En vertical, seleccionar presentación y luz; **Iniciar intento**. Si Android pide permiso, conceder y pulsar **Iniciar** de nuevo. Solo entonces abre cámara frontal, vista previa efímera NV21. Se analiza un cuadro a la vez. Un solo rostro y luminancia media de 35 a 225 habilitan el scoring; esta heurística no mide toda la calidad. Se muestra la media móvil de hasta tres scores: solo se emite decisión después de tres cuadros válidos consecutivos; media ≥0.915 → real probable, inferior → falso probable. Si la captura deja de ser válida se reinicia la ventana. Umbral de laboratorio, no calibrado en este Redmi. Fijar duración antes de la evaluación: el CSV usa el estado al detener y no el mejor resultado del intento.

Se muestran tiempo del análisis del cuadro (detección + PAD cuando aplica), FPS efectivos procesados desde inicio y temperatura **de batería**, no del procesador. **Detener y guardar** cierra la cámara y escribe una fila en `files/attempts.csv` privado. Salir de la actividad cierra la cámara y marca el intento como interrumpido. El archivo incluye ID aleatorio, fecha en epoch ms, etiqueta, luz, estado, score, umbral, duración, cuadros, latencia media, FPS y temperatura inicial/final. No incluye imágenes ni nombres. Para extraer solo el CSV después de intentos supervisados:

```sh
adb -d exec-out run-as lab.pad cat files/attempts.csv > attempts.csv
```

**Pendiente presencial:** comprobar encuadre/orientación frontal, estados con personas y objetos consentidos, guardado de intentos reales y rendimiento térmico sostenido con el protocolo de `../TEST_PLAN.md`. No se midieron APCER/BPCER. El APK es depurable para la extracción USB del CSV; no es un paquete de producción.
