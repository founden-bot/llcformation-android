package cc.llcformation.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManagerFactory

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) go(intent)
        setContent { AppTheme { Root(model, this) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        go(intent)
    }

    /** A reminder opens the deadlines. */
    private fun go(intent: Intent) {
        val tab = Tab.entries.firstOrNull { it.name.equals(intent.getStringExtra("tab"), ignoreCase = true) } ?: return
        model.pages.clear()
        model.tab = tab
    }
}

@Composable
fun Root(model: AppModel, activity: Activity) {
    val held = rememberSaveableStateHolder()
    val page = model.pages.lastOrNull()
    BackHandler(model.pages.isNotEmpty()) { model.back() }
    BackHandler(model.pages.isEmpty() && model.tab != Tab.COST) { model.tab = Tab.COST }

    LaunchedEffect(model.billsRead, page == null) {
        if (model.billsRead == 3 && page == null) runCatching {
            val manager = ReviewManagerFactory.create(activity)
            manager.launchReview(activity, manager.requestReview())
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.weight(1f)) {
            if (page == null) held.SaveableStateProvider(model.tab.name) {
                when (model.tab) {
                    Tab.COST -> CostScreen(model, model.choice, model::choose)
                    Tab.COMPARE -> CompareScreen(model)
                    Tab.DEADLINES -> DeadlinesScreen(model)
                    Tab.ABOUT -> AboutScreen(model)
                }
            } else {
                val key = remember(page) { "page-${System.identityHashCode(page)}" }
                held.SaveableStateProvider(key) {
                    when (page) {
                        is Page.PickState -> PickStateScreen(model, page)
                        is Page.StateCost -> CostScreen(model, page.choice, { page.choice = it }, onBack = model::back)
                        is Page.Bill -> {
                            DisposableEffect(page) { onDispose { if (page !in model.pages) model.billClosed() } }
                            BillScreen(model, page)
                        }
                        is Page.Company -> CompanyScreen(model, page)
                        is Page.Editor -> EditorScreen(model, page)
                        Page.Sources -> SourcesScreen(model)
                    }
                }
            }
        }
        if (page == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
            listOf(
                Triple(Tab.COST, R.string.tab_cost, Icons.Outlined.Payments),
                Triple(Tab.COMPARE, R.string.tab_compare, Icons.AutoMirrored.Outlined.FormatListBulleted),
                Triple(Tab.DEADLINES, R.string.tab_deadlines, Icons.Outlined.CalendarMonth),
                Triple(Tab.ABOUT, R.string.tab_about, Icons.Outlined.Info),
            ).forEach { (tab, name, icon) ->
                NavigationBarItem(
                    selected = model.tab == tab,
                    onClick = { model.tab = tab },
                    icon = { Icon(icon, null) },
                    label = { Text(stringResource(name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.primary, selectedTextColor = MaterialTheme.colorScheme.onSurface, indicatorColor = MaterialTheme.colorScheme.secondaryContainer),
                )
            }
        }
    }
}
