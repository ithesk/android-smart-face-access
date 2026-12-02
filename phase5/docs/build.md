# Fase 5 · Motor biométrico integrado — construcción y verificación

**2026-11-27. Laboratorio. Paquete `lab.gate` 5.0, independiente de las apps de las fases 1–4, que no se tocaron.** Muestra y registra un resultado; **no acciona ninguna puerta** ni escribe asistencia en ningún sistema.

## Flujo
`CameraX → vida pasiva → detección + calidad → identidad → vida activa (solo modo acceso) → política → sesión`

| Etapa | Motor | Procedencia |
|---|---|---|
| Vida pasiva | MiniFASNet V2 + V1SE sobre ncnn (`libengine.so`, detector y recorte propios) | binario y puente JNI de la Fase 1, sin cambios |
| Detección y alineado | YuNet, OpenCV 4.10.0 `FaceDetectorYN` | Fase 2 |
| Identidad | SFace, `FaceRecognizerSF`, galería cifrada AES-256-GCM (Keystore) | Fase 4 |
| Vida activa | MediaPipe Face Landmarker 0.10.14 + motor de desafíos | Fase 3 |

## Reglas (clases puras, con pruebas)
- `Policy`: asistencia exige calidad + vida pasiva + identidad; acceso añade vida activa; laboratorio **nunca** autoriza. Una identidad correcta no compensa una vida pasiva fallida. Una vida pasiva inconclusa (NaN) queda pendiente, no aprueba.
- `Window`: la vida pasiva decide con la media de 3 fotogramas válidos consecutivos (regla de la Fase 1); un fotograma inválido la reinicia. Umbral 0,915.
- `Session`: autorizar requiere 3 decisiones consecutivas para la misma identidad. Un fallo de vida (pasiva o activa) deniega al instante y queda retenido 3 s: los fotogramas buenos posteriores no rescatan la sesión. Los rechazos de identidad necesitan la misma racha. Tiempos monótonos (`System.nanoTime`).
- `Gate`: no repite la autorización de la misma identidad durante 10 s.
- `Flow`: orquestación por fotograma (vida pasiva, desafío, identidad, política, sesión), pura y cubierta por `FlowTest` con secuencias completas, incluidas las que fallaron en el dispositivo. `Main` solo convierte imágenes y llama a los motores.
- En acceso, el desafío (2 gestos aleatorios entre parpadear, sonreír, mirar arriba y girar a un lado; `SecureRandom`; 6 s por gesto) solo empieza con vida pasiva aprobada. Solo se ofrece a un rostro ya reconocido y queda ligado a esa identidad. Se cancela si falta el rostro o la calidad más de 1,5 s, si aparece otro rostro o si la vida pasiva indica riesgo. Parpadeo y sonrisa cuentan cuando, tras el aviso, se vio el estado relajado y después el gesto.
- La vida pasiva solo se evalúa con pose conocida, frontal (|giro| ≤ 10°) y quieta (cambio ≤ 5° entre fotogramas) mientras hay desafío. Fuera de eso queda «no evaluada», nunca aprobada, y se exige de nuevo de frente tras los gestos y antes de autorizar.
- Un desafío superado vale 5 s y solo para el mismo rostro continuo.
- `Continuity`: el rostro se considera el mismo si la ausencia no supera 1,5 s.
- El registro exige vida pasiva aprobada en cada muestra, 5 muestras coherentes y que la persona no esté ya registrada.

Umbrales de vida (0,915), identidad (0,363) y margen (0,12) son valores iniciales **sin calibrar** para este equipo.

## Reproducir
```sh
cd ~/android-smart-face-access/phase5
JH=/opt/homebrew/opt/openjdk@21/bin
$JH/javac -d .localtests src/main/java/lab/gate/{Policy,Gate,Session,Window,Matcher,Challenge,Signal,Extract,Continuity,Flow}.java tests/*.java
for t in PolicyTest SessionTest WindowTest MatcherTest ChallengeTest ExtractTest ContinuityTest FlowTest; do $JH/java -cp .localtests lab.gate.$t; done
./build.sh :assembleDebug :assembleDebugAndroidTest
adb -s <serie-del-telefono> install -r -t build/outputs/apk/debug/Phase5-debug.apk
```
`src/main/jniLibs/arm64-v8a/` contiene `libengine.so`, `libopencv_core.so` y `libopencv_imgproc.so` copiados de `../android/build/lib/arm64-v8a/` (se regeneran con `../android/build.sh`).

## Evidencia observada
- **Lógica en host (TDD, rojo→verde):** `PASS policy and gate`, `PASS session`, `PASS window`, `PASS matcher`, `PASS challenge engine`, `PASS extract`. La prueba de sesión destapó y corrigió un fallo real: con vida pasiva NaN la política habría autorizado.
- **Tres pilas nativas en un proceso, en el Redmi, sin cámara (`CoexistTest`, `OK (1 test)`):** la app lleva dos copias de OpenCV (las del motor pasivo y `libopencv_java4.so`) más MediaPipe. La puntuación pasiva sobre una entrada sintética fija fue `0.46045193` antes y después de cargar y ejecutar YuNet, SFace y MediaPipe, idéntica al valor de la Fase 1 aislada. No se observó interferencia en esa entrada; no es una prueba de precisión.
- **Arranque en frío:** proceso vivo, sin excepciones; la Activity inicializó los motores y llegó a la petición de permiso de cámara (981→2170 ms de arranque total, no es latencia biométrica).
- **Aislamiento:** manifiesto fusionado solo con `CAMERA`; permiso sin conceder; SHA-256 instalado = local (`a8171ad9…`); paquete de prueba retirado; apps y CSV de fases anteriores intactos. APK de 70 MB.

## Registro
`files/events.csv` (privado): una fila por resultado de sesión con época, modo, resultado, motivo, media de vida pasiva, similitud, UUID aleatorio del usuario y ms del fotograma. Sin nombres, imágenes ni embeddings.
```sh
adb -s <serie-del-telefono> exec-out run-as lab.gate cat files/events.csv
```

## Historial de defectos hallados en vivo (modo acceso)
Sesiones de un operador; ver `challenges.csv` y `events*.csv` en el dispositivo.
- 5.0: 3 de 5 intentos genuinos rechazados. 5.1 añadió diagnóstico: de 10 desafíos, 5 sin giro superados y 5 con giro fallidos (signo del giro, vida pasiva 0,845–0,855 con la cabeza a 37–39°, un fotograma sin landmarks).
- 5.2: de 5 desafíos, 2 superados; persistían la vida pasiva evaluada sin pose conocida (0,40), la cancelación por un fotograma sin calidad y un rechazo por vida pasiva (0,62) al volver al frente.
- 5.3: reglas anteriores, giro sin dirección y orquestación movida a `Flow` con pruebas; comprobado por mutación que las pruebas detectan cada defecto reintroducido. **Sin validar en vivo.**
- 5.3 en vivo: 4 desafíos, 2 superados (uno autorizado, otro correctamente suprimido por el intervalo). Fallos: una sonrisa de 0,94 no contada (se exigía el salto entre dos fotogramas consecutivos) y pérdida del rostro durante 3 fotogramas tras girar 27° (la tolerancia de 2 fotogramas equivalía a ~350 ms).
- 5.4: los gestos cuentan si se vio el estado relajado tras el aviso, aunque crezcan en varios fotogramas; la tolerancia de continuidad es de 1,5 s por tiempo; el desafío solo se ofrece a un rostro reconocido con vida pasiva aprobada y queda ligado a esa identidad; un desconocido se rechaza sin desafío. **Sin validar en vivo.**
- Sin resolver: el sentido del giro. En los intentos de un solo lado el ángulo fue negativo tanto al pedir izquierda como derecha; no se sabe hacia dónde giró la persona. Por eso el gesto acepta cualquier lado, lo que reduce la variedad del desafío de 5 a 4 gestos.

## Límites y pendiente
- **Sin validar en vivo todavía.** Falta comprobar con personas: genuino registrado, no registrado, y foto/vídeo en pantalla de un registrado, en asistencia y en acceso.
- La galería de `lab.id` no se comparte: hay que registrarse de nuevo en esta app (clave de Keystore distinta).
- Las cuatro etapas detectan el rostro por separado; se exige exactamente un rostro en todas, pero no hay una prueba criptográfica de que sea el mismo recorte.
- Latencia por fotograma: suma de etapas mostrada en pantalla; sin medir P50/P95 por sesión.
- Sin segundo factor, sin horarios ni permisos, sin registro de asistencia persistente, sin panel administrativo ni auditoría: fases 6, 7 y 10.
- El teléfono está rooteado y con arranque `orange`: no es una autoridad de acceso.

## Paquete de fuentes
El archivo de fuentes omite `phase5/src/main/assets/` y `phase5/src/main/jniLibs/` porque son copias: los modelos salen de `android/vendor/assets/`, `phase3/src/main/assets/` y `phase4/src/main/assets/`; las bibliotecas, de `android/build/lib/arm64-v8a/`.
