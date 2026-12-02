# Fase 7 · Interfaz de terminal y panel de administración

**2026-11-28. Versión 7.0, en `phase5/`.** Muestra y registra; no acciona ninguna puerta; sin permiso de red.

## Pantalla principal
- Arriba: hora, fecha (en español aunque el teléfono esté en otro idioma) y modo.
- Centro: cámara con un óvalo guía que toma el color del estado.
- Abajo: una franja con el estado y una sola instrucción a la vez. Gris = en espera, amarillo = validando, verde = aceptado, rojo = rechazado (azul = laboratorio).
- Indicaciones de posición sin «izquierda/derecha» (la vista está espejada): acércate, aléjate, centra el rostro, poca luz, un solo rostro.
- El nombre solo aparece al aceptar. Un rechazo no muestra nombre ni puntuaciones.
- Tono breve al aceptar o rechazar (se puede desactivar). Las métricas solo existen en la variante `lab` y se pueden ocultar.
- Ya no hay botones de modo, registro ni menú a la vista: todo está tras el engranaje ⚙.

## Administración
- **Contraseña obligatoria.** Sin valor por defecto: la primera vez se crea (mínimo 8 caracteres, se rechazan las triviales). Sin recuperación: si se pierde hay que borrar los datos de la app.
- Se guarda solo sal + PBKDF2-HMAC-SHA256 (120 000 iteraciones) en `admin.enc`, cifrado con AES-256-GCM y clave del Keystore. Un archivo ilegible detiene el arranque; nunca equivale a «sin contraseña».
- Cinco fallos bloquean 5 minutos; la cuenta de fallos sobrevive a reiniciar la app (el tiempo de bloqueo en curso no).
- La sesión se cierra a los 2 minutos sin actividad, al salir del menú y al empezar un registro biométrico. Una petición de contraseña sin responder se cierra al minuto.
- Mientras el panel está abierto el terminal no procesa rostros.
- Funciones: registrar usuario, usuarios (editar, PIN, eliminar), eventos y exportación, modo, ajustes, historial de auditoría, diagnóstico, cambiar contraseña.

## Auditoría
`databases/audit.db` (Room). Cada entrada lleva el SHA-256 de la anterior: editar, borrar o reordenar una entrada se detecta y el panel lo avisa. Se registran: creación y cambio de contraseña, entradas, fallos y bloqueos, altas, ediciones (qué campo cambió, nunca el PIN), bajas, cambios de modo y de ajustes, exportaciones. Los usuarios se identifican por su UUID.

## Evidencia observada
- Host, rojo→verde: `PASS admin` (contraseña, bloqueo, sesión, persistencia, cadena de auditoría, guía de posición). Siete mutaciones introducidas, las siete detectadas. Trece suites en total.
- Redmi, sin cámara: `OK (5 tests)`, incluida la credencial cifrada en un archivo de prueba y la cadena de auditoría en Room.
- Arranque en frío de ambas variantes sin excepciones; manifiestos sin permisos de red; SHA-256 instalado = local (`57597e07…`).
- En el teléfono: la pantalla nueva registró ENTRADA, SALIDA y un duplicado con el propietario delante; el engranaje abre «Crear contraseña de administrador».
- Defecto encontrado y corregido en esa prueba: el diálogo de contraseña se cerraba solo, porque el control de caducidad actuaba antes de haber sesión.

## Sin validar
- Nadie ha creado la contraseña ni recorrido el panel en el dispositivo: entrada, bloqueo, caducidad, edición, auditoría y diagnóstico solo están probados como lógica.
- Modo acceso con la interfaz nueva; tonos; legibilidad a distancia.

## Límites
- La cadena de auditoría detecta alteraciones parciales; con root se puede reescribir entera o borrar `admin.enc` junto con los datos. En este teléfono (root, arranque no verificado) la contraseña frena a quien usa la pantalla, no a quien tiene ADB.
- Sin modo quiosco: se puede salir de la app con los botones del sistema (Fase 13).
- El bloqueo por tiempo se reinicia al reiniciar la app.
- Borrar un usuario no borra sus eventos ni sus entradas de auditoría.
