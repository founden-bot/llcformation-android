package cc.llcformation.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import java.time.LocalDate
import java.time.ZoneOffset

object Links {
    const val SITE = "https://llcformation.cc"

    /** An address on llcformation.cc, marked as opened from this app. */
    fun page(path: String, place: String): Uri = Uri.parse(SITE + path).buildUpon()
        .appendQueryParameter("utm_source", "android_app").appendQueryParameter("utm_medium", "app").appendQueryParameter("utm_campaign", place).build()

    fun open(context: Context, page: Uri) {
        val bar = CustomTabColorSchemeParams.Builder().setToolbarColor(context.getColor(R.color.page)).build()
        try {
            CustomTabsIntent.Builder().setDefaultColorSchemeParams(bar).setShowTitle(true).build().launchUrl(context, page)
        } catch (_: ActivityNotFoundException) {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    fun share(context: Context, words: String, page: Uri) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "$words\n$page")
        context.startActivity(Intent.createChooser(send, null))
    }

    fun addToCalendar(context: Context, title: String, day: LocalDate) {
        val start = day.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val event = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, title)
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 86_400_000)
        runCatching { context.startActivity(event) }
    }
}
