package com.pary.app.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramCheckpointTest {
    @Test
    fun draftFlushCompletesBeforeOffsetCheckpoint() {
        val events = mutableListOf<String>()

        val result = checkpointAfterDraftFlush(
            flushDrafts = {
                events += "flush"
                true
            },
            checkpoint = {
                events += "checkpoint"
                true
            },
        )

        assertTrue(result)
        assertEquals(listOf("flush", "checkpoint"), events)
    }

    @Test
    fun failedDraftFlushPreventsOffsetCheckpoint() {
        var checkpointCalled = false

        val result = checkpointAfterDraftFlush(
            flushDrafts = { false },
            checkpoint = {
                checkpointCalled = true
                true
            },
        )

        assertFalse(result)
        assertFalse(checkpointCalled)
    }
}
