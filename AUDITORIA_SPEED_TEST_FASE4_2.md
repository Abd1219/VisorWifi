# Auditoría — Speed Test Fase 4.2: subida HTTP acotada

**Fecha:** 7 de diciembre de 2026

## Dictamen

**Corregido con validación pendiente en campo.** La subida deja de emitir un único `POST` de duración abierta con `Transfer-Encoding: chunked`. Ahora completa la ventana de medición con solicitudes `POST` consecutivas, de cuerpo binario fijo de hasta 1 MiB, con `Content-Length` y respuesta 2xx obligatoria por solicitud.

## Motivo

La aplicación recibió `HTTP 413` durante `UPLOADING` por Wi-Fi y posteriormente también por datos móviles. Eso descarta atribuir el problema sólo al enlace Wi-Fi. La forma anterior acumulaba una carga de tamaño no declarado durante diez segundos; un límite de cuerpo o una política contra chunked podía rechazarla.

La primera ejecución real con cuerpos de 512 KiB completó. Una ejecución inmediata posterior terminó con `unexpected end of stream`, sin código HTTP ni cuerpo de error: el extremo remoto cerró el socket. Se elevó el tamaño fijo predeterminado a 1 MiB para reducir la cadencia de solicitudes sin volver a cargas no acotadas.

## Cambio aplicado

- `SpeedTestConfig.uploadRequestSizeBytes` declara un máximo de 1 MiB por POST.
- `LibreSpeedClient.upload` usa `setFixedLengthStreamingMode`, establece `Content-Length` y elimina `setChunkedStreamingMode`.
- Cada POST se cierra y exige estado 2xx antes de sumar su carga al resultado final.
- El diagnóstico HTTP registra `Content-Length` y deja `Transfer-Encoding` sin establecer para la subida fija.
- Se conserva la duración de fase, cancelación, TLS, endpoint, validación y la separación de métricas HTTP respecto de ICMP/PHY.

## Evidencia y pruebas

- Servidor HTTP local: se comprueba `Content-Length`, ausencia de `Transfer-Encoding`, throughput tras 2xx y diagnóstico de un 413.
- `bash ./gradlew :app:testDebugUnitTest --tests 'com.abdapps.visorwifi.speedtest.LibreSpeedClientTransportTest' --no-daemon` — **BUILD SUCCESSFUL**.
- `bash ./gradlew :app:assembleDebug --no-daemon` — **BUILD SUCCESSFUL**.
- `git diff --check` — sin salida.
- Se instaló el APK de depuración mediante ADB en el dispositivo de prueba y se confirmó `MainActivity` en primer plano.

## Limitaciones

- Una respuesta 2xx acredita aceptación HTTP de esa solicitud, no recepción remota por cada byte escrito localmente.
- `unexpected end of stream` no proporciona headers ni código HTTP para atribuir su emisor.
- Falta confirmar mediante dos ejecuciones manuales consecutivas en el dispositivo que el límite de 1 MiB elimina tanto el 413 como el cierre remoto.
