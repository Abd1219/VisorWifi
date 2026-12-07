package com.abdapps.visorwifi.speedtest.config

import com.abdapps.visorwifi.speedtest.domain.SpeedTestServer
import com.abdapps.visorwifi.speedtest.domain.ServerValidationStatus
import com.abdapps.visorwifi.speedtest.domain.SpeedTestProtocol
import com.abdapps.visorwifi.speedtest.domain.SpeedTestServerType

/**
 * Punto de inyección para un servidor LibreSpeed aprobado.
 */
fun interface SpeedTestServerSource {
    fun approvedServer(): SpeedTestServer?
}

object NoApprovedSpeedTestServerSource : SpeedTestServerSource {
    override fun approvedServer(): SpeedTestServer? = null
}

/** Configuración aprobada para pruebas iniciadas expresamente por la persona usuaria. */
object ClouviderAtlantaSpeedTestServerSource : SpeedTestServerSource {
    override fun approvedServer(): SpeedTestServer = SpeedTestServer(
        id = "clouvider_atlanta",
        name = "Atlanta — Clouvider",
        baseUrl = "https://atl.speedtest.clouvider.net/backend/",
        pingUrl = "https://atl.speedtest.clouvider.net/backend/empty.php",
        downloadUrl = "https://atl.speedtest.clouvider.net/backend/garbage.php",
        uploadUrl = "https://atl.speedtest.clouvider.net/backend/empty.php",
        serverType = SpeedTestServerType.PUBLIC,
        protocol = SpeedTestProtocol.HTTPS,
        location = "Atlanta",
        validationStatus = ServerValidationStatus.NOT_VALIDATED
    )
}
