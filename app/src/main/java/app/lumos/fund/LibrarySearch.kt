package app.lumos.fund

import android.util.LruCache
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal class LibrarySearch(private val files: LibraryFiles) {
    private val indexes = HashMap<Int, StudyIndex>(2)
    private val chapters = HashMap<Int, StudyIndex>(2)
    private fun index(course: Int, topics: Boolean): StudyIndex {
        val cache = if (topics) chapters else indexes
        return synchronized(cache) {
            cache.getOrPut(course) {
                val sql = if (topics) "SELECT id,title,chapter,section,subsection,content FROM topics WHERE subject=?"
                    else "SELECT id,stem,options,topic,explanation FROM questions NOT INDEXED WHERE subject=?"
                StudyIndex(files.query(sql, course.toString()) { cursor ->
                    val body = buildString {
                        for (i in 1 until cursor.columnCount) {
                            if (!cursor.isNull(i)) append(cursor.getString(i)).append(' ')
                        }
                    }
                    cursor.getString(0) to body
                })
            }
        }
    }

    suspend fun topics(course: Int, word: String): Set<String> {
        val caller = currentCoroutineContext()
        caller.ensureActive()
        return index(course, true).match(word) { caller.ensureActive() }
    }

    suspend fun questions(course: Int, word: String): Set<String> {
        val caller = currentCoroutineContext()
        caller.ensureActive()
        return index(course, false).match(word) { caller.ensureActive() }
    }

    suspend fun results(data: SubjectData, word: String, notes: Map<String, String>): SearchResults {
        val qids = questions(data.course, word)
        val tids = topics(data.course, word)
        currentCoroutineContext().ensureActive()
        return SearchResults(
            data.all.filter { it.qid in qids },
            data.topics.filter { it.id in tids },
            data.findNotes(notes, SearchQuery(word))
        )
    }

    suspend fun warm(course: Int) {
        index(course, false)
        currentCoroutineContext().ensureActive()
        index(course, true)
    }

    private val nearby=LruCache<String,Connections>(2)
    internal fun matchPractice(data:SubjectData,t:Lesson):List<Spot>{
        val key="q"+data.course
        val graph=nearby.get(key)?:Connections(data.eligible.map{Fragment(it.qid,it.hint,it.short)}).also{nearby.put(key,it)}
        val ids=graph.near(t.topic.title,t.topic.section+" "+t.text)
        return ids.mapNotNull(data.byId::get)
    }
    internal fun matchNotes(data:SubjectData,q:Question):List<Topic>{
        val key="t"+data.course
        val graph=nearby.get(key)?:Connections(files.query("SELECT id,title,section,substr(content,1,130) FROM topics WHERE subject=?",
            data.course.toString()){c->Fragment(c.getString(0),c.getString(1),c.getString(2)+" "+c.getString(3))}
        ).also{nearby.put(key,it)}
        val ids=graph.near(q.topic.substringAfterLast('>'),q.stem+" "+q.note,limit=5)
        return ids.mapNotNull(data.topicById::get)
    }

    fun trim() {
        nearby.evictAll()
        synchronized(indexes) { indexes.clear() }
        synchronized(chapters) { chapters.clear() }
    }
}
