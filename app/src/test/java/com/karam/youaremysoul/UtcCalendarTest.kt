package com.karam.youaremysoul

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class UtcCalendarTest {
    @Test
    fun schedulesRefreshForTheNextUtcMidnight() {
        assertEquals(
            500L,
            millisUntilNextUtcMidnight(Instant.parse("2026-11-28T23:59:59.500Z"))
        )
        assertEquals(
            86_400_000L,
            millisUntilNextUtcMidnight(Instant.parse("2026-11-28T00:00:00Z"))
        )
    }

    @Test
    fun utcMidnightRefreshDoesNotDependOnLocalTimezone() {
        assertEquals(
            1_000L,
            millisUntilNextUtcMidnight(Instant.parse("2026-11-28T23:59:59Z"))
        )
    }
}
