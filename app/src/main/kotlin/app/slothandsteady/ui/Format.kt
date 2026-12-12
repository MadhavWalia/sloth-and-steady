package app.slothandsteady.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One date style everywhere (D52): "Sun 21 Mar", the year only when it isn't this year; ranges "18–24 Jan"; times "06:00". */
object Fmt {
    private val dm: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    private val edm: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
    private val d: DateTimeFormatter = DateTimeFormatter.ofPattern("d", Locale.ENGLISH)
    private val mon: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)
    val weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)

    /** "Sun 21 Mar", or "Sun 5 Apr 2027" when [date] isn't in [today]'s year. */
    fun date(date: LocalDate, today: LocalDate = LocalDate.now()): String = edm.format(date) + if (date.year != today.year) " ${date.year}" else ""

    /** "21 Mar" without the weekday, for tight spots; same year rule. */
    fun short(date: LocalDate, today: LocalDate = LocalDate.now()): String = dm.format(date) + if (date.year != today.year) " ${date.year}" else ""

    /** "18–24 Jan", "28 Jan – 3 Feb", or with years when the range crosses into another year. */
    fun range(a: LocalDate, b: LocalDate, today: LocalDate = LocalDate.now()): String = when {
        a.year != b.year -> "${dm.format(a)} ${a.year} – ${dm.format(b)} ${b.year}"
        // an ordinary space before the month: "18–24" is one span of days, and with a no-break space the whole range
        // became one word, which a narrow heading at 2× font could only split inside "Jan" (D59)
        a.month == b.month -> "${d.format(a)}–${d.format(b)} ${mon.format(b)}" + if (b.year != today.year) " ${b.year}" else ""
        else -> "${dm.format(a)} – ${dm.format(b)}" + if (b.year != today.year) " ${b.year}" else ""
    }
}
