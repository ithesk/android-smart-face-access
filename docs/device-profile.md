# Perfil del Redmi de laboratorio — inspección ADB USB

Fuente: `adb -d shell` sin root. El dispositivo también figura por TCP; se seleccionó solo USB. No se leyó ni escribió firmware.

|Lectura|Valor observado|
|---|---|
|Nombre / modelo|Redmi A5 / 25028RN03L|
|Android / SDK|15 / 35|
|SoC / placa informados por el kernel y el sistema|UMS9230E / ums9230; no se verificó la denominación comercial T7250|
|CPU presentes / ABI|0–7 / arm64-v8a, armeabi-v7a, armeabi|
|MemTotal de Linux|2 855 416 kB; no equivale a capacidad comercial|
|Cámaras públicas|2; frontal 270°, trasera 90° según media.camera|
|Batería puntual|100 %, USB, 4407 mV, 28,3 °C, estado 5|
|Estado térmico de Android|0 en la lectura, no es una medición bajo carga|
|Arranque verificado|orange; no tratar este teléfono como autoridad de acceso|

No se midieron consumo, aceleración, precisión ni estabilidad prolongada. No se comprobó capacidad nominal de batería; el contador de carga no es esa capacidad.

Para repetir desde el ordenador, con un solo teléfono USB autorizado: `sh scripts/profile.sh`. La salida ampliada de cámara es para inspección local: no publicarla sin revisar identificadores y nombres de paquetes.
