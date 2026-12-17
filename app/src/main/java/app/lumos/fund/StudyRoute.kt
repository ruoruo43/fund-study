package app.lumos.fund

import kotlin.random.Random

/** A preview and Start share the same seed. Only an explicit 换一组 changes the nonce. */
internal fun dailyBatch(
    data: SubjectData, records: Map<String, Record>, day: Long, goal: Int, done: Int, nonce: Int
): TodaySet {
    val seed = (((day * 7 + data.course) * 211 + goal) * 4099 + done) * 65537L + nonce
    return todaySet(data.eligible, records, day, goal, done, Random(seed))
}

internal fun duePractice(data: SubjectData, records: Map<String, Record>, day: Long): List<Spot> =
    records.mapNotNull { (id, record) ->
        if (record.times <= 0 || id in data.flags) return@mapNotNull null
        val due = nextReview(record)
        if (due > day) null else data.byId[id]?.let { it to due }
    }.sortedWith(compareBy({ it.second }, { it.first.qid })).map { it.first }

/** All drill entry points share the same filtered pool; original papers/history stay intact. */
internal fun practiceWeakness(data: SubjectData, records: Map<String, Record>): List<WeakPoint> =
    data.byFocus.mapNotNull { (label, items) ->
        var misses = 0
        var attempts = 0
        items.forEach { spot ->
            records[spot.qid]?.let { misses += it.wrong; attempts += it.times }
        }
        if (misses == 0) null
        else WeakPoint(label, misses, attempts, items.sortedByDescending { records[it.qid]?.wrong ?: 0 })
    }

/** Missing chapters must not shift the references of every chapter that follows. */
internal class CourseMaterials(chapters: List<Chapter>) {
    private val sections = buildMap<Triple<Int, Int, Int>, List<Topic>> {
        val distinct = chapters.groupBy { it.course to it.number }
        for ((key, candidates) in distinct) {
            val chapter = candidates.singleOrNull() ?: continue
            if (key.second <= 0) continue
            chapter.units.groupBy { chapter.sectionOrdinal(it.section) }.forEach { (number, units) ->
                if (number > 0 && units.map { it.section }.distinct().size == 1) {
                    put(Triple(key.first, key.second, number), units.flatMap { it.topics }.distinctBy { it.id })
                }
            }
        }
    }

    fun forGoal(goal: Objective): List<Topic> {
        val available = sections[Triple(goal.course, goal.chapter, goal.section)].orEmpty()
        return MaterialIndex.get(goal, available)
    }
}
