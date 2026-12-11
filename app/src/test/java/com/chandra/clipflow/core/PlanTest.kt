package com.chandra.clipflow.core

import org.junit.Assert.*
import org.junit.Test

/** Guards the monetisation rules: a Free user must never be able to record above the Free limits. */
class PlanTest {
    @Test fun freeAllowsUpTo1080p30() {
        assertTrue(Plan.FREE.allows(Resolution.FHD))
        assertFalse(Plan.FREE.allows(Resolution.QHD))
        assertFalse(Plan.FREE.allows(Resolution.UHD))
        assertTrue(Plan.FREE.allows(Fps.F30))
        assertFalse(Plan.FREE.allows(Fps.F60))
    }

    @Test fun premiumAllowsEverything() {
        Resolution.entries.forEach { assertTrue(Plan.PREMIUM.allows(it)) }
        Fps.entries.forEach { assertTrue(Plan.PREMIUM.allows(it)) }
    }

    @Test fun clampLowersTamperedFreeConfig() {
        val tampered = RecordingConfig(resolution = Resolution.UHD, fps = Fps.F60, bitrateMbps = 40)
        val c = tampered.clampTo(Plan.FREE)
        assertEquals(Resolution.FHD, c.resolution)
        assertEquals(Fps.F30, c.fps)
        assertEquals(Limits.FREE_MAX_BITRATE_MBPS, c.bitrateMbps)
    }

    @Test fun clampLeavesPremiumUntouched() {
        val cfg = RecordingConfig(resolution = Resolution.UHD, fps = Fps.F60, bitrateMbps = 40)
        assertEquals(cfg, cfg.clampTo(Plan.PREMIUM))
    }

    @Test fun gameplayPresetNeedsPremium() {
        val gameplay = BuiltInProfiles.all.first { it.name == "Gameplay" }
        assertFalse(gameplay.usableOn(Plan.FREE))
        assertTrue(gameplay.usableOn(Plan.PREMIUM))
        assertTrue(BuiltInProfiles.all.filter { it.name != "Gameplay" }.all { it.usableOn(Plan.FREE) })
    }

    @Test fun customProfilesArePremiumOnly() {
        assertFalse(Plan.FREE.canSaveProfiles)
        assertTrue(Plan.PREMIUM.canSaveProfiles)
    }
}
