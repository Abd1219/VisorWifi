package com.abdapps.visorwifi.speedtest.librespeed

import com.abdapps.visorwifi.speedtest.domain.HttpErrorBodyState
import com.abdapps.visorwifi.speedtest.domain.HttpFailureDiagnostic
import com.abdapps.visorwifi.speedtest.domain.HttpFailurePhase
import java.io.InputStream
import java.net.URI

internal object HttpFailureDiagnosticCapture {
    const val MAX_ERROR_BODY_BYTES = 4 * 1024
    private val allowedResponseHeaders = setOf(
        "server", "via", "content-type", "x-cache", "x-cache-hits", "x-served-by",
        "x-request-id", "x-amz-cf-id", "cf-ray", "cdn-cache", "x-proxy-id"
    )

    fun capture(
        phase: HttpFailurePhase,
        method: String,
        endpoint: String,
        statusCode: Int,
        locallyWrittenBytes: Long,
        elapsedMillis: Long,
        requestContentType: String?,
        requestTransferEncoding: String?,
        requestContentLength: Long?,
        responseHeaders: Map<String?, List<String>?>,
        errorStream: () -> InputStream?
    ): HttpFailureDiagnostic {
        val body = readErrorBody(errorStream)
        return HttpFailureDiagnostic(
            phase = phase,
            method = method,
            sanitizedEndpoint = sanitizeEndpoint(endpoint),
            statusCode = statusCode,
            locallyWrittenBytes = locallyWrittenBytes,
            elapsedMillis = elapsedMillis,
            requestContentType = requestContentType,
            requestTransferEncoding = requestTransferEncoding,
            requestContentLength = requestContentLength,
            responseHeaders = sanitizeHeaders(responseHeaders),
            errorBody = body.text,
            errorBodyState = body.state,
            errorBodyTruncated = body.truncated
        )
    }

    private data class Body(val text: String?, val state: HttpErrorBodyState, val truncated: Boolean)

    private fun readErrorBody(source: () -> InputStream?): Body = try {
        val stream = source() ?: return Body(null, HttpErrorBodyState.NOT_AVAILABLE, false)
        stream.use { input ->
            val bytes = ByteArray(MAX_ERROR_BODY_BYTES)
            var total = 0
            while (total < bytes.size) {
                val count = input.read(bytes, total, bytes.size - total)
                if (count < 0) break
                if (count == 0) break
                total += count
            }
            val truncated = if (total == bytes.size) input.read() != -1 else false
            if (total == 0) Body(null, HttpErrorBodyState.EMPTY, false)
            else Body(sanitizeText(bytes.copyOf(total).toString(Charsets.UTF_8)), HttpErrorBodyState.CAPTURED, truncated)
        }
    } catch (_: Exception) {
        Body(null, HttpErrorBodyState.READ_FAILED, false)
    }

    private fun sanitizeEndpoint(endpoint: String): String = try {
        val uri = URI(endpoint)
        "${uri.scheme}://${uri.authority ?: ""}${uri.path ?: ""}"
    } catch (_: Exception) {
        "[invalid endpoint]"
    }

    private fun sanitizeHeaders(headers: Map<String?, List<String>?>): Map<String, String> = headers
        .asSequence()
        .mapNotNull { (name, values) ->
            val normalized = name?.lowercase() ?: return@mapNotNull null
            if (normalized !in allowedResponseHeaders) return@mapNotNull null
            normalized to sanitizeText(values.orEmpty().joinToString(", "))
        }
        .toMap()
        .toSortedMap()

    private fun sanitizeText(value: String): String = value
        .replace(Regex("[\\p{Cntrl}&&[^\\r\\n\\t]]"), "�")
        .replace(Regex("(?i)\\b(bearer|basic)\\s+[^\\s]+"), "$1 [REDACTED]")
        .replace(Regex("(?i)\\b(authorization|cookie|set-cookie)\\s*[:=]\\s*[^\\r\\n]+"), "$1: [REDACTED]")
        .replace(Regex("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b"), "[REDACTED_IP]")
        .replace(Regex("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b"), "[REDACTED_EMAIL]")
        .take(MAX_ERROR_BODY_BYTES)
}
