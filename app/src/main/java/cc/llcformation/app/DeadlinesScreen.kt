package cc.llcformation.app

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun deadlineTitle(kind: DeadlineKind) = stringResource(if (kind == DeadlineKind.STATE) R.string.state_filing else R.string.form_5472)

@Composable
fun DeadlinesScreen(model: AppModel) {
    val add = {
        val choice = model.choice
        val draft = SavedCompany(state = choice.state, entity = choice.entity, foreignOwned = !choice.hasSsn)
        model.pages += Page.Editor(suggested(model, draft), isNew = true)
    }
    Screen(
        stringResource(R.string.tab_deadlines),
        actions = { if (model.companies.isNotEmpty()) IconButton(onClick = add) { Icon(Icons.Outlined.Add, stringResource(R.string.add_company)) } },
    ) {
        if (model.companies.isEmpty()) item {
            Group {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(44.dp), tint = quiet)
                    Text(stringResource(R.string.never_miss), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Text(stringResource(R.string.never_miss_text), style = MaterialTheme.typography.bodyMedium, color = quiet, textAlign = TextAlign.Center)
                    Button(onClick = add, shape = RoundedCornerShape(14.dp), modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.add_company), maxLines = 1) }
                }
            }
        } else {
            val deadlines = Day.deadlines(model.companies)
            item("next") {
                Group(stringResource(R.string.next_up)) {
                    if (deadlines.isEmpty()) Words(stringResource(R.string.no_dates), quietly = true)
                    deadlines.forEachIndexed { i, deadline ->
                        if (i > 0) Line()
                        Cell(Modifier.semantics(mergeDescendants = true) {}, onClick = { model.pages += Page.Company(deadline.company.id) }) {
                            Column(Modifier.weight(1f)) {
                                Text(deadlineTitle(deadline.kind), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(deadline.company.name, style = MaterialTheme.typography.bodySmall, color = quiet)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(shortDate(deadline.date), style = MaterialTheme.typography.bodyMedium.tabular())
                                Text(daysAway(deadline.daysLeft()), style = MaterialTheme.typography.bodySmall, color = quiet)
                            }
                        }
                    }
                }
            }
            item("companies") {
                Group(stringResource(R.string.your_companies)) {
                    model.companies.forEachIndexed { i, company ->
                        if (i > 0) Line()
                        Cell(onClick = { model.pages += Page.Company(company.id) }) {
                            Column(Modifier.weight(1f)) {
                                Text(company.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(companyTitle(model.state(company.state)?.name ?: company.state, company.entity), style = MaterialTheme.typography.bodySmall, color = quiet)
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quiet)
                        }
                    }
                }
            }
        }
    }
}

private class Step(val id: String, val title: Int, val text: Int, val path: Int?, val englishPath: String?)

/** What to set up after forming the company, each with the site's page on it, in the reader's language where the site has one. */
private fun steps(company: SavedCompany) = listOfNotNull(
    Step("ein", R.string.step_ein, R.string.step_ein_text, R.string.path_ein, null),
    Step("bank", R.string.step_bank, R.string.step_bank_text, null, "/non-us-founders/business-bank-account"),
    Step("address", R.string.step_address, R.string.step_address_text, null, "/non-us-founders/us-business-address"),
    if (company.entity == Entity.LLC && company.foreignOwned) Step("5472", R.string.step_5472, R.string.step_5472_text, R.string.path_5472, null) else null,
)

@Composable
fun CompanyScreen(model: AppModel, page: Page.Company) {
    val context = LocalContext.current
    val company = model.companies.firstOrNull { it.id == page.id }
    if (company == null) {
        LaunchedEffect(Unit) { model.back() }
        return
    }
    var asking by remember { mutableStateOf(false) }
    val costs = model.state(company.state)?.costs(company.entity)
    val calendarTitle = "${stringResource(R.string.state_filing)}: ${company.name}"

    Screen(company.name, onBack = model::back, actions = { TextButton(onClick = { model.pages += Page.Editor(company, isNew = false) }) { Text(stringResource(R.string.edit)) } }) {
        if (costs != null) item("filing") {
            Group(stringResource(R.string.state_filing), foot = if (booleanResource(R.bool.english)) null else stringResource(R.string.state_words_english)) {
                if (company.stateDue != null) {
                    Amount(stringResource(R.string.next_due), longDate(company.stateDue), strong = true)
                    FlowRow(Modifier.padding(horizontal = 6.dp)) {
                        TextButton(onClick = { model.filed(company) }) { Text(stringResource(R.string.filed_it), maxLines = 1) }
                        TextButton(onClick = { Links.addToCalendar(context, calendarTitle, company.stateDue) }) { Text(stringResource(R.string.add_calendar), maxLines = 1) }
                    }
                }
                Words(costs.due, quietly = true)
                Amount(stringResource(R.string.cost_each_year), usd(costs.yearly))
            }
        }
        item("steps") {
            Group(stringResource(R.string.after_you_form)) {
                steps(company).forEachIndexed { i, step ->
                    if (i > 0) Line()
                    val done = step.id in company.done
                    val title = stringResource(step.title)
                    val mark = "${stringResource(R.string.mark_done)}: $title"
                    val path = step.path?.let { stringResource(it) } ?: step.englishPath.orEmpty()
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)) {
                        IconButton(onClick = { model.save(company.copy(done = if (done) company.done - step.id else company.done + step.id)) }, modifier = Modifier.semantics { contentDescription = mark }) {
                            Icon(if (done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (done) MaterialTheme.colorScheme.primary else quiet)
                        }
                        Column(Modifier.weight(1f).padding(top = 10.dp)) {
                            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(step.text), style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.padding(top = 2.dp))
                            TextButton(onClick = { Links.open(context, Links.page(path, "step-${step.id}")) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                                Text(stringResource(R.string.how_to), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        item("remove") {
            TextButton(onClick = { asking = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.remove_company), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        text = { Text(stringResource(R.string.remove_question)) },
        confirmButton = { TextButton(onClick = { asking = false; model.back(); model.remove(company.id) }) { Text(stringResource(R.string.remove), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun suggested(model: AppModel, company: SavedCompany): SavedCompany {
    val costs = model.state(company.state)?.costs(company.entity) ?: return company
    return company.copy(stateDue = Day.suggested(costs, company.formed), everyTwoYears = costs.everyTwoYears)
}

@Composable
fun EditorScreen(model: AppModel, page: Page.Editor) {
    val context = LocalContext.current
    val company = page.company
    val state = model.state(company.state)
    val costs = state?.costs(company.entity)
    val unnamed = stringResource(R.string.my_company)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun change(next: SavedCompany) { page.company = suggested(model, next) }

    Screen(
        stringResource(if (page.isNew) R.string.add_company else R.string.edit), onBack = model::back,
        actions = {
            TextButton(onClick = {
                val saved = company.copy(name = company.name.trim().ifEmpty { unnamed })
                model.back()
                model.save(saved)
                if (saved.remind && Day.deadlines(listOf(saved)).isNotEmpty() && Build.VERSION.SDK_INT >= 33 && !Reminders.allowed(context)) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }) { Text(stringResource(R.string.save), fontWeight = FontWeight.SemiBold) }
        },
    ) {
        item("company") {
            Group {
                OutlinedTextField(
                    company.name, { page.company = company.copy(name = it) }, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    singleLine = true, shape = RoundedCornerShape(14.dp), label = { Text(stringResource(R.string.company_name)) },
                    keyboardOptions = LatinKeys.copy(capitalization = KeyboardCapitalization.Words),
                )
                Cell(onClick = { model.pages += Page.PickState(company.state) { change(page.company.copy(state = it)) } }) {
                    Text(stringResource(R.string.state), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(state?.name ?: company.state, style = MaterialTheme.typography.bodyLarge, color = quiet)
                    Icon(Icons.Outlined.UnfoldMore, null, tint = quiet)
                }
                Segmented(entityChoices(), company.entity, Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { change(company.copy(entity = it)) }
                DateRow(stringResource(R.string.formed_on), company.formed) { change(company.copy(formed = it)) }
                if (company.entity == Entity.LLC) SwitchRow(stringResource(R.string.foreign_owned), company.foreignOwned) { page.company = company.copy(foreignOwned = it) }
            }
        }
        item("filing") {
            val rule = when {
                costs == null -> null
                costs.recurring && costs.dueRule == null -> stringResource(R.string.rule_unknown, costs.due.trimEnd('.'))
                costs.recurring -> stringResource(R.string.rule_check, costs.due.trimEnd('.'))
                else -> stringResource(R.string.rule_none, costs.due.trimEnd('.'))
            }
            Group(stringResource(R.string.state_filing), foot = rule) {
                SwitchRow(stringResource(R.string.track_state), company.stateDue != null) { on ->
                    page.company = company.copy(stateDue = if (on) costs?.let { Day.suggested(it, company.formed) } ?: Day.anniversaryMonth(company.formed) else null)
                }
                if (company.stateDue != null) {
                    DateRow(stringResource(R.string.next_due), company.stateDue) { page.company = company.copy(stateDue = it) }
                    SwitchRow(stringResource(R.string.every_two_years), company.everyTwoYears) { page.company = company.copy(everyTwoYears = it) }
                }
            }
        }
        item("remind") {
            Group(foot = stringResource(R.string.remind_foot)) { SwitchRow(stringResource(R.string.remind_me), company.remind) { page.company = company.copy(remind = it) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRow(label: String, date: LocalDate, onPick: (LocalDate) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Cell(onClick = { open = true }) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(longDate(date), style = MaterialTheme.typography.bodyLarge, color = quiet)
    }
    if (open) {
        val picked = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    open = false
                    picked.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(picked) }
    }
}
