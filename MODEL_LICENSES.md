# Licencias y procedencia de los modelos — fases 0/1

## Fase 4 · SFace (identidad)
Modelo `sface.onnx` = opencv_zoo `face_recognition_sface_2021dec.onnx` (SHA-256 `0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79`, 38 696 353 bytes). Runtime OpenCV 4.10.0 `FaceRecognizerSF` (Apache-2.0). SFace (Apache-2.0 en opencv_zoo); a diferencia de ciertos pesos de InsightFace restringidos a investigación, SFace simplifica el licenciamiento comercial. Plantillas cifradas con AES-256-GCM (Android Keystore). Pendiente: contrastar el SHA con la revisión fijada del zoo.

## Fase 3 · MediaPipe Face Landmarker (vida activa)
Modelo `face_landmarker.task` (SHA-256 `64184e229b263107bc2b804c6625db1341ff2bb731874b0bcc2fe6544e0bc9ff`, 3 758 596 bytes), descargado de Google (mediapipe-models, float16/1). Runtime `com.google.mediapipe:tasks-vision:0.10.14` (Apache-2.0). Permisos de red de las dependencias eliminados con `tools:node="remove"`; la app funciona offline con el modelo local.

## Fase 2 · YuNet (detección)
Modelo `yunet.onnx` (SHA-256 `8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4`, 232 589 bytes). Origen: opencv_zoo, face_detection_yunet, autor Shiqi Yu. Licencia MIT (copia en `phase2/licenses/YuNet.txt`). Runtime: OpenCV 4.10.0 (Apache-2.0), AAR oficial de Maven Central con `FaceDetectorYN`. CameraX 1.4.2 y AndroidX (Apache-2.0). Pendiente: contrastar el SHA-256 con la revisión fijada del zoo.

**Estado: prototipo; distribución comercial no validada.** Los dos repositorios de Minivision incluyen `LICENSE` Apache-2.0 en la raíz. No encontré una licencia independiente junto a los cuatro archivos de `resources/` ni junto a los siete de `engine/src/main/assets/`. Esto no demuestra una prohibición comercial de MiniFASNet, pero tampoco documenta por separado el origen y los derechos de cada peso o de sus datos de entrenamiento.[1][2]

| Componente | Qué está documentado | Acción antes de distribuir |
|---|---|---|
| Código Python y motor Android de Minivision | Licencia de raíz Apache-2.0.[1][2] | Entregar copia de la licencia; conservar avisos pertinentes, identificar archivos modificados y reproducir atribuciones de NOTICE si aplican. La licencia no otorga derechos generales de marca ni garantía de funcionamiento.[3] |
| Clasificadores MiniFASNet | Los `.pth` y los pares NCNN `.param`/`.bin` están en los árboles oficiales. El modelo privado de mayor precisión mencionado en el README no es ninguno de estos archivos.[1][2] | Registrar revisión y hash; para publicación comercial, documentar el alcance sobre pesos y datos con el titular si no hay otra evidencia. No atribuir las métricas del modelo privado al APK. |
| Detector facial | Python distribuye `Widerface-RetinaFace.caffemodel`; el README cita RetinaFace de InsightFace. Android distribuye `detection.bin` y `.param` sin ficha individual en ese directorio.[1][2] | InsightFace distingue código MIT de datos/modelos de investigación no comercial. Una referencia al algoritmo no prueba que estos bytes sean un checkpoint de InsightFace ni que tengan esas mismas condiciones. Confirmar la cadena de procedencia del detector concreto o sustituirlo por uno con derechos claros.[4] |
| Bibliotecas nativas Android | En `engine/src/main/cpp/include`, `ncnn/net.h` declara BSD-3-Clause; `opencv2/core/version.hpp` identifica cabeceras 3.4.2 y `opencv2/core.hpp` conserva condiciones y autores. Se distribuyen `libncnn.a` y bibliotecas OpenCV precompiladas para ARM.[2] | Conservar avisos BSD, condiciones y descargos también al distribuir binarios. No confundir la versión de las cabeceras con una auditoría de todo lo enlazado. Inventariar los binarios que efectivamente incluya el APK. |

Los ejemplos fotográficos se usan desde el clon de investigación; este trabajo no los redistribuye ni acredita permisos sobre las personas fotografiadas. Esta página no sustituye los textos de licencia ni constituye una autorización de lanzamiento.

## Fuentes

[1] Minivision, repositorio Python: https://github.com/minivision-ai/Silent-Face-Anti-Spoofing/tree/b6d5f04ad78778917853b25c778acef6d5626d15

[2] Minivision, repositorio Android: https://github.com/minivision-ai/Silent-Face-Anti-Spoofing-APK/tree/83329c97ba1153e2bbdd374dee1b5d33a7367dc7

[3] Apache License 2.0, §§ 4, 6–8: https://www.apache.org/licenses/LICENSE-2.0

[4] InsightFace, sección License: https://github.com/deepinsight/insightface

## 8.0 · Linphone SDK (intercomunicador SIP)
`org.linphone:linphone-sdk-android:5.4.128`, GPLv3. Distribuir la app cerrada exige licencia comercial de Belledonne Communications o sustituir la pila. Decisión pendiente. Detalle: `phase5/docs/intercom.md`.
