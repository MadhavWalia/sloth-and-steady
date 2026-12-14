package app.slothandsteady.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** D64: every session explains itself, worked out from the runner's paces. */
class GuideTest {
    private val start = LocalDate.of(2026, 12, 14)
    private fun race(m: Double, weeks: Long, target: Int? = null) =
        RaceGoal("r", name = "Race", start = start, distanceM = m, raceDate = start.plusWeeks(weeks).plusDays(6), targetSec = target,
            fitness = Fitness(Result(5_000.0, 25 * 60), 25.0, Level.INTERMEDIATE))

    /** Plans for every kind of main goal and race distance the engine writes. */
    private val plans: List<Plan> by lazy {
        listOf(
            race(5_000.0, 10), race(10_000.0, 12), race(21_097.5, 14, 115 * 60), race(42_195.0, 18, 4 * 3600), race(42_195.0, 18),
            VolumeGoal("v", Role.MAIN, "1,000 km", start, 1000.0, start.plusYears(1), weeklyKm = 18.0),
            ConsistencyGoal("c", Role.MAIN, "4 a week", start, 4),
            BuildUpGoal("b", name = "Back", start = start, fromInjury = true, targetStage = 6),
            BuildUpGoal("b2", name = "Start", start = start, fromInjury = false, targetStage = 6),
        ).map { Engine.build(State(goals = listOf(it)), start) } +
            // a week away with easy running allowed: the optional runs and bodyweight strength
            Engine.build(State(goals = listOf(race(21_097.5, 14, 115 * 60)),
                breaks = listOf(Break("x", "Trip", start.plusWeeks(3), start.plusWeeks(3).plusDays(6), mode = BreakMode.EASY_IF_POSSIBLE))), start)
    }
    private val sessions: List<Session> get() = plans.flatMap { p -> p.weeks.flatMap { w -> w.days.map { it.session } } }

    @Test fun everySessionTheEngineWritesHasAnExplanation() {
        plans.forEach { plan ->
            plan.weeks.flatMap { it.days }.forEach { d ->
                val s = d.session
                val e = Guide.explain(s, plan)
                if (s.type == SessionType.REST || s.type == SessionType.BREAK) { assertNull(s.title, e); return@forEach }
                assertNotNull("no explanation for ${s.title}", e)
                assertTrue("no steps for ${s.title}", e!!.steps.isNotEmpty())
                if (s.isRun || s.type == SessionType.WALK) assertNotNull("no shape for ${s.title}", e.shape)
            }
        }
    }

    @Test fun everyKindHasItsWordsAndTheGuideCanShowIt() {
        val plan = plans[2]
        Guide.Kind.entries.forEach { k ->
            val e = Guide.entry(k)
            assertTrue(k.name, e.name.isNotBlank() && e.gloss.isNotBlank() && e.what.isNotBlank() && e.why.isNotBlank())
            if (k.group != Guide.Group.PLAN) assertNotNull("$k has no feel", e.feel)
            Guide.explain(k, plan, start)   // never throws, with or without a session of this kind in the plan
        }
    }

    @Test fun theKindsAreTheOnesARunnerWouldName() {
        val all = sessions.mapNotNull { Guide.kindOf(it) }.toSet()
        listOf(Guide.Kind.HILLS, Guide.Kind.FARTLEK, Guide.Kind.TEMPO, Guide.Kind.CRUISE, Guide.Kind.INTERVALS,
            Guide.Kind.HALF_PACE, Guide.Kind.GOAL_PACE, Guide.Kind.TIME_TRIAL, Guide.Kind.RACE, Guide.Kind.EASY, Guide.Kind.LONG,
            Guide.Kind.RUN_WALK, Guide.Kind.WALK, Guide.Kind.SHAKEOUT, Guide.Kind.STRENGTH_A, Guide.Kind.STRENGTH_B, Guide.Kind.STRENGTH_R,
            Guide.Kind.BODYWEIGHT).forEach { assertTrue("no plan writes $it", it in all) }
        assertTrue("strides ride on easy runs", sessions.any { Guide.hasStrides(it) })
        // reps only come late in some 5K plans
        assertEquals(Guide.Kind.REPS, Guide.kindOf(Quality("Reps", 10, repM = 400, pace = Pace.REPETITION).session()))
    }

    @Test fun fartlekIsWorkedOutFromThePlansPaces() {
        val plan = plans[2]
        val s = Library.base[1].session()
        val e = Guide.explain(s, plan)!!
        assertEquals(Guide.Kind.FARTLEK, e.entry.kind)
        val threshold = Paces.mmss(Paces.threshold(plan.vdot))
        assertEquals(listOf("Warm up", "6 times", "Between", "Cool down"), e.steps.map { it.label })
        assertTrue(e.steps[1].note, e.steps[1].note.contains(threshold))
        assertTrue(plan.paceFor(s).contains(threshold))
        assertEquals("2 min" to "jog", e.steps[2].figure to e.steps[2].words)
        assertTrue("the easy steps carry the easy range", e.steps[0].note == plan.paceFor(Library.easy(5.0)).removePrefix("Easy ").replace(" /km", " /km"))
        // warm-up, 6 efforts with 5 jogs between, cool-down
        assertEquals(13, e.shape!!.segments.size)
        assertEquals(6, e.shape.segments.count { it.effort == Guide.Effort.BRISK })
    }

    @Test fun qualitySessionsSayWhatHappensBetweenTheReps() {
        assertEquals("2 km easy, the reps with a jog back down between, 2 km easy.", Library.base[0].session().detail)
        assertEquals("2 km easy and 4 strides, the reps with a 2–3 min jog between, 2 km easy.", Library.build[2].session().detail)
        assertEquals("2 km easy, the effort, 2 km easy.", Library.build[0].session().detail)
        // hills: up hard, walk or jog down
        val hills = Guide.explain(Library.base[0].session(), plans[2])!!
        assertEquals(Guide.Effort.HILL, hills.shape!!.segments[1].effort)
        assertEquals(Guide.Effort.WALK, hills.shape.segments[2].effort)
        assertTrue(hills.steps[1].note.startsWith("effort, not pace"))
    }

    @Test fun aTempoIsOneBlockAndCruiseIsInPieces() {
        assertEquals(Guide.Kind.TEMPO, Guide.kindOf(Library.build[0].session()))
        assertEquals(Guide.Kind.CRUISE, Guide.kindOf(Library.build[1].session()))
        val tempo = Guide.explain(Library.build[0].session(), plans[2])!!
        assertEquals(listOf("Warm up", "Then", "Cool down"), tempo.steps.map { it.label })
        assertEquals(3, tempo.shape!!.segments.size)
    }

    @Test fun strengthDaysListTheirRoutine() {
        val a = Guide.explain(Session(SessionType.STRENGTH, "Strength A", strength = "A"), plans[2])!!
        assertEquals(Strength.rows("A").map { it.first }, a.steps.map { it.label })
        assertNull("no shape for strength", a.shape)
    }

    @Test fun nextFindsTheComingSessionAndPhasesTheirWeeks() {
        val plan = plans[2]
        val d = Guide.next(Guide.Kind.LONG, plan, start)
        assertNotNull(d)
        assertFalse(d!!.date.isBefore(start))
        assertEquals(1, Guide.weeksOf(Guide.Kind.BASE, plan)!!.first)
        assertTrue(Guide.inPlan(Guide.Kind.TAPER, plan))
        assertFalse("a half plan has no run-walk", Guide.inPlan(Guide.Kind.RUN_WALK, plan))
    }

    @Test fun numbersAndUnitsStayTogether() {
        val loose = Regex("""\d (km|min|s|m)\b""")
        plans.forEach { plan ->
            plan.weeks.flatMap { it.days }.forEach { d ->
                val e = Guide.explain(d.session, plan) ?: return@forEach
                (e.steps.flatMap { listOf(it.figure, it.words, it.note) } + e.shape?.marks.orEmpty().map { it.text } + listOfNotNull(e.shape?.description))
                    .forEach { assertFalse("\"$it\" in ${d.session.title}", loose.containsMatchIn(it)) }
            }
        }
        Guide.Kind.entries.map { Guide.entry(it) }.forEach { e ->
            listOfNotNull(e.what, e.why, e.cant, e.feel?.second).forEach { assertFalse("\"$it\"", Regex("""\d{4}-\d{2}-\d{2}""").containsMatchIn(it)) }
        }
    }
}
