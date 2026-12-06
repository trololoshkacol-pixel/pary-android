package com.pary.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject

/**
 * Единственное хранилище приложения: настройки и данные в SharedPreferences,
 * состояние видно Compose через mutableStateOf.
 */
object Store {
    private const val PREF = "pary"

    private var sp: SharedPreferences? = null

    /** Вызывается после любого изменения данных — чтобы обновить уведомления и виджет. */
    var onChanged: (() -> Unit)? = null

    private var ready = false

    private data class PersistSnapshot(
        val lessons: List<Lesson>,
        val tasks: List<Task>,
        val grades: List<Grade>,
        val gradebook: List<GradebookSubject>,
        val exams: List<Exam>,
        val notes: List<Note>,
        val attendance: Map<String, Att>,
        val journal: List<JournalSubject>,
        val platonusAttendance: List<PlatonusAttendance>,
        val journalAt: Long,
        val chatDrafts: List<ChatDraft>,
        val watchChats: Boolean,
        val watchedPkgs: Set<String>,
        val wakeLog: List<Int>,
        val brain: Map<String, Double>,
        val telegramToken: String,
        val telegramAuto: Boolean,
        val telegramOffset: Long,
        val telegramStatus: String,
        val platonusStatus: String,
        val platonusGpa: String,
        val platonusName: String,
        val platonusGroup: String,
        val focusSessions: List<FocusSession>,
        val theme: String,
        val accent: Int,
        val animations: Boolean,
        val focusDate: String,
        val focusTodayMin: Int,
        val focusTodaySessions: Int,
        val focusGoalMin: Int,
        val silentMode: Boolean,
        val smartAlarm: Boolean,
        val prepMin: Int,
        val alarmBefore: Int,
        val missLimit: Int,
        val widgetMode: String,
        val profileName: String,
        val profileGroup: String,
        val afterNote: String,
        val anchor: LocalDate,
        val anchorParity: Parity,
        val platonusUrl: String,
        val platonusLogin: String,
        val platonusPassword: String,
        val platonusLastSync: Long,
        val telegramTokenFallbackCiphertext: String?,
        val platonusPasswordFallbackCiphertext: String?
    )

    // JSON encoding and SharedPreferences writes are kept off the UI thread.
    private val persistenceExecutor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "pary-persistence").apply { isDaemon = true }
    }
    private val persistenceLock = Any()
    private var pendingSnapshot: PersistSnapshot? = null
    private var persistenceScheduled = false

    // Written by the single persistence executor and observed after queued writes.
    private var lastPersistenceSucceeded = true

    var lessons by mutableStateOf(emptyList<Lesson>())
        private set
    var tasks by mutableStateOf(emptyList<Task>())
        private set
    var grades by mutableStateOf(emptyList<Grade>())
        private set
    var gradebook by mutableStateOf(emptyList<GradebookSubject>())
        private set
    var exams by mutableStateOf(emptyList<Exam>())
        private set
    var notes by mutableStateOf(emptyList<Note>())
        private set
    var attendance by mutableStateOf(emptyMap<String, Att>())
        private set
    var journal by mutableStateOf(emptyList<JournalSubject>())
        private set
    var platonusAttendance by mutableStateOf(emptyList<PlatonusAttendance>())
        private set
    var journalAt by mutableStateOf(0L)
        private set
    var widgetMode by mutableStateOf("next")
        private set
    var chatDrafts by mutableStateOf(emptyList<ChatDraft>())
        private set
    var watchChats by mutableStateOf(AppDefaults.watchChatsEnabled)
        private set
    var watchedPkgs by mutableStateOf(setOf("com.whatsapp", "org.telegram.messenger"))
        private set
    var wakeLog by mutableStateOf(emptyList<Int>())
        private set
    var brain by mutableStateOf(emptyMap<String, Double>())
        private set
    var telegramToken by mutableStateOf("")
        private set
    var telegramAuto by mutableStateOf(false)
        private set
    var telegramOffset by mutableStateOf(0L)
        private set
    var telegramStatus by mutableStateOf("")
        private set

    var theme by mutableStateOf("light")
        private set
    var accent by mutableStateOf(0)
        private set
    var focusTodayMin by mutableStateOf(0)
        private set
    var focusTodaySessions by mutableStateOf(0)
        private set
    var focusGoalMin by mutableStateOf(90)
        private set
    var focusSessions by mutableStateOf(emptyList<FocusSession>())
        private set
    private var focusDate = LocalDate.now().toString()
    var animations by mutableStateOf(true)
        private set
    var silentMode by mutableStateOf(true)
        private set
    var smartAlarm by mutableStateOf(true)
        private set
    var prepMin by mutableStateOf(90)
        private set
    var alarmBefore by mutableStateOf(1440)
        private set
    var missLimit by mutableStateOf(3)
        private set
    var profileName by mutableStateOf("")
        private set
    var profileGroup by mutableStateOf(AppDefaults.profileGroup)
        private set
    var afterNote by mutableStateOf("")
        private set
    var anchor by mutableStateOf(
        LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    )
        private set
    var anchorParity by mutableStateOf(Parity.NUM)
        private set

    var platonusUrl by mutableStateOf("")
        private set
    var platonusLogin by mutableStateOf("")
        private set
    var platonusPassword by mutableStateOf("")
        private set
    private var unreadablePlatonusPasswordCiphertext: String? = null
    private var unreadableTelegramTokenCiphertext: String? = null
    var platonusLastSync by mutableStateOf(0L)
        private set
    var platonusGpa by mutableStateOf("")
        private set
    var platonusName by mutableStateOf("")
        private set
    var platonusGroup by mutableStateOf("")
        private set
    var platonusStatus by mutableStateOf("")
        private set

    // ---------- инициализация ----------

    fun init(ctx: Context) {
        if (ready) return
        val s = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        sp = s
        lessons =
            readArray(s.getString("lessons", null), ::lessonFrom).ifEmpty { AppDefaults.lessons }
        tasks = readArray(s.getString("tasks_v4", null), ::taskFrom)
        grades = readArray(s.getString("grades", null), ::gradeFrom)
        gradebook = readArray(s.getString("gradebook_v1", null), GradebookSubject::from)
        exams = readArray(s.getString("exams", null), ::examFrom)
        notes = readArray(s.getString("notes", null), ::noteFrom)
        attendance = loadAttendance(s)
        journal = readArray(s.getString("journal_v1", null), ::journalSubjectFrom)
        platonusAttendance =
            readArray(s.getString("plat_att", null)) { PlatonusAttendance.from(it) }
        theme = s.getString("theme", "light") ?: "light"
        accent = s.getInt("accent", 0).coerceIn(0, 9)
        focusDate =
            s.getString("focus_date", LocalDate.now().toString()) ?: LocalDate.now().toString()
        focusTodayMin = s.getInt("focus_today_min", 0).coerceAtLeast(0)
        focusTodaySessions = s.getInt("focus_today_sessions", 0).coerceAtLeast(0)
        focusSessions = readArray(s.getString("focus_sessions_v1", null), FocusSession::from)
            .filterNotNull().sortedBy { it.completedAt }.takeLast(500)
        focusGoalMin = s.getInt("focus_goal_min", 90).coerceIn(15, 480)
        if (focusDate != LocalDate.now().toString()) {
            focusDate = LocalDate.now().toString()
            focusTodayMin = 0
            focusTodaySessions = 0
        }
        animations = s.getBoolean("anim", true)
        silentMode = s.getBoolean("silent", true)
        smartAlarm = s.getBoolean("alarm", true)
        prepMin = s.getInt("prep", 90)
        alarmBefore = s.getInt("alarmBefore", 1440)
        missLimit = s.getInt("limit", 3)
        profileName = s.getString("pname", "") ?: ""
        profileGroup = s.getString("pgroup", AppDefaults.profileGroup) ?: AppDefaults.profileGroup
        afterNote = s.getString("note", "") ?: ""
        anchorParity = Parity.ofKey(s.getString("anchorT", "n")).let {
            if (it == Parity.BOTH) Parity.NUM else it
        }
        platonusUrl = s.getString("plat_url", AppDefaults.platonusUrl) ?: AppDefaults.platonusUrl
        platonusLogin = s.getString("plat_login", "") ?: ""
        readSecret(s, "plat_pass").also {
            platonusPassword = it.value
            unreadablePlatonusPasswordCiphertext = it.unreadableCiphertext
        }
        platonusStatus = s.getString("plat_status", "") ?: ""
        platonusLastSync = s.getLong("plat_last", 0L)
        platonusGpa = s.getString("plat_gpa", "") ?: ""
        platonusName = s.getString("plat_name", "") ?: ""
        platonusGroup = s.getString("plat_group", "") ?: ""
        journalAt = s.getLong("journal_at", 0L)
        widgetMode = s.getString("widget_mode", "next") ?: "next"
        chatDrafts = readArray(s.getString("chat_drafts", null), ::chatDraftFrom)
        watchChats = s.getBoolean("watch_chats", AppDefaults.watchChatsEnabled)
        readSecret(s, "tg_token").also {
            telegramToken = it.value
            unreadableTelegramTokenCiphertext = it.unreadableCiphertext
        }
        telegramAuto = s.getBoolean("tg_auto", false)
        telegramOffset = s.getLong("tg_offset", 0L)
        telegramStatus = s.getString("tg_status", "") ?: ""
        brain = runCatching {
            val o = org.json.JSONObject(s.getString("brain", "{}") ?: "{}")
            o.keys().asSequence().associateWith { o.optDouble(it, 0.0) }
        }.getOrDefault(emptyMap())
        wakeLog = s.getString("wake_log", "").orEmpty()
            .split(",").mapNotNull { it.trim().toIntOrNull() }.takeLast(20)
        watchedPkgs =
            (
                s.getStringSet(
                    "watched_pkgs",
                    null
                ) ?: setOf("com.whatsapp", "org.telegram.messenger")
                )
                .toSet()
        anchor = runCatching { LocalDate.parse(s.getString("anchor", "") ?: "") }
            .getOrElse { LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        ready = true
        if (!s.contains("att")) attachFromLegacy(s)
    }

    private data class SecretReadResult(val value: String, val unreadableCiphertext: String?)

    /** Reads legacy plaintext credentials and preserves ciphertext if Keystore cannot decrypt it. */
    private fun readSecret(s: SharedPreferences, key: String): SecretReadResult {
        val stored = s.getString(key, "") ?: ""
        val result = Secure.decryptResult(stored)
        val value = result.getOrElse {
            return SecretReadResult(
                value = "",
                unreadableCiphertext = stored.takeIf { it.startsWith("enc:") }
            )
        }
        if (Secure.needsMigration(stored) && value.isNotEmpty()) {
            runCatching { Secure.encrypt(value) }.onSuccess { encrypted ->
                // Keep the original value if Keystore is temporarily unavailable.
                s.edit().putString(key, encrypted).commit()
            }
        }
        return SecretReadResult(value = value, unreadableCiphertext = null)
    }

    private fun loadAttendance(s: SharedPreferences): Map<String, Att> {
        val raw = s.getString("att", null)
        if (raw == null) {
            // старый формат: ключи m_<дата><HHMM> со значением «p:Предмет» / «m:Предмет»
            val out = linkedMapOf<String, Att>()
            for ((k, v) in s.all) {
                if (!k.startsWith("m_") || v !is String || v.length < 3) continue
                val body = k.substring(2)
                if (body.length < 14) continue
                val key = body.substring(0, 10) + "@" +
                    body.substring(10, 12) + ":" + body.substring(12, 14)
                out[key] = Att(key, v[0] == 'p', v.substringAfter(":", "?"))
            }
            return out
        }
        return readArray(raw, { o ->
            Att(o.optString("k"), o.optBoolean("p", true), o.optString("s"))
        }).associateBy { it.key }
    }

    private fun attachFromLegacy(s: SharedPreferences) {
        val legacy = s.all.keys.filter { it.startsWith("m_") }
        if (legacy.isEmpty()) return
        val e = s.edit()
        legacy.forEach { e.remove(it) }
        e.putString("att", attJson())
        e.apply()
    }

    private fun <T> readArray(json: String?, parse: (JSONObject) -> T): List<T> = try {
        if (json.isNullOrBlank()) {
            emptyList()
        } else {
            val a = JSONArray(json)
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                runCatching { parse(o) }.getOrNull()
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    // ---------- настройки ----------

    fun updateTheme(v: String) {
        theme = v
        persist()
    }
    fun updateAccent(v: Int) {
        accent = v.coerceIn(0, 9)
        persist()
    }
    fun updateFocusGoal(minutes: Int) {
        focusGoalMin = minutes.coerceIn(15, 480)
        persist()
    }
    fun recordFocusSession(minutes: Int) {
        if (minutes !in 1..240) return
        val completedAt = LocalDateTime.now()
        val today = completedAt.toLocalDate().toString()
        if (focusDate != today) {
            focusDate = today
            focusTodayMin = 0
            focusTodaySessions = 0
        }
        focusTodayMin += minutes
        focusTodaySessions += 1
        focusSessions = (focusSessions + FocusSession(completedAt = completedAt, minutes = minutes))
            .sortedBy { it.completedAt }.takeLast(500)
        persist()
    }
    fun updateAnimations(v: Boolean) {
        animations = v
        persist()
    }
    fun updateSilentMode(v: Boolean) {
        silentMode = v
        persist()
    }
    fun updateSmartAlarm(v: Boolean) {
        smartAlarm = v
        persist()
    }
    fun updatePrep(v: Int) {
        prepMin = v.coerceIn(15, 480)
        persist()
    }
    fun updateAlarmBefore(v: Int) {
        alarmBefore = v.coerceIn(360, 1440)
        persist()
    }
    fun updateMissLimit(v: Int) {
        missLimit = v.coerceIn(1, 30)
        persist()
    }
    fun setProfile(name: String, group: String) {
        profileName = name.trim()
        profileGroup = group.trim()
        persist()
    }
    fun updateAfterNote(v: String) {
        afterNote = v
        persist()
    }
    fun setWeek(p: Parity) {
        anchor = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        anchorParity = if (p == Parity.BOTH) Parity.NUM else p
        persist()
    }

    fun updatePlatonus(url: String, login: String, password: String) {
        platonusUrl = url.trim()
        platonusLogin = login.trim()
        updateCredential(platonusPassword, unreadablePlatonusPasswordCiphertext, password).also {
            platonusPassword = it.plaintext
            unreadablePlatonusPasswordCiphertext = it.fallbackCiphertext
        }
        persist()
    }

    fun updateTelegram(token: String, auto: Boolean) {
        updateCredential(telegramToken, unreadableTelegramTokenCiphertext, token.trim()).also {
            telegramToken = it.plaintext
            unreadableTelegramTokenCiphertext = it.fallbackCiphertext
        }
        telegramAuto = auto
        persist()
    }

    fun updateTelegramOffset(v: Long): Boolean {
        val next = maxOf(telegramOffset, v)
        val saved = sp?.edit()?.putLong("tg_offset", next)?.commit() ?: false
        if (saved) telegramOffset = next
        return saved
    }

    fun updateTelegramStatus(v: String, notify: Boolean = true) {
        telegramStatus = v
        sp?.edit()?.putString("tg_status", v)?.apply()
        if (notify) onChanged?.invoke()
    }

    fun isChatHomework(text: String): Boolean = MiniBrain.judge(brain, text)

    /** Учит мини-ИИ на твоём решении. */
    fun teachBrain(text: String, positive: Boolean) {
        brain = MiniBrain.learn(brain.toMutableMap(), text, positive)
        persist()
    }

    /** Запоминает, за сколько до пары ты реально встал. */
    fun recordWake(prepMinutes: Int) {
        if (prepMinutes !in 15..480) return
        wakeLog = (wakeLog + prepMinutes).takeLast(20)
        persist()
    }

    /** Привычка: медиана последних подъёмов. */
    fun learnedPrep(): Int? {
        if (wakeLog.size < 2) return null
        val sorted = wakeLog.sorted()
        return sorted[sorted.size / 2].coerceIn(15, 480)
    }

    fun updateWatchChats(v: Boolean) {
        watchChats = v
        persist()
    }

    fun updateWatched(pkgs: Set<String>) {
        watchedPkgs = pkgs
        persist()
    }

    /** Кладёт черновик задачи; одинаковые сообщения не дублируются. */
    fun addChatDraft(draft: ChatDraft, notify: Boolean = true): Boolean {
        val norm = draft.text.trim().lowercase()
        if (norm.isBlank()) return false
        if (chatDrafts.any {
                it.text.trim().lowercase() == norm && it.chat == draft.chat
            }
        ) {
            return false
        }
        chatDrafts = (chatDrafts + draft).takeLast(60)
        persistChatDrafts(notify)
        return true
    }

    fun dismissDraft(id: Long) {
        chatDrafts.firstOrNull { it.id == id }?.let { teachBrain(it.text, false) }
        chatDrafts = chatDrafts.filterNot { it.id == id }
        persist()
    }

    fun acceptDraft(id: Long) {
        val d = chatDrafts.firstOrNull { it.id == id } ?: return
        teachBrain(d.text, true)
        tasks = tasks + Task(
            title = d.text.take(120),
            subject = ChatParser.subjectFrom(d.chat),
            due = d.due,
            priority = 2,
            note = "Из чата: ${d.chat}"
        )
        chatDrafts = chatDrafts.filterNot { it.id == id }
        persist()
    }

    fun updateWidgetMode(v: String) {
        widgetMode = v
        persist()
    }

    fun updateJournal(list: List<JournalSubject>) {
        journal = list
        journalAt = System.currentTimeMillis()
        persist()
    }

    fun updatePlatonusProfile(gpa: String, name: String, group: String) {
        if (gpa.isNotBlank()) platonusGpa = gpa
        if (name.isNotBlank()) platonusName = name
        if (group.isNotBlank()) platonusGroup = group
        persist()
    }

    fun replacePlatonusAttendance(list: List<PlatonusAttendance>) {
        platonusAttendance = list.distinctBy { it.key + it.subject }
        persist()
    }

    fun replacePlatonusTasks(list: List<Task>) {
        tasks = Logic.mergeImportedTasks(tasks, list, "platonus")
        persist()
    }

    fun updatePlatonusStatus(v: String) {
        platonusStatus = v
        persist()
    }

    fun updatePlatonusLastSync(ms: Long) {
        platonusLastSync = ms
        persist()
    }

    /** Replaces one imported source without deleting manual or other-provider lessons. */
    fun replaceImported(list: List<Lesson>) {
        replaceImportedSource("platonus", list)
    }

    /** Imports recurring calendar lessons while preserving manual and Platonus entries. */
    fun replaceCalendarImported(list: List<Lesson>) {
        replaceImportedSource("calendar", list)
    }

    private fun replaceImportedSource(source: String, list: List<Lesson>) {
        lessons = Logic.mergeImportedLessons(lessons, list, source)
        persist()
    }

    fun importedCount(): Int = lessons.count { it.source == "platonus" }

    fun parityToday(): Parity = Logic.parityOn(anchor, anchorParity, LocalDate.now())
    fun parityOn(date: LocalDate): Parity = Logic.parityOn(anchor, anchorParity, date)
    fun dayLessons(date: LocalDate): List<Lesson> = Logic.lessonsOn(lessons, date, parityOn(date))
    fun subjects(): List<String> = Logic.subjects(lessons)
    fun subjectNames(): List<String> = (
        Logic.subjects(lessons) + grades.map { it.subject } +
            tasks.map { it.subject } +
            gradebook.map { it.subject }
        )
        .filter { it.isNotBlank() }.distinct().sorted()

    // ---------- расписание ----------

    fun addLesson(l: Lesson) {
        lessons = lessons + l
        persist()
    }
    fun updateLesson(l: Lesson) {
        lessons = lessons.map {
            if (it.id ==
                l.id
            ) {
                l
            } else {
                it
            }
        }
        persist()
    }
    fun deleteLesson(id: Long) {
        lessons = lessons.filterNot { it.id == id }
        persist()
    }

    // ---------- отметки ----------

    fun attendanceFor(l: Lesson, date: LocalDate): Att? = attendance[l.keyOn(date)]

    fun mark(l: Lesson, date: LocalDate, present: Boolean) {
        val key = l.keyOn(date)
        attendance = attendance + (key to Att(key, present, l.subject))
        persist()
    }

    fun unmark(l: Lesson, date: LocalDate) {
        attendance = attendance - l.keyOn(date)
        persist()
    }

    fun stats(): Map<String, Pair<Int, Int>> = Logic.subjectStats(attendance.values)

    fun totalPresent(): Int = attendance.values.count { it.present }
    fun totalMissed(): Int = attendance.values.count { !it.present }

    // ---------- задачи ----------

    fun addTask(t: Task) {
        tasks = tasks + t
        persist()
    }
    fun updateTask(t: Task) {
        tasks = tasks.map { if (it.id == t.id) t else it }
        persist()
    }
    fun deleteTask(id: Long) {
        tasks = tasks.filterNot { it.id == id }
        persist()
    }
    fun toggleTask(id: Long) {
        tasks = tasks.map { if (it.id == id) it.copy(done = !it.done) else it }
        persist()
    }

    fun openTasks(): List<Task> = tasks.filterNot { it.done }

    fun removeCompleted() {
        tasks = tasks.filterNot { it.done }
        persist()
    }

    // ---------- оценки ----------

    fun addGrade(g: Grade) {
        grades = grades + g
        persist()
    }
    fun deleteGrade(id: Long) {
        grades = grades.filterNot { it.id == id }
        persist()
    }

    // ---------- ручной кредитный журнал ----------
    fun addGradebookSubject(subject: GradebookSubject) {
        gradebook = gradebook + subject
        persist()
    }
    fun updateGradebookSubject(subject: GradebookSubject) {
        gradebook =
            gradebook.map { if (it.id == subject.id) subject else it }
        persist()
    }
    fun deleteGradebookSubject(id: Long) {
        gradebook = gradebook.filterNot { it.id == id }
        persist()
    }
    fun addAssessment(subjectId: Long, record: AssessmentRecord) {
        gradebook =
            gradebook.map {
                if (it.id ==
                    subjectId
                ) {
                    it.copy(records = it.records + record)
                } else {
                    it
                }
            }
        persist()
    }
    fun updateAssessment(subjectId: Long, record: AssessmentRecord) {
        gradebook =
            gradebook.map {
                if (it.id ==
                    subjectId
                ) {
                    it.copy(
                        records = it.records.map { old ->
                            if (old.id ==
                                record.id
                            ) {
                                record
                            } else {
                                old
                            }
                        }
                    )
                } else {
                    it
                }
            }
        persist()
    }
    fun deleteAssessment(subjectId: Long, recordId: Long) {
        gradebook =
            gradebook.map {
                if (it.id ==
                    subjectId
                ) {
                    it.copy(records = it.records.filterNot { r -> r.id == recordId })
                } else {
                    it
                }
            }
        persist()
    }
    fun avgAll(): Double? = Logic.average(grades.map { it.value })
    fun avgBySubject(): Map<String, Double> = grades.groupBy { it.subject }
        .mapValues { (_, v) -> Logic.average(v.map { it.value }) ?: 0.0 }

    // ---------- экзамены ----------

    fun addExam(e: Exam) {
        exams = exams + e
        persist()
    }
    fun updateExam(e: Exam) {
        exams = exams.map { if (it.id == e.id) e else it }
        persist()
    }
    fun deleteExam(id: Long) {
        exams = exams.filterNot { it.id == id }
        persist()
    }
    fun upcomingExams(): List<Exam> = exams.filterNot { it.passed }.sortedBy { it.at }

    // ---------- заметки ----------

    fun addNote(n: Note) {
        notes = notes + n
        persist()
    }
    fun deleteNote(id: Long) {
        notes = notes.filterNot { it.id == id }
        persist()
    }

    // ---------- сохранение ----------

    private fun journalSubjectFrom(o: JSONObject): JournalSubject = JournalSubject.from(o)

    private fun chatDraftFrom(o: JSONObject): ChatDraft = ChatDraft.from(o)

    private fun attJson(): String {
        val a = JSONArray()
        for (v in attendance.values) {
            a.put(
                JSONObject().put("k", v.key).put("p", v.present).put("s", v.subject)
            )
        }
        return a.toString()
    }

    private fun draftsJson(drafts: List<ChatDraft>): String =
        JSONArray().also { a -> drafts.forEach { a.put(it.toJson()) } }.toString()

    private fun persistChatDrafts(notify: Boolean) {
        val prefs = sp ?: return
        val drafts = chatDrafts.toList()
        persistenceExecutor.execute {
            runCatching {
                prefs.edit().putString("chat_drafts", draftsJson(drafts)).commit()
            }
        }
        if (notify) onChanged?.invoke()
    }

    /** Commits the latest draft snapshot before a Telegram update is acknowledged. */
    fun flushChatDrafts(timeoutMillis: Long = 5_000): Boolean {
        val prefs = sp ?: return false
        return try {
            persistenceExecutor.submit<Boolean> {
                prefs.edit().putString("chat_drafts", draftsJson(chatDrafts.toList())).commit()
            }.get(timeoutMillis, TimeUnit.MILLISECONDS)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        } catch (_: Exception) {
            false
        }
    }

    /** Waits for queued snapshots and returns the actual SharedPreferences commit result. */
    fun flushPersistence(timeoutMillis: Long = 5_000): Boolean = try {
        persistenceExecutor.submit<Boolean> { lastPersistenceSucceeded }
            .get(timeoutMillis, TimeUnit.MILLISECONDS)
    } catch (interrupted: InterruptedException) {
        Thread.currentThread().interrupt()
        false
    } catch (_: Exception) {
        false
    }

    private fun persist() {
        val prefs = sp ?: return
        val snapshot = PersistSnapshot(
            lessons, tasks, grades, gradebook, exams, notes, attendance.toMap(), journal,
            platonusAttendance, journalAt, chatDrafts, watchChats, watchedPkgs.toSet(),
            wakeLog, brain.toMap(), telegramToken, telegramAuto, telegramOffset, telegramStatus,
            platonusStatus, platonusGpa, platonusName, platonusGroup, focusSessions,
            theme, accent, animations, focusDate, focusTodayMin, focusTodaySessions, focusGoalMin,
            silentMode, smartAlarm, prepMin, alarmBefore, missLimit, widgetMode,
            profileName, profileGroup, afterNote, anchor, anchorParity,
            platonusUrl, platonusLogin, platonusPassword, platonusLastSync,
            unreadableTelegramTokenCiphertext, unreadablePlatonusPasswordCiphertext
        )
        synchronized(persistenceLock) {
            pendingSnapshot = snapshot
            if (!persistenceScheduled) {
                persistenceScheduled = true
                persistenceExecutor.execute {
                    while (true) {
                        val next = synchronized(persistenceLock) {
                            val value = pendingSnapshot
                            pendingSnapshot = null
                            if (value == null) persistenceScheduled = false
                            value
                        } ?: break
                        lastPersistenceSucceeded =
                            runCatching { writeSnapshot(prefs, next) }.getOrDefault(false)
                    }
                }
            }
        }
        onChanged?.invoke()
    }

    private fun writeSnapshot(prefs: SharedPreferences, snapshot: PersistSnapshot): Boolean {
        val encryptedSecrets = encryptSecrets(
            snapshot.telegramToken,
            snapshot.platonusPassword,
            telegramFallbackCiphertext = snapshot.telegramTokenFallbackCiphertext,
            platonusFallbackCiphertext = snapshot.platonusPasswordFallbackCiphertext,
            encrypt = Secure::encrypt
        ).getOrElse { return false }
        val e = prefs.edit()
        e.putString(
            "lessons",
            JSONArray().also { a ->
                snapshot.lessons.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putString(
            "tasks_v4",
            JSONArray().also { a ->
                snapshot.tasks.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putString(
            "grades",
            JSONArray().also { a ->
                snapshot.grades.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putString(
            "gradebook_v1",
            JSONArray().also { a ->
                snapshot.gradebook.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putString(
            "exams",
            JSONArray().also { a ->
                snapshot.exams.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putString(
            "notes",
            JSONArray().also { a ->
                snapshot.notes.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putString(
            "att",
            JSONArray().also { a ->
                snapshot.attendance.values.forEach { v ->
                    a.put(JSONObject().put("k", v.key).put("p", v.present).put("s", v.subject))
                }
            }.toString()
        )
        e.putString(
            "journal_v1",
            JSONArray().also { a ->
                snapshot.journal.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putString(
            "plat_att",
            JSONArray().also { a ->
                snapshot.platonusAttendance.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putLong("journal_at", snapshot.journalAt)
        e.putString(
            "chat_drafts",
            JSONArray().also { a ->
                snapshot.chatDrafts.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putBoolean("watch_chats", snapshot.watchChats)
        e.putStringSet("watched_pkgs", snapshot.watchedPkgs.toSet())
        e.putString("wake_log", snapshot.wakeLog.joinToString(","))
        e.putString(
            "brain",
            JSONObject().also { o ->
                snapshot.brain.forEach { (k, v) -> o.put(k, v) }
            }.toString()
        )
        e.putBoolean("tg_auto", snapshot.telegramAuto)
        e.putLong("tg_offset", snapshot.telegramOffset)
        e.putString("tg_status", snapshot.telegramStatus)
        e.putString("tg_token", encryptedSecrets.telegramToken.orEmpty())
        e.putString("plat_status", snapshot.platonusStatus)
            .putString(
                "plat_gpa",
                snapshot.platonusGpa
            ).putString("plat_name", snapshot.platonusName)
            .putString("plat_group", snapshot.platonusGroup)
        e.putString(
            "focus_sessions_v1",
            JSONArray().also { a ->
                snapshot.focusSessions.forEach { a.put(it.toJson()) }
            }.toString()
        )
        e.putString(
            "theme",
            snapshot.theme
        ).putInt("accent", snapshot.accent).putBoolean("anim", snapshot.animations)
            .putString(
                "focus_date",
                snapshot.focusDate
            ).putInt("focus_today_min", snapshot.focusTodayMin)
            .putInt(
                "focus_today_sessions",
                snapshot.focusTodaySessions
            ).putInt("focus_goal_min", snapshot.focusGoalMin)
            .putBoolean("silent", snapshot.silentMode).putBoolean("alarm", snapshot.smartAlarm)
            .putInt(
                "prep",
                snapshot.prepMin
            ).putInt("alarmBefore", snapshot.alarmBefore).putInt("limit", snapshot.missLimit)
            .putString("widget_mode", snapshot.widgetMode)
            .putString("pname", snapshot.profileName).putString("pgroup", snapshot.profileGroup)
            .putString("note", snapshot.afterNote)
            .putString(
                "anchor",
                snapshot.anchor.toString()
            ).putString("anchorT", snapshot.anchorParity.key)
            .putString(
                "plat_url",
                snapshot.platonusUrl
            ).putString("plat_login", snapshot.platonusLogin)
            .putLong("plat_last", snapshot.platonusLastSync)
        e.putString("plat_pass", encryptedSecrets.platonusPassword.orEmpty())
        return e.commit()
    }

    // ---------- резервная копия ----------

    fun exportJson(): String = StoreBackupCodec.encode(
        StoreBackup(
            lessons = lessons,
            tasks = tasks,
            grades = grades,
            gradebook = gradebook,
            exams = exams,
            notes = notes,
            attendance = attendance.values.toList(),
            focusSessions = focusSessions,
            journal = journal,
            platonusAttendance = platonusAttendance,
            journalAt = journalAt
        )
    )

    fun importJson(text: String): Boolean {
        return runCatching {
            val backup = StoreBackupCodec.decode(text) ?: return false

            // Missing sections stay untouched; present empty arrays intentionally clear that section.
            backup.lessons?.let { lessons = it }
            backup.tasks?.let { tasks = it }
            backup.grades?.let { grades = it }
            backup.gradebook?.let { gradebook = it }
            backup.exams?.let { exams = it }
            backup.notes?.let { notes = it }
            backup.attendance?.let { attendance = it.associateBy { record -> record.key } }
            backup.focusSessions?.let {
                focusSessions =
                    it.sortedBy { session -> session.completedAt }.takeLast(500)
            }
            backup.journal?.let { journal = it }
            backup.platonusAttendance?.let {
                platonusAttendance =
                    it.distinctBy { record -> record.key + record.subject }
            }
            backup.journalAt?.let { journalAt = it }
            persist()
            true
        }.getOrDefault(false)
    }
}
