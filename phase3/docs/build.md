# Fase 3 · Detección activa de vida (MediaPipe Face Landmarker + motor de desafíos)

**2026-11-27. Laboratorio. Paquete `lab.active`, versión 3.0, independiente de `lab.pad` (Fase 1) y `lab.yunet` (Fase 2), que no se tocaron.** No identifica personas, no evalúa anti-spoofing pasivo, no abre puertas, no guarda imágenes ni usa red. Un gesto facial por sí solo no es autorización.

## Pila
Proyecto Gradle propio (AGP 8.7.3) reutilizando el SDK y Gradle locales de `phase2/.local`. CameraX 1.4.2 (`Preview` + `ImageAnalysis` KEEP_ONLY_LATEST, salida RGBA_8888, cada `ImageProxy` se cierra en `finally`). MediaPipe `tasks-vision` 0.10.14 (`FaceLandmarker`, RunningMode.IMAGE, blendshapes y matriz de transformación activados). Solo `arm64-v8a`. UI por código.

## Red eliminada
MediaPipe y AndroidX fusionan `INTERNET` y `ACCESS_NETWORK_STATE`; ambos se retiran con `tools:node="remove"`. Verificado en el manifiesto fusionado: solo queda `CAMERA`. Comprobado en el dispositivo: `dumpsys package lab.active` sin `INTERNET`. El reconocimiento de landmarks corre con el modelo local, sin red.

## Reproducir
```sh
cd ~/android-smart-face-access/phase3
./build.sh :assembleDebug
SER=<serie-del-telefono>
adb -s $SER install -r -t build/outputs/apk/debug/Phase3-debug.apk
```

## Modelo
`src/main/assets/face_landmarker.task`, SHA-256 `64184e229b263107bc2b804c6625db1341ff2bb731874b0bcc2fe6544e0bc9ff`, 3 758 596 bytes. Origen: Google `storage.googleapis.com/mediapipe-models/face_landmarker/.../float16/1/face_landmarker.task`. Licencia en `../MODEL_LICENSES.md`.

## Pruebas y evidencia observada
- **Lógica pura, host (TDD, rojo→verde):** `Challenge` (selección aleatoria segura determinista por semilla; paso tras el prompt; sin bypass del orden; cancelación por tiempo, otra_persona, riesgo_pasivo, continuidad; umbrales de giro) — `PASS challenge engine` (8 casos). `Extract` (blink/smile = máximo de pares de blendshapes; yaw/pitch desde matriz fila-mayor; identidad→0, +30°→30) — `PASS extract`.
- **Inferencia real en el Redmi, sin cámara:** `SyntheticTest` crea `FaceLandmarker` desde el asset y ejecuta `detect` sobre un bitmap plano 320×240; `faces=0` como se espera. `OK (1 test)`. Prueba de cableado, no de precisión.
- **Aislamiento:** APK sin `INTERNET`; permiso de cámara sin conceder; SHA-256 instalado = local (`451a713d…`); paquete de prueba retirado; `lab.pad`, `lab.yunet` y los CSV de Fase 1 intactos.

## App
Al pulsar **Iniciar desafío** se eligen 3 acciones con `SecureRandom` (parpadear, sonreír, girar izquierda/derecha, mirar arriba). Cada fotograma: RGBA→bitmap vertical, `FaceLandmarker.detect`, se construye una `Signal` (presencia, token de continuidad que cambia tras un hueco sin rostro, calidad por tamaño del rostro, blink/smile de blendshapes, yaw/pitch de la matriz) y se alimenta al motor, que exige que cada gesto ocurra tras su prompt, en orden, con el mismo rostro continuo. Overlay de landmarks reflejado como la vista previa frontal. `riesgo_pasivo` está cableado en falso: aún no se integra MiniFASNet (eso es Fase 5).

## Pendiente presencial
Confirmar el **signo de yaw/pitch** con giros reales (izquierda/derecha y arriba), calibrar umbrales de blink/smile/pose con personas que consientan, y validar continuidad y cancelaciones en vivo. Nada de esto autoriza acceso ni sustituye la prueba pasiva.
