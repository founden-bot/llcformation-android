package cc.llcformation.app

import java.io.File
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.abs
import kotlin.math.roundToLong

/** Only public price data is kept here. A new app release starts with its own new snapshot.
 * An interrupted download or failed disk write must leave the last valid answer intact. */
class Prices(private val folder: File, private val bundled: Overview) {
    private val stateSlugs = bundled.states.associate { it.code to it.slug }
    private val codes = stateSlugs.keys
    private var latest = bundled.readOn

    private fun <T> read(name: String, raw: String?, parse: (String) -> T?): T? {
        val file = File(folder, name)
        val result = runCatching { parse(raw ?: file.readText()) }.getOrNull() ?: return null
        if (raw != null) runCatching {
            folder.mkdirs()
            val temp = File.createTempFile("tmp", ".json", folder)
            try {
                temp.writeText(raw)
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } finally { temp.delete() }
        }
        return result
    }

    @Synchronized
    fun overview(raw: String? = null): Overview? = read("states.json", raw) { text ->
        Feed.overview(text).takeIf { candidate ->
            candidate.version == bundled.version && candidate.usable &&
                candidate.states.size == codes.size && candidate.states.map { it.code }.toSet() == codes &&
                candidate.states.all { stateSlugs[it.code] == it.slug } &&
                java.time.LocalDate.parse(candidate.readOn).toString() >= latest
        }?.also { latest = it.readOn }
    }

    @Synchronized
    fun services(state: UsState, raw: String? = null): StateServices? {
        if (state.code !in codes) return null
        return read(state.code + ".json", raw) { text -> Feed.services(text).takeIf { it.matches(state) } }
    }
}

/** Some plans include the filing fee or collect extra charges together. Each complete board must
 * also have a conventional itemized bill that matches the state total in this edition of the feed. */
fun StateServices.matches(state: UsState): Boolean = code == state.code && usable &&
    Entity.entries.all { entity ->
        val costs = state.costs(entity)
        listOf(true, false).all { hasSsn ->
            val choice = Choice(code, entity, hasSsn)
            val rows = offers(choice)
            rows.map { it.slug }.distinct().size == rows.size && rows.all { it.matches(choice) } && (costs.yearOne == null || rows.any { row ->
                val filing = row.lines.firstOrNull { it.key == "state" }?.usd
                val annual = row.lines.firstOrNull { it.key == "state-yearly" }?.usd
                filing != null && annual != null && abs(filing + annual - costs.yearOne) < 0.005
            })
        }
    }

private fun Double.cents() = (this * 100).roundToLong().toString()

/** The website quotes the plan and all three amounts in cents. A Start and the total above it
 * must describe the same company, owner and plan. Never invent a checkout amount from a bill. */
private fun ServiceOffer.matches(choice: Choice): Boolean {
    if (slug.isEmpty() || slug.any { it !in 'a'..'z' && it !in '0'..'9' && it != '-' }) return false
    val url = URI(path)
    if (url.rawPath != "/services/$slug" || url.isAbsolute || url.rawAuthority != null || url.rawFragment != null) return false
    val pairs = url.rawQuery?.split('&') ?: return false
    val params = pairs.associate { it.substringBefore('=') to it.substringAfter('=') }
    if (pairs.size != 4 || params.size != 4 || params["st"] != choice.state || params["e"] != choice.entity.key ||
        params["d"] != (if (choice.entity == Entity.LLC) "llc" else "c-corp")) return false
    val quote = params["quote"]?.split('.') ?: return !start && params["ssn"] == (if (choice.hasSsn) "yes" else "no")
    if (quote.size != 7 || plan == null || yearOne == null || abs(lines.sumOf { it.usd ?: 0.0 } - yearOne) >= 0.005) return false
    val filing = quote[2].toLongOrNull() ?: return false
    return quote[0] == (if (choice.hasSsn) "us" else "intl") &&
        quote[1] == plan.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }.take(40) &&
        filing >= 0 && filing <= (yearOne * 100).roundToLong() &&
        quote[3] == yearOne.cents() && quote[4] == (yearly?.cents() ?: "na") &&
        quote[5] == choice.state && quote[6] == choice.entity.key
}

val ServiceOffer.atFiling: Double? get() =
    URI(path).rawQuery?.split('&')?.firstOrNull { it.startsWith("quote=") }
        ?.substringAfter('=')?.split('.')?.getOrNull(2)?.toLongOrNull()?.div(100.0)

fun UsState.comparisonPath(choice: Choice) =
    "/services?state=$slug&entity=" + choice.entity.key + "&ssn=" + if (choice.hasSsn) "yes" else "no"

fun UsState.agentsPath() = "/registered-agents/$slug#agents-for-hire"
