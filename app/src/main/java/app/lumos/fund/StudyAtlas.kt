package app.lumos.fund

import java.util.Locale

/** Goals are the same objects used for mock exams. Our diagrams and prompts are study aids,
 * never replacements for the outline, original handouts or official answer keys. */
internal enum class Diagram(val label: String) {
    Flow("流程图"), Compare("对照图"), Roles("关系图"), Time("时间线"), Check("判断路径")
}

internal data class AtlasStop(val label: String, val text: String)
internal data class AtlasScene(
    val code: String, val title: String, val kind: Diagram, val focus: String,
    val stops: List<AtlasStop>, val related: String, val course: Int
) {
    val chapter get() = code.substringBefore('.').toInt()
}
internal data class AtlasChapter(val number: Int, val label: String, val question: String)
internal data class AtlasCard(
    val goal: Objective, val scene: AtlasScene, val question: String, val explanation: String
) {
    val code get() = goal.code
    val lab = AtlasLab.entries.firstOrNull { goal.key in it.goals }
    val reference = Outline.referenceNote(goal, ATLAS_EDITION)
}

internal data class AtlasMark(
    val level: Int = 0, val lastDay: Long = -1L, val dueDay: Long = -1L,
    val misses: Int = 0, val pinned: Boolean = false, val note: String = ""
) {
    val rated get() = lastDay >= 0L
    fun due(day: Long) = rated && dueDay <= day

    fun rate(day: Long, known: Boolean): AtlasMark {
        require(day >= 0)
        if (!known) return copy(level = 0, lastDay = day, dueDay = day, misses = misses + 1)
        // An early re-read is welcome, but must not inflate the interval or postpone a review.
        if (rated && dueDay > day && level > 0) return copy(lastDay = day)
        val next = (level + 1).coerceAtMost(5)
        return copy(level = next, lastDay = day, dueDay = day + reviewDelay(next))
    }
}

internal data class AtlasRoute(
    val reviewed: Int, val today: Int, val due: List<AtlasCard>, val batch: List<AtlasCard>
)

internal enum class AtlasFilter(val label: String) {
    All("全部"), Due("待回忆"), Pinned("已收藏"), Notes("有笔记"), Required("要求掌握"), Changed("考纲变化")
}

internal class AtlasBook(
    val course: Int, val chapters: List<AtlasChapter>, val scenes: List<AtlasScene>, val cards: List<AtlasCard>
) {
    val byCode = cards.associateBy { it.code }
    val guides by lazy { AtlasGuides(this) }
    val byScene = cards.groupBy { it.scene.code }
    val byChapter = cards.groupBy { it.goal.chapter }
    val scenesByChapter = scenes.groupBy { it.chapter }
    val sceneIndex = scenes.associateBy { it.code }
    val labCards = cards.filter { it.lab != null }.distinctBy { it.lab }
    private val index by lazy {
        StudyIndex(cards.map { card ->
            val body = listOf(card.code, card.goal.label, card.goal.ability, card.scene.title,
                card.question, card.explanation, card.lab?.title.orEmpty())
            card.code to body.joinToString(" ").lowercase(Locale.ROOT)
        })
    }

    fun search(query: String): List<AtlasCard> {
        if (query.isBlank()) return cards
        val codes = index.match(query)
        return cards.filter { it.code in codes }
    }

    fun find(filter: AtlasFilter, query: String, marks: Map<String, AtlasMark>, day: Long): List<AtlasCard> {
        val found = if (query.isBlank() || marks.values.none { it.note.isNotBlank() }) search(query)
        else {
            val words = query.trim().split(Regex("\\s+")).distinct()
            val matches = words.associateWith(index::match)
            cards.filter { card ->
                val note = marks[card.code]?.note.orEmpty()
                words.all { card.code in matches.getValue(it) || note.contains(it, ignoreCase = true) }
            }
        }
        return when (filter) {
            AtlasFilter.All -> found
            AtlasFilter.Due -> found.filter { marks[it.code]?.due(day) == true }
                .sortedBy { marks[it.code]?.dueDay }
            AtlasFilter.Pinned -> found.filter { marks[it.code]?.pinned == true }
            AtlasFilter.Notes -> found.filter { marks[it.code]?.note?.isNotBlank() == true }
            AtlasFilter.Required -> found.filter { it.goal.level == 3 }
            AtlasFilter.Changed -> found.filter { Outline.isNew(it.goal) || Outline.updated(it.goal) }
        }
    }

    fun route(marks: Map<String, AtlasMark>, day: Long): AtlasRoute {
        val reviewed = cards.filter { marks[it.code]?.rated == true }
        val due = reviewed.filter { marks.getValue(it.code).due(day) }
            .sortedWith(compareBy<AtlasCard> { marks.getValue(it.code).dueDay }
                .thenByDescending { marks.getValue(it.code).misses })
        val fresh = cards.filter { marks[it.code]?.rated != true }
            .sortedByDescending { marks[it.code]?.pinned == true }
        return AtlasRoute(
            reviewed.size, reviewed.count { marks.getValue(it.code).lastDay == day },
            due, (due.asSequence() + fresh.asSequence()).take(5).toList()
        )
    }
}

internal object StudyAtlas {
    private val law by lazy { load(1, lawChapters, lawScenes, lawPrompts) }
    private val equity by lazy { load(3, equityChapters, equityScenes, equityPrompts) }
    fun book(course: Int): AtlasBook = when (course) {
        1 -> law
        3 -> equity
        else -> throw IllegalArgumentException("Unsupported course")
    }

    private fun rows(block: String) = block.trim().lines().filter { it.isNotBlank() }.map { it.trim().split('|') }

    private fun load(course: Int, overview: String, diagrams: String, prompts: String): AtlasBook {
        val chapters = rows(overview).mapIndexed { index, fields ->
            require(fields.size == 2)
            AtlasChapter(index + 1, fields.first(), fields.last())
        }
        val goals = Outline.all(course, ATLAS_EDITION)
        val scenes = rows(diagrams).map { fields ->
            require(fields.size in 7..10) { "Invalid diagram: ${fields.first()}" }
            val steps = fields.subList(4, fields.lastIndex).map {
                require('：' in it) { "Missing label: $it" }
                AtlasStop(it.substringBefore('：'), it.substringAfter('：'))
            }
            AtlasScene(fields[0], fields[1], Diagram.valueOf(fields[2]), fields[3], steps, fields.last(), course)
        }
        val byScene = scenes.associateBy { it.code }
        val codes = goals.map { it.code.substringBeforeLast('.') }.distinct()
        require(scenes.map { it.code } == codes && chapters.size == goals.last().chapter)
        require(scenes.all { it.related in byScene && it.related != it.code })
        val cues = rows(prompts)
        require(cues.map { it.first() } == goals.map { it.code }) { "Prompts and goals must agree in course $course" }
        val cards = goals.mapIndexed { index, goal ->
            val fields = cues[index]
            require(fields.size == 3) { "Invalid prompt: ${goal.key}" }
            AtlasCard(goal, byScene.getValue(goal.code.substringBeforeLast('.')), fields[1], fields[2])
        }
        return AtlasBook(course, chapters, scenes, cards)
    }
}

/** Scoped practice can revisit already-rated cards, but it never pulls a card from another scope. */
internal fun focusedRecall(
    cards: List<AtlasCard>, marks: Map<String, AtlasMark>, day: Long
): List<AtlasCard> = cards.distinctBy { it.code }.sortedWith(compareBy<AtlasCard> {
    val mark = marks[it.code]
    when {
        mark?.due(day) == true -> 0
        mark?.rated != true && mark?.pinned == true -> 1
        mark?.rated != true -> 2
        else -> 3
    }
}.thenBy { marks[it.code]?.dueDay ?: -1L }).take(5)

internal data class AtlasMaterial(val topics: List<Topic>, val spots: List<Spot>, val exact: Boolean)

internal fun resolveAtlasMaterial(
    data: SubjectData, card: AtlasCard, related: () -> List<Spot>
): AtlasMaterial {
    if (data.course != card.goal.course) return AtlasMaterial(emptyList(), emptyList(), false)
    val lessons = data.atlasMaterials.forGoal(card.goal)
    val direct = data.byFocus[card.goal.label].orEmpty().filterNot { it.qid in data.inferred }
    val spots = direct.ifEmpty(related).asSequence()
        .filter { it.qid !in data.flags && data.byId[it.qid] == it }.distinctBy { it.qid }.take(10).toList()
    return AtlasMaterial(lessons, spots, direct.isNotEmpty())
}
