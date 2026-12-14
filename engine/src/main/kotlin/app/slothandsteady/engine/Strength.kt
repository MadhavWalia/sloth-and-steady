package app.slothandsteady.engine

/** Strength routines carried over from Sub4 (lld/11-open-questions.md Q7): exercise and sets, per routine code. */
object Strength {
    fun rows(code: String): List<Pair<String, String>> = when (code) {
        "A" -> listOf("Goblet squat, later back squat" to "3 × 8", "Romanian deadlift" to "3 × 8", "Bulgarian split squat" to "3 × 8 each",
            "Single-leg calf raise" to "3 × 12–15 each", "Bent-knee calf raise" to "3 × 15", "Side plank" to "3 × 30–45\u00A0s each", "Dead bug" to "3 × 10 each")
        "B" -> listOf("Step-up, knee-high box" to "3 × 10 each", "Single-leg Romanian deadlift" to "3 × 8 each", "Hip thrust" to "3 × 10",
            "Hamstring slider curl" to "3 × 6–8", "Calf drop off a step, 3\u00A0s down" to "3 × 12 each", "Pogo hops" to "3 × 20", "Pallof press" to "3 × 10 each")
        "R" -> listOf("Glute bridge" to "2 × 12", "Clamshell" to "2 × 15 each", "Calf raise" to "2 × 15", "Bird dog" to "2 × 8 each",
            "Dead bug" to "2 × 8 each", "Calf, hamstring, hip flexor stretch" to "30\u00A0s each")
        else -> emptyList()
    }
}
