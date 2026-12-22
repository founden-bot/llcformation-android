package cc.llcformation.app

import android.content.Context
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** A company the reader formed, kept on this phone only. */
data class SavedCompany(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val state: String = "WY",
    val entity: Entity = Entity.LLC,
    val formed: LocalDate = LocalDate.now(),
    /** When its next state filing is due (null: the state asks for none, or the reader turned it off). */
    val stateDue: LocalDate? = null,
    val everyTwoYears: Boolean = false,
    val foreignOwned: Boolean = true,
    val remind: Boolean = true,
    val done: Set<String> = emptySet(),
)

enum class DeadlineKind { STATE, FORM_5472 }

data class Deadline(val company: SavedCompany, val kind: DeadlineKind, val date: LocalDate) {
    fun daysLeft(today: LocalDate = LocalDate.now()) = ChronoUnit.DAYS.between(today, date).toInt()
}

object Day {
    /** The first day of the kind asked for that is still ahead, looking from the year after the company was formed. */
    private fun next(formed: LocalDate, today: LocalDate, day: (Int) -> LocalDate?): LocalDate? =
        (formed.year + 1..formed.year + 81).asSequence().mapNotNull(day).firstOrNull { !it.isBefore(today) }

    /** "06-01", with "/odd", "/even" or "/match" (like the year it was formed) for a filing due every second year. */
    fun next(rule: String, formed: LocalDate, today: LocalDate = LocalDate.now()): LocalDate? {
        val (monthDay, years) = rule.split("/").let { it[0] to it.getOrNull(1) }
        val (month, day) = monthDay.split("-").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return null
        return next(formed, today) { year ->
            val asked = when (years) {
                "odd" -> year % 2 == 1
                "even" -> year % 2 == 0
                "match" -> year % 2 == formed.year % 2
                else -> true
            }
            if (asked) LocalDate.of(year, month, day) else null
        }
    }

    /** The first day of the month the company was formed in, next time it comes round: the earliest day such a filing can be due. */
    fun anniversaryMonth(formed: LocalDate, today: LocalDate = LocalDate.now()): LocalDate =
        next(formed, today) { LocalDate.of(it, formed.month, 1) } ?: formed

    /**
     * The filing after one that was made. One due in the first weeks after formation (California's, within 90 days) is followed by
     * filings in the anniversary month, so the next is counted from formation: 90 days late otherwise.
     */
    fun following(due: LocalDate, formed: LocalDate, years: Int): LocalDate =
        if (due.isAfter(formed.plusDays(92))) due.plusYears(years.toLong()) else LocalDate.of(formed.year + years, formed.month, 1)

    /** The next state filing day by the state's own rule, shown beside its words for the reader to check; null when they do not settle it. */
    fun suggested(costs: StateCosts, formed: LocalDate, today: LocalDate = LocalDate.now()): LocalDate? {
        val rule = costs.dueRule
        if (!costs.recurring || rule == null) return null
        return when (rule) {
            "first" -> anniversaryMonth(formed, today)
            "before" -> next(formed, today) { LocalDate.of(it, formed.month, 1).minusDays(1) }
            "last" -> next(formed, today) { LocalDate.of(it, formed.month, 1).plusMonths(1).minusDays(1) }
            "date" -> next(formed, today) { year -> LocalDate.of(year, formed.month, 1).let { it.withDayOfMonth(minOf(formed.dayOfMonth, it.lengthOfMonth())) } }
            "90days" -> formed.plusDays(90).takeIf { !it.isBefore(today) }
            else -> next(rule, formed, today)
        }
    }

    fun deadlines(companies: List<SavedCompany>, today: LocalDate = LocalDate.now()): List<Deadline> = companies.flatMap { company ->
        listOfNotNull(
            company.stateDue?.let { Deadline(company, DeadlineKind.STATE, it) },
            if (company.foreignOwned && company.entity == Entity.LLC) next("04-15", company.formed, today)?.let { Deadline(company, DeadlineKind.FORM_5472, it) } else null,
        )
    }.sortedBy { it.date }
}

/** The saved companies, in the app's own storage on this phone. */
object CompanyFile {
    private const val KEY = "companies.v1"
    private fun file(context: Context) = context.getSharedPreferences("companies", Context.MODE_PRIVATE)

    fun read(context: Context): List<SavedCompany> = runCatching {
        val saved = JSONArray(file(context).getString(KEY, null) ?: return emptyList())
        List(saved.length()) { i ->
            val o = saved.getJSONObject(i)
            SavedCompany(
                id = o.getString("id"),
                name = o.getString("name"),
                state = o.getString("state"),
                entity = Entity.of(o.getString("entity")),
                formed = LocalDate.parse(o.getString("formed")),
                stateDue = o.optString("stateDue").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
                everyTwoYears = o.getBoolean("everyTwoYears"),
                foreignOwned = o.getBoolean("foreignOwned"),
                remind = o.getBoolean("remind"),
                done = o.getJSONArray("done").let { d -> (0 until d.length()).map { d.getString(it) }.toSet() },
            )
        }
    }.getOrDefault(emptyList())

    fun write(context: Context, companies: List<SavedCompany>) {
        val out = JSONArray()
        companies.forEach { c ->
            out.put(
                JSONObject().put("id", c.id).put("name", c.name).put("state", c.state).put("entity", c.entity.key).put("formed", c.formed.toString())
                    .put("stateDue", c.stateDue?.toString().orEmpty()).put("everyTwoYears", c.everyTwoYears).put("foreignOwned", c.foreignOwned)
                    .put("remind", c.remind).put("done", JSONArray(c.done.toList())),
            )
        }
        file(context).edit().putString(KEY, out.toString()).apply()
    }
}
