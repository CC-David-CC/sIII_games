package com.ksu.phonegames.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignTest {
    @Test fun freshCampaignStartsAtLevelOne() {
        val c = Campaign(3)
        assertEquals(1, c.level)
        assertFalse(c.campaignDone)
    }

    @Test fun singleLevelCampaignEndsImmediately() {
        val c = Campaign(1)
        assertFalse(c.advance())
        assertTrue(c.campaignDone)
        assertEquals(1, c.level)
    }

    @Test fun advanceWalksEveryLevelThenStops() {
        val c = Campaign(3)
        assertTrue(c.advance()); assertEquals(2, c.level)
        assertTrue(c.advance()); assertEquals(3, c.level)
        assertFalse(c.advance())
        assertTrue(c.campaignDone)
        assertEquals(3, c.level)
    }

    @Test fun advanceAfterDoneNeverResurrects() {
        val c = Campaign(2)
        c.advance(); c.advance()
        assertTrue(c.campaignDone)
        assertFalse(c.advance())
        assertFalse(c.advance())
        assertEquals(2, c.level)
    }

    @Test fun resetRestoresStartState() {
        val c = Campaign(3)
        c.advance(); c.advance(); c.advance()
        assertTrue(c.campaignDone)
        c.reset()
        assertEquals(1, c.level)
        assertFalse(c.campaignDone)
        assertTrue(c.advance())
    }

    @Test fun overlaysCarryTitleAndNextPrompt() {
        val c = Campaign(3)
        val lv = c.levelOverlay("LEVEL 1 CLEAR!", "body text", "TAP FOR LEVEL 2")
        assertTrue(lv.contains("LEVEL 1 CLEAR!"))
        assertTrue(lv.contains("body text"))
        assertTrue(lv.contains("TAP FOR LEVEL 2"))
        val dn = c.doneOverlay("CAMPAIGN COMPLETE!", "all done")
        assertTrue(dn.contains("CAMPAIGN COMPLETE!"))
        assertTrue(dn.contains("all done"))
        assertTrue(dn.contains("TAP FOR MENU"))
    }

    @Test fun twoLevelCampaignIsPlayable() {
        val c = Campaign(2)
        assertTrue(c.advance())
        assertFalse(c.advance())
        assertTrue(c.campaignDone)
    }
}
