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

    @Test
    fun journeyMilestonesUseTheDisplayedCalendarDay() {
        val start = LocalDate.parse("2026-11-01")
        val milestones = listOf(7, 10, 12, 15, 20)
        assertEquals(-1, calculateJourneyMilestoneStage(start, start, milestones))
        assertEquals(0, calculateJourneyMilestoneStage(start, start.plusDays(6), milestones))
        assertEquals(2, calculateJourneyMilestoneStage(start, start.plusDays(11), milestones))
        assertEquals(4, calculateJourneyMilestoneStage(start, start.plusDays(19), milestones))
        assertEquals(-1, calculateJourneyMilestoneStage(start, start.minusDays(1), milestones))
    }

    @Test fun allTwentyOneScenesAreAvailableOnDayTwentyOne() {
        val start = LocalDate.parse("2026-11-01")
        assertEquals(21, calculateUnlockedAnimationCount(start, start.plusDays(20)))
    }

    @Test fun ownerMasterAccessCountsAllTwentyOneScenesAsAvailable() {
        assertEquals(21, calculateAccessibleAnimationCount(4, true, emptySet()))
    }

    @Test fun grantedScenesAreIncludedWithoutDoubleCountingEarnedScenes() {
        assertEquals(5, calculateAccessibleAnimationCount(3, false, setOf(3, 4, 5)))
    }

    @Test fun persistedProgressAndAdditionalGrantBothAppearInAvailableCount() {
        assertEquals(9, calculateAccessibleAnimationCount(8, false, setOf(8, 21)))
    }

    @Test fun invalidSceneGrantsDoNotInflateAvailableCount() {
        assertEquals(2, calculateAccessibleAnimationCount(2, false, setOf(0, 22, -1)))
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
