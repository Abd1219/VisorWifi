package com.abdapps.visorwifi.speedtest.librespeed

import com.abdapps.visorwifi.speedtest.domain.SpeedTestConfig
import com.abdapps.visorwifi.speedtest.domain.SpeedTestMetrics
import com.abdapps.visorwifi.speedtest.domain.SpeedTestSample
import com.abdapps.visorwifi.speedtest.domain.SpeedTestServer
import com.abdapps.visorwifi.speedtest.domain.SpeedTestStatus
import com.abdapps.visorwifi.speedtest.domain.HttpFailureDiagnostic
import com.abdapps.visorwifi.speedtest.domain.HttpFailurePhase
import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import kotlin.coroutines.coroutineContext

/** Cliente HTTP para los endpoints declarados de LibreSpeed. */
open class LibreSpeedClient {
    private val activeConnection = AtomicReference<HttpURLConnection?>(null)
    @Volatile private var diagnosticPhase = HttpFailurePhase.VALIDATING
    @Volatile private var _lastFailureDiagnostic: HttpFailureDiagnostic? = null
    val lastFailureDiagnostic: HttpFailureDiagnostic? get() = _lastFailureDiagnostic

    fun setDiagnosticPhase(phase: HttpFailurePhase) { diagnosticPhase = phase }
    fun clearFailureDiagnostic() { _lastFailureDiagnostic = null }

    data class ProbeSummary(val latenciesMs: List<Double>, val successful: Int, val failed: Int) {
        companion object { fun empty() = ProbeSummary(emptyList(), 0, 0) }
    }

    open suspend fun ping(server: SpeedTestServer, count: Int, timeoutMillis: Int, clockNanos: () -> Long): ProbeSummary {
        val successes = mutableListOf<Double>()
        var failures = 0
        repeat(count) {
            coroutineContext.ensureActive()
            try {
                val start = clockNanos()
                execute(server.pingUrl, "GET", timeoutMillis).use { stream -> stream.read() }
                coroutineContext.ensureActive()
                successes += (clockNanos() - start) / 1_000_000.0
            } catch (_: IOException) {
                // disconnect() commonly materializes as SocketException; never turn cancellation into a failed ping.
                coroutineContext.ensureActive()
                failures++
            }
        }
        return ProbeSummary(successes, successes.size, failures)
    }

    open suspend fun download(server: SpeedTestServer, config: SpeedTestConfig, clockNanos: () -> Long, onSample: (SpeedTestSample) -> Unit): Double {
        require(config.phaseDurationMillis > 0) { "phaseDurationMillis must be positive" }
        require(config.downloadChunkSizeMiB in 1..1024) { "downloadChunkSizeMiB must be between 1 and 1024" }
        val targetNanos = config.phaseDurationMillis * 1_000_000
        var activeNanos = 0L
        var lastSample = clockNanos()
        var bytes = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (activeNanos < targetNanos) {
            coroutineContext.ensureActive()
            var responseBytes = 0L
            val requestStart = clockNanos()
            execute(cacheBustedDownloadUrl(server.downloadUrl, config.downloadChunkSizeMiB), "GET", config.timeoutMillis).use { raw ->
                BufferedInputStream(raw).use { input ->
                    while (activeNanos + (clockNanos() - requestStart) < targetNanos) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        bytes += read
                        responseBytes += read
                        val now = clockNanos()
                        val effective = activeNanos + (now - requestStart)
                        if (now - lastSample >= config.sampleIntervalMillis * 1_000_000) {
                            onSample(SpeedTestSample(now, SpeedTestStatus.DOWNLOADING, bytes, SpeedTestMetrics.megabitsPerSecond(bytes, effective)))
                            lastSample = now
                        }
                    }
                }
            }
            activeNanos += clockNanos() - requestStart
            if (activeNanos >= targetNanos) break
            val expected = config.expectedDownloadResponseBytes
            if (expected == null || responseBytes != expected) {
                onSample(SpeedTestSample(clockNanos(), SpeedTestStatus.DOWNLOADING, bytes, null, "EOF before verified response completion"))
                throw IncompleteDownloadException(bytes, activeNanos)
            }
            // A verified finite LibreSpeed garbage.php body completed; close it, then start one new stream.
            // Inter-request gaps are intentionally excluded from activeNanos and therefore from Mbps.
            yield()
        }
        val elapsed = activeNanos
        if (bytes == 0L) throw IOException("LibreSpeed download returned no body bytes")
        return SpeedTestMetrics.megabitsPerSecond(bytes, elapsed) ?: throw IOException("Invalid download duration")
    }

    open suspend fun upload(server: SpeedTestServer, config: SpeedTestConfig, clockNanos: () -> Long, onSample: (SpeedTestSample) -> Unit): Double {
        require(config.phaseDurationMillis > 0) { "phaseDurationMillis must be positive" }
        require(config.uploadRequestSizeBytes in 1..(4 * 1024 * 1024)) {
            "uploadRequestSizeBytes must be between 1 and 4194304"
        }
        val targetNanos = config.phaseDurationMillis * 1_000_000
        val payload = ByteArray(config.uploadRequestSizeBytes) { (it and 0xff).toByte() }
        val writeBufferSize = minOf(DEFAULT_BUFFER_SIZE, payload.size)
        var activeNanos = 0L
        var lastSample = clockNanos()
        var bytes = 0L
        while (activeNanos < targetNanos) {
            coroutineContext.ensureActive()
            val connection = connection(server.uploadUrl, "POST", config.timeoutMillis).apply {
                doOutput = true
                setFixedLengthStreamingMode(payload.size)
                setRequestProperty("Content-Type", "application/octet-stream")
            }
            activeConnection.set(connection)
            val requestStart = clockNanos()
            try {
                connection.outputStream.use { output ->
                    var offset = 0
                    while (offset < payload.size) {
                        coroutineContext.ensureActive()
                        val count = minOf(writeBufferSize, payload.size - offset)
                        output.write(payload, offset, count)
                        // write() means the JVM accepted bytes for the socket; not remote per-byte acknowledgement.
                        offset += count
                        bytes += count
                        val now = clockNanos()
                        val elapsed = activeNanos + (now - requestStart)
                        if (now - lastSample >= config.sampleIntervalMillis * 1_000_000) {
                            onSample(SpeedTestSample(now, SpeedTestStatus.UPLOADING, bytes, SpeedTestMetrics.megabitsPerSecond(bytes, elapsed)))
                            lastSample = now
                        }
                    }
                    output.flush()
                }
                val code = connection.responseCode
                if (code !in 200..299) throw httpStatusException(
                    connection, "POST", server.uploadUrl, bytes, requestStart,
                    "application/octet-stream", null, payload.size.toLong()
                )
                connection.inputStream.close()
            } finally {
                activeConnection.compareAndSet(connection, null)
                connection.disconnect()
            }
            activeNanos += clockNanos() - requestStart
        }
        val elapsed = activeNanos
        if (bytes == 0L) throw IOException("No upload bytes were written")
        return SpeedTestMetrics.megabitsPerSecond(bytes, elapsed) ?: throw IOException("Invalid upload duration")
    }

    fun cancelActiveRequest() { activeConnection.getAndSet(null)?.disconnect() }

    protected fun execute(url: String, method: String, timeoutMillis: Int): InputStream {
        val startedAt = System.nanoTime()
        return connection(url, method, timeoutMillis).let { connection ->
        activeConnection.set(connection)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw httpStatusException(
                connection, method, url, 0L, startedAt, null, null, null
            )
            DisconnectingInputStream(connection.inputStream, connection)
        } catch (e: Exception) {
            activeConnection.compareAndSet(connection, null)
            connection.disconnect()
            throw e
        }
        }
    }

    protected fun connection(url: String, method: String, timeoutMillis: Int): HttpURLConnection =
        (URL(url).openConnection() as? HttpURLConnection ?: throw IOException("URL is not HTTP: $url")).apply {
            requestMethod = method; connectTimeout = timeoutMillis; readTimeout = timeoutMillis
            instanceFollowRedirects = false; useCaches = false; setRequestProperty("Cache-Control", "no-cache")
        }

    private fun httpStatusException(
        connection: HttpURLConnection,
        method: String,
        endpoint: String,
        locallyWrittenBytes: Long,
        startedAtNanos: Long,
        contentType: String?,
        transferEncoding: String?,
        contentLength: Long?
    ): HttpStatusException {
        val diagnostic = HttpFailureDiagnosticCapture.capture(
            phase = diagnosticPhase,
            method = method,
            endpoint = endpoint,
            statusCode = connection.responseCode,
            locallyWrittenBytes = locallyWrittenBytes,
            elapsedMillis = (System.nanoTime() - startedAtNanos) / 1_000_000,
            requestContentType = contentType,
            requestTransferEncoding = transferEncoding,
            requestContentLength = contentLength,
            responseHeaders = connection.headerFields,
            errorStream = { connection.errorStream }
        )
        _lastFailureDiagnostic = diagnostic
        return HttpStatusException(diagnostic.statusCode, diagnostic)
    }

    private fun cacheBustedDownloadUrl(url: String, chunkSizeMiB: Int): String =
        url + if ('?' in url) "&" else "?" + "r=${System.nanoTime()}&ckSize=$chunkSizeMiB"

    private inner class DisconnectingInputStream(input: InputStream, private val connection: HttpURLConnection) : FilterInputStream(input) {
        override fun close() {
            try { super.close() } finally {
                activeConnection.compareAndSet(connection, null)
                connection.disconnect()
            }
        }
    }
}

class HttpStatusException(
    val statusCode: Int,
    val diagnostic: HttpFailureDiagnostic? = null
) : IOException("HTTP $statusCode")

/** The response ended before the configured measurement window; bytes are diagnostic only. */
class IncompleteDownloadException(val bytesReceived: Long, val elapsedNanos: Long) :
    IOException("Download response ended before measurement window completed")
