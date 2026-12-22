package cc.llcformation.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

@Composable
fun AboutScreen(model: AppModel) {
    val context = LocalContext.current

    @Composable
    fun link(label: String, path: String) = Cell(onClick = { Links.open(context, Links.page(path, "about")) }) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quiet)
    }

    Screen(stringResource(R.string.tab_about)) {
        item { Group { Words(stringResource(R.string.about_text)) } }
        item {
            Group(stringResource(R.string.where_from)) {
                Words(stringResource(R.string.where_from_text))
                longDate(model.overview.readOn)?.let { Amount(stringResource(R.string.last_read), it, quietValue = true) }
                Line()
                Cell(onClick = { model.pages += Page.Sources }) {
                    Text(stringResource(R.string.official_sources), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = quiet)
                }
                Line()
                link(stringResource(R.string.how_we_compare), "/methodology")
            }
        }
        item { Group(stringResource(R.string.good_to_know)) { Words(stringResource(R.string.disclaimer)) } }
        item {
            Group(stringResource(R.string.privacy)) {
                Words(stringResource(R.string.privacy_text))
                Line()
                link(stringResource(R.string.privacy_policy), "/legal/privacy")
            }
        }
        item {
            Group {
                link(stringResource(R.string.contact), "/contact")
                Line()
                link("llcformation.cc", "/")
            }
        }
    }
}

/** Every state's official website its fees were read on, and the day: the source of each government figure in the app. */
@Composable
fun SourcesScreen(model: AppModel) = Screen(stringResource(R.string.official_sources), onBack = model::back) {
    item { Group { Words(stringResource(R.string.disclaimer)) } }
    item {
        SelectionContainer {
            Column {
                Group {
                    Amount("EIN, Form SS-4, Form 5472", "", "https://www.irs.gov")
                    model.overview.states.forEach { state ->
                        Line()
                        val sites = (state.llc.sources + state.corp.sources).distinct().joinToString("\n") { "https://$it" }
                        Amount(state.name, longDate(state.llc.readOn).orEmpty(), sites, quietValue = true)
                    }
                }
            }
        }
    }
}
