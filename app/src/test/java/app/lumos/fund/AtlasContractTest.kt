package app.lumos.fund

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Integration fixture built from the live domain, never from the Android context or any exercise data. */
class AtlasContractTest {
    private fun <T> Iterable<T>.array(block: (T) -> Any): JSONArray =
        JSONArray().also { result -> forEach { result.put(block(it)) } }

    private fun json(vararg fields: Pair<String, Any>) =
        JSONObject().also { result -> fields.forEach { (name, value) -> result.put(name, value) } }

    private fun AtlasPlot.fields(): JSONObject {
        val common = json("points" to JSONArray(points), "summary" to summary)
        return when (this) {
            is AtlasPlot.Parts -> common.put("type", "parts").put("labels", JSONArray(labels)).put("unit", unit)
            is AtlasPlot.Bridge -> common.put("type", "bridge").put("labels", JSONArray(labels)).put("unit", " 万")
            is AtlasPlot.Curve -> common.put("type", "curve").put("focus", focus).put("first", first)
                .put("xUnit", xUnit).put("xLabel", xLabel).put("unit", unit)
        }
    }
    private fun LabResult.fields() = json("label" to label, "value" to value, "formula" to formula,
        "meaning" to meaning, "plot" to plot.fields())

    private fun course(key: Int): JSONObject {
        val book = StudyAtlas.book(key)
        return json(
            "id" to key, "label" to Course.label(key), "name" to Course.names.getValue(key),
            "source" to outlineSource(key).url,
            "chapters" to book.chapters.array { ch ->
                json("number" to ch.number, "label" to ch.label, "question" to ch.question)
            },
            "diagrams" to book.scenes.array { scene ->
                json("section" to scene.code, "title" to scene.title, "type" to scene.kind.name,
                    "label" to scene.kind.label, "focus" to scene.focus, "related" to scene.related,
                    "nodes" to scene.stops.array { json("label" to it.label, "text" to it.text) })
            },
            "cards" to book.cards.array { card ->
                json("code" to card.code, "id" to card.goal.key, "section" to card.scene.code,
                    "title" to card.goal.label, "ability" to card.goal.ability, "level" to card.goal.level,
                    "question" to card.question, "answer" to card.explanation,
                    "change" to when {
                        Outline.isNew(card.goal) -> "新增"
                        Outline.updated(card.goal) -> "调整"
                        else -> ""
                    },
                    "experiment" to (card.lab?.name ?: JSONObject.NULL),
                    "supplement" to (card.reference?.let { json("title" to it.title, "text" to it.text) } ?: JSONObject.NULL),
                    "references" to card.sources().array { json("title" to it.title, "url" to it.url) })
            })
    }

    private fun experiment(lab: AtlasLab): JSONObject {
        val spec = lab.experiment()
        val presets = listOf(LabPreset("初始值", spec.start)) + spec.presets
        return json("id" to lab.name, "title" to lab.title, "prompt" to lab.prompt,
            "source" to lab.url, "cards" to JSONArray(lab.goals.toList()), "assumption" to spec.assumption,
            "controls" to spec.controls.array { c ->
                json("label" to c.label, "unit" to c.unit, "min" to c.min, "max" to c.max,
                    "start" to c.start, "scale" to c.scale)
            },
            "presets" to presets.array { p ->
                json("title" to p.label, "ticks" to JSONArray(p.values), "reading" to lab.evaluate(p.values).fields())
            })
    }

    @Test fun publicAtlasCanBeConsumedWithoutAnAndroidContext() {
        val root = json("schema" to "app.lumos.fund.atlas/v1", "edition" to ATLAS_EDITION,
            "intervalDays" to JSONArray((1..5).map(::reviewDelay)),
            "courses" to Course.names.keys.array(::course),
            "experiments" to AtlasLab.entries.array(::experiment))
        val encoded = root.toString()
        val parsed = JSONObject(encoded)
        val courses = parsed.getJSONArray("courses")
        var count = 0
        val ids = mutableSetOf<String>()
        for (i in 0 until courses.length()) {
            val book = courses.getJSONObject(i)
            val cards = book.getJSONArray("cards")
            count += cards.length()
            for (j in 0 until cards.length()) {
                val card = cards.getJSONObject(j)
                assertTrue(ids.add(card.getString("id")))
                assertTrue(card.getJSONArray("references").length() > 0)
            }
        }
        assertEquals(260, count)
        assertTrue(AtlasLab.entries.flatMap { it.goals.toList() }.all { it in ids })
        assertEquals(AtlasLab.entries.size, parsed.getJSONArray("experiments").length())
        assertEquals("[1,3,7,14,30]", parsed.getJSONArray("intervalDays").toString())
        val dir = System.getProperty("atlas.output")?.let(::File) ?: return
        check(dir.isDirectory || dir.mkdirs())
        File(dir, "atlas-v1.json").writeText(encoded)

        // The portable view uses its own interaction layer. Validate its arithmetic against both
        // boundary cases and deterministic interior points calculated by Kotlin.
        val random = Random(20261217)
        val checks = AtlasLab.entries.array { lab ->
            val spec = lab.experiment()
            val corners = spec.controls.fold(listOf(emptyList<Int>())) { groups, control ->
                groups.flatMap { group -> listOf(control.min, control.max).map { group + it } }
            }
            val inputs = corners + List(30) { spec.controls.map { random.nextInt(it.min, it.max + 1) } }
            json("experiment" to lab.name, "cases" to inputs.array {
                json("ticks" to JSONArray(it), "reading" to lab.evaluate(it).fields())
            })
        }
        File(dir, "parity-cases.json").writeText(checks.toString())
    }
}
