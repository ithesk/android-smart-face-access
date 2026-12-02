# Fase 4 · Identidad (SFace) — construcción y verificación

**2026-11-27. Laboratorio. Paquete `lab.id`, versión 4.0, independiente de `lab.pad`/`lab.yunet`/`lab.active`, que no se tocaron.** Identifica rostros ya registrados; no evalúa anti-spoofing ni autoriza accesos. Una similitud alta no es certeza de identidad.

## Pila
Gradle propio (AGP 8.7.3) reutilizando SDK/Gradle de `phase2/.local`. CameraX 1.4.2 (`Preview` + `ImageAnalysis` KEEP_ONLY_LATEST, RGBA_8888, `ImageProxy` cerrado en `finally`). OpenCV 4.10.0 (AAR): `FaceDetectorYN` (YuNet) para detectar y alinear, `FaceRecognizerSF` (SFace) para el embedding de 128. Almacén cifrado con AES-256-GCM y clave no exportable del Android Keystore. Solo `arm64-v8a`. Red de dependencias eliminada con `tools:node="remove"` (manifiesto fusionado: solo CAMERA).

## Modelos
- `yunet.onnx` SHA-256 `8f2383e4…` (igual que Fase 2).
- `sface.onnx` SHA-256 `0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79`, 38 696 353 bytes, de opencv_zoo `face_recognition_sface_2021dec.onnx`. Licencia en `../MODEL_LICENSES.md`. Pendiente: contrastar el SHA con la revisión fijada del zoo.

## Reproducir
```sh
cd ~/android-smart-face-access/phase4
./build.sh :assembleDebug
SER=<serie-del-telefono>
adb -s $SER install -r -t build/outputs/apk/debug/Phase4-debug.apk
```

## Pruebas y evidencia observada
- **Lógica pura, host (TDD, rojo→verde):** `Matcher` — coseno invariante a magnitud; 1:N con umbral y margen sobre el segundo mejor; rechazo de desconocido y ambiguo; galería vacía; verificación 1:1; consistencia de registro. `PASS matcher` (12 asserts).
- **Inferencia real + cifrado en el Redmi, sin cámara:** `SyntheticTest` ejecuta SFace sobre un recorte sintético 112×112 → embedding de **128** finito, y hace round-trip del almacén cifrado por Keystore (guardar/leer preservando nombre, fecha y vector). `OK (1 test)`. Prueba de cableado, no de precisión.
- **Arranque:** la Activity arranca en frío y permanece viva (`lab.id VIVO`), sin excepciones.
- **Aislamiento:** APK sin `INTERNET`; cámara sin conceder; SHA-256 instalado = local (`46b1ae24…`); paquete de prueba retirado; `lab.pad`/`lab.yunet`/`lab.active` y los CSV de Fase 1 intactos.

## App
Tres modos: **Identificar** (1:N por fotograma: YuNet detecta el rostro, SFace extrae el embedding, `Matcher` decide ✔nombre / ambiguo / desconocido con la similitud), **Registrar** (pide un nombre, captura 5 muestras válidas de un solo rostro, verifica consistencia mutua y descarta duplicados contra la galería, y guarda cifrado) y **Usuarios** (lista y borrado). Umbral coseno 0.363 y margen 0.12 **por defecto de OpenCV, no calibrados** para este dispositivo. No se guardan imágenes; los embeddings se cifran.

## Pendiente
Calibrar umbral y margen con datos independientes del registro y medir FAR/FRR por sesión; integrar la prueba de vida (pasiva/activa) antes de cualquier autorización — SFace solo reconoce, no detecta fraude. El registro aún no exige detección de vida. Panel administrativo completo (departamentos, permisos, auditoría) y la integración de fases corresponden a fases posteriores.
