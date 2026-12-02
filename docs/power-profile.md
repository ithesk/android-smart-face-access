# Control de carga del Redmi A5 de laboratorio — inspección de solo lectura

**2026-11-27. `adb -s <serie> shell su -c` (Magisk). No se escribió ningún valor.** Teléfono conectado a un puerto USB del Mac (SDP, 500 mA).

## Hardware de carga
| Elemento | Lectura |
|---|---|
| Gestor | `charger-manager` de Unisoc (`/sys/devices/platform/charger-manager`), con sistema de votos `sprd_vote` |
| Cargador | `sc89601_charger` (I2C 2-006b) |
| Medidor | `sc27xx-fgu` (PMIC SC27xx) |
| Bomba de carga | no presente (`cp_num` 0, `charge_pump_present` 0) |
| Servicio del fabricante | `micharge-hal-1-0` en ejecución |

## Estado en el momento de la lectura
100 %, `status` Charging, 4,386–4,388 V, 33,0 °C (ambiente interno 40,8 °C), `health` Good, límite de entrada 500 mA, voto CCCV 4,45 V. `charge_full` 5 146 mAh de 5 200 mAh de diseño. `cycle_count` 3035 frente a `fg1_cycle` 3 y `fg1_soh` 100: los dos contadores no concuerdan y no se sabe cuál es fiable.

Es decir: el equipo permanece al 100 % y ~4,39 V mientras está enchufado, que es la condición que más envejece una batería de litio en un terminal siempre conectado.

## Controles encontrados (escribibles por root; valores actuales)
| Nodo bajo `/sys/class/power_supply/battery/` | Valor | Lectura probable | Certeza |
|---|---|---|---|
| `charger.0/stop_charge` | 0 | detener la carga manteniendo la entrada | interfaz estándar de `charger-manager` de Unisoc; efecto en este equipo sin comprobar |
| `charger.0/enable_power_path` | 1 | camino de potencia del cargador: alimentar el sistema desde el USB | activado; es lo que permitiría «batería en reposo» al detener la carga |
| `input_suspend` | 0 | cortar la entrada USB: el teléfono pasa a consumir de la batería | no es bypass |
| `batt_protect` | 0 | probable modo de protección del fabricante | desconocido |
| `charge_control_limit` | 500000 | límite de corriente (µA), no de porcentaje | probable |
| `constant_charge_current`, `input_current_limit` | 480000, 500000 | corrientes de carga y entrada | — |
| `charger.0/jeita_control`, `thermal_limit_current`, `step_chg_control` | 1, 2100000, 1 | protecciones térmicas y perfil de carga | **no tocar** |

No apareció ningún nodo de límite por porcentaje (`charge_control_end_threshold` o similar) ni ajuste del sistema para ello (`Charging policy: 0`, sin claves en `settings`).

## Prueba de `stop_charge` (autorizada por el propietario, 2026-11-27 19:01–19:04)
Datos crudos: `power-test-stop_charge-2026-11-27.csv` (una muestra cada ~5 s). Pantalla apagada (`mWakefulness=Asleep`), puerto USB del Mac a 500 mA, batería al 100 %.

| Fase | `stop_charge` | Cargador (`sc89601`) | Corriente de batería | Voltaje | Temperatura | USB |
|---|---|---|---|---|---|---|
| Antes (30 s) | 0 | Charging | +196 a +428 mA | 4,393–4,412 V | 32,7→32,6 °C | en línea |
| Parado (165 s) | 1 | Not charging | 0 ± 1 mA en 26 de 30 muestras; picos de −18, −33 y −200 mA | 4,372–4,377 V | 32,5→31,7 °C | en línea |
| Después (2 muestras) | 0 | Charging | +303 mA a los 6 s | 4,399 V | 31,6 °C | en línea |

- **Reposo de batería confirmado con poca carga:** con la carga detenida y el USB conectado, la batería ni cargó ni se descargó; el sistema se alimentó por el camino de potencia. Los picos negativos son la batería cubriendo demandas momentáneas por encima de lo que daba la entrada.
- El porcentaje no cambió (100 %; medidor 98,0 %).
- **Android siguió diciendo «Charging»** (`battery/status`) mientras el cargador decía «Not charging»: el estado que ve una app normal no refleja el corte.
- La prueba terminó antes de tiempo: el USB se desconectó a las 19:04:30, después de restaurar `0` y ver reanudada la carga. Sin cargador, `stop_charge` se lee como `1` aunque se escriba `0`: parece reflejar «no está cargando», así que solo se puede comprobar con el cable puesto.
- **Sin probar:** el mismo corte con la pantalla y la cámara activas, y con un cargador de pared. Con 500 mA de entrada y la app funcionando la batería podría descargarse despacio aunque el reposo funcione.

## Lo que la inspección sola no demostraba
La inspección no lo demuestra: hay que detener la carga una vez y medir. Prueba propuesta, reversible y sin tocar voltajes ni protecciones:
1. Anotar `status`, `current_now` (batería y medidor), voltaje y temperatura durante 30 s.
2. Escribir `1` en `charger.0/stop_charge`.
3. Medir 2–3 minutos: si `status` deja de ser Charging y la corriente de batería queda cerca de 0 con el USB en línea, hay reposo de batería real; si la batería se descarga a la corriente del sistema, solo hay corte de carga.
4. Escribir `0` y comprobar que vuelve al estado inicial. Un reinicio también lo restablece.

Límite de la medición desde este puesto: con 500 mA de entrada el sistema puede consumir más de lo que entra y la batería complementaría la diferencia aunque el reposo funcione. La prueba concluyente necesita un cargador de pared.
