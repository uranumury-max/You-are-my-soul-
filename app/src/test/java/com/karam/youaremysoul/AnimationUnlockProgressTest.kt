package com.karam.youaremysoul

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class AnimationUnlockProgressTest {
    @Test fun firstJourneyDayUnlocksOnlyFirstScene() {
        val day = LocalDate.parse("2026-11-27")
        assertEquals(1, calculateUnlockedAnimationCount(day, day))
    }

    @Test fun unlocksOneAdditionalSceneEachCalendarDay() {
        val start = LocalDate.parse("2026-11-27")
        assertEquals(2, calculateUnlockedAnimationCount(start, start.plusDays(1)))
        assertEquals(7, calculateUnlockedAnimationCount(start, start.plusDays(6)))
    }

    @Test fun allTwentyOneScenesAreAvailableOnDayTwentyOne() {
        val start = LocalDate.parse("2026-11-01")
        assertEquals(21, calculateUnlockedAnimationCount(start, start.plusDays(20)))
    }

    @Test fun sameDayNeverUnlocksMoreThanOneScene() {
        val date = LocalDate.parse("2026-11-27")
        assertEquals(1, calculateUnlockedAnimationCount(date, date))
    }

    @Test
    fun journeyProgressIsIndependentFromTheRelationshipCounter() {
        val world = WorldSnapshot(
            relationshipStartDate = "2026-07-14",
            journeyStartDate = "2026-11-16"
        )
        val today = LocalDate.parse("2026-11-27")

        assertEquals(136L, ChronoUnit.DAYS.between(LocalDate.parse(world.relationshipStartDate), today))
        assertEquals(12, calculateUnlockedAnimationCount(LocalDate.parse(world.journeyStartDate), today))
    }

    @Test fun unlockCountNeverExceedsTwentyOne() {
        val start = LocalDate.parse("2026-11-01")
        assertEquals(21, calculateUnlockedAnimationCount(start, start.plusDays(50)))
    }

    @Test fun futureStartDateKeepsFirstSceneAvailable() {
        val today = LocalDate.parse("2026-11-27")
        assertEquals(1, calculateUnlockedAnimationCount(today.plusDays(3), today))
    }
}
