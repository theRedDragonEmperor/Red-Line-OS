package com.redline.os

import com.redline.os.core.database.IceCardEntity
import com.redline.os.feature.media.LocalAudioRepository
import com.redline.os.feature.safety.SosEmergencyDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SosEmergencyDispatcherTest {

    @Test
    fun parseEmergencyContacts_splitsAndSanitizesMultipleNumbers() {
        val parsed = SosEmergencyDispatcher.parseEmergencyContacts("+91 98765-43210, 91234 56789; +919876543210\n112")
        assertEquals(listOf("+919876543210", "9123456789", "112"), parsed)
    }

    @Test
    fun isIceCardConfigured_detectsDefaultVsRealPhone() {
        assertFalse(SosEmergencyDispatcher.isIceCardConfigured(IceCardEntity()))
        assertFalse(SosEmergencyDispatcher.isIceCardConfigured(IceCardEntity(emergencyPhone = "112")))
        assertFalse(SosEmergencyDispatcher.isIceCardConfigured(IceCardEntity(emergencyPhone = "12345")))
        assertTrue(SosEmergencyDispatcher.isIceCardConfigured(IceCardEntity(emergencyPhone = "+919876543210")))
    }

    @Test
    fun buildSosMessage_includesPinpointMapLinkAndMedicalDetails() {
        val card = IceCardEntity(
            riderName = "Rohan",
            bloodGroup = "B+",
            allergies = "Penicillin",
            emergencyContactName = "Mom",
            emergencyPhone = "+919876543210",
        )
        val msg = SosEmergencyDispatcher.buildSosMessage(
            card = card,
            bikePlate = "KA-32-RL-0001",
            impactG = 4.8f,
            lat = 17.329731,
            lng = 76.834296,
            gpsLocked = true,
            timestampMs = 1700000000000L,
        )
        assertTrue(msg.contains("https://maps.google.com/?q=17.329731,76.834296"))
        assertTrue(msg.contains("Rider: Rohan"))
        assertTrue(msg.contains("Blood: B+"))
        assertTrue(msg.contains("Penicillin"))
        assertTrue(msg.contains("KA-32-RL-0001"))
        assertTrue(msg.contains("4.8G"))
    }

    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("0:00", LocalAudioRepository.formatDuration(0L))
        assertEquals("0:09", LocalAudioRepository.formatDuration(9_400L))
        assertEquals("3:45", LocalAudioRepository.formatDuration(225_000L))
    }
}
