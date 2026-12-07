package com.abdapps.visorwifi.speedtest

import com.abdapps.visorwifi.AppScreen
import com.abdapps.visorwifi.speedtest.config.NoApprovedSpeedTestServerSource
import com.abdapps.visorwifi.speedtest.config.ClouviderAtlantaSpeedTestServerSource
import com.abdapps.visorwifi.speedtest.domain.ServerValidationStatus
import com.abdapps.visorwifi.speedtest.domain.SpeedTestProtocol
import com.abdapps.visorwifi.speedtest.domain.SpeedTestStatus
import com.abdapps.visorwifi.speedtest.domain.HttpFailureDiagnostic
import com.abdapps.visorwifi.speedtest.domain.HttpFailurePhase
import com.abdapps.visorwifi.speedtest.domain.HttpErrorBodyState
import com.abdapps.visorwifi.viewmodel.SpeedTestPresentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure UI-contract tests; none starts HTTP or claims a synthetic result is a real measurement. */
class SpeedTestPhase3PresentationTest {
    @Test fun bottomNavigationExposesFourStableDestinations() {
        assertEquals(
            listOf(AppScreen.MONITOR, AppScreen.AP_LOCATOR, AppScreen.SPEED_TEST, AppScreen.REPORTS),
            AppScreen.entries.toList()
        )
    }

    @Test fun noApprovedSourceLeavesRealMeasurementUnavailable() {
        assertEquals(null, NoApprovedSpeedTestServerSource.approvedServer())
    }

    @Test fun approvedClouviderSourceDeclaresOnlyAuthorizedHttpsEndpoints() {
        val server = ClouviderAtlantaSpeedTestServerSource.approvedServer()

        assertEquals("clouvider_atlanta", server.id)
        assertEquals("Atlanta — Clouvider", server.name)
        assertEquals("https://atl.speedtest.clouvider.net/backend/", server.baseUrl)
        assertEquals("https://atl.speedtest.clouvider.net/backend/empty.php", server.pingUrl)
        assertEquals("https://atl.speedtest.clouvider.net/backend/garbage.php", server.downloadUrl)
        assertEquals("https://atl.speedtest.clouvider.net/backend/empty.php", server.uploadUrl)
        assertEquals(SpeedTestProtocol.HTTPS, server.protocol)
        assertEquals(ServerValidationStatus.NOT_VALIDATED, server.validationStatus)
    }

    @Test fun configuredServerEnablesStartAndRetainsProviderAttribution() {
        assertTrue(SpeedTestPresentation.canStartTest(true, SpeedTestStatus.IDLE))
        assertFalse(SpeedTestPresentation.canStartTest(false, SpeedTestStatus.IDLE))
        assertFalse(SpeedTestPresentation.canStartTest(true, SpeedTestStatus.DOWNLOADING))
        assertEquals("Servidor de pruebas proporcionado por Clouvider", SpeedTestPresentation.serverAttribution)
        assertEquals("https://www.clouvider.com", SpeedTestPresentation.serverAttributionUrl)
    }

    @Test fun failedOrCancelledTestsDoNotPresentMeasurementsAsCompletedResults() {
        assertFalse(SpeedTestPresentation.shouldShowResult(SpeedTestStatus.FAILED))
        assertFalse(SpeedTestPresentation.shouldShowResult(SpeedTestStatus.CANCELLED))
        assertTrue(SpeedTestPresentation.shouldShowResult(SpeedTestStatus.COMPLETED))
    }

    @Test fun httpDiagnosticIsAvailableOnlyWhenTheEnginePublishedOne() {
        assertFalse(SpeedTestPresentation.canShowHttpDiagnostic(null))
        assertTrue(SpeedTestPresentation.canShowHttpDiagnostic(HttpFailureDiagnostic(
            HttpFailurePhase.UPLOADING, "POST", "https://example.test/empty.php", 413,
            1, 1, "application/octet-stream", "chunked", null, emptyMap(),
            null, HttpErrorBodyState.NOT_AVAILABLE, false
        )))
    }

    @Test fun activeEnginePhasesAreTheOnlyCancellableStates() {
        assertTrue(SpeedTestPresentation.isRunning(SpeedTestStatus.PREPARING))
        assertTrue(SpeedTestPresentation.isRunning(SpeedTestStatus.PINGING))
        assertTrue(SpeedTestPresentation.isRunning(SpeedTestStatus.DOWNLOADING))
        assertTrue(SpeedTestPresentation.isRunning(SpeedTestStatus.UPLOADING))
        assertFalse(SpeedTestPresentation.isRunning(SpeedTestStatus.IDLE))
        assertFalse(SpeedTestPresentation.isRunning(SpeedTestStatus.COMPLETED))
    }

    @Test fun terminalStatesHaveHonestUserLabels() {
        assertEquals("Prueba completada.", SpeedTestPresentation.phaseLabel(SpeedTestStatus.COMPLETED))
        assertEquals("No se pudo completar la prueba.", SpeedTestPresentation.phaseLabel(SpeedTestStatus.FAILED))
        assertEquals("Prueba cancelada.", SpeedTestPresentation.phaseLabel(SpeedTestStatus.CANCELLED))
    }
}
