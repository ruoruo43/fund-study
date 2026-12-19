package app.lumos.fund

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** Retain the existing per-subject keys without loading legacy study plans. */
class StudyNotes(context: Context) {
    private val prefs = context.getSharedPreferences("coach_v1", Context.MODE_PRIVATE)
    private var course = 1
    var entries by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun load(subject: Int): Map<String, String> = buildMap {
        val prefix = "note$subject:"
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(prefix) && value is String) put(key.removePrefix(prefix), value)
        }
    }

    fun select(subject: Int, saved: Map<String, String>) {
        course = subject
        entries = saved
    }

    fun save(id: String, text: String) {
        val value = text.trim().take(3000)
        val key = "note$course:$id"
        entries = if (value.isEmpty()) entries - id else entries + (id to value)
        prefs.edit { if (value.isEmpty()) remove(key) else putString(key, value) }
    }
}
