package app.slothandsteady.engine

import java.time.LocalDate

/**
 * What each session means and how to run it (D64). One set of explanations serves the "How to run it" sheet and the
 * Session guide. Each has seven parts: name and plain gloss, what it is, its shape (effort over time), the session worked
 * out from the runner's paces, how it should feel, why it is in the plan, and what to do if you can't.
 */
object Guide {

    /** Effort levels for the shape, as a share of its height. */
    enum class Effort(val level: Float, val hard: Boolean) {
        WALK(0.13f, false), EASY(0.28f, false), STEADY(0.45f, false), BRISK(0.66f, true), HARD(0.84f, true), HILL(0.96f, true)
    }

    data class Segment(val effort: Effort, val minutes: Double)
    /** A bracket under segments [from] until [to] (exclusive), with its words. */
    data class Mark(val from: Int, val to: Int, val text: String)
    data class Shape(val segments: List<Segment>, val marks: List<Mark>, val description: String)

    /** One line of "your session": "Warm up · 2 km easy · 6:19–6:57 /km". [figure] is set in the bold face. */
    data class Step(val label: String, val figure: String, val words: String, val note: String = "")

    enum class Group(val title: String) {
        EASY("Easy running"), HARD("Hard sessions"), STRENGTH("Strength"), PLAN("How the plan is built"),
    }

    enum class Kind(val group: Group) {
        EASY(Group.EASY), STRIDES(Group.EASY), LONG(Group.EASY), RUN_WALK(Group.EASY), WALK(Group.EASY), SHAKEOUT(Group.EASY),
        HILLS(Group.HARD), FARTLEK(Group.HARD), TEMPO(Group.HARD), CRUISE(Group.HARD), INTERVALS(Group.HARD), REPS(Group.HARD),
        HALF_PACE(Group.HARD), GOAL_PACE(Group.HARD), TIME_TRIAL(Group.HARD), RACE(Group.HARD),
        STRENGTH_A(Group.STRENGTH), STRENGTH_B(Group.STRENGTH), STRENGTH_R(Group.STRENGTH), BODYWEIGHT(Group.STRENGTH),
        BASE(Group.PLAN), BUILD(Group.PLAN), PEAK(Group.PLAN), TAPER(Group.PLAN), PACE_BANDS(Group.PLAN),
    }

    /** The words of an explanation; the parts that depend on the runner (shape, steps) come from [explain]. */
    data class Entry(
        val kind: Kind,
        val name: String,
        val gloss: String,
        val what: String,
        /** A short heading and a sentence or two; null for the plan's phases. */
        val feel: Pair<String, String>?,
        val why: String,
        val cant: String?,
    )

    /** An explanation for one session or one kind: the words plus the shape and the steps, worked out for the runner. */
    data class Explained(val entry: Entry, val shape: Shape?, val steps: List<Step>)

    // ---------------------------------------------------------------- the words

    private val ENTRIES: Map<Kind, Entry> = listOf(
        Entry(Kind.EASY, "Easy", "Conversational",
            "Most of your running. Slow enough to talk in full sentences the whole way.",
            "Easy" to "Full sentences. About 3–4 out of 10. Slower than you think is fine.",
            "Easy running builds the engine everything else sits on, and lets you recover from the hard days.",
            "Tired: shorten it, don't speed it up."),
        Entry(Kind.STRIDES, "Strides", "Quick, relaxed bursts",
            "A few short, quick runs at the end of an easy run, about 20 seconds each. Fast and smooth, never a sprint.",
            "Fast but smooth" to "Relaxed face and shoulders, quick feet. You should not be out of breath.",
            "They keep your legs quick and your form tidy without tiring you.",
            "Skip them on a day your legs are heavy."),
        Entry(Kind.LONG, "Long run", "Your longest run of the week",
            "An easy run that grows through the plan. Some late in a race plan finish at goal pace.",
            "Easy" to "Easy all the way, unless the last kilometres are at goal pace. The end can feel harder; that is the run working.",
            "It builds endurance and lets you practise eating and drinking on the move.",
            "Short on time or tired: cut it short rather than speed it up."),
        Entry(Kind.RUN_WALK, "Run-walk", "Run a few minutes, walk one",
            "Run for a few minutes, walk for one, and repeat. The walk is planned, not a failure.",
            "Easy" to "Full sentences while running. About 3 out of 10.",
            "It builds time on your feet with less strain, on the way to running continuously.",
            "Anything hurts: stop and walk home. The plan repeats the week."),
        Entry(Kind.WALK, "Brisk walk", "Walking with purpose",
            "A walk fast enough to breathe a little harder, before any running.",
            "Purposeful" to "Faster than a stroll; you can still talk easily.",
            "It gets your legs and joints used to regular work before the running starts.",
            "Bad weather: any brisk walking counts, indoors too."),
        Entry(Kind.SHAKEOUT, "Shakeout", "A short jog the day before a race",
            "A few easy kilometres and a couple of strides, to loosen up before race day.",
            "Very easy" to "Easier than easy. You should finish feeling you did almost nothing.",
            "It keeps your legs from feeling flat on race morning without tiring them.",
            "Travelling or short on time: a 10 minute jog is enough, or rest."),
        Entry(Kind.HILLS, "Hills", "Short uphill repeats",
            "Run hard up a steady hill for the time given, then turn and jog or walk back down. Pick a hill you could still run up on an easy day: steady, not steep.",
            "Strong and driving" to "Breathing hard by the top, about 8 out of 10. Run tall, short quick steps, drive your arms. Don't race the first one: the last should be as strong.",
            "Hills build leg strength and speed with less pounding than fast running on the flat, and the slope makes good form automatic. They come before the faster sessions, to get your legs ready for them.",
            "No hill: a treadmill at 6–8% incline, a multi-storey car park ramp, a long bridge, or stairs (take each rep as 20–30 s)."),
        Entry(Kind.FARTLEK, "Fartlek", "Speed play",
            "Swedish for \"speed play\". Inside an easy run you put brisk stretches, run by feel, with easy jogging between. No track and no exact distances.",
            "Hard but controlled" to "You could say a few words, not a sentence. About 7 out of 10. The last one should feel like the first.",
            "It teaches your legs to change gear and run faster than race pace without the strain of a track session. It is the gentlest speed work in the plan, so it comes before the harder intervals and tempo.",
            "No watch: run brisk from one lamp post or corner to a landmark you can see, then jog to the next. Short on time: do fewer."),
        Entry(Kind.TEMPO, "Tempo", "Comfortably hard, held steady",
            "One continuous block at a pace you could hold for about an hour in a race: faster than easy, well short of flat out.",
            "Comfortably hard" to "A few words at a time. About 7 out of 10. If you have to slow down at the end, it started too fast.",
            "Tempo raises the pace you can hold for a long time without tiring fast.",
            "Break it up: two halves with a 1 minute jog between still does the job."),
        Entry(Kind.CRUISE, "Cruise intervals", "Tempo in pieces",
            "Tempo pace in chunks with a short jog between, so you hold the pace for longer in total than in one block.",
            "Comfortably hard" to "As tempo: a few words at a time, about 7 out of 10. The short jog is not quite enough to recover, and that is the point.",
            "More time at tempo pace than one block allows, for the same effort.",
            "Short on time: one rep fewer."),
        Entry(Kind.INTERVALS, "Intervals", "Hard repeats with recoveries",
            "Repeats at about your 5K race pace, with a jog between that lets you get your breath back.",
            "Hard" to "Breathing heavily, no talking. About 8–9 out of 10. Every rep at the same pace: if the last is much slower, the first was too fast.",
            "They raise the most oxygen your body can use (your VO₂ max), which lifts every pace below it. They come once the base can take them.",
            "No track: any flat loop or path works; the pace matters, not the exact distance."),
        Entry(Kind.REPS, "Reps", "Short, fast and fully recovered",
            "Short repeats faster than 5K pace, with a full recovery jog so each one is quick and smooth.",
            "Fast and relaxed" to "Quick but never straining. About 8 out of 10. If your form breaks, stop the set.",
            "They sharpen speed and running economy for short races.",
            "No flat stretch: do them as strides on the flat part of any route."),
        Entry(Kind.HALF_PACE, "Half pace", "Race rhythm for the half",
            "Long repeats at the pace you plan to race the half marathon, with a short jog between.",
            "Controlled" to "Steady and sustainable, about 6–7 out of 10. It should feel like a pace you could hold for a long time.",
            "It teaches your body the exact rhythm of race day, so it feels familiar when it matters.",
            "Hot or windy: run by effort and let the pace drift."),
        Entry(Kind.GOAL_PACE, "Goal pace", "Race rhythm for the marathon",
            "A long stretch at the pace you plan to run the marathon, inside a longer easy run.",
            "Controlled" to "Comfortable early, focused at the end. About 6 out of 10.",
            "It practises the pace, the fuelling and the patience race day needs.",
            "Hot or windy: run by effort and let the pace drift."),
        Entry(Kind.TIME_TRIAL, "Time trial", "A solo test",
            "A hard, even effort over a set distance, on your own. The result updates your predicted finish and every pace in the plan.",
            "Race effort" to "Hard from halfway, very hard at the end. Start a touch slower than you think you can.",
            "It tells the plan where you really are, so the paces and the prediction stop being guesses.",
            "Not feeling well: move it in the day sheet. A test on a bad day gives a wrong number."),
        Entry(Kind.RACE, "Race day", "What the plan was for",
            "The race. Start controlled and run even; the plan has done the work.",
            "Even" to "The first half should feel easier than you want. Hard at the end is right.",
            "Everything in the plan leads here.",
            "Unwell on the day: don't start. There will be another race."),
        Entry(Kind.STRENGTH_A, "Strength A", "Legs and core",
            "Seven exercises for the muscles that take the pounding: squats, deadlifts, calves and core.",
            "Strong, not wrecked" to "Leave two reps in the tank on every set. You should run normally the next day.",
            "Stronger legs and calves cut the injury risk that rises with mileage, and make you more economical.",
            "No gym: squats and lunges holding a backpack, single-leg calf raises on a step, plank."),
        Entry(Kind.STRENGTH_B, "Strength B", "Single leg and hips",
            "Seven exercises on one leg at a time and the hips, plus hops for spring.",
            "Strong, not wrecked" to "Leave two reps in the tank. Pogo hops are quick and light, never heavy landings.",
            "Running is a series of one-legged hops: these make each landing stable and springy.",
            "No gym: step-ups on a stair, single-leg deadlifts with a bag, bridges on the floor."),
        Entry(Kind.STRENGTH_R, "Recovery routine", "Mobility, 20–25 minutes",
            "Gentle exercises and stretches for the hips, calves and core.",
            "Easy" to "Nothing should hurt. Breathe slowly through the stretches.",
            "It keeps the muscles that work hardest supple while the running builds back up.",
            "Short on time: the calf raises and the stretches."),
        Entry(Kind.BODYWEIGHT, "Bodyweight strength", "Optional, during a break",
            "Squats, lunges, calf raises and a plank, about 20 minutes, with no equipment.",
            "Easy to moderate" to "Enough to feel the muscles working. Stop before it gets sore.",
            "It holds on to strength while running is off.",
            "Skip it if you are ill."),
        Entry(Kind.BASE, "Base", "Easy running, hills and strides",
            "The first weeks. Mostly easy running that grows, with hills, fartlek and strides for strength and speed.",
            null, "A wide base lets the harder weeks land without injury.", null),
        Entry(Kind.BUILD, "Build", "Tempo and intervals arrive",
            "The middle weeks. The long run keeps growing and the hard sessions get harder: tempo, cruise intervals and intervals.",
            null, "This is where most of the fitness is built.", null),
        Entry(Kind.PEAK, "Peak", "The hardest weeks",
            "The weeks most like the race: sessions at race pace and the longest runs.",
            null, "They make race day feel familiar.", null),
        Entry(Kind.TAPER, "Taper", "Less running, fresh legs for race day",
            "The last weeks. Running drops while a little speed stays, so you arrive rested.",
            null, "Fitness doesn't fade in two weeks; tiredness does.", null),
        Entry(Kind.PACE_BANDS, "Pace bands", "Why a pace is a range",
            "Easy paces are a range, like 6:19–6:57 /km. Anywhere in it is right; the slow end on tired days, in heat or on hills.",
            null, "Paces come from your fitness and update after every time trial and race you log.", null),
    ).associateBy { it.kind }

    fun entry(kind: Kind): Entry = ENTRIES.getValue(kind)
    val kinds: List<Kind> get() = Kind.entries

    // ---------------------------------------------------------------- which kind a session is

    /** The kind that explains [s], or null for rest and break days. */
    fun kindOf(s: Session): Kind? = when (s.type) {
        SessionType.REST, SessionType.BREAK -> null
        SessionType.WALK -> Kind.WALK
        SessionType.RUN_WALK -> Kind.RUN_WALK
        SessionType.EASY -> if (s.title.startsWith("Shakeout")) Kind.SHAKEOUT else Kind.EASY
        SessionType.LONG -> Kind.LONG
        SessionType.TIME_TRIAL -> Kind.TIME_TRIAL
        SessionType.RACE -> Kind.RACE
        SessionType.STRENGTH -> when {
            s.optional -> Kind.BODYWEIGHT
            s.strength == "A" -> Kind.STRENGTH_A
            s.strength == "B" -> Kind.STRENGTH_B
            s.strength == "R" -> Kind.STRENGTH_R
            else -> Kind.BODYWEIGHT
        }
        SessionType.QUALITY -> when (s.pace) {
            Pace.HILL -> Kind.HILLS
            Pace.FARTLEK -> Kind.FARTLEK
            Pace.THRESHOLD -> if ((s.work?.reps ?: 1) > 1 || s.title.startsWith("Cruise")) Kind.CRUISE else Kind.TEMPO
            Pace.INTERVAL -> Kind.INTERVALS
            Pace.REPETITION -> Kind.REPS
            Pace.HALF -> Kind.HALF_PACE
            else -> Kind.GOAL_PACE
        }
    }

    /** Whether [s] has strides in it (an easy run "+ 6 × 20 s strides", the day-before run, the shakeout). */
    fun hasStrides(s: Session): Boolean = s.type == SessionType.EASY && (s.detail.contains("strides") || s.title.contains("strides"))

    /** Whether a day's session is one of [kind]: strides count on the easy runs that carry them. */
    fun matches(s: Session, kind: Kind): Boolean = kindOf(s) == kind || (kind == Kind.STRIDES && hasStrides(s)) ||
        // a run day that also carries a strength routine
        (kind == Kind.STRENGTH_A && s.strength == "A") || (kind == Kind.STRENGTH_B && s.strength == "B")

    private val PHASES = mapOf(Kind.BASE to Phase.BASE, Kind.BUILD to Phase.BUILD, Kind.PEAK to Phase.SPECIFIC, Kind.TAPER to Phase.TAPER)

    /** The next day on or after [today] with a session of [kind], or null. */
    fun next(kind: Kind, plan: Plan, today: LocalDate): Day? =
        plan.weeks.asSequence().flatMap { it.days }.filter { !it.date.isBefore(today) }.firstOrNull { matches(it.session, kind) &&
            // a plain easy run explains Easy; the ones with strides explain Strides
            !(kind == Kind.EASY && hasStrides(it.session)) }

    /** The plan's weeks of a phase, as [first, last] week numbers, or null when the plan has none. */
    fun weeksOf(kind: Kind, plan: Plan): IntRange? {
        val phase = PHASES[kind] ?: return null
        val ws = plan.weeks.filter { it.phase == phase }.map { it.index }
        return if (ws.isEmpty()) null else ws.first()..ws.last()
    }

    /** Whether the plan has this kind at all (any day, or for a phase any week). */
    fun inPlan(kind: Kind, plan: Plan): Boolean = when (kind.group) {
        Group.PLAN -> kind == Kind.PACE_BANDS || weeksOf(kind, plan) != null
        else -> plan.weeks.any { w -> w.days.any { matches(it.session, kind) } }
    }

    // ---------------------------------------------------------------- worked out for the runner

    private fun easyRange(plan: Plan): String { val e = Paces.easy(plan.vdot); return "${Paces.mmss(e.start)}–${Paces.mmss(e.endInclusive)} /km" }
    private fun easySec(plan: Plan): Double { val e = Paces.easy(plan.vdot); return (e.start + e.endInclusive) / 2 }
    private fun km(k: Double) = "${kmText(k)} km"
    private fun min(m: Int) = "$m min"

    private fun repPace(q: Quality, plan: Plan): Double = when (q.pace) {
        Pace.FARTLEK, Pace.THRESHOLD -> Paces.threshold(plan.vdot)
        Pace.INTERVAL -> Paces.interval(plan.vdot)
        Pace.REPETITION -> Paces.repetition(plan.vdot)
        Pace.HALF -> Paces.raceMinutes(plan.vdot, 21_097.5) * 60 / 21.0975
        Pace.GOAL -> if (plan.goalSecPerKm > 0) plan.goalSecPerKm else Paces.raceMinutes(plan.vdot, 42_195.0) * 60 / 42.195
        else -> Paces.threshold(plan.vdot)
    }

    private fun effortOf(p: Pace) = when (p) {
        Pace.HILL -> Effort.HILL
        Pace.FARTLEK, Pace.THRESHOLD -> Effort.BRISK
        Pace.INTERVAL, Pace.REPETITION -> Effort.HARD
        else -> Effort.STEADY
    }

    private fun repWords(q: Quality): String = when (q.pace) {
        Pace.HILL -> "hard uphill"
        Pace.FARTLEK -> "brisk"
        Pace.THRESHOLD -> "at tempo pace"
        Pace.INTERVAL -> "hard"
        Pace.REPETITION -> "fast"
        Pace.HALF -> "at half pace"
        else -> "at goal pace"
    }

    private fun repFigure(q: Quality): String = when {
        q.repM > 0 -> distanceText(q.repM).let { if (it.endsWith("K") || it.contains("marathon", true)) km(q.repM / 1000.0) else it }
        q.repMin > 0 -> min(q.repMin)
        else -> "${q.repSec} s"
    }

    private fun repMinutes(q: Quality, plan: Plan): Double = when {
        q.repM > 0 -> q.repM / 1000.0 * repPace(q, plan) / 60
        q.repMin > 0 -> q.repMin.toDouble()
        else -> q.repSec / 60.0
    }

    /** The quality session's structure; sessions written before D64 carry none, so parse the title. */
    private fun workOf(s: Session): Quality? = s.work ?: run {
        val m = Regex("""^(\D+?) (\d+) × (\d+(?:\.\d+)?) ?(km|m|min|s)""").find(s.title)
        val one = Regex("""^(\D+?) (\d+) min""").find(s.title)
        when {
            m != null -> {
                val (label, reps, n, unit) = m.destructured
                val v = n.toDouble()
                when (unit) {
                    "km" -> Quality(label, reps.toInt(), repM = (v * 1000).toInt(), pace = s.pace)
                    "m" -> Quality(label, reps.toInt(), repM = v.toInt(), pace = s.pace)
                    "min" -> Quality(label, reps.toInt(), repMin = v.toInt(), pace = s.pace)
                    else -> Quality(label, reps.toInt(), repSec = v.toInt(), pace = s.pace)
                }
            }
            one != null -> Quality(one.groupValues[1], 1, repMin = one.groupValues[2].toInt(), pace = s.pace)
            else -> null
        }
    }

    /** The explanation of one day's session, worked out from the runner's paces. Null for rest and break days. */
    fun explain(s: Session, plan: Plan): Explained? {
        val kind = kindOf(s) ?: return null
        return Explained(entry(kind), shapeOf(s, kind, plan), stepsOf(s, kind, plan))
    }

    /** The explanation of a kind from the guide: its next session in the plan when there is one, else a typical one. */
    fun explain(kind: Kind, plan: Plan, today: LocalDate): Explained {
        val day = next(kind, plan, today)
        if (day != null && kind != Kind.STRIDES) return Explained(entry(kind), shapeOf(day.session, kind, plan), stepsOf(day.session, kind, plan))
        val typical = typical(kind) ?: return Explained(entry(kind), null, emptyList())
        return Explained(entry(kind), shapeOf(typical, kind, plan), stepsOf(typical, kind, plan))
    }

    /** A representative session for a kind with none coming up in the plan. */
    private fun typical(kind: Kind): Session? = when (kind) {
        Kind.EASY -> Library.easy(5.0)
        Kind.STRIDES -> Library.easy(5.0, strides = true)
        Kind.LONG -> Library.long(12.0)
        Kind.RUN_WALK -> Session(SessionType.RUN_WALK, "Run-walk 4 km", "5 min run / 1 min walk.", 4.0, pace = Pace.RUN_WALK)
        Kind.WALK -> Session(SessionType.WALK, "Brisk walk 30 min", minutes = 30)
        Kind.SHAKEOUT -> Session(SessionType.EASY, "Shakeout 3 km", "+ 3 strides.", 3.0, pace = Pace.EASY)
        Kind.HILLS -> Library.base[0].session()
        Kind.FARTLEK -> Library.base[1].session()
        Kind.TEMPO -> Library.build[0].session()
        Kind.CRUISE -> Library.build[1].session()
        Kind.INTERVALS -> Library.build[2].session()
        Kind.REPS -> Quality("Reps", 10, repM = 400, pace = Pace.REPETITION).session()
        Kind.HALF_PACE -> Quality("Half pace", 3, repM = 3000, pace = Pace.HALF).session()
        Kind.GOAL_PACE -> Quality("Goal pace", 1, repM = 10_000, pace = Pace.GOAL).session()
        Kind.TIME_TRIAL -> Library.timeTrial(5000.0)
        Kind.RACE -> null
        Kind.STRENGTH_A -> Session(SessionType.STRENGTH, "Strength A", strength = "A")
        Kind.STRENGTH_B -> Session(SessionType.STRENGTH, "Strength B", strength = "B")
        Kind.STRENGTH_R -> Session(SessionType.STRENGTH, "Strength R", strength = "R")
        Kind.BODYWEIGHT -> Session(SessionType.STRENGTH, "Bodyweight strength, optional", optional = true)
        else -> null
    }

    /** The distance named in a run's title ("Easy 4.5 km + 4 strides" gives 4.5), or null for runs given in minutes. */
    private fun titleKm(s: Session): Double? = Regex("""(\d+(?:\.\d+)?) km""").find(s.title)?.groupValues?.get(1)?.toDoubleOrNull()

    private val STRIDES_RE = Regex("""(\d+)[\s\u00A0]*(?:×[\s\u00A0]*20[\s\u00A0]*s[\s\u00A0]*)?strides""")

    private fun stepsOf(s: Session, kind: Kind, plan: Plan): List<Step> {
        val easy = easyRange(plan)
        val warm = Step("Warm up", km(2.0), "easy", easy)
        val cool = Step("Cool down", km(2.0), "easy", easy)
        val strides = STRIDES_RE.find(s.title + " " + s.detail)?.groupValues?.get(1)?.toIntOrNull()
        return when (kind) {
            Kind.EASY, Kind.STRIDES, Kind.SHAKEOUT -> buildList {
                val what = if (kind == Kind.SHAKEOUT) "very easy" else "easy"
                val k = titleKm(s)
                if (k != null) add(Step("Run", km(k), what, if (kind == Kind.SHAKEOUT) "slower than your easy pace" else "$easy, or slower"))
                else if (s.minutes > 0) add(Step("Run", min(s.minutes), what, "any pace you can talk at"))
                if (strides != null) {
                    add(Step("$strides times", "20 s", "quick and relaxed", "after the run: build up, hold, ease off"))
                    add(Step("Between", "", "walk back", "a full minute"))
                }
            }
            Kind.LONG -> {
                val fast = Regex("""Last (\d+(?:\.\d+)?) km""").find(s.detail)?.groupValues?.get(1)?.toDoubleOrNull()
                val goal = Regex("""goal (\d+:\d+)""").find(plan.paceFor(s))?.groupValues?.get(1)
                if (fast != null && fast > 0) listOf(
                    Step("First", km(s.km - fast), "easy", easy),
                    Step("Last", km(fast), "at goal pace", goal?.let { "$it /km" } ?: ""),
                ) else listOf(Step("Run", km(s.km), "easy", easy))
            }
            Kind.RUN_WALK -> {
                val run = Regex("""(\d+) min run""").find(s.detail)?.groupValues?.get(1)?.toIntOrNull() ?: 5
                listOf(Step("Repeat", min(run), "easy run", "conversational"), Step("Then", min(1), "brisk walk", ""),
                    Step("Until", km(s.km), "covered", "about ${((s.km * 7.5) / (run + 1)).toInt().coerceAtLeast(2)} rounds"))
            }
            Kind.WALK -> listOf(Step("Walk", min(s.minutes), "brisk", "breathing a little harder"))
            Kind.HILLS, Kind.FARTLEK, Kind.TEMPO, Kind.CRUISE, Kind.INTERVALS, Kind.REPS, Kind.HALF_PACE, Kind.GOAL_PACE -> {
                val q = workOf(s) ?: return listOf(warm, cool)
                val pace = when (q.pace) {
                    Pace.HILL -> "effort, not pace: the watch will look slow"
                    Pace.FARTLEK -> "about ${Paces.mmss(repPace(q, plan))} /km, by feel"
                    else -> "about ${Paces.mmss(repPace(q, plan))} /km"
                }
                val warmUp = if (q.pace == Pace.INTERVAL || q.pace == Pace.REPETITION) warm.copy(words = "easy, then 4 strides") else
                    if (q.pace == Pace.HILL) warm.copy(words = "easy on the flat") else warm
                buildList {
                    add(warmUp)
                    if (q.reps > 1) {
                        add(Step("${q.reps} times", repFigure(q), repWords(q), pace))
                        // "2 min jog": the figure in the bold face like every step; "jog back down" has none
                        val rec = q.recovery.removePrefix("a ").removePrefix("an ")
                        val split = Regex("""^([\d–.]+\u00A0\S+) (.+)$""").find(rec)
                        add(Step("Between", split?.groupValues?.get(1) ?: "", split?.groupValues?.get(2) ?: rec, when (q.pace) {
                            Pace.HILL -> "start the next one at the bottom"
                            Pace.INTERVAL -> "until your breathing settles"
                            Pace.FARTLEK -> "slow right down; walk if you need to"
                            else -> ""
                        }))
                    } else add(Step("Then", repFigure(q), repWords(q), pace))
                    add(cool)
                }
            }
            Kind.TIME_TRIAL -> {
                val m = Regex("""^(\S+)""").find(s.title)?.value
                val metres = ((s.km - 4) * 1000).coerceAtLeast(1000.0)
                val aim = Paces.raceMinutes(plan.vdot, metres) * 60 / (metres / 1000)
                listOf(Step("Warm up", km(2.0), "easy and 2 strides", easy),
                    Step("Then", if (m == "5K" || m == "10K") m else km(metres / 1000), "as fast as you can hold evenly", "aim near ${Paces.mmss(aim)} /km"),
                    Step("Cool down", km(2.0), "easy", ""), Step("After", "", "log your time", "the plan updates your paces"))
            }
            Kind.RACE -> listOf(Step("Before", if (s.km <= 10.5) min(10) else "", if (s.km <= 10.5) "easy jog and 3 strides" else "a few minutes of walking and easy jogging", ""),
                Step("Race", km(s.km), "even effort", plan.paceFor(s)), Step("After", "", "log your time", "walk, drink, eat"))
            Kind.STRENGTH_A, Kind.STRENGTH_B, Kind.STRENGTH_R -> Strength.rows(s.strength ?: kind.name.last().toString()).map { (name, sets) -> Step(name, sets, "", "") }
            Kind.BODYWEIGHT -> listOf(Step("Squats", "3 × 15", ""), Step("Lunges", "3 × 10 each", ""), Step("Calf raises", "3 × 20", ""), Step("Plank", "3 × 30–45 s", ""))
            else -> emptyList()
        }
    }

    private fun shapeOf(s: Session, kind: Kind, plan: Plan): Shape? {
        val warmMin = 2 * easySec(plan) / 60
        fun easyRun(km: Double, words: String): Shape = Shape(listOf(Segment(Effort.EASY, km * easySec(plan) / 60)), listOf(Mark(0, 1, words)), "$words, all at an even easy effort")
        val strides = STRIDES_RE.find(s.title + " " + s.detail)?.groupValues?.get(1)?.toIntOrNull()
        return when (kind) {
            Kind.EASY, Kind.STRIDES, Kind.SHAKEOUT, Kind.LONG -> {
                val runKm = titleKm(s) ?: if (s.minutes > 0) 0.0 else s.km
                val runMin = if (runKm > 0) runKm * easySec(plan) / 60 else s.minutes.toDouble().coerceAtLeast(20.0)
                val runWords = if (runKm > 0) "${km(runKm)} easy" else "${min(s.minutes)} easy"
                val fast = Regex("""Last (\d+(?:\.\d+)?) km""").find(s.detail)?.groupValues?.get(1)?.toDoubleOrNull()
                when {
                    kind == Kind.LONG && fast != null && fast > 0 -> {
                        val gp = if (plan.goalSecPerKm > 0) plan.goalSecPerKm else Paces.raceMinutes(plan.vdot, 42_195.0) * 60 / 42.195
                        Shape(listOf(Segment(Effort.EASY, (s.km - fast) * easySec(plan) / 60), Segment(Effort.STEADY, fast * gp / 60)),
                            listOf(Mark(0, 1, "${km(s.km - fast)} easy"), Mark(1, 2, "${km(fast)} at goal pace")),
                            "${km(s.km - fast)} easy, then the last ${km(fast)} at goal pace")
                    }
                    strides != null -> {
                        val segs = mutableListOf(Segment(Effort.EASY, runMin))
                        repeat(strides) { i -> segs += Segment(Effort.HARD, 1 / 3.0); if (i < strides - 1) segs += Segment(Effort.WALK, 1.0) }
                        Shape(segs, listOf(Mark(0, 1, runWords), Mark(1, segs.size, "$strides × 20 s")), "$runWords, then $strides quick strides with walks between")
                    }
                    else -> Shape(listOf(Segment(Effort.EASY, runMin)), listOf(Mark(0, 1, runWords)), "$runWords, all at an even easy effort")
                }
            }
            Kind.RUN_WALK -> {
                val run = Regex("""(\d+) min run""").find(s.detail)?.groupValues?.get(1)?.toIntOrNull() ?: 5
                val rounds = ((s.km * 7.5) / (run + 1)).toInt().coerceIn(2, 8)
                val segs = (0 until rounds).flatMap { listOf(Segment(Effort.EASY, run.toDouble()), Segment(Effort.WALK, 1.0)) }
                Shape(segs, listOf(Mark(0, segs.size, "$rounds × ($run min run, 1 min walk)")), "$rounds rounds of $run minutes running and 1 minute walking")
            }
            Kind.WALK -> Shape(listOf(Segment(Effort.WALK, s.minutes.toDouble())), listOf(Mark(0, 1, "${min(s.minutes)} brisk walk")), "${s.minutes} minutes of brisk walking")
            Kind.HILLS, Kind.FARTLEK, Kind.TEMPO, Kind.CRUISE, Kind.INTERVALS, Kind.REPS, Kind.HALF_PACE, Kind.GOAL_PACE -> {
                val q = workOf(s) ?: return easyRun(s.km, "${km(s.km)} easy")
                val eff = effortOf(q.pace)
                val segs = mutableListOf(Segment(Effort.EASY, warmMin))
                repeat(q.reps) { i ->
                    segs += Segment(eff, repMinutes(q, plan))
                    if (i < q.reps - 1) segs += Segment(if (q.pace == Pace.HILL) Effort.WALK else Effort.EASY, q.recoveryMin)
                }
                segs += Segment(Effort.EASY, warmMin)
                val middle = if (q.reps > 1) "${q.reps} × ${repFigure(q)}, ${q.recovery.removePrefix("a ").removePrefix("an ")}" else "${repFigure(q)} ${repWords(q)}"
                Shape(segs, listOf(Mark(0, 1, "${km(2.0)} easy"), Mark(1, segs.size - 1, middle), Mark(segs.size - 1, segs.size, "${km(2.0)} easy")),
                    "2\u00A0km easy, then " + (if (q.reps > 1) "${q.reps} efforts of ${repFigure(q)} ${repWords(q)} with ${q.recovery} between" else "${repFigure(q)} ${repWords(q)}") + ", then 2\u00A0km easy")
            }
            Kind.TIME_TRIAL, Kind.RACE -> {
                val metres = if (kind == Kind.RACE) s.km * 1000 else ((s.km - 4) * 1000).coerceAtLeast(1000.0)
                val t = Paces.raceMinutes(plan.vdot, metres)
                val segs = listOf(Segment(Effort.EASY, if (kind == Kind.RACE) 10.0 else warmMin), Segment(Effort.HARD, .3), Segment(Effort.EASY, .7),
                    Segment(Effort.HARD, .3), Segment(Effort.EASY, 1.5), Segment(Effort.HARD, t), Segment(Effort.EASY, if (kind == Kind.RACE) 10.0 else warmMin))
                Shape(segs, listOf(Mark(0, 5, "warm up"), Mark(5, 6, "${km(metres / 1000)} hard and even"), Mark(6, 7, if (kind == Kind.RACE) "walk" else "cool down")),
                    "A warm-up with strides, ${km(metres / 1000)} hard and even, then an easy cool-down")
            }
            else -> null
        }
    }
}
