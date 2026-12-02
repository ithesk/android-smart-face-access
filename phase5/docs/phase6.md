# Fase 6 · Modos de funcionamiento — construcción y verificación

**2026-11-27. Versión 6.0. Vive en `phase5/` porque amplía la app integrada.** Muestra y registra resultados; **no acciona ninguna puerta** y no tiene permiso de red.

## Variantes
| Variante | Paquete | Modos | Extras |
|---|---|---|---|
| `lab` | `lab.gate` (actualiza la app de la Fase 5 y conserva sus datos) | asistencia, acceso, laboratorio | métricas en pantalla, registros de diagnóstico, interruptores de capas |
| `terminal` | `lab.terminal` | asistencia, acceso | ninguno |

Ambas son compilaciones de depuración firmadas con la clave de depuración: ninguna es un paquete de producción.

```sh
cd ~/android-smart-face-access/phase5
./build.sh :assembleLabDebug :assembleTerminalDebug :assembleLabDebugAndroidTest
# build/outputs/apk/lab/debug/Phase5-lab-debug.apk · build/outputs/apk/terminal/debug/Phase5-terminal-debug.apk
```

## Qué hace cada modo
- **Asistencia.** Tras la biometría (vida pasiva + identidad): el usuario debe estar activo; se registra ENTRADA o SALIDA alternando; una marca dentro del intervalo mínimo (60 s por defecto, configurable) no se registra; el primer marcaje de un día nuevo es ENTRADA aunque faltara la salida anterior; si el reloj retrocedió no se registra. Si la vida pasiva aprueba pero queda por debajo de 0,97 (configurable, 0 lo desactiva) se pide además un gesto.
- **Acceso.** Tras la biometría (vida pasiva + gestos + identidad): usuario activo, permiso de acceso, día y horario autorizados (admite turnos que cruzan la medianoche) y **PIN** como segundo factor. Tres PIN fallidos bloquean al usuario 60 s. El aviso de PIN caduca a los 20 s y solo vale para la persona que acaba de pasar la biometría. Un usuario nuevo queda activo y **sin** permiso de acceso.
- **Laboratorio** (solo variante `lab`). Muestra qué decidirían las capas seleccionadas en Ajustes (vida pasiva, gestos, identidad). Nunca llega a la sesión: no registra asistencia ni acceso. Sus transiciones se anotan en `files/lab.csv`.

## Datos
- **Usuarios** (`gallery.enc`, AES-256-GCM, Keystore): plantillas, nombre, código de empleado, departamento, activo, permiso, días y horario, y el PIN como PBKDF2-HMAC-SHA256 (120 000 iteraciones, sal de 16 bytes). Formato versión 2; la versión 1 se sigue leyendo. Un archivo ilegible detiene el arranque: nunca se sustituye por una galería vacía. Se escribe en un temporal y se renombra.
- **Eventos** (`databases/events.db`, Room 2.6.1, **sin cifrar**): UUID aleatorio del usuario, código de empleado, hora, tipo (ENTRY, EXIT, ACCESS, DENIED), modo, resultado o motivo, identificador aleatorio de la instalación, estado de sincronización y las dos puntuaciones. Sin nombres, imágenes ni plantillas. También se anotan los rechazos biométricos.
- **Exportación** (Menú → Eventos → Exportar): `eventos-*.csv`, `eventos-*.json` y `odoo-asistencia-*.json` en el directorio externo de la app (`Android/data/<paquete>/files/export`), legible por USB. Las celdas que una hoja de cálculo ejecutaría como fórmula se neutralizan.
- **Odoo.** `Odoo.map` empareja entradas y salidas por empleado en registros `check_in`/`check_out` en UTC, con el código de empleado como `employee_barcode`; deja abiertas las entradas sin salida y lista las salidas huérfanas. Solo es el formato: la app no tiene red, y enviarlo requerirá un componente autenticado aparte.

## Evidencia observada
- **Lógica en host, rojo→verde, con comprobación por mutación:** `PASS rules` (asistencia, acceso, PIN, bloqueo, exportación, Odoo), `PASS desk` (qué ocurre tras la biometría), `PASS gallery` (formato v1 y v2), y `PASS flow` ampliado (escalado por duda, modo laboratorio, interruptores sin efecto fuera de laboratorio). Doce suites en total.
- **En el Redmi, sin cámara, `OK (3 tests)`:** coexistencia de los tres motores (puntuación pasiva `0.46045193`, sin cambio), Room en memoria (inserción, última marca por usuario, filtros) y galería cifrada con política y PIN en un archivo de prueba aparte.
- **Migración con datos reales, solo lectura:** la galería existente se abre con el formato nuevo: 1 usuario, 5 plantillas, sin PIN, sin permiso de acceso. Copia previa en `files/gallery.v1.bak`.
- **Arranque en frío** de ambas variantes: proceso vivo, sin excepciones. Manifiestos fusionados solo con `CAMERA`. SHA-256 instalado = local (`b4439506…`).

## Sin validar
- **Nada de la interfaz nueva se ha usado en vivo**: menú, edición de usuario, diálogo de PIN, lista de eventos, exportación y ajustes solo han compilado y arrancado.
- La prueba con pantalla en modo acceso (Fase 5) sigue pendiente.

## Límites conocidos
- **El menú no tiene credenciales de administrador** (Fase 7): quien tenga el terminal puede cambiar permisos, horarios y PIN, borrar usuarios o desactivar el segundo factor. No apto fuera del laboratorio.
- El horario y el cambio de día dependen del reloj del sistema, que en este teléfono es manipulable.
- Borrar un usuario elimina plantillas y PIN, pero sus eventos permanecen con su UUID y código; no hay política de retención (Fase 10).
- El bloqueo por PIN vive en memoria: reiniciar la app lo borra.
- MediaPipe incluye el componente de telemetría `com.google.android.datatransport` (servicios no exportados y una base de datos local). En el dispositivo tenía 0 eventos en cola y la app no tiene permiso de red; no se ha retirado del manifiesto para no arriesgar un fallo de MediaPipe. Pendiente para el informe de seguridad.
- `androidx.profileinstaller.ProfileInstallReceiver` queda exportado (protegido por el permiso DUMP), como en cualquier app AndroidX.

## 9.1 · Terminal combinado (asistencia + acceso)

Modo `COMBINED`, elegible en el terminal y en el panel web. Una sola pasada por la cámara:

- Todos los usuarios activos marcan ENTRADA/SALIDA como en asistencia (rostro + vida pasiva, gesto solo si hay duda).
- Quien tiene permiso de acceso y está en horario pasa además la comprobación de acceso: gestos y PIN. La marca se
  registra al reconocer el rostro; el PIN solo decide la puerta. Una marca repetida no se registra pero la puerta se ofrece igual.
- Sin permiso de acceso no hay mensaje ni rechazo. Fuera de horario, sin PIN o con PIN bloqueado: la marca queda y se
  registra un `DENIED` con el motivo.
- Sigue sin accionar ninguna puerta.

Lógica en `Desk.authorized` (tipo `COMBINED`) y `Flow.door`; pruebas en `DeskTest` y `FlowTest` (C1–C4), con cinco
mutaciones detectadas. Sin probar en vivo.

## 9.2 · Registro guiado por ángulos

El alta facial ya no toma cinco muestras frontales seguidas. `Enroll` (puro, `EnrollTest`) guía: frente (2 muestras con
vida pasiva) → un lado (15–35°) → el otro lado → frente otra vez (vida pasiva desde cero). Cancela si falla la vida
pasiva, si un paso supera 20 s, si el rostro desaparece más de 1,5 s o si el rostro frontal cambia. Una vista lateral
solo se guarda si coincide con el rostro frontal (≥ 0,363). Sin medir: efecto de las plantillas laterales en falsos
aceptados y en el reconocimiento. Sin probar en vivo.
