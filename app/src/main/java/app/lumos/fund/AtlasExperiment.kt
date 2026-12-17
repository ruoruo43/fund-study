package app.lumos.fund

import java.util.Locale

/** Integer ticks keep slider endpoints and presets reproducible across locales and devices. */
internal data class LabControl(
    val label: String, val unit: String, val min: Int, val max: Int, val start: Int, val scale: Int = 1
) {
    fun format(tick: Int) = (tick.toDouble() / scale).display() + unit
}
internal data class LabPreset(val label: String, val values: List<Int>)
internal data class Experiment(
    val controls: List<LabControl>, val presets: List<LabPreset>, val assumption: String
) {
    val start get() = controls.map { it.start }
}
internal sealed interface AtlasPlot {
    val points: List<Double>
    val summary: String

    data class Parts(
        val labels: List<String>, override val points: List<Double>, val unit: String
    ) : AtlasPlot {
        val legend get() = labels.zip(points) { label, amount -> "$label ${amount.display()}$unit" }
        override val summary get() = legend.joinToString("，")
    }
    /** Starting enterprise, deduction, addition, resulting equity, all in 万元. */
    data class Bridge(override val points: List<Double>) : AtlasPlot {
        val labels = listOf("企业", "减债", "加现金", "股权")
        override val summary get() = labels.zip(points) { label, amount ->
            "$label ${amount.display()} 万元"
        }.joinToString("，")
    }
    data class Curve(
        override val points: List<Double>, val first: Int, val focus: Int, val unit: String,
        val xUnit: String = "年", val xLabel: String = "年数"
    ) : AtlasPlot {
        fun tick(index: Int) = "${first + index} $xUnit · ${points[index].display()}$unit"
        override val summary get() = "横轴是$xLabel。${tick(0)}，选中 ${tick(focus)}，${tick(points.lastIndex)}。"
    }
}
internal data class LabResult(
    val label: String, val value: String, val formula: String, val meaning: String, val plot: AtlasPlot
)

internal fun Double.display(): String {
    if (this == 0.0) return "0"
    val fixed = String.format(Locale.ROOT, "%,.2f", this)
    return fixed.trimEnd('0').removeSuffix(".")
}
private fun Double.multiple() = String.format(Locale.ROOT, "%.2f", this)

private val experiments by lazy {
    val nav = LabControl("份额净值", " 元", 50, 300, 125, 100)
    val years = LabControl("间隔", " 年", 1, 10, 2)
    val contribution = LabControl("累计实缴", " 万", 10, 200, 100)
    mapOf(
        AtlasLab.UnitValue to Experiment(
            listOf(LabControl("资产合计", " 万", 50, 200, 120), LabControl("负债合计", " 万", 0, 50, 20),
                LabControl("总份额", " 万份", 10, 200, 80)),
            listOf(LabPreset("份额翻倍", listOf(120, 20, 160)), LabPreset("负债减少", listOf(120, 10, 80))),
            "假设同一类份额，资产和负债按同一时点计量。改变份额数量只模拟拆分或合并，不代表有人申购、赎回。"
        ),
        AtlasLab.Exposure to Experiment(
            listOf(LabControl("甲的权重", "%", 0, 100, 50), LabControl("乙的跌幅", "%", 0, 40, 0)),
            listOf(LabPreset("一起跌 20%", listOf(50, 20)), LabPreset("全部持有甲", listOf(100, 0))),
            "初值 100 元，只持有甲、乙两种资产，甲下跌 20%，乙跌幅可调。未使用杠杆，不计费用、交易、分红，非投资建议。"
        ),
        AtlasLab.PriceEarnings to Experiment(
            listOf(LabControl("可比市盈率", " 倍", 1, 24, 12), LabControl("同口径净利润", " 万", 1, 20, 5)),
            listOf(LabPreset("倍数翻倍", listOf(24, 5)), LabPreset("利润翻倍", listOf(12, 10))),
            "正盈利、可比公司、相同口径和期间的简式示例。实际估值需要考虑盈利质量、成长、风险与流动性等差异，不宜将负利润机械相乘。"
        ),
        AtlasLab.Weight to Experiment(
            listOf(LabControl("收益指标占总分", "%", 10, 100, 50), LabControl("其中三年以上指标", "%", 80, 100, 80)),
            listOf(LabPreset("收益指标占 75%", listOf(75, 80))),
            "只演示加权关系，不代表所有岗位的考核方案。一般规则中的 80% 是基金投资收益指标内部的下限；岗位、任职期限和例外以指引为准。"
        ),
        AtlasLab.Units to Experiment(
            listOf(nav, LabControl("假设申购费率", "%", 0, 200, 100, 100)),
            listOf(LabPreset("净值翻倍", listOf(250, 100)), LabPreset("免申购费", listOf(125, 0))),
            "固定申购 10,100 元，示例按前端比例费率、外扣法计算，不考虑固定费用及产品特有的舍入、尾差规则。"
        ),
        AtlasLab.Redemption to Experiment(
            listOf(nav, LabControl("假设赎回费率", "%", 0, 150, 50, 100)),
            listOf(LabPreset("免赎回费", listOf(125, 0)), LabPreset("净值下降", listOf(95, 50))),
            "固定赎回 8,000 份，仅扣赎回费。实际费率与产品类型、持有期限及适用规则等有关。这里的百分比不是实收费率表。"
        ),
        AtlasLab.Equity to Experiment(
            listOf(LabControl("企业价值", " 万", 50, 200, 100), LabControl("债务", " 万", 0, 150, 30),
                LabControl("可加回现金", " 万", 0, 80, 10)),
            listOf(LabPreset("净现金", listOf(100, 10, 30)), LabPreset("高负债", listOf(100, 125, 10))),
            "假设企业价值仅含经营性资产，忽略优先股、少数股东权益等其他调整。结果为负只是简化算式的缺口，不等于股价可为负。"
        ),
        AtlasLab.Discount to Experiment(
            listOf(LabControl("期末现金流", " 万", 50, 250, 121), LabControl("年折现率", "%", 0, 30, 10), years),
            listOf(LabPreset("晚一年", listOf(121, 10, 3)), LabPreset("零折现率", listOf(121, 0, 2))),
            "假设年末仅有一笔现金流，按年复利、固定折现率计算。完整估值要逐笔折现，不应漏掉其他期间现金流与终值。"
        ),
        AtlasLab.Ownership to Experiment(
            listOf(LabControl("投前估值", " 万", 10, 200, 80), LabControl("本次增资", " 万", 0, 100, 20)),
            listOf(LabPreset("增资翻倍", listOf(80, 40)), LabPreset("投前翻倍", listOf(160, 20))),
            "只考虑现金增资，按同一价格发行新股，忽略老股转让、期权池变化、反稀释与其他特殊条款。"
        ),
        AtlasLab.Timing to Experiment(
            listOf(LabControl("一次性回款", " 万", 10, 250, 121), years),
            listOf(LabPreset("一年收回", listOf(121, 1)), LabPreset("亏损 19%", listOf(81, 2))),
            "期初投入 100 万元，期间无分红或追加出资。只有首尾两笔、间隔为整数年时才用此简式。IRR 是内部收益率，不是累计回报率。"
        ),
        AtlasLab.Returns to Experiment(
            listOf(contribution, LabControl("累计已分配", " 万", 0, 200, 80), LabControl("剩余净值", " 万", 0, 200, 60)),
            listOf(LabPreset("原价变现 30 万", listOf(100, 110, 30)), LabPreset("剩余归零", listOf(100, 80, 0))),
            "按同一投资者、同一时点计算，分母用累计实缴而非认缴。变现例假定按账面价值卖出并立即分配，不计费用、税费及其他变化。"
        ),
        AtlasLab.Waterfall to Experiment(
            listOf(contribution, LabControl("可分配回款", " 万", 0, 300, 150), LabControl("超额分成比例", "%", 0, 40, 20)),
            listOf(LabPreset("未能返本", listOf(100, 80, 20)), LabPreset("刚好返本", listOf(100, 100, 20))),
            "只演示整体先返本、再按约定分配超额的简化瀑布。不含优先回报、追补、管理费和管理人跟投，真实顺序以合同为准。"
        )
    )
}

internal fun AtlasLab.experiment() = experiments.getValue(this)

/** A curve tap changes one independent variable; other sliders keep their current values. */
internal fun AtlasLab.selectPoint(ticks: List<Int>, index: Int): List<Int> {
    val axis = when (this) {
        AtlasLab.PriceEarnings -> 0
        AtlasLab.Timing -> 1
        AtlasLab.Discount -> 2
        else -> throw IllegalArgumentException("This experiment has no time or multiple axis")
    }
    val spec = experiment()
    require(ticks.size == spec.controls.size)
    val range = spec.controls[axis]
    require(index in 0..(range.max - range.min))
    return ticks.toMutableList().also { it[axis] = range.min + index }
}

internal fun AtlasLab.evaluate(values: List<Int>): LabResult {
    val knobs = experiment().controls
    require(values.size == knobs.size && values.indices.all { values[it] in knobs[it].min..knobs[it].max })
    val a = values[0].toDouble() / knobs[0].scale
    val b = values[1].toDouble() / knobs[1].scale
    val c = values.getOrNull(2)?.toDouble() ?: 0.0
    return when (this) {
        AtlasLab.UnitValue -> {
            val result = StudyMath.unitValue(a, b, c)
            LabResult("每份净值", "${result.display()} 元", "(${a.display()} − ${b.display()}) ÷ ${c.display()}",
                "先从资产里扣除负债，再分摊到每份。只做份额拆分时，单位净值变化不等于总资产发生盈亏。",
                AtlasPlot.Parts(listOf("基金资产净值", "负债"), listOf(a - b, b), " 万"))
        }
        AtlasLab.Exposure -> {
            val loss = 100 * StudyMath.loss(a / 100.0, .2, b / 100.0)
            LabResult("组合跌幅", "${loss.display()}%",
                "${a.display()}% × 20% + ${(100 - a).display()}% × ${b.display()}%",
                if (b == 20.0) "两者跌幅相同。改变权重也无法消除这次共同下跌的影响。"
                else "每种资产贡献的损失与它的权重和跌幅都有关。分散持仓不能保证不亏损，试试同时下跌。",
                AtlasPlot.Parts(listOf("剩余", "甲损失", "乙损失"), listOf(100 - loss, a * .2, (100 - a) * b / 100.0), " 元"))
        }
        AtlasLab.PriceEarnings -> {
            val value = StudyMath.pe(a, b)
            LabResult("简化股权估值", "${value.display()} 万元",
                "${a.display()} × ${b.display()} = ${value.display()}",
                "市盈率配股东口径净利润，得到股权价值，不是另需减债的企业价值。倍数或利润单独翻倍时，估值也翻倍。",
                AtlasPlot.Curve((1..24).map { StudyMath.pe(it.toDouble(), b) }, 1, a.toInt() - 1, " 万", "倍", "市盈率"))
        }
        AtlasLab.Weight -> {
            val value = 100 * StudyMath.combinedWeight(a / 100.0, b / 100.0)
            LabResult("中长期指标占总分", "${value.display()}%", "${a.display()}% × ${b.display()}% = ${value.display()}%",
                "先划出收益指标，再从这部分里取中长期权重。它不是全部工资的比例。",
                AtlasPlot.Parts(listOf("三年以上", "其余收益指标", "其他考核"),
                    listOf(value, (a - value).coerceAtLeast(0.0), 100 - a), "%"))
        }
        AtlasLab.Units -> {
            val order = StudyMath.purchase(10100.0, b / 100.0, a)
            LabResult("得到的份额", "${order.units.display()} 份",
                "10,100 ÷ (1 + ${b.display()}%) ÷ ${a.display()}",
                "先扣费，再用净申购金额除以净值。净值翻倍，费率不变时买到的份额减半。",
                AtlasPlot.Parts(listOf("净申购", "申购费"), listOf(order.net, order.fee), " 元"))
        }
        AtlasLab.Redemption -> {
            val order = StudyMath.redeem(8000.0, a, b / 100.0)
            LabResult("预计到账", "${order.net.display()} 元",
                "8,000 × ${a.display()} × (1 − ${b.display()}%)",
                "赎回总额 ${order.gross.display()} 元。扣掉赎回费才是到账金额；份额数量本身不是金额。",
                AtlasPlot.Parts(listOf("到账", "赎回费"), listOf(order.net, order.fee), " 元"))
        }
        AtlasLab.Equity -> {
            val value = StudyMath.equity(a, b, c)
            LabResult("股权价值（简式）", "${value.display()} 万元",
                "${a.display()} − ${b.display()} + ${c.display()} = ${value.display()}",
                when {
                    value < 0 -> "债务高于本例资产合计，简式出现缺口，需重新评估偿债及权益价值。"
                    b < c -> "现金超过债务。净债务为负时，减去它反而会提高股权价值。"
                    else -> "减去债权人对应的债务，再加回未包含在经营价值内的现金。"
                }, AtlasPlot.Bridge(listOf(a, -b, c, value)))
        }
        AtlasLab.Discount -> {
            val amount = StudyMath.presentValue(a, b / 100.0, c.toInt())
            LabResult("今天的现值", "${amount.display()} 万元",
                "${a.display()} ÷ (1 + ${b.display()}%) ^ ${c.display()}",
                if (b == 0.0) "折现率为零，晚收到并不改变本例的现值。" else "折现率为正，等额回款离今天越远，现值越低。",
                AtlasPlot.Curve((1..10).map { StudyMath.presentValue(a, b / 100.0, it) }, 1, c.toInt() - 1, " 万"))
        }
        AtlasLab.Ownership -> {
            val share = 100 * StudyMath.ownership(a, b)
            LabResult("新投资人持股", "${share.display()}%",
                "${b.display()} ÷ (${a.display()} + ${b.display()}) = ${share.display()}%",
                "投后估值 ${(a + b).display()} 万元。增资款进入公司，旧股东持股合计变成 ${(100 - share).display()}%。",
                AtlasPlot.Parts(listOf("新投资人", "原股东"), listOf(share, 100 - share), "%"))
        }
        AtlasLab.Timing -> {
            val rates = (1..10).map { 100 * StudyMath.twoFlowRate(100.0, a, it) }
            val index = b.toInt() - 1
            LabResult("年化内部收益率 IRR", "${rates[index].display()}%",
                "(${a.display()} ÷ 100) ^ (1 ÷ ${b.display()}) − 1",
                "总回报 ${(a - 100).display()}%。" + when {
                    a == 100.0 -> "恰好返本，换一个年数，年化结果仍为零。"
                    a < 100.0 -> "年数拉长，每年的折算跌幅变小，但总损失没有减少。"
                    else -> "年数拉长，年化收益率降低，但本例的累计回款不变。"
                }, AtlasPlot.Curve(rates, 1, index, "%"))
        }
        AtlasLab.Returns -> {
            val result = StudyMath.multiples(a, b, c)
            LabResult("总价值倍数 TVPI", "${result.tvpi.multiple()} 倍",
                "(${b.display()} + ${c.display()}) ÷ ${a.display()} = ${result.tvpi.multiple()}",
                "DPI 只看已分配，RVPI 看剩余净值。两者相加才是 TVPI，总价值并不等于已拿回的钱。",
                AtlasPlot.Parts(listOf("DPI 已分配", "RVPI 剩余"), listOf(result.dpi, result.rvpi), " 倍"))
        }
        AtlasLab.Waterfall -> {
            val result = StudyMath.split(a, b, c / 100.0)
            LabResult("管理人超额分成", "${result.carry.display()} 万元",
                "max(${b.display()} − ${a.display()}, 0) × ${c.display()}%",
                when {
                    b < a -> "还有 ${(a - b).display()} 万元本金未能收回，本例没有可分成的超额。"
                    b == a -> "全部用于返本，没有利润可分。"
                    else -> "先返还本金，再分剩余的 ${(b - a).display()} 万元。不要直接按全部回款计算分成。"
                }, AtlasPlot.Parts(listOf("返本", "投资人收益", "管理人分成"),
                    listOf(result.principal, result.investorProfit, result.carry), " 万"))
        }
    }
}
