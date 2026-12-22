package cc.llcformation.app

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

enum class Entity(val key: String) {
    LLC("llc"), CORP("corp");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: LLC
    }
}

data class Choice(val state: String, val entity: Entity, val hasSsn: Boolean)

/** `key` says what the line is ("before", "formation", "initial", "report", "tax"), so the app can name it in the reader's language. */
data class FeeLine(val key: String, val label: String, val usd: Double?, val excluded: Boolean, val note: String?)

data class StateCosts(
    val complete: Boolean,
    val publication: Boolean,
    val yearly: Double?,
    val yearOne: Double?,
    val fiveYears: Double?,
    val due: String,
    /** How its yearly filing day is counted ("06-01", "04-01/odd", "first", "last", "before", "date", "90days"); null when the state's words do not settle it. */
    val dueRule: String?,
    val recurring: Boolean,
    val everyTwoYears: Boolean,
    /** The official websites these fees were read on, and the day. */
    val sources: List<String>,
    val readOn: String?,
    val lines: List<FeeLine>,
)

data class UsState(val code: String, val name: String, val slug: String, val llc: StateCosts, val corp: StateCosts) {
    fun costs(entity: Entity) = if (entity == Entity.LLC) llc else corp
}

data class Overview(val version: Int, val readOn: String, val agentUsd: Double?, val states: List<UsState>) {
    /** Whole: every state, each naming the official website its fees were read on. An answer that lacks either never replaces the app's own copy. */
    val usable get() = states.size >= 51 && states.all { it.llc.sources.isNotEmpty() && it.corp.sources.isNotEmpty() }
}

data class BillLine(val key: String, val label: String, val usd: Double?, val note: String?) {
    val included get() = usd == 0.0 && note.orEmpty().startsWith("Included")
}

data class ServiceOffer(
    val slug: String,
    val name: String,
    val logo: Boolean,
    val plan: String?,
    val yearOne: Double?,
    val yearly: Double?,
    val start: Boolean,
    val path: String,
    val lines: List<BillLine>,
    val gaps: List<String>,
)

data class StateServices(val code: String, private val boards: Map<String, List<ServiceOffer>>) {
    /** Whole: every company has its services, and each bill line says what it is, which the app needs to write it in the reader's language. */
    val usable get() = boards.values.all { it.isNotEmpty() } && boards.values.flatten().all { o -> o.lines.isNotEmpty() && o.lines.all { it.key.isNotEmpty() } }

    fun offers(choice: Choice) = boards["${choice.entity.key}/${if (choice.hasSsn) "ssn" else "abroad"}"].orEmpty()
}

private fun JSONObject.number(key: String): Double? = if (isNull(key)) null else getDouble(key)
private fun JSONObject.text(key: String): String? = if (isNull(key)) null else getString(key)
private fun <T> JSONArray?.objects(read: (JSONObject) -> T): List<T> = if (this == null) emptyList() else List(length()) { read(getJSONObject(it)) }
private fun JSONArray?.texts(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }

/** Reads the site's own app data (llcformation.cc/api/v1/formation-costs), which the app also carries as a copy. */
object Feed {
    private fun costs(o: JSONObject) = StateCosts(
        complete = o.getBoolean("complete"),
        publication = o.optBoolean("publication"),
        yearly = o.number("yearly"),
        yearOne = o.number("yearOne"),
        fiveYears = o.number("fiveYears"),
        due = o.getString("due"),
        dueRule = o.text("dueRule"),
        recurring = o.getBoolean("recurring"),
        everyTwoYears = o.getBoolean("everyTwoYears"),
        sources = o.optJSONArray("sources").texts(),
        readOn = o.text("readOn"),
        lines = o.optJSONArray("lines").objects {
            FeeLine(it.getString("key"), it.getString("label"), it.number("usd"), it.optBoolean("excluded"), it.text("note"))
        },
    )

    fun overview(raw: String): Overview = JSONObject(raw).let { o ->
        Overview(
            version = o.getInt("version"),
            readOn = o.getString("readOn"),
            agentUsd = o.number("agentUsd"),
            states = o.optJSONArray("states").objects {
                UsState(it.getString("code"), it.getString("name"), it.getString("slug"), costs(it.getJSONObject("llc")), costs(it.getJSONObject("corp")))
            },
        )
    }

    private fun offer(o: JSONObject) = ServiceOffer(
        slug = o.getString("slug"),
        name = o.getString("name"),
        logo = o.optBoolean("logo"),
        plan = o.text("plan"),
        yearOne = o.number("yearOne"),
        yearly = o.number("yearly"),
        start = o.optBoolean("start"),
        path = o.getString("path"),
        lines = o.optJSONArray("lines").objects { BillLine(it.optString("key"), it.getString("label"), it.number("usd"), it.text("note")) },
        gaps = o.optJSONArray("gaps").texts(),
    )

    fun services(raw: String): StateServices = JSONObject(raw).let { o ->
        StateServices(
            o.getString("code"),
            listOf("llc", "corp").flatMap { e -> listOf("ssn", "abroad").map { b -> "$e/$b" to o.getJSONObject(e).optJSONArray(b).objects(::offer) } }.toMap(),
        )
    }
}

/** US dollars, written the American way in every language, with cents only when there are any. */
fun dollars(value: Double): String = NumberFormat.getCurrencyInstance(Locale.US).run {
    currency = Currency.getInstance("USD")
    val digits = if (value % 1.0 == 0.0) 0 else 2
    minimumFractionDigits = digits
    maximumFractionDigits = digits
    format(value)
}
