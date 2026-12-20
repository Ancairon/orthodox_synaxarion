package gr.orthodox.synaxarion.data.namedays

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import gr.orthodox.synaxarion.calendar.FeastRule
import gr.orthodox.synaxarion.calendar.OrthodoxCalendarCalculator
import gr.orthodox.synaxarion.data.model.SynaxarionJsonFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** `assets/namedays.json`, built by tools/build_namedays.py (decision 66). */
@Serializable
data class NamedaysFile(val allSaintsPaschaOffset: Int, val groups: List<NamedayGroup>)

/** One name with its short forms; the first name is the main one. Exactly one date rule. */
@Serializable
data class NamedayGroup(
    val names: List<String>,
    val month: Int? = null,
    val day: Int? = null,
    val paschaOffset: Int? = null,
    val beforePaschaMoveTo: Int? = null,
) {
    fun rule(): FeastRule? = FeastRule.from(month, day, paschaOffset, null, beforePaschaMoveTo)
}

/** Who celebrates on a date. On All Saints the app shows a fixed text instead of names (decision 68). */
data class DayNamedays(val groups: List<List<String>>, val allSaints: Boolean) {
    /** Each group's main name, without repeats, in file order. */
    val mainNames: List<String> get() = groups.map { it.first() }.distinct()
    val isEmpty: Boolean get() = groups.isEmpty() && !allSaints

    companion object {
        val NONE = DayNamedays(emptyList(), allSaints = false)

        fun on(file: NamedaysFile, date: LocalDate): DayNamedays = DayNamedays(
            groups = file.groups
                .filter { group -> group.rule()?.let { OrthodoxCalendarCalculator.occursOn(it, date) } == true }
                .map { it.names },
            allSaints = OrthodoxCalendarCalculator.paschaOffset(date) == file.allSaintsPaschaOffset,
        )
    }
}

@Singleton
class NamedaysRepository @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val mutex = Mutex()
    private var file: NamedaysFile? = null

    suspend fun forDate(date: LocalDate): DayNamedays {
        if (!OrthodoxCalendarCalculator.isSupported(date)) return DayNamedays.NONE
        return DayNamedays.on(load(), date)
    }

    private suspend fun load(): NamedaysFile = mutex.withLock {
        file ?: withContext(Dispatchers.IO) {
            context.assets.open(ASSET).bufferedReader().use { it.readText() }
        }.let { SynaxarionJsonFormat.decodeFromString(NamedaysFile.serializer(), it) }.also { file = it }
    }

    private companion object {
        const val ASSET = "namedays.json"
    }
}
