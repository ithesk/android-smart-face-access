# Administración web y pantalla completa

**2026-11-28. Versión 7.1, en `phase5/`.** Decisión del propietario: servidor HTTPS dentro de la propia app biométrica.

## Qué cambia en el modelo de seguridad
- **La app ahora declara `INTERNET`.** Hasta la 7.0 no tenía ningún permiso de red. La biometría sigue siendo local y la app no inicia conexiones salientes, pero el sistema ya no lo impide: es código lo que lo garantiza, no el permiso.
- Por eso se **retiró del manifiesto el transporte de telemetría** que MediaPipe arrastra (`com.google.android.datatransport`: dos servicios y un receptor). MediaPipe sigue funcionando sin él (prueba de coexistencia en dispositivo).
- Con la web activa, cualquier equipo de la misma red puede intentar la contraseña de administrador.

## Cómo se usa
1. En el terminal: ⚙ → contraseña → **Administración web** → Activar. Viene **apagada** y solo se enciende desde el terminal.
2. Esa pantalla muestra la dirección (`https://<IP>:8443`) y la huella SHA-256 del certificado.
3. El navegador avisará de un certificado no reconocido: es autofirmado, generado en el Keystore del teléfono. Comparar la huella antes de aceptar.
4. Entrar con la contraseña de administrador.

## Qué se puede hacer
Usuarios (código, departamento, activo, permiso, días, horario, PIN, eliminar), eventos y descarga CSV/JSON/Odoo, modo, ajustes, auditoría y diagnóstico.
**No** se puede: alta facial ni cambiar o crear la contraseña de administrador (solo en el terminal).

## Controles
- TLS 1.2/1.3, clave EC P-256 no exportable del Keystore.
- Sesión por cookie `HttpOnly; Secure; SameSite=Strict`; 10 min de inactividad, 8 h como máximo, 4 sesiones.
- Toda escritura exige un token CSRF por sesión; se rechazan peticiones de otro origen y las dirigidas a un nombre de host (rebinding DNS).
- 5 contraseñas fallidas bloquean **la web** 5 minutos. No bloquean la entrada desde el terminal, para que nadie en la red pueda dejar fuera al administrador.
- Entrar por web **no** abre el panel del terminal.
- Solo GET y POST, cuerpos de formulario, límites de 8 KB de cabeceras y 16 KB de cuerpo, una petición por conexión, 4 hilos.
- CSP sin scripts en línea; la página escribe los datos como texto, nunca como HTML.
- Todo cambio hecho por web queda en la auditoría con prefijo `web_` y la IP de origen; nunca el PIN ni la contraseña.
- Cambiar la contraseña en el terminal o desactivar la web cierra todas las sesiones web.

## Pantalla completa
Las barras del sistema se ocultan; deslizar desde el borde las muestra un momento. **No es modo quiosco**: se puede salir de la app (Fase 13).

## Evidencia observada
- Host, rojo→verde: `PASS web` (análisis de peticiones y límites, sesiones, reglas de acceso, validación de ediciones, JSON). Nueve mutaciones, nueve detectadas. Catorce suites en total.
- Redmi: apretón TLS 1.3 real con la clave del Keystore (`TLS_AES_128_GCM_SHA256`); `OK (6 tests)` en `lab.gate`.
- Redmi, variante `terminal` en instalación desechable con un usuario sintético: recorrido completo por HTTPS (`WebE2ETest`, `OK`): sin sesión todo da 401, CSRF y origen, edición con PIN, modo, ajustes, exportación, auditoría sin PIN ni contraseña, borrado, cierre de sesión, bloqueo por intentos y apagado.
- La página y su JavaScript, en un navegador real contra un servidor simulado: entrada, pestañas, edición, mensajes de error, y un nombre con HTML malicioso mostrado como texto.
- `lab.gate` 7.1 instalado: arranca, puerto 8443 cerrado mientras la web está apagada, SHA-256 instalado = local (`2cf3ef51…`).

## Sin validar
- **Nadie ha entrado todavía a la web real del teléfono desde un navegador**: la página se probó contra un simulador y el servidor con un cliente de pruebas, no los dos juntos.
- El aviso de certificado en cada navegador, y Safari/iOS en particular.
- Comportamiento si cambia la IP del teléfono o se cae la Wi-Fi.

## Límites
- Certificado autofirmado: si no se compara la huella, alguien en la red puede interponerse y capturar la contraseña.
- El bloqueo por intentos de la web vive en memoria y es global: un atacante en la red puede mantener la web bloqueada (no el terminal).
- El servidor vive mientras la app está abierta en pantalla.
- El archivo `databases/com.google.android.datatransport.events` de versiones anteriores sigue en el teléfono, vacío.
