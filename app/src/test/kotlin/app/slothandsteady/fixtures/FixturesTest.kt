package app.slothandsteady.fixtures

import app.slothandsteady.data.StateStore
import app.slothandsteady.engine.Engine
import app.slothandsteady.engine.State
import app.slothandsteady.engine.Status
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Phase 6 checkpoint (lld/12-ui-testing.md): every committed fixture is exactly what Fixtures.kt generates,
 * loads through StateStore (migrations included) to the same State, and builds a plan.
 * Regenerate after changing Fixtures.kt: -Pfixtures.write=true
 */
class FixturesTest {
    private val dir = File("src/test/resources/fixtures")
    private val pretty = Json(from = StateStore.JSON) { prettyPrint = true }
    private val write = System.getProperty("fixtures.write") == "true"

    private fun json(s: State) = pretty.encodeToString(State.serializer(), s) + "\n"

    /** name -> today and a one-line description; tools/seed reads it to set the emulator clock. */
    private fun index() = pretty.encodeToString(JsonObject.serializer(), JsonObject(Fixtures.all.associate { f ->
        f.name to JsonObject(mapOf("today" to JsonPrimitive(f.today.toString()), "about" to JsonPrimitive(f.about)))
    })) + "\n"

    @Test fun committedFixturesMatchTheGenerator() {
        if (write) {
            dir.mkdirs()
            dir.listFiles { f -> f.extension == "json" }?.forEach { it.delete() }
            Fixtures.all.forEach { File(dir, "${it.name}.json").writeText(json(it.state)) }
            File(dir, "index.json").writeText(index())
        }
        Fixtures.all.forEach { f ->
            val file = File(dir, "${f.name}.json")
            assertTrue("missing ${file.path}: run with -Pfixtures.write=true", file.exists())
            assertEquals("${f.name}.json is stale: run with -Pfixtures.write=true", json(f.state), file.readText())
        }
        assertEquals("index.json is stale: run with -Pfixtures.write=true", index(), File(dir, "index.json").readText())
    }

    @Test fun everyFixtureLoadsThroughStateStoreAndBuildsAPlan() {
        Fixtures.all.forEach { f ->
            val tmp = Files.createTempDirectory("fixture").toFile()
            File(dir, "${f.name}.json").copyTo(File(tmp, "state.json"))
            val loaded = StateStore(tmp).load()
            assertFalse("${f.name}: fell back to the backup copy", loaded.recoveredFromBackup)
            assertEquals("${f.name}: round trip changed the state", f.state, loaded.state)
            val plan = Engine.build(loaded.state, f.today)
            assertEquals("${f.name}: one standing per goal", loaded.state.goals.size, plan.standings.size)
            tmp.deleteRecursively()
        }
    }

    /** Each fixture actually shows what its name promises. */
    @Test fun fixturesShowWhatTheirNamesSay() {
        fun plan(n: String) = Fixtures.named(n).let { Engine.build(it.state, it.today) }
        assertTrue(Fixtures.named("first_run").state.main == null)
        assertEquals(1, plan("fresh_plan").weekOf(Fixtures.named("fresh_plan").today)!!.index)
        Fixtures.named("mid_plan").state.log.values.map { it.status }.toSet().let { assertTrue(Status.DONE in it && Status.SKIPPED in it) }
        Fixtures.named("on_break").let { f -> assertTrue("today is on a break", plan("on_break").day(f.today)!!.brk != null) }
        assertTrue("at_risk shows an AtRiskFlag", plan("at_risk").standings.any { it.atRisk != null })
        assertTrue("a year of logs", Fixtures.named("year_of_logs").state.log.size > 150)
        assertTrue(Fixtures.named("edge_long_text").state.goals.all { it.name.length > 50 })
    }
}
