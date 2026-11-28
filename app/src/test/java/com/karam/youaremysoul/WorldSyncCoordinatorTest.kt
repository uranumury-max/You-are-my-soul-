package com.karam.youaremysoul

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldSyncCoordinatorTest {
    @Test
    fun doNotRebuildSnapshotWhileLocalEventsArePending() {
        assertFalse(shouldRebuildSyncedSnapshot(hasPendingLocalEvents = true, moreRemoteEventsAvailable = false))
    }

    @Test
    fun doNotRebuildSnapshotWhileRemotePagesRemain() {
        assertFalse(shouldRebuildSyncedSnapshot(hasPendingLocalEvents = false, moreRemoteEventsAvailable = true))
    }

    @Test
    fun rebuildOnlyAfterOutboxAndRemotePagesAreDrained() {
        assertTrue(shouldRebuildSyncedSnapshot(hasPendingLocalEvents = false, moreRemoteEventsAvailable = false))
    }
}
