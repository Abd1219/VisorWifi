# VisorWifi 📡📶

**VisorWifi** es una aplicación móvil moderna para Android diseñada para monitorear y analizar el rendimiento, la latencia, el jitter y la itinerancia (roaming) de redes inalámbricas en tiempo real. 

Construida bajo los estándares modernos de desarrollo de Android con **Jetpack Compose** para una interfaz neo-brutalista premium y **Corrutinas de Kotlin** para el procesamiento concurrente eficiente en segundo plano.

---

## 🚀 Características Principales

*   **Monitoreo en Segundo Plano Continuo**: Funciona mediante un servicio en primer plano (**Foreground Service**) con una notificación persistente e interactiva. Los datos se siguen registrando de forma ininterrumpida incluso si sales de la aplicación o apagas la pantalla.
*   **Control de monitoreo adaptable**: La tarjeta de estado prioriza el espacio del botón **MONITOREAR**/**DETENER**, conserva una altura táctil mínima y evita que la etiqueta se divida en varias líneas.
*   **Medición Concurrente de Latencia (LAN & WAN)**:
    *   **LAN (Acceso Local)**: Mide el tiempo de respuesta (RTT) hacia la puerta de enlace (Gateway) del router de forma periódica cada segundo.
    *   **WAN (Internet)**: Mide el tiempo de respuesta hacia los servidores DNS públicos primarios (DNS de Google `8.8.8.8` y Cloudflare `1.1.1.1`).
*   **Vistas de Monitor para cada contexto**: El selector local **RESUMEN / TÉCNICA** alterna únicamente la densidad de información: el resumen muestra la latencia de Internet y una lectura clara de la conexión Wi-Fi; la vista técnica conserva las métricas LAN/WAN, los historiales y el registro de roaming. No modifica la captura ni el diagnóstico.
*   **Cálculo y Visualización de Jitter de Red**: El jitter (variabilidad absoluta entre respuestas ICMP consecutivas) se presenta en una gráfica independiente, con curvas LAN y WAN. Así no comparte escala ni se confunde con la latencia medida.
*   **Pérdida de respuestas ICMP**: Calcula el porcentaje de respuestas ICMP perdidas sobre una ventana móvil de los últimos 100 puntos. Las comprobaciones TCP se presentan aparte y no cuentan como respuestas ICMP.
*   **Navegación inferior principal**: La barra inferior mantiene cuatro destinos —Monitor, AP Locator, Speed Test y Reportes— con la sección activa resaltada en cian. Reportes es un estado vacío preparado para una fase posterior, sin historial ficticio.
*   **Módulo AP Locator (Localización Estimada de Access Points)**:
    *   **Funcionamiento Dual e Independiente**: Funciona sincronizado con el servicio en segundo plano o de forma independiente mediante [WifiInfoProvider](app/src/main/java/com/abdapps/visorwifi/provider/WifiInfoProvider.kt) y [WifiSnapshot](app/src/main/java/com/abdapps/visorwifi/model/WifiSnapshot.kt) con polling directo.
    *   **Selección de BSSID**: Muestra el AP conectado y resultados de escaneos Wi-Fi almacenados por Android. La medición de dirección solo funciona para el AP al que el teléfono está conectado; seleccionar otro BSSID hace que el escaneo se detenga al detectar que no coincide.
    *   **Calibración y Rotación 360°**: Guía al usuario para acumular muestras de RSSI y orientación durante el giro. La estimación depende de las lecturas del dispositivo y no determina el ángulo físico real del AP.
    *   **Motor de Estimación de Dirección (RssiDirectionAnalyzer)**: Algoritmo determinista puro que procesa las muestras mediante *Filtro de Mediana*, *Media Móvil*, *Binning Angular de 10°* y *Centroide Ponderado Circular*.
    *   **Brújula Neo-Brutalista Interactiva**: Renderizado en Canvas Compose con doble referencia angular (azimut del teléfono vs flecha compensada en tiempo real hacia la dirección estimada del AP).
    *   **Calculadora de Confianza (0–100%)**: Evalúa 5 factores clave (cantidad de muestras, rango RSSI, varianza de zona de pico, cobertura angular y consistencia) para informar la fiabilidad de la medición.
    *   **Historial de Puntos de Medición**: Registra las estimaciones por posición física durante la sesión para comparación en campo.
*   **Diagnóstico heurístico de red**: El monitor y los reportes usan reglas deterministas basadas en latencia ICMP, RSSI, jitter y pérdida. No hay IA implementada ni conectada al flujo actual. Bajo `engine/ia` se conserva un prototipo de puntuación heurística no utilizado; una IA real queda como trabajo futuro.
*   **Contexto de conectividad para Speed Test (Fase 2, sin UI todavía)**: El proveedor independiente identifica la ruta efectiva de la app (Wi-Fi, datos móviles, VPN, otra o ninguna), Internet disponible/validado, uso medido y portal cautivo. También expone un `Flow` cancelable de cambios de red y datos Wi-Fi únicamente cuando Android y los permisos los permiten. No altera el monitor actual ni inicia/cancela mediciones automáticamente.
*   **Speed Test (Atlanta — Clouvider)**: Las pruebas HTTP se ejecutan únicamente cuando la persona usuaria pulsa iniciar, contra el servidor LibreSpeed autorizado de Atlanta. La subida usa solicitudes `POST` consecutivas, acotadas a 1 MiB y con `Content-Length`; no usa un cuerpo chunked ilimitado. La pantalla identifica al proveedor Clouvider, conserva cancelación y cambios de conectividad, y separa download, upload, latencia y jitter HTTP de las métricas ICMP y PHY Wi-Fi. No muestra resultados durante error o cancelación; ante una respuesta HTTP no 2xx permite abrir un diagnóstico local sanitizado.
*   **Generador Profesional de Reportes PDF**:
    *   Genera un reporte técnico V5 de tres páginas: resumen ejecutivo y diagnóstico, métricas detalladas, y evidencia gráfica con eventos, observaciones y firmas.
    *   Conserva las métricas del periodo (LAN, WAN, pérdida ICMP, jitter, RSSI, PHY, banda, roaming y TCP complementario) sin modificar los cálculos de monitoreo ni el diagnóstico.
    *   Las gráficas de latencia y RSSI se renderizan fuera de pantalla a alta resolución y se insertan proporcionalmente dentro del área útil A4. Identifican picos LAN/WAN y el peor RSSI real; RSSI incluye referencias visuales de los umbrales existentes sin alterar las muestras ni su escala.
    *   **Sanitización de Glifos y Compatibilidad Tipográfica**: Normaliza ligaduras latinas (`fi`, `fl`, `ff`), en-dashes (`–`), caracteres matemáticos y emojis para evitar fallos de renderizado en el motor PDF Skia de Android.
    *   **Interpretación para cliente**: Distingue el estado global del periodo del comportamiento predominante; contextualiza picos aislados, presenta recomendaciones según pérdida ICMP, latencia o cobertura reales, y crea una conclusión clara sin alterar métricas ni diagnóstico.
*   **Mecanismos de Resiliencia (Fallback)**:
    *   **Ping ICMP**: Intenta medir RTT con `/system/bin/ping`.
    *   **Sonda TCP complementaria**: Si falla ICMP, intenta establecer conexiones TCP en puertos seleccionados. La tarjeta y el PDF muestran ese tiempo por separado; no se mezcla con latencia, jitter ni pérdida ICMP. Un rechazo de conexión cuenta como respuesta del host y su tiempo se registra como tiempo de conexión TCP.
    *   **Sin simulación telemétrica**: Si fallan ICMP y las sondas TCP, se conserva el fallo; la app no inventa valores de latencia.
*   **Historiales fieles a las muestras**: Las gráficas de latencia, jitter y RSSI usan segmentos lineales, sin suavizado que pudiera ocultar oscilaciones reales. El gráfico RSSI ([RssiChart](app/src/main/java/com/abdapps/visorwifi/ui/components/RssiChart.kt)) conserva sus referencias técnicas (Bueno: -60 dBm, Regular: -70 dBm, Malo: -80 dBm).
*   **Detección de Roaming y Transición de Red**: 
    *   Registra en tiempo real cuando el dispositivo realiza itinerancia (**Roaming** inalámbrico al cambiar de antena/BSSID dentro del mismo SSID).
    *   Registra cambios de red completos (**SSID**) detallando la fuerza de la señal al momento de la transición.
*   **Telemetría WiFi Avanzada**: 
    *   **Intensidad de Señal (RSSI)** cualitativa (Excelente, Muy Buena, Buena, Regular, Débil) y cuantitativa en dBm.
    *   **Banda de Frecuencia**: Clasificación automática del canal (2.4 GHz, 5 GHz y 6 GHz).
    *   **Velocidades Físicas (PHY Link Speeds)**: Tasas teóricas de transmisión (TX) y recepción (RX) en Mbps actualizadas en tiempo real (disponibles en API 29+).

---

## 🛠️ Stack Tecnológico

*   **Lenguaje**: [Kotlin](https://kotlinlang.org/)
*   **Interfaz de Usuario**: [Jetpack Compose](https://developer.android.com/compose) (Material 3)
*   **Concurrencia**: [Kotlin Coroutines](https://kotlinlang.org/docs/coroutines-overview.html) (`async`/`await`, `SupervisorJob`, `Dispatchers.IO`)
*   **Reactividad**: [Kotlin Flows](https://kotlinlang.org/docs/flow.html) (`MutableSharedFlow`, reactividad sin hilos de UI bloqueados)
*   **Sensores & Orientación**: `SensorManager` (`TYPE_ACCELEROMETER`, `TYPE_MAGNETIC_FIELD`, `TYPE_ROTATION_VECTOR`)
*   **Generación de Documentos**: `android.graphics.pdf.PdfDocument` con renderizado vectorial nativo
*   **Componentes de Android**:
    *   `Service` (Foreground Service persistente)
    *   `NotificationManager` & `NotificationChannel` (API 26+)
    *   `WifiManager` & `WifiInfo` (Telemetría de enlace)
    *   `ConnectivityManager` & `NetworkCapabilities` (contexto independiente de Speed Test)
    *   `ServiceConnection` (Binding y sincronización con estados Compose)
*   **Visualización**: [MPAndroidChart](https://github.com/PhilJay/MPAndroidChart) y Canvas nativo de Compose para la brújula interactiva

---

## 📂 Estructura del Código Fuente

El código fuente está completamente documentado y comentado en español bajo el estándar de **KDoc** para facilitar su comprensión:

*   **Modelo de Datos**:
    *   [LatencyPoint.kt](app/src/main/java/com/abdapps/visorwifi/model/LatencyPoint.kt): Almacena la telemetría recolectada por segundo (LAN, WAN, RSSI, BSSID, SSID, PHY Speeds).
    *   [WifiSnapshot.kt](app/src/main/java/com/abdapps/visorwifi/model/WifiSnapshot.kt): Snapshot desacoplado del adaptador Wi-Fi.
    *   [PdfGenerator.kt](app/src/main/java/com/abdapps/visorwifi/model/PdfGenerator.kt): Motor de renderizado del reporte PDF V5, con escalado proporcional de gráficas, anotaciones basadas en muestras reales y sanitización tipográfica.
    *   [Modelos AP Locator](app/src/main/java/com/abdapps/visorwifi/model/aplocator/): Modelos inmutables (`RssiOrientationSample`, `DirectionEstimate`, `MeasurementPoint`, `ApInfo`, `ApLocatorSession`).
*   **Servicio & Proveedores de Datos**:
    *   [NetworkMonitorService.kt](app/src/main/java/com/abdapps/visorwifi/NetworkMonitorService.kt): Monitoreo a 1Hz, fallbacks TCP, búfer circular e historial de roaming.
    *   [WifiInfoProvider.kt](app/src/main/java/com/abdapps/visorwifi/provider/WifiInfoProvider.kt): Consultas instantáneas de red desacopladas del servicio.
    *   [ConnectivitySnapshotProvider.kt](app/src/main/java/com/abdapps/visorwifi/speedtest/connectivity/ConnectivitySnapshotProvider.kt): Snapshot y observación cancelable de conectividad para una futura pantalla Speed Test.
    *   [SensorOrientationManager.kt](app/src/main/java/com/abdapps/visorwifi/aplocator/SensorOrientationManager.kt): Gestor de sensores de acelerómetro y magnetómetro con suavizado de paso bajo.
*   **Motor AP Locator & Diagnóstico**:
    *   [RssiDirectionAnalyzer.kt](app/src/main/java/com/abdapps/visorwifi/engine/aplocator/RssiDirectionAnalyzer.kt): Algoritmo determinista puro de filtrado y estimación angular.
    *   [ConfidenceCalculator.kt](app/src/main/java/com/abdapps/visorwifi/engine/aplocator/ConfidenceCalculator.kt): Ponderador de 5 factores de confianza de estimación.
    *   [NetworkDiagnosisEngine.kt](app/src/main/java/com/abdapps/visorwifi/engine/NetworkDiagnosisEngine.kt): Motor de Fase 1 para diagnósticos heurísticos inmediatos.
    *   [HybridDiagnosisEngine.kt](app/src/main/java/com/abdapps/visorwifi/engine/ia/HybridDiagnosisEngine.kt): Prototipo heurístico no conectado al monitor; no implementa IA real.
*   **Interfaz de Usuario (UI)**:
    *   [MainActivity.kt](app/src/main/java/com/abdapps/visorwifi/MainActivity.kt): Actividad principal con navegación Compose.
    *   [ModeSwitcher.kt](app/src/main/java/com/abdapps/visorwifi/ui/components/ModeSwitcher.kt): Selector visual superior entre Monitor y AP Locator.
    *   [LatencyMonitorScreen.kt](app/src/main/java/com/abdapps/visorwifi/ui/screens/LatencyMonitorScreen.kt): Pantalla principal con vistas Resumen y Técnica; conserva el control de inicio/parada legible aun con espacio horizontal reducido.
    *   [MonitorViewModeSwitcher.kt](app/src/main/java/com/abdapps/visorwifi/ui/components/MonitorViewModeSwitcher.kt): Alternancia local entre el resumen para cliente y el detalle técnico, sin alterar datos.
    *   [ConnectionSummaryCard.kt](app/src/main/java/com/abdapps/visorwifi/ui/components/ConnectionSummaryCard.kt): Lectura de SSID, calidad RSSI, nivel y banda derivada de la última muestra.
    *   [JitterChart.kt](app/src/main/java/com/abdapps/visorwifi/ui/components/JitterChart.kt): Historial independiente de jitter ICMP LAN/WAN.
    *   [ApLocatorScreen.kt](app/src/main/java/com/abdapps/visorwifi/ui/screens/ApLocatorScreen.kt): Pantalla declarativa completa del módulo AP Locator (3 estados).
    *   [CompassView.kt](app/src/main/java/com/abdapps/visorwifi/ui/components/aplocator/CompassView.kt): Brújula nativa interactiva en Canvas Compose.

---

## 🔨 Compilación y Ejecución

El proyecto incluye un script de compilación rápido (`compile.bat`) para compilar sin necesidad de abrir Android Studio completo.

### Requisitos
*   Dispositivo físico Android o Emulador (se recomienda dispositivo físico para obtener lecturas reales de RSSI, SSID y BSSID).
*   Permisos necesarios en el dispositivo:
    *   **Ubicación (`ACCESS_FINE_LOCATION`)**: Android la requiere para ciertas lecturas Wi-Fi, incluido el acceso a SSID/BSSID y resultados de escaneo en las versiones aplicables. La lista de resultados proviene del último escaneo disponible del sistema; la app no fuerza uno nuevo en cada consulta.
    *   **Notificaciones (`POST_NOTIFICATIONS`)**: Requerido en Android 13+ para mostrar la notificación del Foreground Service.

### Compilar desde consola (Windows)
1.  Asegúrate de que la ruta del JDK embebido de Android Studio sea la correcta en tu sistema.
2.  Ejecuta el siguiente comando en la terminal para compilar el código Kotlin:
    ```powershell
    .\compile.bat compileDebugKotlin
    ```
3.  Para compilar el APK de depuración completo:
    ```powershell
    .\compile.bat assembleDebug
    ```

---

## 📜 Licencia

Desarrollado de manera abierta por **AbdApps** para fines educativos y auditorías de conectividad de red.
