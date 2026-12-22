package cc.llcformation.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class StateOrder(val figure: (StateCosts) -> Double?) {
    FIRST({ it.yearOne }), YEARLY({ it.yearly }), FIVE({ it.fiveYears })
}

/** Each complete state's place by what it charges, equal amounts sharing one; a state with an unconfirmed fee has none. */
fun ranks(states: List<UsState>, entity: Entity, order: StateOrder): Map<String, Int> {
    val known = states.filter { it.costs(entity).complete }.mapNotNull { s -> order.figure(s.costs(entity))?.let { s.code to it } }
    return known.associate { (code, own) -> code to 1 + known.count { it.second < own } }
}

@Composable
fun CompareScreen(model: AppModel) {
    var entity by rememberSaveable { mutableStateOf(Entity.LLC) }
    var order by rememberSaveable { mutableStateOf(StateOrder.FIRST) }
    var search by rememberSaveable { mutableStateOf("") }
    val states = model.overview.states
    val rank = remember(states, entity, order) { ranks(states, entity, order) }
    val found = states.filter { matches(it, search) }
    val ranked = found.filter { it.code in rank }.sortedWith(compareBy({ order.figure(it.costs(entity)) }, { it.name }))
    val open = found.filter { it.code !in rank }

    @Composable
    fun row(state: UsState) = Cell(Modifier.semantics(mergeDescendants = true) {}, onClick = { model.pages += Page.StateCost(model.choice.copy(state = state.code, entity = entity)) }) {
        Text(rank[state.code]?.toString() ?: "–", Modifier.widthIn(min = 26.dp), style = MaterialTheme.typography.bodyMedium.tabular(), color = quiet)
        Text(state.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(order.figure(state.costs(entity))?.let { dollars(it) } ?: "–", style = MaterialTheme.typography.bodyLarge.tabular(), fontWeight = FontWeight.SemiBold)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quiet)
    }

    Screen(stringResource(R.string.every_state)) {
        item("order") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Segmented(entityChoices(), entity) { entity = it }
                Segmented(
                    listOf(StateOrder.FIRST to stringResource(R.string.first_year), StateOrder.YEARLY to stringResource(R.string.order_yearly), StateOrder.FIVE to stringResource(R.string.five_years)),
                    order,
                ) { order = it }
                Text(stringResource(R.string.compare_foot), style = MaterialTheme.typography.bodySmall, color = quiet, modifier = Modifier.padding(horizontal = 4.dp))
                SearchField(search) { search = it }
            }
        }
        if (ranked.isNotEmpty()) item("ranked") {
            Group(stringResource(R.string.lowest_first)) { ranked.forEachIndexed { i, state -> if (i > 0) Line(); row(state) } }
        }
        if (open.isNotEmpty()) item("open") {
            Group(stringResource(R.string.not_ranked), foot = stringResource(R.string.not_ranked_foot)) { open.forEachIndexed { i, state -> if (i > 0) Line(); row(state) } }
        }
        if (found.isEmpty()) item("none") { Group { Words(stringResource(R.string.nothing_found), quietly = true) } }
    }
}
