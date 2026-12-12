package app.slothandsteady.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    val dayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    val weekdayDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    val fullDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
    val dayYear: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    val weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

    fun range(a: LocalDate, b: LocalDate): String = "${dayMonth.format(a)} – ${dayMonth.format(b)}"
}
