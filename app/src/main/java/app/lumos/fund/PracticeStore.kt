package app.lumos.fund

internal enum class SaveAction {
    Start, Restart, Move, Select, RetryAt, Nested;

    fun plan(session: Session): WritePlan {
        if (this == Nested) return WritePlan()
        if (session.day != null) return WritePlan(daily = true)
        return WritePlan(
            replace = this == Start || this == Restart,
            resetPaper = this == Restart && session.paperId != null,
            position = this != Select,
            choice = this == Select || this == RetryAt
        )
    }
}

internal data class WritePlan(
    val daily: Boolean = false,
    val replace: Boolean = false,
    val resetPaper: Boolean = false,
    val position: Boolean = false,
    val choice: Boolean = false
) {
    val persistent get() = daily || position || choice
}

internal interface PracticeStore {
    fun question(spot: Spot): Question
    fun cached(spot: Spot): Question?
    fun resume(): Resume?
    fun paper(paper: ExamPaper, restart: Boolean, position: Int): Resume
    fun save(session: Session, action: SaveAction, record: Record?)
    fun favorite(id: String, record: Record)
}

internal class LocalPracticeStore(
    private val library: Library,
    private val progress: Progress,
    private val data: SubjectData
) : PracticeStore {
    override fun question(spot: Spot) = library.question(spot)
    override fun cached(spot: Spot) = library.peek(spot)
    override fun resume() = progress.restore(data)
    override fun paper(paper: ExamPaper, restart: Boolean, position: Int): Resume {
        val rows = library.paper(data, paper.id)
        if (rows.isEmpty()) throw UserError("这份试卷暂无可练习的题目")
        val choices = if (restart) emptyMap() else progress.paperChoices(data.course, paper)
        val pos = if (restart) 0 else position.coerceIn(rows.indices)
        return Resume(paper.title, rows, pos, choices, paper.id)
    }
    override fun save(session: Session, action: SaveAction, record: Record?) =
        progress.save(data.course, session, action, record)
    override fun favorite(id: String, record: Record) = progress.favorite(data.course, id, record)
}
