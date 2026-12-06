package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlatonusConnectionTest {
    @Test
    fun domainWithoutSchemeGetsSecureOrigin() {
        assertEquals(
            "https://platonus.example.edu",
            normalizePlatonusBaseUrl("platonus.example.edu")
        )
    }

    @Test
    fun webLoginPathAndFragmentAreReducedToApiOrigin() {
        assertEquals(
            "https://platonus.example.edu",
            normalizePlatonusBaseUrl("https://platonus.example.edu/#/login")
        )
        assertEquals(
            "https://platonus.example.edu:8443",
            normalizePlatonusBaseUrl("http://platonus.example.edu:8443/login")
        )
    }

    @Test
    fun malformedOrCredentialBearingUrlsAreRejected() {
        assertEquals("", normalizePlatonusBaseUrl(""))
        assertEquals("", normalizePlatonusBaseUrl("https:///login"))
        assertEquals("", normalizePlatonusBaseUrl("https://user:pass@platonus.example.edu"))
    }

    @Test
    fun attendanceStatusParserDoesNotSilentlyDropUnknownStatuses() {
        assertEquals(true, parseAttendancePresence("present"))
        assertEquals(false, parseAttendancePresence("Н"))
        assertEquals(false, parseAttendancePresence("false"))
        assertEquals(null, parseAttendancePresence("excused"))
        assertEquals(null, parseAttendancePresence(""))
    }

    @Test
    fun attendancePayloadValidationRequiresAttendanceSchemaNotJustValidJson() {
        assertEquals(true, isValidAttendancePayload("""{"records":[]}"""))
        assertEquals(true, isValidAttendancePayload("""{"data":{"records":[]}}"""))
        assertEquals(true, isValidAttendancePayload("""{"journalRecords":[]}"""))
        assertEquals(true, isValidAttendancePayload("""{"attendanceList":[]}"""))
        assertEquals(true, isValidAttendancePayload("""[]"""))
        assertEquals(
            true,
            isValidAttendancePayload("""[{"status":"present","date":"2026-12-06"}]""")
        )
        assertEquals(false, isValidAttendancePayload(""))
        assertEquals(false, isValidAttendancePayload("<html>login expired</html>"))
        assertEquals(false, isValidAttendancePayload("""{"records":"""))
        assertEquals(false, isValidAttendancePayload("""{"error":"access denied"}"""))
        assertEquals(false, isValidAttendancePayload("""{"message":"session expired"}"""))
        assertEquals(false, isValidAttendancePayload("""{"data":{"error":"403"}}"""))
        assertEquals(false, isValidAttendancePayload("""[{"title":"not an attendance record"}]"""))
    }

    @Test
    fun taskParserRejectsPartialArraysAndAcceptsCompleteEmptySnapshots() {
        val client = Platonus("https://platonus.example.edu", "login", "password")
        val valid = client.parseTaskArray(
            org.json.JSONArray("""[{"taskName":"Эссе","subjectName":"Английский"}]""")
        )
        val partial = client.parseTaskArray(
            org.json.JSONArray("""[{"taskName":"Эссе"},null,{"taskName":"Тест"}]""")
        )
        val empty = client.parseTaskArray(org.json.JSONArray())

        assertEquals("Эссе", valid.value?.single()?.title)
        assertEquals(null, partial.value)
        assertEquals(emptyList<Task>(), empty.value)
    }

    @Test
    fun journalParserRejectsPartialArraysAndAcceptsCompleteEmptySnapshots() {
        val client = Platonus("https://platonus.example.edu", "login", "password")
        val valid = client.parseJournalArray(
            org.json.JSONArray("""[{"subjectName":"Математика","subjectID":17}]""")
        )
        val partial = client.parseJournalArray(
            org.json.JSONArray("""[{"subjectName":"Математика"},null]""")
        )
        val missingName = client.parseJournalArray(
            org.json.JSONArray("""[{"subjectName":""}]""")
        )
        val empty = client.parseJournalArray(org.json.JSONArray())

        assertEquals("Математика", valid.value?.single()?.name)
        assertEquals(null, partial.value)
        assertEquals(null, missingName.value)
        assertEquals(emptyList<JournalSubject>(), empty.value)
    }

    @Test
    fun completeSnapshotMergeRequiresEveryTermToSucceed() {
        val merged = combineCompleteSnapshots(
            Platonus.Result<List<String>>(value = listOf("first")),
            Platonus.Result<List<String>>(value = listOf("second"))
        )
        val failed = combineCompleteSnapshots(
            Platonus.Result(value = listOf("first")),
            Platonus.Result<List<String>>(error = "403")
        )
        val emptySuccess = combineCompleteSnapshots(
            Platonus.Result<List<String>>(value = emptyList()),
            Platonus.Result(value = emptyList())
        )

        assertEquals(listOf("first", "second"), merged)
        assertEquals(null, failed)
        assertEquals(emptyList<String>(), emptySuccess)
    }

    @Test
    fun fullSyncKeepsProfileOnlyResultsAsUsableData() {
        val profileOnly = PlatonusFullSync.Out(
            message = "Авторизация успешна · Профиль загружен",
            version = "",
            lessons = null,
            subjects = null,
            tasks = null,
            attendance = null,
            gpa = "",
            name = "Студент",
            group = "ИС-24"
        )

        assertEquals(true, profileOnly.hasUsableData)
    }

    @Test
    fun emptyTaskResponseIsNotTreatedAsUsableDataOrDeletionEvidence() {
        val emptyTasks = PlatonusFullSync.Out(
            message = "Авторизация успешна",
            version = "",
            lessons = null,
            subjects = null,
            tasks = emptyList(),
            attendance = null,
            gpa = "",
            name = "",
            group = ""
        )

        assertEquals(null, emptyTasks.usableTasks)
        assertEquals(false, emptyTasks.hasUsableData)
    }

    @Test
    fun profileSuccessDoesNotMakeEmptyTaskResponseReplaceExistingTasks() {
        val profileOnly = PlatonusFullSync.Out(
            message = "Авторизация успешна · Профиль загружен",
            version = "",
            lessons = null,
            subjects = null,
            tasks = emptyList(),
            attendance = null,
            gpa = "",
            name = "Студент",
            group = "ИС-24"
        )

        assertEquals(true, profileOnly.hasUsableData)
        assertEquals(null, profileOnly.usableTasks)
    }

    @Test
    fun fullSyncRecognizesCompleteFailureAsNoUsableData() {
        val failed = PlatonusFullSync.Out(
            message = "Доступ запрещён (403)",
            version = "",
            lessons = null,
            subjects = null,
            tasks = null,
            attendance = null,
            gpa = "",
            name = "",
            group = ""
        )

        assertEquals(false, failed.hasUsableData)
    }
}
