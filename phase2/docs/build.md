# Fase 2 · Detección facial y calidad (YuNet) — construcción y verificación

**2026-11-27. Laboratorio. Paquete `lab.yunet`, versión 2.0, independiente de `lab.pad` (Fase 1), que no se tocó.** No identifica personas, no evalúa anti-spoofing, no abre puertas, no guarda imágenes ni pide red.

## Pila
Proyecto Gradle propio (`com.android.application` 8.7.3) con SDK local enlazado en `.local/sdk` (platform 35, build-tools 35.0.0, platform-tools), Gradle 8.9 y JDK 21 de Homebrew. CameraX 1.4.2 (`Preview` + `ImageAnalysis` con `STRATEGY_KEEP_ONLY_LATEST`, salida YUV_420_888, cada `ImageProxy` se cierra en `finally`). Detección con OpenCV 4.10.0 (AAR oficial de Maven Central, incluye `objdetect.FaceDetectorYN` y libs nativas arm64). Solo `arm64-v8a`. UI construida por código, sin recursos XML.

## Reproducir
```sh
cd ~/android-smart-face-access/phase2
./build.sh :assembleDebug            # APK principal
./build.sh :assembleDebugAndroidTest # APK de prueba instrumentada
SER=<serie-del-telefono>   # Redmi por USB (hay otra entrada TCP; usar -s)
adb -s $SER install -r -t build/outputs/apk/debug/Phase2-debug.apk
```
La primera compilación descarga AGP, CameraX y OpenCV de `google()`/`mavenCentral()`.

## Modelo
`src/main/assets/yunet.onnx`, SHA-256 `8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4`, 232 589 bytes, ONNX válido (export pytorch 1.7). Procedencia y licencia en `../MODEL_LICENSES.md` y `licenses/YuNet.txt` (MIT, Shiqi Yu / opencv_zoo). Pendiente: contrastar el SHA-256 con la revisión fijada de opencv_zoo.

## Pruebas y evidencia observada
- **Lógica pura, host (TDD):** `Geometry.clip` (recorte absoluto a los bordes o nulo) y `Quality.reason` (orden determinista: sin_rostro, multiples_rostros, rostro_pequeno, poca_luz, sobreexpuesto, desenfoque, descentrado, ok). Ambas ROJO→VERDE antes de implementar. `PASS clipped and empty crop`, `PASS quality gating`.
- **Inferencia real en el Redmi, sin cámara:** `SyntheticTest` carga `FaceDetectorYN` desde el asset y ejecuta `detect` sobre un fotograma uniforme 320×240; comprueba `meanLuma≈128` y salida vacía o de 15 columnas. `OK (1 test)`. Es prueba de cableado nativo, no de precisión.
- **Latencia solo-detector, fotograma sintético uniforme (sin cámara), medianas de 15:** 640×480 → **66,1 ms**; 1280×720 → **180,0 ms**. No es rendimiento con cámara ni con rostros reales.
- **Aislamiento:** el APK solo declara `CAMERA` (sin `INTERNET`); permiso sin conceder (`appops CAMERA: ignore`) tras las pruebas; SHA-256 instalado = local (`bb8b2cd3…`). Paquete de prueba desinstalado. `lab.pad` y sus `attempts.csv`/`attempts-v2.csv` intactos.

## App
`FaceDetectorYN` (score 0.6, NMS 0.3, topK 50). Cada fotograma: YUV_420_888 → BGR, rotado a vertical según `rotationDegrees`; se fija el tamaño de entrada al del fotograma; se dibujan todos los rostros (caja + 5 puntos) en una capa escalada y reflejada como la vista previa frontal. Métricas en pantalla: nº de rostros, motivo de calidad, resolución real de análisis, latencia, FPS efectivos, luminancia media y nitidez (varianza del laplaciano del recorte). Botón para alternar 640×480 ↔ 1280×720. La detección es por fotograma; las heurísticas de calidad son de laboratorio, no métricas validadas.

## Pendiente presencial
Comprobar encuadre/orientación y espejo de la capa frente a la vista previa, multirrostro, los disparadores de calidad y la latencia y FPS reales con rostros en ambas resoluciones. Nada de esto valida identidad ni anti-spoofing.
