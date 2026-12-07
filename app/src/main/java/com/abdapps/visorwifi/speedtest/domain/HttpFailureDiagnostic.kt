package com.abdapps.visorwifi.speedtest.domain

/** Diagnóstico local y efímero de una respuesta HTTP no exitosa; no acredita bytes remotos. */
data class HttpFailureDiagnostic(
    val phase: HttpFailurePhase,
    val method: String,
    val sanitizedEndpoint: String,
    val statusCode: Int,
    /** Bytes aceptados por OutputStream local; no son confirmación del servidor. */
    val locallyWrittenBytes: Long,
    val elapsedMillis: Long,
    val requestContentType: String?,
    val requestTransferEncoding: String?,
    val requestContentLength: Long?,
    val responseHeaders: Map<String, String>,
    val errorBody: String?,
    val errorBodyState: HttpErrorBodyState,
    val errorBodyTruncated: Boolean
) {
    fun userMessage(): String = "Error durante $phase: HTTP $statusCode"
}

enum class HttpFailurePhase { VALIDATING, PING, DOWNLOADING, UPLOADING }

enum class HttpErrorBodyState { NOT_AVAILABLE, EMPTY, CAPTURED, READ_FAILED }
