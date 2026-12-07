# Auditoría — Speed Test Fase 4.1: observabilidad HTTP

**Fecha:** 23 de noviembre de 2026

## Dictamen

**Aprobado con observaciones.** Se incorporó observabilidad HTTP local, efímera y acotada para respuestas no 2xx, sin iniciar tráfico automático. La observabilidad permite atribuir un 413 a una fase, conservar su código original y exponer datos técnicos sanitizados mediante el resultado en memoria. La Fase 4.2 cambió después el formato de subida; los ejemplos chunked de esta auditoría describen el comportamiento anterior.

## Archivos modificados y creados

- `speedtest/domain/HttpFailureDiagnostic.kt` — modelo de fallo HTTP, fase y estado del cuerpo de error.
- `speedtest/librespeed/HttpFailureDiagnosticCapture.kt` — captura acotada, sanitización y filtro de headers.
- `speedtest/librespeed/LibreSpeedClient.kt` — captura en los puntos existentes de respuesta no 2xx, sin cambiar solicitudes.
- `speedtest/domain/SpeedTestEngine.kt` — asociación de fase y publicación del diagnóstico local en el resultado.
- `speedtest/domain/SpeedTestResult.kt` — campo opcional `httpFailureDiagnostic`.
- `SpeedTestEngineTest.kt` — contrato de fase y preservación del 413.
- `HttpFailureDiagnosticCaptureTest.kt` — pruebas unitarias de captura y sanitización.

## Modelo implementado

`HttpFailureDiagnostic` contiene:

- fase: `VALIDATING`, `PING`, `DOWNLOADING` o `UPLOADING`;
- método, endpoint sin query string, código HTTP y tiempo transcurrido;
- tipo de contenido, transferencia y `Content-Length` declarado cuando exista;
- bytes escritos en el `OutputStream` local, expresamente descritos como no confirmados por el servidor;
- headers permitidos (`Server`, `Via`, `Content-Type` y encabezados explícitos de caché/CDN/proxy);
- cuerpo de error sanitizado, con máximo de 4 KiB, su estado y marca de truncamiento.

No se conservan cookies, `Authorization`, credenciales, direcciones IP del usuario, encabezados no permitidos ni cuerpos completos. No se usa Room, telemetría, logs automáticos ni persistencia.

## Ejemplo de diagnóstico HTTP 413

```text
phase: UPLOADING
method: POST
sanitizedEndpoint: https://atl.speedtest.clouvider.net/backend/empty.php
statusCode: 413
requestContentType: application/octet-stream
requestTransferEncoding: chunked
requestContentLength: null
locallyWrittenBytes: <contador local; no confirmado remotamente>
responseHeaders: <sólo encabezados permitidos disponibles>
errorBody: <máximo 4 KiB, sanitizado>
```

La interfaz principal conserva su diseño: para un 413 presenta `Error durante UPLOADING: HTTP 413`; los resultados continúan como `N/D` si la prueba no se completa. El diagnóstico queda en el resultado local para una futura sección técnica, sin saturar la pantalla actual.

## Protocolo y endpoints de esta fase

Sin cambios a:

- streaming chunked;
- `Content-Length` (no se introduce uno);
- tamaño ni duración de fases;
- timeouts, reintentos, TLS o validación de certificados;
- endpoints de Atlanta — Clouvider;
- `LibreSpeedServerValidator`.

Tampoco se modificaron monitor ICMP, `NetworkDiagnosisEngine`, PDF ni otras pantallas. La Fase 4.2 reemplazó posteriormente el upload chunked por cuerpos fijos acotados con `Content-Length`.

## Pruebas ejecutadas

- `bash ./gradlew :app:testDebugUnitTest --no-daemon` — **BUILD SUCCESSFUL**.
- `bash ./gradlew :app:assembleDebug --no-daemon` — **BUILD SUCCESSFUL**.
- `bash ./gradlew :app:compileDebugAndroidTestKotlin --no-daemon` — **BUILD SUCCESSFUL**.
- `git diff --check` — sin salida.

Las pruebas nuevas cubren captura de 413, headers permitidos y sensibles excluidos, cuerpo vacío, cuerpo mayor de 4 KiB, error de lectura de `errorStream`, sanitización, preservación de código, fase y contador local de bytes.

## Limitaciones pendientes

- Un header de servidor, CDN o proxy no identifica por sí solo al emisor del rechazo.
- La confirmación definitiva de origen exige ejecutar una prueba manual iniciada por el usuario en la red Wi‑Fi afectada y revisar el diagnóstico local resultante.
- Los bytes del diagnóstico son bytes aceptados localmente por `OutputStream`; no prueban recepción remota por el servidor.
- No se ejecutaron pruebas instrumentadas en dispositivo en esta fase; sólo se compiló ese código.
