package com.pary.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PlatonusConnectionTest {
    @Test
    fun domainWithoutSchemeGetsSecureOrigin() {
        assertEquals("https://platonus.example.edu", normalizePlatonusBaseUrl("platonus.example.edu"))
    }

    @Test
    fun webLoginPathAndFragmentAreReducedToApiOrigin() {
        assertEquals(
            "https://platonus.example.edu",
            normalizePlatonusBaseUrl("https://platonus.example.edu/#/login"),
        )
        assertEquals(
            "https://platonus.example.edu:8443",
            normalizePlatonusBaseUrl("http://platonus.example.edu:8443/login"),
        )
    }

    @Test
    fun malformedOrCredentialBearingUrlsAreRejected() {
        assertEquals("", normalizePlatonusBaseUrl(""))
        assertEquals("", normalizePlatonusBaseUrl("https:///login"))
        assertEquals("", normalizePlatonusBaseUrl("https://user:pass@platonus.example.edu"))
    }

    @Test
    fun completeSnapshotMergeRequiresEveryTermToSucceed() {
        val merged = combineCompleteSnapshots(
            Platonus.Result<List<String>>(value = listOf("first")),
            Platonus.Result<List<String>>(value = listOf("second")),
        )
        val failed = combineCompleteSnapshots(
            Platonus.Result(value = listOf("first")),
            Platonus.Result<List<String>>(error = "403"),
        )
        val emptySuccess = combineCompleteSnapshots(
            Platonus.Result<List<String>>(value = emptyList()),
            Platonus.Result(value = emptyList()),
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
            group = "ИС-24",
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
            group = "",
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
            group = "ИС-24",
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
            group = "",
        )

        assertEquals(false, failed.hasUsableData)
    }
}
