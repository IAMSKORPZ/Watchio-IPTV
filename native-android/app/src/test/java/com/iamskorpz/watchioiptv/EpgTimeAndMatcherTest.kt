package com.iamskorpz.watchioiptv

import com.iamskorpz.watchioiptv.core.database.EpgChannelEntity
import com.iamskorpz.watchioiptv.core.database.LiveStreamEntity
import com.iamskorpz.watchioiptv.core.database.M3uItemEntity
import com.iamskorpz.watchioiptv.core.security.SensitiveUrlMasker
import com.iamskorpz.watchioiptv.data.epg.EpgChannelMatcher
import com.iamskorpz.watchioiptv.data.epg.EpgMatchIndex
import com.iamskorpz.watchioiptv.data.epg.GuideProgramme
import com.iamskorpz.watchioiptv.data.epg.XmlTvParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgTimeAndMatcherTest {
    private val parser = XmlTvParser()

    @Test
    fun parsesXmlTvTimezoneOffsets() {
        assertEquals(0L, parser.parseXmlTvTime("19700101000000 +0000"))
        assertEquals(-3_600_000L, parser.parseXmlTvTime("19700101010000 +0200"))
        assertEquals(18_000_000L, parser.parseXmlTvTime("19700101000000 -0500"))
        assertEquals(-5_400_000L, parser.parseXmlTvTime("19700101000000 +0130"))
        assertEquals(0L, parser.parseXmlTvTime("19700101000000"))
        assertNull(parser.parseXmlTvTime("bad"))
    }

    @Test
    fun matcherUsesSafePriorityAndAvoidsAmbiguousCompactMatches() {
        val channels = listOf(
            channel("bbc.one", "BBC One"),
            channel("BBC.TWO", "BBC Two"),
            channel("four-seven", "Channel 4Seven"),
            channel("four7", "4 Seven"),
            channel("four7-alt", "4Seven"),
        )
        val matcher = EpgChannelMatcher()
        assertEquals("bbc.one", matcher.match("bbc.one", "Wrong", channels))
        assertEquals("BBC.TWO", matcher.match("bbc.two", "Wrong", channels))
        assertEquals("bbc.one", matcher.match(null, "BBC One", channels))
        assertEquals("bbc.one", matcher.match(null, "bbc one", channels))
        assertNull(matcher.match(null, "UK | 4 Seven HD", channels))

        val channelsWithId = listOf(
            channel("foxbusiness.us", "Fox Business"),
            channel("skypremier.uk", "Sky Cinema Premiere"),
        )
        assertEquals("foxbusiness.us", matcher.match(null, "Fox Business HD US", channelsWithId))
        assertEquals("skypremier.uk", matcher.match(null, "UK | SKY CINEMA PREMIERE FHD", channelsWithId))
    }

    @Test
    fun exactIdWinsAndAmbiguousDisplayNamesStayUnassigned() {
        val channels = listOf(channel("north", "News"), channel("south", "News"))
        val index = EpgMatchIndex(channels)
        assertNull(index.match(null, "News"))
        assertNull(index.match(null, "NEWS"))
        assertNull(EpgChannelMatcher().match(null, "News", channels))
        assertEquals("south", index.match("south", "News"))
    }

    @Test
    fun handlesClockChangesAndMidnightAsAbsoluteTimes() {
        val start = requireNotNull(parser.parseXmlTvTime("20261101013000 -0400"))
        val end = requireNotNull(parser.parseXmlTvTime("20261101013000 -0500"))
        assertEquals(3_600_000L, end - start)
        val midnight = requireNotNull(parser.parseXmlTvTime("20261214000000 +0100"))
        val previous = requireNotNull(parser.parseXmlTvTime("20261213235900 +0100"))
        assertEquals(60_000L, midnight - previous)
        assertNull(parser.parseXmlTvTime("20260230010000 +0000"))
        assertNull(parser.parseXmlTvTime("20260101010000 +0160"))
    }

    @Test
    fun m3uAndXtreamStrongIdsMatch() {
        val channels = listOf(channel("xmltv-id", "Display"))
        val matcher = EpgChannelMatcher()
        val live = LiveStreamEntity("p", "1", "Live", "live", null, null, "xmltv-id", null, 0, 0, 0)
        val m3u = M3uItemEntity("p", "i", "http://example.invalid/1.ts", "Live", "live", "xmltv-id", null, null, null, null, null, "Live", null, "cat", null, null, null, null, null, null, null, "live", null, null, null, 0, 0, 0)
        assertEquals("xmltv-id", matcher.matchXtream(live, channels))
        assertEquals("xmltv-id", matcher.matchM3u(m3u, channels))
    }

    @Test
    fun progressAndMaskingHelpersAreSafe() {
        val masked = SensitiveUrlMasker.mask("http://example.invalid/xmltv.php?username=user&password=pass&token=secret")
        assertTrue(masked.contains("username=***"))
        assertTrue(masked.contains("password=***"))
        assertTrue(masked.contains("token=***"))
        val programme = GuideProgramme("p", "Now", null, 0, 100)
        val progress = ((50 - programme.startEpochMs).toFloat() / (programme.endEpochMs - programme.startEpochMs)).coerceIn(0f, 1f)
        assertEquals(0.5f, progress, 0f)
    }

    private fun channel(id: String, name: String) = EpgChannelEntity("p", id, name, name.lowercase(), null, 0)
}
