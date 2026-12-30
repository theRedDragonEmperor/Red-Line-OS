package com.redline.os

import com.redline.os.core.util.VoiceAction
import com.redline.os.core.util.VoiceCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

    @Test
    fun parsesMediaAndNavVoiceCommands() {
        assertEquals(VoiceAction.NextTrack, VoiceCommandParser.parse("Next song"))
        assertEquals(VoiceAction.PrevTrack, VoiceCommandParser.parse("previous track"))
        assertEquals(VoiceAction.PauseMedia, VoiceCommandParser.parse("pause"))
        assertEquals(VoiceAction.FindFuel, VoiceCommandParser.parse("find petrol pump nearby"))
        assertEquals(VoiceAction.MuteNav, VoiceCommandParser.parse("mute nav"))
        assertEquals(VoiceAction.UnmuteNav, VoiceCommandParser.parse("unmute navigation"))
        assertEquals(VoiceAction.MarkHazard("Pothole"), VoiceCommandParser.parse("mark pothole hazard"))
        assertEquals(VoiceAction.MarkHazard("Waterlogging"), VoiceCommandParser.parse("waterlogging ahead"))
        assertEquals(VoiceAction.MarkHazard("Police / Checkpost"), VoiceCommandParser.parse("police naka"))
        assertEquals(VoiceAction.MarkHazard("Road Hazard"), VoiceCommandParser.parse("mark hazard"))
        assertEquals(VoiceAction.EnableDaylight, VoiceCommandParser.parse("switch to light mode"))
        assertEquals(VoiceAction.EnableDarkMode, VoiceCommandParser.parse("dark mode"))
        assertEquals(VoiceAction.ShareBeacon, VoiceCommandParser.parse("share live location"))
        assertEquals(VoiceAction.ReadEta, VoiceCommandParser.parse("what is my ETA"))
        assertEquals(VoiceAction.EndRide, VoiceCommandParser.parse("end ride"))
        assertEquals(VoiceAction.OpenOled, VoiceCommandParser.parse("open oled hud"))
    }

    @Test
    fun parsesNavigateToDestinationAndHinglish() {
        val nav = VoiceCommandParser.parse("Navigate to Lonavala Tiger Point")
        assertTrue(nav is VoiceAction.NavigateTo)
        assertEquals("Lonavala Tiger Point", (nav as VoiceAction.NavigateTo).query)

        assertEquals(VoiceAction.NextTrack, VoiceCommandParser.parse("gaana badlo"))
        assertEquals(VoiceAction.ReadEta, VoiceCommandParser.parse("kitna time lagega"))
        assertTrue(VoiceCommandParser.parse("hello world") is VoiceAction.Unknown)
    }
}
