package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PersistenceFlushTest {
    @Test
    fun failedFlushDoesNotReportSuccessfulCompletion() {
        val events = mutableListOf<String>()
        val result = completeAfterPersistenceFlush(
            flush = { events += "flush"; false },
            onSuccess = { events += "success"; "success" },
            onFailure = { events += "retry"; "retry" },
        )
        assertEquals("retry", result)
        assertEquals(listOf("flush", "retry"), events)
    }

    @Test
    fun successfulFlushRunsCompletionOnlyAfterCommit() {
        val events = mutableListOf<String>()
        val result = completeAfterPersistenceFlush(
            flush = { events += "flush"; true },
            onSuccess = { events += "success"; "success" },
            onFailure = { events += "retry"; "retry" },
        )
        assertEquals("success", result)
        assertEquals(listOf("flush", "success"), events)
    }

    @Test
    fun backupImportDoesNotReportSuccessWhenPersistenceFlushFails() {
        val imported = completeAfterPersistenceFlush(
            flush = { false },
            onSuccess = { true },
            onFailure = { false },
        )

        assertEquals(false, imported)
    }
}
