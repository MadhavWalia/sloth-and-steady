package app.slothandsteady.data

import app.slothandsteady.engine.State
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The one file the app keeps (lld/05-data.md): state.json, written atomically
 * (tmp file, then rename), with the previous good copy kept as state.json.bak.
 */
class StateStore(dir: File) {
    private val file = File(dir, "state.json")
    private val tmp = File(dir, "state.json.tmp")
    private val bak = File(dir, "state.json.bak")

    data class Loaded(val state: State, val recoveredFromBackup: Boolean, val firstRun: Boolean)

    fun load(): Loaded {
        if (!file.exists() && !bak.exists()) return Loaded(State(), recoveredFromBackup = false, firstRun = true)
        decode(file)?.let { return Loaded(it, recoveredFromBackup = false, firstRun = false) }
        decode(bak)?.let { return Loaded(it, recoveredFromBackup = true, firstRun = false) }
        return Loaded(State(), recoveredFromBackup = true, firstRun = false)
    }

    @Synchronized
    fun save(state: State) {
        tmp.writeText(JSON.encodeToString(State.serializer(), state))
        if (file.exists() && decode(file) != null) Files.copy(file.toPath(), bak.toPath(), StandardCopyOption.REPLACE_EXISTING)
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private fun decode(f: File): State? = runCatching {
        if (!f.exists()) return null
        val tree = JSON.parseToJsonElement(f.readText()).jsonObject
        JSON.decodeFromJsonElement(State.serializer(), Migrations.migrate(tree))
    }.getOrNull()

    companion object {
        val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}

/** Schema migrations, oldest first. Each is a pure function on the JSON tree, with a fixture test. */
object Migrations {
    const val CURRENT = 1
    private val steps: Map<Int, (JsonObject) -> JsonObject> = emptyMap()   // e.g. 1 to { v1 -> v2 }

    fun migrate(tree: JsonObject): JsonObject {
        var t = tree
        var v = t["schema"]?.jsonPrimitive?.int ?: 1
        while (v < CURRENT) { t = steps.getValue(v)(t); v++ }
        return t
    }
}
