package cc.llcformation.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

enum class OfferOrder { BEST, FIRST, AFTER }

private fun List<ServiceOffer>.by(figure: (ServiceOffer) -> Double?) = sortedWith(compareBy(nullsLast()) { figure(it) })

@Composable
fun CostScreen(model: AppModel, choice: Choice, onChoice: (Choice) -> Unit, onBack: (() -> Unit)? = null, list: LazyListState = rememberLazyListState()) {
    val context = LocalContext.current
    var order by rememberSaveable { mutableStateOf(OfferOrder.BEST) }
    val state = model.state(choice.state) ?: return
    val scope = rememberCoroutineScope()
    LaunchedEffect(state) { model.loadServices(state) }
    val offers = model.board(state)?.offers(choice)
    val shown = remember(offers, order) {
        when (order) {
            OfferOrder.BEST -> offers.orEmpty()
            OfferOrder.FIRST -> offers.orEmpty().by { it.yearOne }
            OfferOrder.AFTER -> offers.orEmpty().by { it.yearly }
        }
    }
    val title = companyTitle(state.name, choice.entity)
    val costs = state.costs(choice.entity)
    val shareWords = stringResource(R.string.share_text, title, usd(costs.yearOne), usd(costs.yearly))

    Screen(
        title, onBack, list = list,
        actions = {
            if (costs.complete) IconButton(onClick = { Links.share(context, shareWords, Links.page("/states/${state.slug}?entity=${choice.entity.key}", "share")) }) {
                Icon(Icons.Outlined.Share, stringResource(R.string.share))
            }
        },
    ) {
        item("chooser") {
            Group {
                Cell(onClick = { model.pages += Page.PickState(choice.state) { onChoice(choice.copy(state = it)) } }) {
                    Text(stringResource(R.string.state), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(state.name, style = MaterialTheme.typography.bodyLarge, color = quiet)
                    Icon(Icons.Outlined.UnfoldMore, null, tint = quiet)
                }
                Segmented(entityChoices(), choice.entity, Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { onChoice(choice.copy(entity = it)) }
                SwitchRow(stringResource(R.string.have_ssn), choice.hasSsn) { onChoice(choice.copy(hasSsn = it)) }
            }
        }
        item("state") {
            StateCharges(
                costs,
                // The services item follows the chooser, state fees and due date.
                compare = { scope.launch { list.scrollToItem(3) } },
                agents = if (choice.entity == Entity.LLC) {
                    { Links.open(context, Links.page(state.agentsPath(), "agent")) }
                } else null,
            )
        }
        item("due") {
            Group(stringResource(R.string.when_due), foot = if (booleanResource(R.bool.english)) null else stringResource(R.string.state_words_english)) { Words(costs.due) }
        }
        item("services") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.services_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
                Segmented(
                    listOf(OfferOrder.BEST to stringResource(R.string.order_best), OfferOrder.FIRST to stringResource(R.string.order_first), OfferOrder.AFTER to stringResource(R.string.order_after)),
                    order,
                ) { order = it }
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        if (offers == null) {
                            if (model.loaded(state)) OpenComparison(state, choice) else PriceLoading()
                        }
                        shown.forEachIndexed { i, offer ->
                            if (i > 0) Line()
                            OfferRow(model, offer) { model.pages += Page.Bill(offer.slug, choice) }
                        }
                    }
                }
                Text(
                    stringResource(R.string.services_foot) + "\n" + stringResource(R.string.partner_line),
                    style = MaterialTheme.typography.bodySmall, color = quiet, modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/** What the state itself charges: the totals, each line, and the official page it was read on. */
@Composable
private fun StateCharges(costs: StateCosts, compare: () -> Unit, agents: (() -> Unit)?) {
    val foot = buildList {
        if (costs.everyTwoYears) add(stringResource(R.string.foot_state))
        if (costs.publication) add(stringResource(R.string.foot_newspaper)) else if (!costs.complete) add(stringResource(R.string.foot_incomplete))
        val read = longDate(costs.readOn)
        if (costs.sources.isNotEmpty() && read != null) add(stringResource(R.string.source_line, costs.sources.joinToString(", "), read))
    }.joinToString("\n").ifEmpty { null }
    Group(stringResource(R.string.state_charges), foot = foot) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
            Figure(stringResource(R.string.first_year), costs.yearOne, Modifier.weight(1f))
            Figure(stringResource(R.string.each_year_after), costs.yearly, Modifier.weight(1f))
            Figure(stringResource(R.string.five_years), costs.fiveYears, Modifier.weight(1f))
        }
        Button(
            onClick = compare, shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).heightIn(min = 48.dp),
        ) {
            OneLine(stringResource(R.string.compare_services), MaterialTheme.typography.titleMedium.copy(color = LocalContentColor.current))
        }
        costs.lines.forEach { line ->
            val note = listOfNotNull(
                line.label.takeIf { !plainLabel(line) },
                if (line.excluded) stringResource(R.string.not_in_totals_note) else null,
                line.note,
            ).joinToString("\n").ifEmpty { null }
            Amount(lineName(line), usd(line.usd), note)
        }
        if (agents != null) {
            Line()
            Cell(onClick = agents) {
                Text(stringResource(R.string.agent_if_needed), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.tab_compare), style = MaterialTheme.typography.labelLarge)
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quiet)
            }
        }
    }
}

/** The labels the state records use for the ordinary lines, which the app's own words already say. */
private fun plainLabel(line: FeeLine) = line.key == "formation" || line.label == "Annual report" || line.label == "Report every two years"

@Composable
private fun lineName(line: FeeLine): String = when (line.key) {
    "before" -> stringResource(R.string.line_before)
    "formation" -> stringResource(R.string.line_formation)
    "initial" -> stringResource(R.string.line_initial)
    "report" -> stringResource(if (line.label == "Report every two years") R.string.line_report_two else R.string.line_report)
    "tax" -> stringResource(R.string.line_tax)
    else -> line.label
}

@Composable
private fun Figure(label: String, value: Double?, modifier: Modifier) = Column(modifier.semantics(mergeDescendants = true) {}) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = quiet, minLines = 1, maxLines = 2)
    OneLine(
        if (value == null) "–" else dollars(value),
        MaterialTheme.typography.headlineSmall.tabular().copy(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Start),
    )
}

@Composable
private fun OfferRow(model: AppModel, offer: ServiceOffer, onClick: () -> Unit) = Cell(Modifier.semantics(mergeDescendants = true) {}, onClick) {
    ServiceLogo(model, offer, 42.dp)
    // The name shares its line with the short figure only, so a long "then $159 a year" never squeezes it into breaking mid-word.
    Column(Modifier.weight(1f)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(offer.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                if (offer.yearOne == null) stringResource(R.string.see_bill) else dollars(offer.yearOne),
                style = MaterialTheme.typography.bodyLarge.tabular(), fontWeight = FontWeight.SemiBold,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(offer.plan.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = quiet, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (offer.yearly != null) Text(stringResource(R.string.then_yearly, dollars(offer.yearly)), style = MaterialTheme.typography.bodySmall.tabular(), color = quiet)
        }
    }
    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quiet)
}

@Composable
private fun PriceLoading() {
    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun OpenComparison(state: UsState, choice: Choice) {
    val context = LocalContext.current
    Cell(onClick = { Links.open(context, Links.page(state.comparisonPath(choice), "compare")) }) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.compare_services), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.opens_site), style = MaterialTheme.typography.bodySmall, color = quiet)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quiet)
    }
}

/** One service's whole first-year bill for the chosen company. */
@Composable
fun BillScreen(model: AppModel, page: Page.Bill) {
    val context = LocalContext.current
    val choice = page.choice
    val state = model.state(choice.state) ?: return
    LaunchedEffect(state) { model.loadServices(state) }
    val offer = model.board(state)?.offers(choice)?.firstOrNull { it.slug == page.slug }
    if (offer == null) {
        Screen(companyTitle(state.name, choice.entity), onBack = model::back) {
            item { Group { if (model.loaded(state)) OpenComparison(state, choice) else PriceLoading() } }
        }
        return
    }
    Screen(
        stringResource(R.string.full_bill), onBack = model::back,
        bottom = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 6.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (offer.start) offer.atFiling?.let { Amount(stringResource(R.string.at_filing), dollars(it), strong = true) }
                    Button(
                        onClick = { Links.open(context, Links.page(offer.path, if (offer.start) "start" else "bill")) },
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        OneLine(
                            if (offer.start) stringResource(R.string.start_with, offer.name) else stringResource(R.string.see_plans),
                            MaterialTheme.typography.titleMedium.copy(color = LocalContentColor.current),
                        )
                    }
                    Text(stringResource(R.string.opens_site), style = MaterialTheme.typography.bodySmall, color = quiet, modifier = Modifier.padding(top = 6.dp))
                }
            }
        },
    ) {
        item {
            Group {
                Cell {
                    ServiceLogo(model, offer, 56.dp)
                    Column(Modifier.weight(1f)) {
                        Text(offer.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(companyTitle(state.name, choice.entity), offer.plan).joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = quiet)
                    }
                }
            }
        }
        item {
            Group(
                stringResource(R.string.first_year_bill),
                foot = if (state.costs(choice.entity).publication) stringResource(R.string.foot_newspaper) else null,
            ) {
                offer.lines.forEach { line ->
                    Amount(billName(line, offer), if (line.included) stringResource(R.string.included) else usd(line.usd), billNote(line))
                }
                Line()
                Amount(stringResource(R.string.first_year), if (offer.yearOne == null) stringResource(R.string.no_total) else dollars(offer.yearOne), strong = true)
                Amount(stringResource(R.string.each_year_after), if (offer.yearly == null) stringResource(R.string.no_total) else dollars(offer.yearly), strong = true)
            }
        }
        if (offer.gaps.isNotEmpty()) item {
            Group(stringResource(R.string.not_in_totals)) { offer.gaps.forEach { Words(it) } }
        }
    }
}

@Composable
private fun billName(line: BillLine, offer: ServiceOffer): String = when (line.key) {
    "state" -> if (line.label == "Initial filing after formation") stringResource(R.string.line_initial) else stringResource(R.string.bill_state)
    "state-payment" -> stringResource(R.string.bill_state_payment)
    "state-yearly" -> stringResource(R.string.bill_state_yearly)
    "plan" -> offer.plan?.let { stringResource(R.string.bill_plan, it) } ?: line.label
    "agent" -> stringResource(R.string.bill_agent)
    "ein" -> stringResource(R.string.bill_ein)
    else -> line.label
}

/** The feed's own notes in the reader's language; one written for a single service stays as the site says it. */
@Composable
private fun billNote(line: BillLine): String? = when (line.note) {
    null, "Included" -> null
    "Included, without an SSN" -> stringResource(R.string.note_ein_included)
    "Free from the IRS by fax or mail with Form SS-4" -> stringResource(R.string.note_ein_fax)
    "Free from the IRS online" -> stringResource(R.string.note_ein_online)
    "Billed every year" -> stringResource(R.string.note_yearly)
    "Price not stated" -> stringResource(R.string.note_no_price)
    "Formation filing included in the plan" -> stringResource(R.string.note_filing_in_plan)
    else -> line.note
}

@Composable
fun PickStateScreen(model: AppModel, page: Page.PickState) {
    var search by rememberSaveable { mutableStateOf("") }
    val found = model.overview.states.filter { matches(it, search) }
    Screen(stringResource(R.string.choose_state), onBack = model::back) {
        item("search") { SearchField(search) { search = it } }
        item("list") {
            Group {
                if (found.isEmpty()) Words(stringResource(R.string.nothing_found), quietly = true)
                found.forEach { state ->
                    Cell(onClick = { model.back(); page.onPick(state.code) }) {
                        Text(state.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        if (state.code == page.selected) Icon(Icons.Outlined.Check, null)
                    }
                }
            }
        }
    }
}
