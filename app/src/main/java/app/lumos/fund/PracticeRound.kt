package app.lumos.fund

import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

/** A slot, not a question id, owns the choice. Missing = unseen, "" = viewed only. */
data class Session(
    val title: String,
    val slots: List<Spot>,
    val pos: Int,
    val question: Question,
    val attempts: Map<Int, String> = emptyMap(),
    val paperId: String? = null,
    val day: Long? = null
) {
    init {
        require(pos in slots.indices && (paperId == null || day == null))
    }

    val spot get() = slots[pos]
    val choice get() = attempts[pos]?.takeIf(String::isNotEmpty)
    val revealed get() = pos in attempts
    val answered get() = attempts.values.count(String::isNotEmpty)

    fun resultAt(index: Int, keys: Map<String, String>): Int = when (val pick = attempts[index]) {
        null -> 0
        "" -> 3
        keys[slots[index].qid] -> 1
        else -> 2
    }

    fun record(value: String?): Session {
        require(value == null || value.isEmpty() || value in OPTIONS)
        return copy(attempts = if (value == null) attempts - pos else attempts + (pos to value))
    }

    fun summary(keys: Map<String, String>) = AnswerSheet(
        slots.indices.map { resultAt(it, keys) }, pos
    )

    internal fun resumeData() = Resume(title, slots, pos, attempts, paperId, day)
}

internal val OPTIONS = setOf("A", "B", "C", "D")

data class AnswerSheet(val codes: List<Int>, val current: Int) {
    val correct = codes.count { it == 1 }
    val missed = codes.indices.filter { codes[it] == 2 }
    val viewed = codes.count { it == 3 }
    val unseen = codes.size - correct - missed.size - viewed
    val answered = correct + missed.size
    // Skip the current slot when jumping from the grid. At the end of the round
    // also allow explicitly redoing viewed-only questions, including the current one.
    val nextUnseen = (1 until codes.size).asSequence().map { (current + it) % codes.size }
        .firstOrNull { codes[it] == 0 }
    val firstUnanswered = codes.indexOf(0).takeIf { it >= 0 } ?: codes.indexOf(3).takeIf { it >= 0 }
}

internal data class Resume(
    val title: String,
    val slots: List<Spot>,
    val pos: Int = 0,
    val attempts: Map<Int, String> = emptyMap(),
    val paperId: String? = null,
    val day: Long? = null
) {
    init {
        require(pos in slots.indices && (day == null || paperId == null))
    }

    fun open(question: Question): Session {
        require(slots[pos].qid == question.qid)
        return Session(title, slots, pos, question, attempts, paperId, day)
    }

    fun restart() = copy(pos = 0, attempts = emptyMap())
}

/** Independent of paper_history and of the old planning feature's rounds table. */
internal object DailyPractice {
    const val SIZE = 10

    fun forDay(
        day: Long,
        pool: List<Spot>,
        previous: Resume?,
        random: Random = Random.Default
    ): Resume {
        if (previous?.day == day) return previous
        // Each question enters the pool once, regardless of the number of archived copies.
        val recent = previous?.slots?.mapTo(hashSetOf()) { it.qid }.orEmpty()
        val (fresh, fallback) = pool.distinctBy { it.qid }.partition { it.qid !in recent }
        val first = fresh.sample(SIZE, random)
        val chosen = first + fallback.sample(SIZE - first.size, random)
        if (chosen.isEmpty()) throw UserError("本科目暂无可用试题")
        return Resume(Course.DAILY, chosen, day = day)
    }

    fun encode(round: Resume): String {
        require(round.day != null && round.slots.size <= SIZE)
        val ids = JSONArray()
        val choices = JSONObject()
        round.slots.forEach { ids.put(it.qid) }
        round.attempts.forEach { (index, value) -> choices.put(index.toString(), value) }
        return JSONObject().put("ids", ids).put("position", round.pos).put("choices", choices).toString()
    }

    fun decode(day: Long, payload: String, data: SubjectData): Resume? = runCatching {
        val json = JSONObject(payload)
        val ids = json.getJSONArray("ids").strings()
        require(ids.size in 1..SIZE && ids.distinct().size == ids.size)
        val slots = ids.map { id ->
            require(id !in data.flags)
            data.byId.getValue(id)
        }
        val choices = json.getJSONObject("choices")
        val picks = buildMap {
            for (index in slots.indices) {
                val key = index.toString()
                if (choices.has(key)) put(index, choices.getString(key))
            }
        }
        Resume(Course.DAILY, slots, json.getInt("position"), restoreAttempts(picks, ids.size), day = day)
    }.getOrNull()
}

/** Partial Fisher-Yates. Draws at most limit random numbers even for large banks. */
internal fun <T> List<T>.sample(limit: Int, random: Random = Random.Default): List<T> {
    val n = limit.coerceIn(0, size)
    if (n == 0) return emptyList()
    val indices = HashMap<Int, Int>(n)
    return List(n) { from ->
        val index = random.nextInt(from, size)
        val choice = indices[index] ?: index
        indices[index] = indices[from] ?: from
        this[choice]
    }
}
