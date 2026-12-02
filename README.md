# Android Smart Face Access

Convierte un teléfono Android económico en un **terminal biométrico de asistencia y control de acceso**, con
reconocimiento facial y prueba de vida **100 % locales**: sin nube, sin APIs de pago y sin usar el desbloqueo facial
de Android. Incluye panel de administración web, modo quiosco, intercomunicador SIP y gestión de batería.

> **Estado: prototipo de laboratorio.** Desarrollado y probado en un Xiaomi Redmi A5 (Android 15). Las cifras de
> precisión y antifraude **no están medidas con una población real** (ver [Limitaciones](#limitaciones)). La puerta
> está simulada: el terminal registra la orden de apertura pero no acciona ningún relé.

![Terminal: inicio, timbre, en llamada y marca durante una llamada](docs/screenshots/terminal-llamada.png)

## Qué hace

| Función | Detalle |
|---|---|
| **Asistencia** | ENTRADA/SALIDA alternadas por persona, intervalo mínimo entre marcas, cambio de día. |
| **Control de acceso** | Permiso por persona, días y horario (incluido turno nocturno), segundo factor PIN. |
| **Asistencia + acceso** | Una sola pasada: todos marcan; quien puede entrar pasa además gesto + PIN. |
| **Prueba de vida** | Pasiva (MiniFASNet) en cada intento; activa (gestos aleatorios con MediaPipe) en acceso o si hay duda. |
| **Registro guiado** | Frente → un lado → el otro → frente, con prueba de vida al principio y al final. Solo se guardan vectores, nunca fotos. |
| **Intercomunicador** | Botón «Tocar el timbre» hacia una extensión SIP (FreePBX/Asterisk), solo audio; código de apertura por DTMF. El reconocimiento sigue activo durante la llamada. |
| **Panel web** | HTTPS en la red local, servido por la propia app: resumen del día, estado del equipo, personas, eventos, configuración, auditoría. |
| **Quiosco** | Propietario del dispositivo + lock task: Inicio, Recientes, Atrás y la barra de estado no sacan de la app. Salida solo con contraseña. |
| **Energía** | Reposo de pantalla sin rostro, límite de carga (45–50 %) mediante un servicio root aparte. |
| **Exportación** | CSV, JSON y formato para Odoo. |
| **Auditoría** | Cada acción administrativa queda en una cadena SHA-256: una edición o borrado parcial se detecta. |

## Capturas

Todas las capturas usan datos ficticios.

| Estados del terminal | Panel web: resumen |
|---|---|
| ![Entrada registrada, acceso denegado y teclado de PIN](docs/screenshots/terminal-estados.png) | ![Resumen con estado del equipo](docs/screenshots/panel-resumen.png) |

Más: [personas](docs/screenshots/panel-personas.png) · [configuración](docs/screenshots/panel-configuracion.png) ·
[auditoría](docs/screenshots/panel-auditoria.png).

## Probar el panel sin teléfono

```bash
python3 examples/demo-panel/demo_server.py
# abrir http://127.0.0.1:8765  · contraseña: demo-1234
```

Sirve los archivos reales del panel (`phase5/src/main/assets/web`) con personas, eventos y lecturas inventadas.
Más ejemplos (API, exportaciones, centralita de pruebas) en [`examples/`](examples/README.md).

## Arquitectura

```
CameraX ─► YuNet (detección + calidad) ─► MiniFASNet/ncnn (vida pasiva, media de 3 fotogramas)
                                       ├► SFace (vector 128-D) ─► Matcher 1:N (umbral + margen)
                                       └► MediaPipe Face Landmarker (pose, parpadeo, sonrisa)
                     │
                     ▼
     Flow / Policy / Session / Challenge     ← lógica pura, probada en el PC
                     │
                     ▼
     Desk (asistencia, acceso, PIN) ─► Room (eventos) · AuditDb (cadena SHA-256)
                     │
     Web (HTTPS) · Intercom (Linphone SIP) · Kiosk · Standby · Charge
```

- Todo lo que decide (`Policy`, `Flow`, `Desk`, `Rules`, `Enroll`, `AdminGate`, `WebGuard`, `DoorCode`…) es Java puro
  sin Android, con **18 suites de prueba** que se ejecutan en el PC en segundos y se validaron por mutación.
- Galería biométrica cifrada con AES-256-GCM y clave del Android Keystore. Ninguna imagen sale del teléfono.
- El panel web exige contraseña (PBKDF2), CSRF por sesión, control de origen y `Host` con IP literal (anti DNS-rebinding).

## Estructura

| Carpeta | Contenido |
|---|---|
| `phase5/` | **La app integrada** (`lab.gate`): variantes `lab` (con modo laboratorio) y `terminal`. |
| `phase5/tests/` | Pruebas de lógica en el PC. |
| `phase5/src/androidTest/` | Pruebas en el dispositivo (sin cámara). |
| `android/`, `phase2/`–`phase4/` | Prototipos por fases: vida pasiva, detección, vida activa, identidad. |
| `scripts/` | Descarga de modelos, perfil del dispositivo, límite de carga (Magisk), centralita de pruebas. |
| `docs/`, `phase5/docs/` | Decisiones, mediciones y documentación por fase. |
| `examples/` | Panel de demostración y ejemplos de API y exportación. |

## Compilar

Requisitos: JDK 21, Android SDK (compileSdk 35), Gradle 8.9. Probado en macOS.

```bash
./scripts/fetch-models.sh          # descarga modelos y bibliotecas de terceros y verifica su SHA-256
cd phase5
# pruebas de lógica en el PC
mkdir -p .localtests
javac -d .localtests $(grep -L -E 'android\.|androidx\.|org\.linphone|org\.opencv|com\.google|BuildConfig|Main ' src/main/java/lab/gate/*.java) tests/*.java
for t in tests/*.java; do java -cp .localtests lab.gate.$(basename $t .java); done
# APK (con local.properties apuntando a tu SDK, o ANDROID_HOME definido)
gradle :assembleLabDebug :assembleTerminalDebug
adb install -r -t build/outputs/apk/lab/debug/Phase5-lab-debug.apk
```

Los pesos de los modelos **no están en el repositorio**: `fetch-models.sh` los baja de sus orígenes en revisiones
fijas (opencv_zoo, MediaPipe, Minivision) y aborta si algún hash no coincide.

### Primer arranque

1. Abrir la app → ⚙ → crear la contraseña de administrador (no hay valor por defecto ni recuperación).
2. ⚙ → Registrar usuario, con el consentimiento de la persona.
3. Opcional: ⚙ → Administración web → Activar, y entrar a `https://<ip-del-teléfono>:8443` comprobando la huella del certificado.
4. Opcional, quiosco: `adb shell dpm set-device-owner lab.gate/lab.gate.KioskAdmin` (teléfono sin cuentas) y después ⚙ → Modo quiosco.
   Para salir: ⚙ → Salir de la app. Salida de emergencia: `adb shell dpm remove-active-admin lab.gate/lab.gate.KioskAdmin`.

## Limitaciones

- **Sin métricas de precisión ni de antifraude con población real.** Los umbrales (`ID_THR=0.363`, vida pasiva 0.915)
  son valores de partida medidos con una sola persona. Antes de usarlo para algo más que pruebas hay que calibrarlo
  con muchas personas, fotos impresas, pantallas y máscaras.
- Un teléfono rooteado no es un dispositivo de confianza: con root se pueden leer o alterar datos y auditoría.
- La puerta está simulada (`Door.Simulated`).
- El panel web usa un certificado autofirmado: hay que comparar la huella la primera vez.

## Licencias de terceros

| Componente | Licencia |
|---|---|
| SFace, YuNet (opencv_zoo) | Apache-2.0 / MIT |
| MediaPipe Face Landmarker | Apache-2.0 |
| MiniFASNet y motor ncnn de Minivision | Apache-2.0 (procedencia de los pesos sin documentar por separado; ver `MODEL_LICENSES.md`) |
| OpenCV, ncnn | Apache-2.0 / BSD-3-Clause |
| Linphone SDK | GPLv3, compatible con la licencia del proyecto |
| Geist / Geist Mono | SIL OFL 1.1 |

Detalle y fuentes en [`MODEL_LICENSES.md`](MODEL_LICENSES.md). Los pesos de los modelos no se redistribuyen aquí:
cada uno se descarga de su origen y queda sujeto a su propia licencia.

## Licencia

Software libre y gratuito bajo la [GNU GPL v3](LICENSE): cualquiera puede usarlo, estudiarlo, modificarlo y
compartirlo, siempre que las versiones que distribuya sigan siendo libres bajo la misma licencia. Se ofrece tal cual,
sin garantía; quien lo instale es responsable de cumplir la normativa de protección de datos biométricos de su país
y de obtener el consentimiento de las personas registradas.
