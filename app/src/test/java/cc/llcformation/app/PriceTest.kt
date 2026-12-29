package cc.llcformation.app

import java.io.File
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PriceTest {
    @get:Rule val folder = TemporaryFolder()
    private val assets = File("src/main/assets")
    private val overviewText = File(assets, "states.json").readText()
    private val bundled = Feed.overview(overviewText)
    private val wy = bundled.states.first { it.code == "WY" }
    private fun data(code: String) = File(assets, "services/$code.json").readText()
    private fun open() = Prices(folder.root, bundled)

    @Test fun everyBoardAndEveryStartMatchesTheSelectedCompany() {
        val store = open()
        assertEquals(bundled, store.overview(overviewText))
        for (state in bundled.states) {
            val board = requireNotNull(store.services(state, data(state.code))) { state.code }
            assertEquals(board, store.services(state))
            for (entity in Entity.entries) for (ssn in listOf(true, false)) {
                for (offer in board.offers(Choice(state.code, entity, ssn))) {
                    assertTrue(offer.path.startsWith("/services/" + offer.slug + "?"))
                    if (offer.start) {
                        assertNotNull(offer.atFiling)
                        assertTrue(offer.atFiling!! <= offer.yearOne!!)
                    }
                }
            }
        }
    }

    @Test fun aPartialOrOlderUpdateCannotReplaceTheLastGoodStateFees() {
        val store = open()
        val newer = JSONObject(overviewText).put("readOn", LocalDate.parse(bundled.readOn).plusDays(1).toString())
        val saved = requireNotNull(store.overview(newer.toString()))
        assertNull(store.overview(overviewText))
        assertNull(store.overview(newer.toString().take(200)))
        assertNull(store.overview(JSONObject(newer.toString()).put("version", bundled.version + 1).toString()))
        val states = newer.getJSONArray("states")
        states.put(0, states.getJSONObject(1))
        assertNull(store.overview(newer.toString()))
        assertEquals(saved, open().overview())
    }

    @Test fun aBadQuoteOrWrongStateCannotDisplaceTheSavedBoard() {
        val store = open()
        val raw = data("WY")
        val saved = requireNotNull(store.services(wy, raw))
        val row = saved.offers(Choice("WY", Entity.LLC, false)).first { it.start }
        val url = row.path
        val parts = url.substringAfter("quote=").split(".")
        val altered = listOf(
            url.replace("intl.", "us."), url.replace("st=WY", "st=UT"), url.replace("e=llc", "e=corp"),
            url.replace("/services/", "https://example.org/services/"), url + "&st=WY",
            url.substringBefore("quote=") + "ssn=no",
        ) + listOf(1, 2, 3, 4, 5, 6).map { i ->
            url.substringBefore("quote=") + "quote=" + parts.toMutableList().apply { set(i, "wrong") }.joinToString(".")
        }
        for (value in altered) {
            assertNull(value, store.services(wy, raw.replace(url, value)))
        }
        assertNull(store.services(wy, data("UT")))
        assertNull(store.services(wy, raw.take(200)))
        val changed = wy.copy(llc = wy.llc.copy(yearOne = wy.llc.yearOne!! + 1))
        assertNull(store.services(changed))
        assertEquals(saved, open().services(wy))
    }

    @Test fun changingTheCustomerDoesNotLoseTheProviderOrReuseThePreviousQuote() {
        val store = open()
        val board = requireNotNull(store.services(wy, data("WY")))
        val us = Choice("WY", Entity.LLC, true)
        val abroad = us.copy(hasSsn = false)
        val local = board.offers(us).first { it.start && board.offers(abroad).any { other -> other.slug == it.slug && other.start } }
        val remote = board.offers(abroad).first { it.slug == local.slug }
        assertTrue(local.path.contains("quote=us."))
        assertTrue(remote.path.contains("quote=intl."))
        assertEquals("/services?state=wyoming&entity=corp&ssn=no", wy.comparisonPath(abroad.copy(entity = Entity.CORP)))
        assertEquals("/services?state=wyoming&entity=llc&ssn=yes", wy.comparisonPath(us))
        assertEquals("/registered-agents/wyoming#agents-for-hire", wy.agentsPath())
    }
}
