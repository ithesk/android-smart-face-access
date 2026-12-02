# Modo quiosco

**2026-11-28. Versión 7.2.** Con el quiosco activo no se puede salir del terminal sin la contraseña de administrador.

## Cómo funciona
- Usa el *lock task mode* de Android, que solo puede imponer la app **propietaria del dispositivo**. Sin ese rol Android solo ofrece «fijar pantalla», de la que cualquiera sale con un gesto; por eso no se usa.
- Con el quiosco activo: Inicio, Recientes, Atrás, la barra de estado y abrir otras apps quedan bloqueados; la app pasa a ser la pantalla de inicio (vuelve sola tras cerrarse, actualizarse o reiniciar); el permiso de cámara queda concedido por política.
- Se activa y desactiva en ⚙ → contraseña → **Modo quiosco**. Queda en la auditoría.
- Las métricas (FPS, tiempos) ya no se muestran salvo que se activen en Ajustes de la variante de laboratorio.

## Estado en el Redmi de laboratorio
`lab.gate` es propietaria del dispositivo desde el 2026-11-28 (`adb shell dpm set-device-owner lab.gate/lab.gate.KioskAdmin`, con el teléfono sin cuentas). El quiosco está **apagado** hasta que el administrador lo active.

Efectos del rol, aun con el quiosco apagado: la app no se puede desinstalar ni forzar su cierre, y Android puede mostrar avisos de «dispositivo administrado».

## Cómo salir
1. Desde la app: ⚙ → contraseña → Modo quiosco → «Desactivar y permitir salir».
2. Renunciar al rol: mismo menú → «Renunciar a propietario».
3. Por ADB, aunque la app no responda o se haya perdido la contraseña (la app es `testOnly`):
   `adb shell dpm remove-active-admin lab.gate/lab.gate.KioskAdmin`
Ninguna de las tres borra datos.

## Evidencia observada (variante `terminal`, instalación desechable, y revertido)
- Armado: `mLockTaskModeState=LOCKED`; tras Inicio, Recientes, Atrás, intentar bajar la barra e intentar abrir Ajustes («Activity not started») el foco siguió en la app, con una sola instancia.
- Tras actualizar la app volvió sola y bloqueada.
- Armar y desarmar con el mismo código que los botones (`KioskTest`, `OK`): bloqueado y app como inicio; después sin bloqueo e inicio de vuelta al lanzador.
- Salida por ADB: `Admin removed`, sin propietarios, lanzador normal.
- Defecto encontrado y corregido en el ensayo: Inicio abría una segunda copia de la pantalla (ahora `singleTask`).

## Sin validar
- Los botones del menú en la app real, con el propietario delante.
- **Reinicio del teléfono** con el quiosco activo (no se reinició el equipo). Si el teléfono tiene bloqueo de pantalla, habrá que desbloquearlo tras reiniciar.
- La web de administración y el teclado dentro del quiosco.

## Límites
- `testOnly` y ADB activo son la red de seguridad del laboratorio y, a la vez, una puerta: quien tenga ADB autorizado sale del quiosco. En producción habría que cerrar ADB.
- El botón de encendido sigue funcionando (apagar o reiniciar).
- No oculta notificaciones de llamadas entrantes si el teléfono tiene SIM.
