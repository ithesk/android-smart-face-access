# Cambios

## 7.2 — modo quiosco
Propietario del dispositivo + lock task, configurable en administración; pantalla de inicio persistente; `singleTask`; métricas ocultas por defecto; app `testOnly` para conservar la salida por ADB.

## 7.1 — administración web y pantalla completa
Servidor HTTPS en la app (apagado por defecto), panel web de gestión, permiso `INTERNET` añadido, telemetría de MediaPipe retirada del manifiesto, pantalla completa.

## Fase 7 — 7.0
Pantalla de terminal (reloj, óvalo guía, franja de estado por colores, tonos), panel de administración con contraseña, bloqueo y caducidad de sesión, historial de auditoría encadenado, diagnóstico. Modo, registro y menú pasan a estar tras la contraseña.

## Fase 6 — 6.0
Asistencia (entrada/salida, intervalo, día nuevo), acceso (activo, permiso, horario, PIN con bloqueo), atributos de usuario en la galería cifrada (formato v2), eventos en Room, exportación CSV/JSON y formato Odoo, escalado a gesto por vida pasiva dudosa, laboratorio con interruptores de capas, variantes `lab` y `terminal`.

## Fase 5.1–5.4
Diagnóstico y corrección del modo acceso en vivo: giro sin dirección, vida pasiva solo frontal y quieta, tolerancia de continuidad por tiempo, gestos por armado, desafío ligado a la identidad, orquestación pura `Flow` con pruebas de secuencia.

## Fase 5 — lab.gate 5.0
Motor integrado: vida pasiva + detección/calidad + identidad + vida activa (modo acceso) con política de autorización, máquina de estados de sesión y antiduplicado. Modos asistencia, acceso y laboratorio. Registro con prueba de vida. Corregido en TDD: vida pasiva inconclusa ya no puede autorizar. Coexistencia de ncnn, OpenCV y MediaPipe verificada en dispositivo. Sin apertura de puertas.

## Fase 4 — lab.id 4.0
Identidad con SFace sobre YuNet (OpenCV) y CameraX: registro de usuarios (5 muestras, consistencia, antiduplicado), identificación 1:N y verificación 1:1 con umbral/margen, plantillas cifradas AES-GCM por Keystore (sin imágenes). Pruebas: lógica TDD, SFace y almacén cifrado sintéticos en dispositivo. Offline, sin autorización de acceso.

## Fase 3 — lab.active 3.0
Detección activa de vida: MediaPipe Face Landmarker sobre CameraX y motor de desafíos aleatorios con máquina de estados (parpadeo, sonrisa, giros, mirar arriba), cancelaciones por tiempo/otra persona/continuidad/riesgo. Pruebas: lógica TDD e inferencia sintética en dispositivo. Offline (red de dependencias eliminada), sin identidad ni control de acceso.

## Fase 2 — lab.yunet 2.0
Detección facial y validación de calidad con YuNet (OpenCV FaceDetectorYN) sobre CameraX, proyecto Gradle separado. Overlay de cajas y 5 puntos, alternancia 640×480/1280×720, métricas en pantalla. Pruebas en dispositivo: lógica TDD, inferencia sintética y benchmark de latencia. Sin red, sin identidad, sin control de acceso.

## 0.2 — Registro de decisiones transitorias
CSV separado con presencia de real probable, cuadros clasificados reales y máxima puntuación de decisión. Aviso al guardar. Regresión comprobada con una secuencia sintética que empieza real y termina falsa.

## 0.1 — Laboratorio
Perfil por USB, referencia ncnn de dos ramas, APK sin red, inicio y parada manuales, exportación USB de intentos, prueba sintética en Redmi y protocolo de evaluación.
