# Auditoría técnica — HTTP 413 por Wi‑Fi en Speed Test

**Fecha:** 23 de noviembre de 2026
**Servidor:** Atlanta — Clouvider
**Alcance:** diagnóstico exclusivamente; no se modificó código, protocolo, endpoints ni configuración de red de la aplicación.

> Nota de vigencia: este documento describe el incidente y el cliente chunked anterior. La Fase 4.2 sustituyó esa subida por POST fijos de hasta 1 MiB con `Content-Length`.

## Dictamen

**Fase que falla confirmada: subida HTTP (`UPLOADING`).**

Una prueba única ejecutada desde el teléfono por Wi‑Fi mostró esta secuencia observada por ADB:

1. `Midiendo descarga...`
2. `Midiendo subida...`
3. `No se pudo completar la prueba.`
4. `HTTP 413`

Por tanto, el código 413 no procede de ping ni de descarga: es la respuesta a la solicitud de subida. La aplicación conserva y muestra el mensaje original `HTTP 413`; no muestra resultados parciales como si fueran una prueba completada.

## Condiciones de la prueba observada

| Campo | Valor |
|---|---|
| Transporte efectivo | Wi‑Fi |
| SSID mostrado | `Red_Celulares_5G` |
| Internet | Disponible y validada |
| RSSI | −53 dBm |
| Frecuencia | 5745 MHz |
| Enlace Wi‑Fi | 526 Mbps |
| Resultado visual | Error `HTTP 413`; resultados HTTP en `N/D` |

El antecedente aportado indica que la misma prueba completa por datos móviles y que el fallo se reproduce en más de una red Wi‑Fi. Esta auditoría no ejecutó pruebas adicionales ni automáticas.

## Solicitud HTTP rechazada

| Campo | Evidencia |
|---|---|
| Fase | `UPLOADING` |
| Método | `POST` |
| Endpoint | `https://atl.speedtest.clouvider.net/backend/empty.php` |
| Protocolo | HTTPS |
| `Content-Type` | `application/octet-stream` |
| `Content-Length` | No se establece en el cliente |
| Transferencia solicitada | Chunked, mediante `setChunkedStreamingMode(DEFAULT_BUFFER_SIZE)` |
| Código recibido | 413 |
| Bytes enviados | No disponibles: el contador es local y no se registra al ocurrir el error |
| Headers de respuesta | No disponibles: el cliente no los registra |
| Cuerpo de respuesta | No disponible: el cliente no lee ni registra `errorStream` |

El cliente abre un `POST`, escribe durante la ventana de subida y consulta el código HTTP al cerrar el flujo de salida. Si el código no es 2xx, lanza `HttpStatusException(code)`. Esto está implementado en `LibreSpeedClient.upload`.

## Flujo HTTP revisado

| Fase | Solicitud | Cuerpo de solicitud |
|---|---|---|
| Validación inicial | `GET .../empty.php` | Ninguno |
| Ping | `GET .../empty.php` | Ninguno |
| Descarga | `GET .../garbage.php?r=...&ckSize=100` | Ninguno |
| Subida | `POST .../empty.php` | Binario streaming chunked |

La descarga queda descartada para esta incidencia concreta porque la interfaz ya había cambiado a `Midiendo subida...` cuando apareció el 413.

## Origen posible del rechazo

No hay evidencia suficiente para afirmar si el 413 fue generado por el backend LibreSpeed, una CDN/WAF, un proxy transparente, firewall o router de la ruta Wi‑Fi. La respuesta se recibe tras TLS desde el punto de vista de la aplicación, pero sin headers ni cuerpo no se puede identificar el emisor.

### Hipótesis ordenadas por evidencia

1. **Más probable:** un intermediario específico de la ruta Wi‑Fi limita o rechaza cargas HTTP sostenidas con `Transfer-Encoding: chunked`, por tamaño o política.
2. **Posible:** una ruta/CDN/WAF distinta para Wi‑Fi aplica una política de tamaño o streaming diferente a la usada por datos móviles.
3. **Menos probable:** el propio backend de Clouvider rechaza la solicitud. El éxito por datos móviles lo hace menos consistente, aunque no lo descarta sin evidencia del origen.

El RSSI, la velocidad PHY y la validación de Internet de Android acreditan calidad y conectividad local; no prueban que cada intermediario HTTP permita este tipo de subida.

## Diferencias Wi‑Fi frente a datos móviles

El cliente no selecciona un protocolo, endpoint, TLS, tamaño ni modo de subida diferentes según el transporte. Tanto Wi‑Fi como datos móviles usan el mismo `HttpURLConnection`, HTTPS, `POST`, endpoint y streaming chunked.

La diferencia observada es de resultado por ruta:

| Ruta | Resultado comunicado |
|---|---|
| Datos móviles | Prueba completa correctamente |
| Wi‑Fi | HTTP 413 durante subida |

Esto respalda una diferencia externa a la configuración elegida por la aplicación, pero no identifica por sí mismo al componente que la aplica.

## Manejo de excepción e interfaz

`SpeedTestEngine` conserva `e.message` en el resultado, y `SpeedTestViewModel` lo publica como mensaje de interfaz. Por ello la UI muestra `HTTP 413` literalmente. Sin embargo, el mensaje terminal no incluye la fase, método, endpoint, bytes, headers ni cuerpo de respuesta. La fase se identificó mediante observación de la interfaz durante la ejecución.

## Archivos inspeccionados

- `app/src/main/java/com/abdapps/visorwifi/speedtest/librespeed/LibreSpeedClient.kt`
- `app/src/main/java/com/abdapps/visorwifi/speedtest/librespeed/LibreSpeedServerValidator.kt`
- `app/src/main/java/com/abdapps/visorwifi/speedtest/domain/SpeedTestEngine.kt`
- `app/src/main/java/com/abdapps/visorwifi/viewmodel/SpeedTestViewModel.kt`
- `app/src/main/java/com/abdapps/visorwifi/ui/screens/SpeedTestScreen.kt`

## Confirmación de alcance

Durante esta investigación no se modificaron `LibreSpeedClient`, `LibreSpeedServerValidator`, `SpeedTestEngine`, tamaños de transferencia, endpoints, TLS, monitor ICMP, diagnóstico Wi‑Fi, PDF ni otros módulos. No se desactivó TLS ni validación de certificados. Se ejecutó una sola prueba iniciada expresamente para el diagnóstico.

## Conclusión y siguiente condición

La incidencia ya está atribuida a la **subida HTTP chunked**. Aún no está atribuido el **emisor** del 413 ni la política exacta que lo origina. Cualquier corrección debe esperar a que se decida y apruebe una estrategia de observabilidad que capture, de forma sanitizada y sólo bajo acción de usuario, bytes enviados, headers de respuesta y un cuerpo de error acotado.
