package com.pary.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned, non-secret app backup payload. Nullable sections distinguish a missing
 * section (partial backup) from a present but intentionally empty section.
 */
data class StoreBackup(
    val lessons: List<Lesson>? = null,
    val tasks: List<Task>? = null,
    val grades: List<Grade>? = null,
    val gradebook: List<GradebookSubject>? = null,
    val exams: List<Exam>? = null,
    val notes: List<Note>? = null,
    val attendance: List<Att>? = null,
    val focusSessions: List<FocusSession>? = null,
    val journal: List<JournalSubject>? = null,
    val platonusAttendance: List<PlatonusAttendance>? = null,
    val journalAt: Long? = null
)

object StoreBackupCodec {
    private const val VERSION = 7

    fun encode(backup: StoreBackup): String {
        val root = JSONObject().put("version", VERSION)
        backup.lessons?.let { values ->
            root.put("lessons", JSONArray().also { a -> values.forEach { a.put(it.toJson()) } })
        }
        backup.tasks?.let { values ->
            root.put("tasks", JSONArray().also { a -> values.forEach { a.put(it.toJson()) } })
        }
        backup.grades?.let { values ->
            root.put("grades", JSONArray().also { a -> values.forEach { a.put(it.toJson()) } })
        }
        backup.gradebook?.let { values ->
            root.put("gradebook", JSONArray().also { a -> values.forEach { a.put(it.toJson()) } })
        }
        backup.exams?.let { values ->
            root.put("exams", JSONArray().also { a -> values.forEach { a.put(it.toJson()) } })
        }
        backup.notes?.let { values ->
            root.put("notes", JSONArray().also { a -> values.forEach { a.put(it.toJson()) } })
        }
        backup.attendance?.let { values ->
            root.put(
                "att",
                JSONArray().also { a ->
                    values.forEach {
                        a.put(
                            JSONObject().put("k", it.key).put("p", it.present).put("s", it.subject)
                        )
                    }
                }
            )
        }
        backup.focusSessions?.let { values ->
            root.put(
                "focusSessions",
                JSONArray().also { a ->
                    values.forEach { a.put(it.toJson()) }
                }
            )
        }
        backup.journal?.let { values ->
            root.put("journal", JSONArray().also { a -> values.forEach { a.put(it.toJson()) } })
        }
        backup.platonusAttendance?.let { values ->
            root.put(
                "platonusAttendance",
                JSONArray().also { a ->
                    values.forEach { a.put(it.toJson()) }
                }
            )
        }
        backup.journalAt?.let { root.put("journalAt", it) }
        return root.toString(2)
    }

    fun decode(text: String): StoreBackup? = runCatching {
        val root = JSONObject(text)
        // Never partially import a backup produced by a newer app version: unknown
        // sections or changed semantics could otherwise be silently lost on re-export.
        val version = if (!root.has("version")) {
            1
        } else {
            val rawVersion = (root.opt("version") as? Number)?.toDouble()
            require(
                rawVersion != null &&
                    rawVersion.isFinite() &&
                    rawVersion >= 1.0 &&
                    rawVersion <= VERSION.toDouble() &&
                    rawVersion % 1.0 == 0.0
            ) { "Unsupported backup version" }
            rawVersion.toInt()
        }
        require(version <= VERSION) { "Backup was created by a newer PARY version" }

        val sectionNames = listOf(
            "lessons", "tasks", "grades", "gradebook", "exams", "notes", "att",
            "focusSessions", "journal", "platonusAttendance", "journalAt"
        )
        require(sectionNames.any(root::has)) { "Backup contains no supported sections" }

        StoreBackup(
            lessons = readArray(root, "lessons", ::lessonFrom),
            tasks = readArray(root, "tasks", ::taskFrom),
            grades = readArray(root, "grades", ::gradeFrom),
            gradebook = readArray(root, "gradebook", GradebookSubject::from),
            exams = readArray(root, "exams", ::examFrom),
            notes = readArray(root, "notes", ::noteFrom),
            attendance = readArray(root, "att") {
                Att(it.optString("k"), it.optBoolean("p", true), it.optString("s"))
            },
            focusSessions = readArray(root, "focusSessions") {
                FocusSession.from(it) ?: throw IllegalArgumentException("Invalid focus session")
            },
            journal = readArray(root, "journal", JournalSubject::from),
            platonusAttendance = readArray(root, "platonusAttendance", PlatonusAttendance::from),
            journalAt = if (root.has("journalAt")) {
                (root.opt("journalAt") as? Number)?.toLong()?.takeIf { it >= 0L }
                    ?: throw IllegalArgumentException("Invalid journal timestamp")
            } else {
                null
            }
        )
    }.getOrNull()

    private fun <T> readArray(root: JSONObject, key: String, parse: (JSONObject) -> T): List<T>? {
        if (!root.has(key)) return null
        val array =
            root.optJSONArray(key) ?: throw IllegalArgumentException("Invalid backup section: $key")
        return buildList(array.length()) {
            for (index in 0 until array.length()) {
                val item =
                    array.optJSONObject(index)
                        ?: throw IllegalArgumentException("Invalid item in $key")
                add(parse(item))
            }
        }
    }
}
