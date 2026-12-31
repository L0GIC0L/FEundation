package com.feundation.app.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate

/** Everything the user does is stored in one JSON document via DataStore. */
@Serializable
data class UserData(
    val examDate: Long? = null, // epoch day
    val dailyGoal: Int = 20,
    val newCardsPerDay: Int = 15,
    /** Only read, from data saved before there was [look]: 0 = system, 1 = light, 2 = dark. */
    val themeMode: Int = 0,
    /** Only read, as [themeMode]. */
    val dynamicColor: Boolean = true,
    val look: UiPrefs = UiPrefs(theme = ThemeMode.entries.getOrElse(themeMode) { ThemeMode.SYSTEM }, dynamicColor = dynamicColor),
    val hoursPerWeek: Int = 8,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val questionStats: Map<String, QStat> = emptyMap(),
    val cardStates: Map<String, CardState> = emptyMap(),
    val bookmarks: Set<String> = emptySet(),
    val questionNotes: Map<String, String> = emptyMap(),
    val sessions: List<SessionRecord> = emptyList(),
    val days: Map<Long, DayLog> = emptyMap(),
    val topicsRead: Set<String> = emptySet(),
    val confidence: Map<String, Int> = emptyMap(),
    val planDone: Set<String> = emptySet(),
    /** Quizzes and tests to go on with, the latest first. */
    val unfinished: List<SavedQuiz> = emptyList(),
)

@Serializable
data class QStat(
    val seen: Int = 0,
    val correct: Int = 0,
    val lastCorrect: Boolean = false,
    val lastSeen: Long = 0, // epoch millis
    val timeMs: Long = 0,
)

@Serializable
data class CardState(
    val ease: Double = 2.5,
    val interval: Int = 0, // days
    val reps: Int = 0,
    val due: Long = 0, // epoch day
    val lapses: Int = 0,
    val lastReviewed: Long = 0, // epoch day
)

@Serializable
data class TopicScore(val correct: Int, val total: Int)

@Serializable
data class SessionRecord(
    val at: Long, // epoch millis
    val kind: String, // quiz, test, mock, daily, review
    val title: String,
    val total: Int,
    val correct: Int,
    val durationMs: Long,
    val topics: Map<String, TopicScore> = emptyMap(),
)

@Serializable
data class DayLog(
    val answered: Int = 0,
    val correct: Int = 0,
    val cards: Int = 0,
    val newCards: Int = 0,
    val focusMin: Int = 0,
    val dailyDone: Boolean = false,
) {
    val active: Boolean get() = answered > 0 || cards > 0 || focusMin > 0
}

fun today(): Long = LocalDate.now().toEpochDay()

fun UserData.day(epochDay: Long = today()): DayLog = days[epochDay] ?: DayLog()

fun UserData.updateDay(epochDay: Long = today(), f: (DayLog) -> DayLog): UserData =
    copy(days = days + (epochDay to f(day(epochDay))))

object UserDataSerializer : Serializer<UserData> {
    // coerceInputValues: a choice this version does not know goes back to its default instead of losing all progress.
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = false }
    override val defaultValue: UserData = UserData()

    override suspend fun readFrom(input: InputStream): UserData = try {
        json.decodeFromString(UserData.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable study data", e)
    }

    override suspend fun writeTo(t: UserData, output: OutputStream) {
        output.write(json.encodeToString(UserData.serializer(), t).encodeToByteArray())
    }
}

/** Backup file format: a small envelope around [UserData] so stray JSON files are rejected. */
@Serializable
private data class BackupFile(
    val app: String,
    val version: Int,
    val exportedAt: Long,
    val data: UserData,
)

object Backup {
    private const val APP = "feundation"
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = false; prettyPrint = true }

    fun encode(data: UserData, now: Long = System.currentTimeMillis()): String =
        json.encodeToString(BackupFile.serializer(), BackupFile(APP, 1, now, data))

    /** Returns the stored progress, or null if the text is not an FEundation backup. */
    fun decode(text: String): UserData? = try {
        json.decodeFromString(BackupFile.serializer(), text).takeIf { it.app == APP }?.data
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}

private val Context.userStore by dataStore(
    fileName = "study_data.json",
    serializer = UserDataSerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { UserData() },
)

class StudyRepository(private val context: Context) {
    val data: Flow<UserData> get() = context.userStore.data
    suspend fun update(transform: (UserData) -> UserData) {
        context.userStore.updateData { transform(it) }
    }
}
