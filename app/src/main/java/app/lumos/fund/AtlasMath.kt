package app.lumos.fund

import kotlin.math.pow

private const val metricsUrl = "https://ilpa.org/resources-tools/private-equity-101/private-equity-glossary/"
internal enum class AtlasLab(val title: String, val prompt: String, val url: String, vararg val goals: String) {
    UnitValue("基金份额净值", "份额数量翻倍，基金持有的资产会跟着翻倍吗？",
        "https://www.investor.gov/introduction-investing/investing-basics/glossary/net-asset-value", "1/2.1.a"),
    Exposure("分散与共同下跌", "一种资产下跌，和两种资产一起跌，损失有何不同？",
        "https://www.investor.gov/introduction-investing/investing-basics/save-and-invest/diversify-your-investments", "1/6.2.d"),
    PriceEarnings("市盈率估值", "净利润相同，市盈率提高一倍，股权估值变多少？",
        "https://pages.stern.nyu.edu/~adamodar/pdfiles/eqnotes/packet2aold.pdf#page=5", "3/5.3.b"),
    Weight("考核权重的分母", "某项指标里的 80%，对应总分的多少？",
        "https://fg.amac.org.cn/governmentrules_3854/zcgz_zlgz/zlgz_gmjj/zlgz_gmjj_zhl/202606/t20260616_27835.html", "1/4.5.c"),
    Units("申购份额", "相同金额，净值翻倍后能买到多少份？",
        "https://investor.amac.org.cn/investread/tzbdjczs/202304/P020230410430547949360.pdf#page=14", "1/5.1.c"),
    Redemption("赎回到账", "持有份额、净值与到账金额如何对应？",
        "https://www.csrc.gov.cn/csrc/c100028/c7606047/content.shtml", "1/5.1.d"),
    Equity("企业价值与股权价值", "经营性资产价值相同，净负债变化会怎样？",
        "https://pages.stern.nyu.edu/~adamodar/New_Home_Page/definitions.html", "3/5.3.a"),
    Discount("一笔现金流的现值", "同一笔钱，晚一年收到会怎样？",
        "https://pages.stern.nyu.edu/~adamodar/New_Home_Page/lectures/cash.htm", "3/5.3.c", "3/5.3.e"),
    Ownership("投前、投后与稀释", "投前估值和本轮增资，哪个才是计算持股的分母？",
        "https://www.sec.gov/resources-small-businesses/glossary", "3/5.4.b"),
    Timing("回款时间与 IRR", "同样赚 21%，一年和两年收回有什么区别？",
        metricsUrl, "3/9.3.e"),
    Returns("DPI、RVPI 与 TVPI", "已分配和剩余价值之间挪动 30 万，总倍数会变吗？",
        metricsUrl, "3/9.3.f", "3/9.3.g"),
    Waterfall("本金与超额分配", "回款还不够返本时，有可分成的利润吗？",
        "https://ilpa.org/wp-content/uploads/2020/07/ILPA-Model-Limited-Partnership-Agreement-Whole-of-Fund-Waterfall-July-2020.pdf", "3/9.5.a", "3/9.5.b")
}

internal data class Multiples(val dpi: Double, val rvpi: Double) { val tvpi get() = dpi + rvpi }
internal data class UnitPurchase(val net: Double, val fee: Double, val units: Double)
internal data class CashSplit(val principal: Double, val investorProfit: Double, val carry: Double)
internal data class Redemption(val gross: Double, val fee: Double) { val net get() = gross - fee }

/** Bounded classroom illustrations, not product quotes. Rates are decimals, not percentages. */
internal object StudyMath {
    private fun nonNegative(vararg values: Double) = require(values.all { it.isFinite() && it >= 0.0 })


    fun unitValue(assets: Double, liabilities: Double, units: Double): Double {
        nonNegative(assets, liabilities, units)
        require(assets >= liabilities && units > 0)
        return (assets - liabilities) / units
    }

    /** Non-negative loss fractions of a two-asset, unlevered portfolio. */
    fun loss(weightA: Double, lossA: Double, lossB: Double): Double {
        require(weightA in 0.0..1.0 && lossA in 0.0..1.0 && lossB in 0.0..1.0)
        return weightA * lossA + (1 - weightA) * lossB
    }

    fun pe(multiple: Double, earnings: Double): Double {
        nonNegative(multiple, earnings)
        require(multiple > 0.0 && earnings > 0.0)
        return multiple * earnings
    }

    fun combinedWeight(category: Double, withinCategory: Double): Double {
        require(category in 0.0..1.0 && withinCategory in 0.0..1.0)
        return category * withinCategory
    }

    fun multiples(paidIn: Double, distributed: Double, residual: Double): Multiples {
        nonNegative(paidIn, distributed, residual)
        require(paidIn > 0)
        return Multiples(distributed / paidIn, residual / paidIn)
    }

    /** Exactly two dated flows: one negative contribution and one positive terminal distribution. */
    fun twoFlowRate(paid: Double, proceeds: Double, years: Int): Double {
        nonNegative(paid, proceeds)
        require(paid > 0 && proceeds > 0 && years > 0)
        return (proceeds / paid).pow(1.0 / years) - 1
    }

    fun presentValue(future: Double, rate: Double, years: Int): Double {
        nonNegative(future)
        require(rate.isFinite() && rate > -1.0 && years > 0)
        return future / (1.0 + rate).pow(years)
    }

    fun purchase(amount: Double, feeRate: Double, nav: Double): UnitPurchase {
        nonNegative(amount, feeRate, nav)
        require(nav > 0 && feeRate <= 1)
        val net = amount / (1 + feeRate)
        return UnitPurchase(net, amount - net, net / nav)
    }

    fun redeem(units: Double, nav: Double, feeRate: Double): Redemption {
        nonNegative(units, nav, feeRate)
        require(nav > 0 && feeRate <= 1)
        val gross = units * nav
        return Redemption(gross, gross * feeRate)
    }

    fun ownership(preMoney: Double, invested: Double): Double {
        nonNegative(preMoney, invested)
        require(preMoney + invested > 0)
        return invested / (preMoney + invested)
    }

    fun equity(enterprise: Double, debt: Double, cash: Double): Double {
        nonNegative(enterprise, debt, cash)
        return enterprise - debt + cash
    }

    /** Simplified whole-fund example: no hurdle, catch-up, fees or manager co-investment. */
    fun split(paidIn: Double, cash: Double, rate: Double): CashSplit {
        nonNegative(paidIn, cash, rate)
        require(paidIn > 0 && rate <= 1)
        val returned = minOf(cash, paidIn)
        val profit = cash - returned
        val carry = profit * rate
        return CashSplit(returned, profit - carry, carry)
    }
}
