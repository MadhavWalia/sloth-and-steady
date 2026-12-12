package app.slothandsteady.data

import app.slothandsteady.engine.Engine
import app.slothandsteady.engine.Plan
import app.slothandsteady.engine.State
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/**
 * The single source of truth for screens and the widget (lld/03-architecture.md, data flow):
 * holds State, rebuilds the Plan on every change, saves, and tells listeners
 * (widget refresh, reminder rescheduling) that something changed.
 */
class AppModel(private val store: StateStore, private val today: () -> LocalDate = LocalDate::now) {
    private val loaded = store.load()
    private val _state = MutableStateFlow(loaded.state)
    val state: StateFlow<State> = _state.asStateFlow()
    val recoveredFromBackup: Boolean = loaded.recoveredFromBackup

    private var cache: Triple<State, LocalDate, Plan>? = null
    private val listeners = mutableListOf<(State) -> Unit>()

    fun plan(date: LocalDate = today()): Plan {
        val s = _state.value
        cache?.let { (cs, cd, p) -> if (cs === s && cd == date) return p }
        return Engine.build(s, date).also { cache = Triple(s, date, it) }
    }

    fun update(change: (State) -> State) {
        val next = synchronized(this) {
            val n = change(_state.value)
            if (n == _state.value) return
            store.save(n)
            _state.value = n
            n
        }
        listeners.forEach { it(next) }
    }

    fun onChange(listener: (State) -> Unit) { listeners += listener }
}
