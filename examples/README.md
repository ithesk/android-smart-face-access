# Ejemplos

Todo lo que hay aquí usa datos inventados.

## Panel de demostración

```bash
python3 examples/demo-panel/demo_server.py
# http://127.0.0.1:8765 · contraseña demo-1234
```

Sirve el panel real con una API simulada: tres personas, eventos de hoy, lecturas del equipo, auditoría. Los cambios
de modo y de quiosco se reflejan; el resto se acepta pero no se guarda.

## API del terminal real

El terminal sirve el panel en `https://<ip-del-teléfono>:8443` con un certificado autofirmado (compruebe su huella
en ⚙ → Administración web). Reglas:

- Se entra con `POST /api/login` y se recibe la cookie `sid` y un token `csrf`.
- Toda escritura (`POST`) necesita la cabecera `X-CSRF: <token>`.
- El `Host` debe ser una IP; las peticiones a un nombre de host se rechazan (protección contra DNS rebinding).
- 5 contraseñas fallidas bloquean la web 5 minutos (no bloquean el terminal).

```bash
T=https://192.168.1.50:8443
# entrar (pide la contraseña sin dejarla en el historial)
read -rs -p "Contraseña: " PW; echo
CSRF=$(curl -sk -c /tmp/sid -d "password=$PW" $T/api/login | python3 -c 'import sys,json;print(json.load(sys.stdin)["csrf"])'); unset PW

curl -sk -b /tmp/sid $T/api/summary | python3 -m json.tool | head -40   # resumen del día y estado del equipo
curl -sk -b /tmp/sid $T/api/events                                       # eventos recientes
curl -sk -b /tmp/sid $T/api/audit                                        # historial de auditoría y si la cadena está íntegra

# cambiar el modo (ATTENDANCE, ACCESS, COMBINED)
curl -sk -b /tmp/sid -H "X-CSRF: $CSRF" -d "mode=COMBINED" $T/api/mode

curl -sk -b /tmp/sid -H "X-CSRF: $CSRF" -X POST $T/api/logout; rm /tmp/sid
```

| Ruta | Método | Para qué |
|---|---|---|
| `/api/login`, `/api/logout` | POST | Sesión |
| `/api/state` | GET | Modo, ajustes, quiosco, SIP, carga, diagnóstico |
| `/api/summary` | GET | Contadores de hoy, presentes, actividad, estado del equipo |
| `/api/users`, `/api/user`, `/api/user/delete` | GET / POST | Personas: datos, permiso, horario, PIN (el alta facial solo en el terminal) |
| `/api/events`, `/api/audit` | GET | Eventos y auditoría |
| `/api/mode`, `/api/settings`, `/api/power`, `/api/sip`, `/api/kiosk` | POST | Configuración |

## Exportaciones

Generadas con el propio código de la app (`Export`, `Odoo`) a partir de seis eventos de ejemplo:

- [`exports/events.csv`](exports/events.csv) y [`exports/events.json`](exports/events.json): un evento por fila. La
  persona va como UUID aleatorio + código de empleado; nunca nombre, foto ni datos biométricos. Las celdas que una hoja
  de cálculo ejecutaría como fórmula se neutralizan.
- [`exports/odoo-attendance.json`](exports/odoo-attendance.json): pares entrada/salida para `hr.attendance` de Odoo,
  en UTC, con el empleado identificado por su código (`employee_barcode`).

## Centralita SIP de pruebas

[`../scripts/test-pbx/`](../scripts/test-pbx/) contiene la configuración de un Asterisk mínimo en Docker: la
extensión `700` es el terminal; la `200` contesta, teclea un código de apertura y devuelve el audio en eco. Sustituya
`__PASSWORD__` en `pjsip.conf` por una contraseña propia antes de arrancarlo.
