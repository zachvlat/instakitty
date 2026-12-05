package com.zachvlat.instakitty

import com.zachvlat.instakitty.util.formatCount
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatCountTest {

    @Test
    fun roundsInsteadOfTruncating() {
        assertEquals("999", formatCount(999))
        assertEquals("1k", formatCount(1_000))
        assertEquals("2k", formatCount(1_999))
        assertEquals("1M", formatCount(1_000_000))
        assertEquals("1.5M", formatCount(1_500_000))
    }
}
