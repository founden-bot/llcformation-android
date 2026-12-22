package cc.llcformation.app

import android.graphics.Bitmap
import android.icu.text.RelativeDateTimeFormatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** The brand teal is for buttons, switches and the selected tab only; every word stays in the neutral ink. */
private val Light = Color(0xFFF4F4F5).let { page ->
    lightColorScheme(
        primary = Color(0xFF0E7490), onPrimary = Color.White, primaryContainer = Color(0xFFE4E4E7), onPrimaryContainer = Color(0xFF18181B),
        secondary = Color(0xFF52525B), onSecondary = Color.White, secondaryContainer = Color(0xFFE4E4E7), onSecondaryContainer = Color(0xFF18181B),
        tertiary = Color(0xFF52525B), onTertiary = Color.White, tertiaryContainer = Color(0xFFE4E4E7), onTertiaryContainer = Color(0xFF18181B),
        background = page, onBackground = Color(0xFF18181B), surface = page, onSurface = Color(0xFF18181B),
        surfaceVariant = Color(0xFFE4E4E7), onSurfaceVariant = Color(0xFF5B5B64), surfaceTint = page,
        outline = Color(0xFFA1A1AA), outlineVariant = Color(0xFFE4E4E7), surfaceBright = Color.White, surfaceDim = Color(0xFFE4E4E7),
        surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFEBEBED),
    )
}
private val Dark = Color(0xFF111113).let { page ->
    darkColorScheme(
        primary = Color(0xFF5CC4DD), onPrimary = Color(0xFF06262F), primaryContainer = Color(0xFF3F3F46), onPrimaryContainer = Color(0xFFFAFAFA),
        secondary = Color(0xFFA1A1AA), onSecondary = Color(0xFF18181B), secondaryContainer = Color(0xFF3F3F46), onSecondaryContainer = Color(0xFFFAFAFA),
        tertiary = Color(0xFFA1A1AA), onTertiary = Color(0xFF18181B), tertiaryContainer = Color(0xFF3F3F46), onTertiaryContainer = Color(0xFFFAFAFA),
        background = page, onBackground = Color(0xFFFAFAFA), surface = page, onSurface = Color(0xFFFAFAFA),
        surfaceVariant = Color(0xFF3F3F46), onSurfaceVariant = Color(0xFFB4B4BD), surfaceTint = page,
        outline = Color(0xFF71717A), outlineVariant = Color(0xFF2E2E33), surfaceBright = Color(0xFF4A4A52), surfaceDim = page,
        surfaceContainerLowest = Color(0xFF1C1C1F), surfaceContainerLow = Color(0xFF1C1C1F), surfaceContainer = Color(0xFF1C1C1F),
        surfaceContainerHigh = Color(0xFF242428), surfaceContainerHighest = Color(0xFF2E2E33),
    )
}

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)

/** The app's own ink for secondary words. */
val quiet: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales[0]

@Composable
fun longDate(day: LocalDate): String = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale()))

@Composable
fun shortDate(day: LocalDate): String = day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale()))

@Composable
fun longDate(iso: String?): String? = iso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { longDate(it) }

/** "in 12 days", "tomorrow", "5 days ago", in the phone's own words for each language. */
@Composable
fun daysAway(days: Int): String {
    // The figures and dates around it are in Western digits in every language, so the days are too.
    val words = RelativeDateTimeFormatter.getInstance(Locale.Builder().setLocale(locale()).setUnicodeLocaleKeyword("nu", "latn").build())
    return when {
        days == 0 -> words.format(RelativeDateTimeFormatter.Direction.THIS, RelativeDateTimeFormatter.AbsoluteUnit.DAY)
        days == 1 -> words.format(RelativeDateTimeFormatter.Direction.NEXT, RelativeDateTimeFormatter.AbsoluteUnit.DAY)
        days > 1 -> words.format(days.toDouble(), RelativeDateTimeFormatter.Direction.NEXT, RelativeDateTimeFormatter.RelativeUnit.DAYS)
        else -> words.format(-days.toDouble(), RelativeDateTimeFormatter.Direction.LAST, RelativeDateTimeFormatter.RelativeUnit.DAYS)
    }
}

@Composable
fun usd(value: Double?): String = if (value == null) stringResource(R.string.not_confirmed) else dollars(value)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: @Composable () -> Unit = {},
    list: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    val sides = if (onBack == null) WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal) else WindowInsets.safeDrawing
    Scaffold(
        contentWindowInsets = sides,
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() }) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = bottom,
    ) { inside ->
        val direction = LocalLayoutDirection.current
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(
                start = inside.calculateStartPadding(direction) + 16.dp, end = inside.calculateEndPadding(direction) + 16.dp,
                top = inside.calculateTopPadding() + 4.dp, bottom = inside.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }
}

/** A titled card of rows, with a line of explanation under it. */
@Composable
fun Group(title: String? = null, foot: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (title != null) Text(
            title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
        )
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLowest, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp), content = content)
        }
        if (foot != null) Text(foot, style = MaterialTheme.typography.bodySmall, color = quiet, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp))
    }
}

@Composable
fun Line() = HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun Cell(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) = Row(
    modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
)

/** A label with its amount or value at the end of the line, and a quieter line of detail under the label. */
@Composable
fun Amount(label: String, value: String, note: String? = null, strong: Boolean = false, quietValue: Boolean = false) = Row(
    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(16.dp),
) {
    val weight = if (strong) FontWeight.SemiBold else FontWeight.Normal
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = weight)
        if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = quiet, modifier = Modifier.padding(top = 2.dp))
    }
    Text(value, style = MaterialTheme.typography.bodyMedium.tabular(), fontWeight = weight, color = if (quietValue) quiet else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.End)
}

fun TextStyle.tabular() = copy(fontFeatureSettings = "tnum")

@Composable
fun Words(text: String, quietly: Boolean = false) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = if (quietly) quiet else MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp))

@Composable
fun SwitchRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
    Switch(on, onCheckedChange = null)
}

/** One choice out of a few, side by side. A long word shrinks to its place and never wraps. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) = Row(
    modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(3.dp).selectableGroup(),
) {
    options.forEach { (value, label) ->
        val on = value == selected
        Box(
            Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (on) MaterialTheme.colorScheme.surfaceBright else Color.Transparent)
                .selectable(on, role = Role.RadioButton) { onSelect(value) }.heightIn(min = 42.dp).padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) { OneLine(label, MaterialTheme.typography.labelLarge.copy(color = if (on) MaterialTheme.colorScheme.onSurface else quiet, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)) }
    }
}

/** Words that keep to one line at any length by growing smaller. */
@Composable
fun OneLine(text: String, style: TextStyle, modifier: Modifier = Modifier) =
    BasicText(text, modifier, style = style.copy(textAlign = TextAlign.Center), maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp))

/** State names and US company names are written in Latin letters: the keyboard opens on them, whatever language the app is in. */
val LatinKeys = KeyboardOptions(keyboardType = KeyboardType.Ascii, hintLocales = LocaleList("en-US"))

@Composable
fun SearchField(text: String, onChange: (String) -> Unit) = OutlinedTextField(
    text, onChange, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp),
    placeholder = { Text(stringResource(R.string.find_state)) }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, keyboardOptions = LatinKeys,
)

/** A service's own logo on white, or its initials until it is read. */
@Composable
fun ServiceLogo(model: AppModel, offer: ServiceOffer, size: Dp) {
    val logo = produceState<Bitmap?>(null, offer.slug) { if (offer.logo) value = model.logo(offer.slug) }.value
    val shape = RoundedCornerShape(size * 0.24f)
    Box(
        Modifier.size(size).clip(shape).background(Color.White).border(1.dp, Color(0x1F000000), shape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (logo != null) Image(logo.asImageBitmap(), null, Modifier.size(size * 0.84f))
        else Text(
            offer.name.split(" ").filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }.uppercase(), color = Color(0xFF52525B),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
        )
    }
}

fun matches(state: UsState, search: String): Boolean {
    val words = search.trim().lowercase(Locale.ROOT)
    return words.isEmpty() || state.name.lowercase(Locale.ROOT).contains(words) || state.code.lowercase(Locale.ROOT) == words
}

@Composable
fun companyTitle(state: String, entity: Entity) = stringResource(if (entity == Entity.LLC) R.string.title_llc else R.string.title_corp, state)

@Composable
fun entityChoices() = listOf(Entity.LLC to stringResource(R.string.llc), Entity.CORP to stringResource(R.string.corp))

@Composable
fun Gap(width: Dp) = Spacer(Modifier.width(width))
