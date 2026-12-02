# Android Smart Face Access — laboratorio PAD 0.2

Desde 0.2, exportar con `adb -d exec-out run-as lab.pad cat files/attempts-v2.csv > attempts-v2.csv`. El archivo anterior queda intacto. La columna `ever_real_probable` indica si hubo alguna decisión real durante el intento; `real_probable_frames` cuenta cuadros con esa decisión, no intentos; `peak_decision_score` es el máximo de las medias utilizadas para decidir, vacío si nunca hubo decisión. El umbral y el campo de estado final no cambiaron.

Abrir «PAD · Laboratorio», seleccionar tipo de presentación y luz, iniciar y conceder cámara. Si se solicita permiso, volver a pulsar Iniciar. Mantener el teléfono vertical; detener y guardar una vez por presentación. No controla puertas ni registra identidades. APK: `android/dist/pad-lab.apk`. Reproducción, instalación y exportación: `docs/build.md`. Antes de evaluar leer `TEST_PLAN.md`, `SECURITY.md` y `MODEL_LICENSES.md`.
