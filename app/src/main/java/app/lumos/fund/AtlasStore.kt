package app.lumos.fund

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

internal const val ATLAS_NOTE_LIMIT = 600
internal const val PREF_COURSE = "course"
internal const val PREF_READING = "reading"
internal fun cursorKey(course: Int) = "resume/${ATLAS_EDITION}/$course"

/** The original exercise database, its migrations, and its counters never take part in these writes. */
internal data class AtlasSnapshot(
    val records: Map<Int, Map<String, AtlasMark>> = emptyMap(),
    val preferences: Map<String, String> = emptyMap()
) {
    fun withMark(course: Int, code: String, mark: AtlasMark): AtlasSnapshot {
        val changed = records[course].orEmpty() + (code to mark)
        return copy(records = records + (course to changed))
    }
    fun withPreference(key: String, value: String) = copy(preferences = preferences + (key to value))
}

internal interface AtlasArchive : AutoCloseable {
    fun read(): AtlasSnapshot
    fun write(course: Int, code: String, mark: AtlasMark)
    fun addAll(entries: List<AtlasEntry>)
    fun prefer(key: String, value: String)
}

/** Each statement commits one logical change. On failure the caller keeps the last saved state. */
internal class AtlasStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "atlas.db", null, 1), AtlasArchive {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE cards (
            edition INTEGER NOT NULL, course INTEGER NOT NULL, code TEXT NOT NULL,
            level INTEGER NOT NULL CHECK(level BETWEEN 0 AND 5),
            lastDay INTEGER NOT NULL, dueDay INTEGER NOT NULL, misses INTEGER NOT NULL,
            pinned INTEGER NOT NULL, note TEXT NOT NULL,
            PRIMARY KEY(edition,course,code))""")
        db.execSQL("CREATE TABLE prefs (name TEXT PRIMARY KEY, value TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("No migration registered for $oldVersion to $newVersion")
    }

    override fun read(): AtlasSnapshot {
        val db = readableDatabase
        val records = mutableMapOf<Int, MutableMap<String, AtlasMark>>()
        db.rawQuery(
            "SELECT course,code,level,lastDay,dueDay,misses,pinned,note FROM cards WHERE edition=?",
            arrayOf(ATLAS_EDITION.toString())
        ).use { rows ->
            while (rows.moveToNext()) {
                val course = rows.getInt(0)
                val code = rows.getString(1)
                if (course !in Course.names || code !in StudyAtlas.book(course).byCode) continue
                records.getOrPut(course) { mutableMapOf() }[code] = AtlasMark(
                    rows.getInt(2), rows.getLong(3), rows.getLong(4), rows.getInt(5),
                    rows.getInt(6) != 0, rows.getString(7)
                )
            }
        }
        val prefs = buildMap {
            db.rawQuery("SELECT name,value FROM prefs", null).use { rows ->
                while (rows.moveToNext()) put(rows.getString(0), rows.getString(1))
            }
        }
        return AtlasSnapshot(records, prefs)
    }

    override fun write(course: Int, code: String, mark: AtlasMark) {
        require(code in StudyAtlas.book(course).byCode && mark.note.length <= ATLAS_NOTE_LIMIT)
        writableDatabase.execSQL(
            """INSERT OR REPLACE INTO cards
                (edition,course,code,level,lastDay,dueDay,misses,pinned,note) VALUES(?,?,?,?,?,?,?,?,?)""",
            arrayOf<Any>(ATLAS_EDITION, course, code, mark.level, mark.lastDay, mark.dueDay, mark.misses,
                if (mark.pinned) 1 else 0, mark.note)
        )
    }

    override fun addAll(entries: List<AtlasEntry>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Guard against an out-of-date preview even if a different writer appeared.
            val existing = read()
            check(existing.newEntries(entries).size == entries.size)
            entries.forEach { write(it.course, it.code, it.mark) }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    override fun prefer(key: String, value: String) {
        writableDatabase.execSQL("INSERT OR REPLACE INTO prefs (name,value) VALUES(?,?)", arrayOf(key, value))
    }
}
