# Auditoría — Speed Test Fase 4

**Fecha:** 23 de noviembre de 2026

## Resultado

Se activó exclusivamente el servidor LibreSpeed autorizado **Atlanta — Clouvider** mediante la fuente de configuración existente. No se sustituyeron el motor HTTP, el cliente, el validador ni la coordinación de conectividad.

## Configuración conectada

`ClouviderAtlantaSpeedTestServerSource` es ahora la fuente predeterminada de `SpeedTestViewModel` y su factory. `NoApprovedSpeedTestServerSource` se conserva como contrato explícito para instalaciones sin configuración y pruebas.

| Campo | Valor |
|---|---|
| ID | `clouvider_atlanta` |
| Nombre | Atlanta — Clouvider |
| Base | `https://atl.speedtest.clouvider.net/backend/` |
| Ping / upload | `https://atl.speedtest.clouvider.net/backend/empty.php` |
| Download | `https://atl.speedtest.clouvider.net/backend/garbage.php` |
| Protocolo | HTTPS |

La pantalla habilita iniciar sólo cuando hay fuente configurada y no hay ejecución activa. Muestra la atribución enlazable “Servidor de pruebas proporcionado por Clouvider” hacia `https://www.clouvider.com`. No presenta resultados HTTP hasta que la ejecución llega a `COMPLETED`; errores y cancelaciones conservan su mensaje real sin métricas inventadas.

## Validaciones y límites

La configuración conserva `LibreSpeedServerValidator`, la validación sintáctica HTTPS/host, la sonda HTTP 2xx de ping, timeouts, cancelación y prevención de ejecuciones simultáneas. La evolución posterior de Fase 4.1 y 4.2 añade diagnóstico HTTP sanitizado y sustituye la subida chunked ilimitada por POST consecutivos y acotados con `Content-Length`; la sonda sólo acredita accesibilidad y la compatibilidad se marca al finalizar ping, descarga y subida de la prueba completa.

No se agregaron tráfico automático, temporizadores, telemetría, permisos, redirecciones inseguras ni cambios al monitor ICMP, diagnóstico Wi-Fi o PDF.

## Pruebas

- `bash ./gradlew :app:testDebugUnitTest`: completó; los XML de resultados registran 80 pruebas, 0 fallos y 0 errores, incluidas 7 de `SpeedTestPhase3PresentationTest`.
- `bash ./gradlew :app:assembleDebug`: completó; generó `app/build/outputs/apk/debug/app-debug.apk`.
- `bash ./gradlew :app:compileDebugAndroidTestKotlin`: completó; se actualizó el producto de compilación de esa tarea. No se ejecutó ninguna prueba instrumentada.
- `git diff --check`: completó sin salida.

## Módulos protegidos

Sin modificación: `NetworkMonitorService`, `NetworkDiagnosisEngine`, `PdfGenerator` y los módulos de monitor/diagnóstico Wi-Fi. `LibreSpeedClient` y `SpeedTestEngine` cambiaron posteriormente en las Fases 4.1 y 4.2, sin alterar dichos módulos protegidos.

## Dictamen

**Aprobado con observaciones.** La activación está compilada y cubierta por pruebas JVM de configuración/presentación, pero no acredita compatibilidad completa en Android. Se requiere una prueba real iniciada manualmente desde teléfono, tanto por Wi-Fi como por datos móviles, para comprobar TLS, ping, descarga, subida, cancelación y cambios de conectividad frente al servidor autorizado.
