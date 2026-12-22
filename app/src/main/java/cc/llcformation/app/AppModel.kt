package cc.llcformation.app

import android.app.Application
import android.content.Context
import android.icu.util.TimeZone
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

enum class Tab { COST, COMPARE, DEADLINES, ABOUT }

/** A page opened over the tabs; the back button closes the last one. */
sealed interface Page {
    class PickState(val selected: String, val onPick: (String) -> Unit) : Page
    class StateCost(first: Choice) : Page { var choice by mutableStateOf(first) }
    class Bill(val offer: ServiceOffer, val state: UsState, val entity: Entity) : Page
    class Company(val id: String) : Page
    class Editor(first: SavedCompany, val isNew: Boolean) : Page { var company by mutableStateOf(first) }
    data object Sources : Page
}

class AppModel(app: Application) : AndroidViewModel(app) {
    private val data = CostData(app)
    private val prefs = app.getSharedPreferences("app", Context.MODE_PRIVATE)
    private val refreshed = mutableSetOf<String>()

    var overview by mutableStateOf(data.bundledOverview())
        private set
    val services = mutableStateMapOf<String, StateServices>()
    var companies by mutableStateOf(CompanyFile.read(app))
        private set
    var choice by mutableStateOf(savedChoice())
        private set
    var tab by mutableStateOf(Tab.COST)
    val pages = mutableStateListOf<Page>()
    /** Bills closed so far: someone who read three has seen what the app does, the one moment it asks for a rating. */
    var billsRead by mutableIntStateOf(prefs.getInt("billsRead", 0))
        private set

    /** The company the reader last priced. A first visit opens on Wyoming, and on "I have an SSN" when the phone's clock is in the US. */
    private fun savedChoice() = Choice(
        state = prefs.getString("state", null) ?: "WY",
        entity = Entity.of(prefs.getString("entity", null)),
        hasSsn = prefs.getBoolean("ssn", runCatching { TimeZone.getRegion(TimeZone.getDefault().id) == "US" }.getOrDefault(false)),
    )

    init {
        viewModelScope.launch {
            data.freshOverview()?.takeIf { it.version == overview.version && it.states.size >= 51 }?.let { overview = it }
        }
        Reminders.look(app)
    }

    fun state(code: String) = overview.states.firstOrNull { it.code == code }

    fun choose(next: Choice) {
        choice = next
        prefs.edit().putString("state", next.state).putString("entity", next.entity.key).putBoolean("ssn", next.hasSsn).apply()
    }

    suspend fun loadServices(code: String) {
        if (services[code] == null) data.bundledServices(code)?.let { services[code] = it }
        if (code in refreshed) return
        data.freshServices(code)?.takeIf { it.offers(Choice(code, Entity.LLC, false)).isNotEmpty() }?.let {
            services[code] = it
            refreshed += code
        }
    }

    suspend fun logo(slug: String) = data.logo(slug)

    fun back() { pages.removeLastOrNull() }

    fun billClosed() {
        billsRead += 1
        prefs.edit().putInt("billsRead", billsRead).apply()
    }

    fun save(company: SavedCompany) = change(if (companies.any { it.id == company.id }) companies.map { if (it.id == company.id) company else it } else companies + company)
    fun remove(id: String) = change(companies.filterNot { it.id == id })

    /** The state filing was made: its next one is one year on, or two where the state asks every second year. */
    fun filed(company: SavedCompany) {
        val due = company.stateDue ?: return
        save(company.copy(stateDue = Day.following(due, company.formed, if (company.everyTwoYears) 2 else 1)))
    }

    private fun change(next: List<SavedCompany>) {
        companies = next
        val app = getApplication<Application>()
        CompanyFile.write(app, next)
        Reminders.look(app)
    }
}
