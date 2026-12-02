# Reposo de pantalla y límite de carga (7.5)

## Reposo
- Tras N segundos sin rostro, toque ni actividad (60 por defecto; 0 = nunca) la pantalla pasa a negro con la hora, a brillo bajo (3 % por defecto). Vuelve al detectar un rostro o al tocarla.
- En reposo la cámara sigue encendida, pero solo se analiza un fotograma cada 0,4 s. No apaga la pantalla ni la cámara: reduce brillo y trabajo, no los elimina.
- Reglas en `Standby` (pura, `PowerTest`). Ajustes: web → Configuración → «Pantalla, reposo y batería».

## Límite de carga
- La app **no tiene root**. Escribe cuatro números en `files/charge.conf` y lee `files/charge.status`.
- Los aplica `scripts/charge-limit.sh`, instalado en el teléfono como servicio de Magisk (`/data/adb/service.d/charge-limit.sh`), que escribe en `charger.0/stop_charge`. No ejecuta nada del archivo de la app y valida los rangos por su cuenta.
- Regla (igual que `ChargeRule`): detener al llegar al límite alto, reanudar al bajar del bajo, detener por temperatura con 3 °C de margen para reanudar; ante cualquier duda, carga normal.
- Quitar: borrar ese archivo y reiniciar (o escribir 0 en `stop_charge`).

## Evidencia
- `PASS power` (reposo, regla de carga, validación del formulario).
- El script, simulado con un sysfs falso: 12 casos correctos, incluida una línea maliciosa en el archivo.
- En el Redmi: script en ejecución; la app lee su estado (`reason=desactivado`, 79 %, 40,4 °C, sin alimentación).

## Sin validar
- El límite de carga **con el teléfono enchufado** (estaba desenchufado): que detenga al 50 % y reanude al 45 %.
- El reposo en vivo (no se puede capturar la pantalla real).
- `POST /api/power` de extremo a extremo en el dispositivo: con el quiosco activo no se puede abrir la app de pruebas.
- Que el servicio arranque solo tras reiniciar.
