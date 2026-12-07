package com.abdapps.visorwifi.speedtest

import com.abdapps.visorwifi.speedtest.domain.HttpErrorBodyState
import com.abdapps.visorwifi.speedtest.domain.HttpFailurePhase
import com.abdapps.visorwifi.speedtest.librespeed.HttpFailureDiagnosticCapture
import java.io.ByteArrayInputStream
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpFailureDiagnosticCaptureTest {
    @Test fun capturesSanitized413DetailsWithoutQueryOrSensitiveHeaders() {
        val diagnostic = capture(
            body = "edge\u0000 rejected",
            headers = mapOf(
                "Server" to listOf("edge-a"),
                "Via" to listOf("proxy"),
                "Set-Cookie" to listOf("secret"),
                "Authorization" to listOf("secret")
            )
        )

        assertEquals(HttpFailurePhase.UPLOADING, diagnostic.phase)
        assertEquals("POST", diagnostic.method)
        assertEquals("https://example.test/backend/empty.php", diagnostic.sanitizedEndpoint)
        assertEquals(413, diagnostic.statusCode)
        assertEquals(1234L, diagnostic.locallyWrittenBytes)
        assertEquals("application/octet-stream", diagnostic.requestContentType)
        assertEquals("chunked", diagnostic.requestTransferEncoding)
        assertEquals("edge� rejected", diagnostic.errorBody)
        assertEquals(HttpErrorBodyState.CAPTURED, diagnostic.errorBodyState)
        assertEquals(mapOf("server" to "edge-a", "via" to "proxy"), diagnostic.responseHeaders)
    }

    @Test fun recordsEmptyAndUnavailableErrorBodies() {
        assertEquals(HttpErrorBodyState.EMPTY, capture(body = "").errorBodyState)
        assertEquals(HttpErrorBodyState.NOT_AVAILABLE, capture(errorStream = { null }).errorBodyState)
    }

    @Test fun limitsOversizedErrorBodyToFourKiB() {
        val diagnostic = capture(body = "x".repeat(HttpFailureDiagnosticCapture.MAX_ERROR_BODY_BYTES + 100))

        assertEquals(HttpFailureDiagnosticCapture.MAX_ERROR_BODY_BYTES, diagnostic.errorBody!!.toByteArray().size)
        assertTrue(diagnostic.errorBodyTruncated)
    }

    @Test fun recordsErrorStreamReadFailureWithoutReplacingHttpStatus() {
        val diagnostic = capture(errorStream = { throw IOException("read failed") })

        assertEquals(413, diagnostic.statusCode)
        assertEquals(HttpErrorBodyState.READ_FAILED, diagnostic.errorBodyState)
        assertNull(diagnostic.errorBody)
    }

    @Test fun excludesUnknownResponseHeadersAndKeepsDeclaredContentLength() {
        val diagnostic = capture(
            headers = mapOf("X-Unknown" to listOf("discard"), "Content-Type" to listOf("text/plain")),
            contentLength = 99L
        )

        assertEquals(mapOf("content-type" to "text/plain"), diagnostic.responseHeaders)
        assertEquals(99L, diagnostic.requestContentLength)
        assertFalse(diagnostic.errorBodyTruncated)
    }

    @Test fun redactsSensitiveTokensAndPersonalIdentifiersFromErrorBody() {
        val diagnostic = capture(body = "Bearer secret-token user@example.com 192.0.2.1")

        assertEquals("Bearer [REDACTED] [REDACTED_EMAIL] [REDACTED_IP]", diagnostic.errorBody)
    }

    private fun capture(
        body: String = "failure",
        headers: Map<String?, List<String>?> = emptyMap(),
        contentLength: Long? = null,
        errorStream: (() -> java.io.InputStream?)? = null
    ) = HttpFailureDiagnosticCapture.capture(
        phase = HttpFailurePhase.UPLOADING,
        method = "POST",
        endpoint = "https://example.test/backend/empty.php?token=private",
        statusCode = 413,
        locallyWrittenBytes = 1234,
        elapsedMillis = 20,
        requestContentType = "application/octet-stream",
        requestTransferEncoding = "chunked",
        requestContentLength = contentLength,
        responseHeaders = headers,
        errorStream = errorStream ?: { ByteArrayInputStream(body.toByteArray()) }
    )
}
