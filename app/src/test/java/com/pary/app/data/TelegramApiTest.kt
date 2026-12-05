package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramApiTest {
    @Test
    fun malformedUpdatesWithoutPositiveIdsAreIgnoredAndNotCheckpointed() {
        val response = """{"ok":true,"result":[
            {"message":{"text":"Сделать задачу","chat":{"id":-10,"title":"Группа"}}},
            {"update_id":0,"message":{"text":"Ещё задача","chat":{"id":-10,"title":"Группа"}}},
            {"update_id":-4,"message":{"text":"Плохой id","chat":{"id":-10,"title":"Группа"}}}
        ]}"""

        val result = TelegramApi.parseUpdatesResponse(response, 0)

        assertTrue(result.error.isEmpty())
        assertEquals(emptyList<TelegramApi.Update>(), result.value?.first)
        assertEquals(0L, result.value?.second)
    }

    @Test
    fun validUpdatesAreParsedAndAdvanceOffsetEvenWithoutMessages() {
        val response = """{"ok":true,"result":[
            {"update_id":12,"message":{"text":"Сдать лабораторную","chat":{"id":-1001,"title":"Учёба"}}},
            {"update_id":13,"edited_message":{"text":"ignored"}}
        ]}"""

        val result = TelegramApi.parseUpdatesResponse(response, 10)

        assertTrue(result.error.isEmpty())
        assertEquals(listOf(TelegramApi.Update(12, -1001, "Учёба", "Сдать лабораторную")), result.value?.first)
        assertEquals(14L, result.value?.second)
    }

    @Test
    fun updatesBelowStoredOffsetAreAlreadyCheckpointedAndIgnored() {
        // The stored offset is the next expected id, so id 19 was handled before offset 20 was saved.
        val response = """{"ok":true,"result":[
            {"update_id":19,"message":{"text":"Сдать работу","chat":{"id":-1001,"title":"Учёба"}}}
        ]}"""

        val result = TelegramApi.parseUpdatesResponse(response, 20)

        assertEquals(emptyList<TelegramApi.Update>(), result.value?.first)
        assertEquals(20L, result.value?.second)
    }

    @Test
    fun updateWithIdEqualToStoredOffsetIsNewAndKept() {
        // Regression: the first message after a checkpoint has id == offset and used to be dropped.
        val response = """{"ok":true,"result":[
            {"update_id":20,"message":{"text":"Сдать отчёт","chat":{"id":-1001,"title":"Учёба"}}},
            {"update_id":21,"message":{"text":"Принести тетрадь","chat":{"id":-1001,"title":"Учёба"}}}
        ]}"""

        val result = TelegramApi.parseUpdatesResponse(response, 20)

        assertTrue(result.error.isEmpty())
        assertEquals(
            listOf(
                TelegramApi.Update(20, -1001, "Учёба", "Сдать отчёт"),
                TelegramApi.Update(21, -1001, "Учёба", "Принести тетрадь"),
            ),
            result.value?.first,
        )
        assertEquals(22L, result.value?.second)
    }
}
