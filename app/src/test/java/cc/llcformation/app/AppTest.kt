package cc.llcformation.app

import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppTest {
    private val assets = File("src/main/assets")
    private val overview = Feed.overview(File(assets, "states.json").readText())
    private val formed = LocalDate.of(2026, 12, 22)
    private fun state(code: String) = overview.states.first { it.code == code }
    private fun due(code: String, entity: Entity = Entity.LLC, on: LocalDate = formed) = Day.suggested(state(code).costs(entity), on, formed)

    @Test fun `the app carries every state and its services`() {
        assertEquals(51, overview.states.size)
        overview.states.forEach { s ->
            val services = Feed.services(File(assets, "services/${s.code}.json").readText())
            for (entity in Entity.entries) for (ssn in listOf(true, false)) {
                val offers = services.offers(Choice(s.code, entity, ssn))
                assertTrue("${s.code} $entity", offers.size > 5)
                // The year-one total is the sum of the lines the reader sees under it.
                offers.filter { it.yearOne != null }.forEach { o -> assertEquals("${s.code} ${o.slug}", o.yearOne!!, o.lines.sumOf { it.usd ?: 0.0 }, 0.01) }
                assertTrue("${s.code} $entity has a service to start with", offers.any { it.start })
            }
            listOf(s.llc, s.corp).forEach { assertTrue(s.code, it.sources.isNotEmpty() && it.readOn != null) }
        }
    }

    @Test fun `an answer that lacks something never replaces the app's own copy`() {
        assertTrue(overview.usable)
        assertTrue(Feed.services(File(assets, "services/WY.json").readText()).usable)
        // The site's feed of 22 December 2026, before it named the official websites and the kind of each bill line.
        assertTrue(!overview.copy(states = overview.states.map { it.copy(llc = it.llc.copy(sources = emptyList())) }).usable)
        assertTrue(!Feed.services(File(assets, "services/WY.json").readText().replace(Regex("\"key\":\"[^\"]*\","), "")).usable)
        assertTrue(!overview.copy(states = overview.states.take(50)).usable)
    }

    @Test fun `each state's filing day follows its own rule`() {
        assertEquals(LocalDate.of(2027, 12, 1), due("WY"))
        assertEquals(LocalDate.of(2027, 6, 1), due("DE"))
        assertEquals(LocalDate.of(2027, 3, 1), due("DE", Entity.CORP))
        assertEquals(LocalDate.of(2027, 5, 1), due("FL"))
        assertEquals(LocalDate.of(2027, 3, 22), due("CA"))
        assertEquals(LocalDate.of(2027, 11, 30), due("IL"))
        assertEquals(LocalDate.of(2027, 12, 31), due("WA"))
        assertEquals(LocalDate.of(2027, 4, 1), due("IA"))
        assertEquals(LocalDate.of(2028, 1, 2), due("AK"))
        assertEquals(LocalDate.of(2027, 2, 28), due("OR", on = LocalDate.of(2024, 2, 29)))
        assertNull(due("NY"))
        overview.states.forEach { s -> for (e in Entity.entries) if (s.costs(e).recurring && s.costs(e).dueRule != null) assertNotNull("${s.code} $e", due(s.code, e)) }
    }

    @Test fun `the filing after one that was made`() {
        assertEquals(LocalDate.of(2028, 12, 1), Day.following(LocalDate.of(2027, 12, 1), formed, 1))
        // California's first statement is due within 90 days, the next in the month the LLC was formed, two years on.
        assertEquals(LocalDate.of(2028, 12, 1), Day.following(LocalDate.of(2027, 3, 22), formed, 2))
    }

    @Test fun `reminders come a month before, a week before and on the day`() {
        val zone = ZoneId.of("Asia/Karachi")
        val company = SavedCompany(name = "Test LLC", state = "WY", formed = formed, stateDue = LocalDate.of(2027, 12, 1), foreignOwned = true)
        val plan = Reminders.plan(listOf(company), formed, zone)
        assertEquals(6, plan.size)
        assertEquals(listOf(DeadlineKind.FORM_5472, DeadlineKind.STATE), plan.map { it.deadline.kind }.distinct())
        assertEquals(LocalDate.of(2027, 3, 16).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(), plan.first().at)
        assertTrue(Reminders.plan(listOf(company.copy(remind = false)), formed, zone).isEmpty())
    }

    @Test fun `only states with every fee confirmed are ranked`() {
        val rank = ranks(overview.states, Entity.LLC, StateOrder.FIRST)
        overview.states.forEach { assertEquals(it.code, it.llc.complete, it.code in rank) }
        assertEquals(1, rank.values.min())
    }

    @Test fun `money is written the American way`() {
        assertEquals("$1,234", dollars(1234.0))
        assertEquals("$103.75", dollars(103.75))
    }
}
