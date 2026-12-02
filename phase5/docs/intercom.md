# Intercomunicador SIP (8.0)

Botón «Llamar» en el terminal → llama a una extensión fija de la centralita (FreePBX/Asterisk) con audio y vídeo. Las llamadas entrantes se rechazan. Durante la llamada el reconocimiento facial se detiene y la cámara pasa a la llamada.

## Configuración (web → Configuración → Intercomunicador)
Servidor, puerto, transporte, extensión y contraseña del terminal, extensión de destino, duración máxima y código de apertura. La contraseña y el código se guardan cifrados (`sip.enc`) y nunca se devuelven a la web.

En FreePBX: crear una extensión PJSIP para el terminal, permitir vídeo (h264 o vp8) en ella y en la de destino, DTMF por RFC 4733/2833.

## Puerta
**No hay ningún mecanismo conectado.** Al teclear el código en el teléfono que contesta, el terminal solo registra un evento `DOOR / simulada` y una entrada de auditoría (`Door.Simulated`). El controlador real (ESP32) es una fase posterior.
Reglas (`DoorCode`, `IntercomRule`, `IntercomTest`): solo en llamadas hechas por el terminal a la extensión configurada y ya conectadas; pausa larga descarta dígitos; 6 s de espera tras abrir; 24 dígitos sin acierto bloquean hasta colgar.

## Pila y licencia
Linphone SDK 5.4.128 (`org.linphone:linphone-sdk-android`), **GPLv3**. Distribuir el producto cerrado exige licencia comercial de Belledonne Communications o sustituir la pila. Decisión pendiente del propietario.
La librería obliga a usar su `libc++_shared.so` (más nueva) para toda la app, incluidos OpenCV y el motor de vida pasiva.

## Permisos nuevos
`RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE`, `WAKE_LOCK`. Se retiraron del manifiesto los que la librería pide y no se usan (Bluetooth, notificaciones, servicios en primer plano, vibración).

## Evidencia (2026-11-28, Redmi contra un Asterisk 23 de pruebas en el Mac, `scripts/test-pbx`)
- Registro con contraseña: correcto.
- Llamada a la 200 (contesta y teclea 2580): `puerta_simulada` a los 6 s; colgó la centralita a los 18 s.
- Llamada a la 201 (teclea 1111): ningún evento de puerta.
- Tras las llamadas la app vuelve al reconocimiento; ajustes del intercomunicador restaurados (apagado).

## Sin validar
- **Que el audio y el vídeo del terminal lleguen al otro extremo.** En la red de pruebas (Asterisk dentro de una máquina virtual con NAT) la centralita no recibió RTP del teléfono; el sentido contrario sí funcionó (los tonos llegaron). Hay que probarlo con la FreePBX real en la LAN.
- Vídeo en pantalla, eco y volumen del altavoz, calidad.
- Guardar la configuración desde la web de extremo a extremo.
- Que el reconocimiento facial no se haya degradado con la `libc++_shared.so` nueva (la app arranca y carga los motores; no se repitieron las pruebas de coexistencia).
