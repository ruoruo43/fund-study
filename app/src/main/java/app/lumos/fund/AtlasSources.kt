package app.lumos.fund

/** Edition is part of the saved key. Never silently attach a cue or a note to next year's code. */
internal const val ATLAS_EDITION = 2026
internal data class AtlasSource(val title: String, val url: String)

internal fun outlineSource(course: Int): AtlasSource {
    val file = when (course) {
        1 -> "P020260630399995319242.pdf"
        3 -> "P020260630399995526911.pdf"
        else -> error("Unsupported course")
    }
    return AtlasSource("基金业协会 · ${Course.label(course)}考纲（PDF）", "https://www.amac.org.cn/xwfb/tzgg/202606/$file")
}

private val fundLaw = AtlasSource("证券投资基金法",
    "https://fg.amac.org.cn/governmentrules_3854/flfg/fl/202003/t20200311_24633.html")
private val privateRule = AtlasSource("私募投资基金监督管理条例",
    "https://www.mee.gov.cn/zcwj/gwywj/202307/t20230710_1035724.shtml")
private val disclosure = AtlasSource("私募投资基金信息披露监督管理办法",
    "https://www.csrc.gov.cn/csrc/c101953/c7616837/content.shtml")
private val suitability = AtlasSource("证券期货投资者适当性管理办法",
    "https://www.csrc.gov.cn/csrc/c106256/c1653849/content.shtml")
private val ethic = AtlasSource("从业人员资格和自律规则",
    "https://www.amac.org.cn/xwfb/xhyw/202311/t20231124_24149.html")

/** For further reading: section-level links do not purport to be official solutions. */
private fun AtlasCard.furtherReading(): AtlasSource? = when (goal.key) {
    "1/5.1.e", "3/4.2.c", "3/4.2.e", "3/4.2.f" -> suitability
    "1/5.3.e" -> disclosure
    "1/7.3.e" -> AtlasSource("反不正当竞争法（2025 年修订）", "https://ipc.court.gov.cn/zh-cn/news/view-6249.html")
    "3/9.7.a" -> AtlasSource("协会信披实施细则 · 第三十二条",
        "https://www.amac.org.cn/xwfb/tzgg/202606/P020260605683618804893.pdf#page=11")
    "3/4.2.d" -> AtlasSource("私募监管暂行办法 · 第十二条",
        "https://www.csrc.gov.cn/csrc/c106256/c1653981/content.shtml")
    else -> when ("${goal.course}/${scene.code}") {
        "1/2.1", "1/2.2", "1/3.1", "1/3.2", "1/3.3", "1/4.1", "1/4.3", "1/4.4" -> fundLaw
        "1/4.2", "1/5.3", "3/1.3", "3/2.1", "3/2.2", "3/2.4", "3/3.3", "3/4.1", "3/4.2",
        "3/4.4", "3/8.2", "3/9.2", "3/9.6" -> privateRule
        "1/4.5", "1/7.1", "1/7.2", "1/7.3", "1/7.4", "1/7.5", "1/7.6", "1/7.7" -> ethic
        "1/4.6" -> AtlasSource("证券期货经营机构及其工作人员廉洁从业规定",
            "https://www.csrc.gov.cn/csrc/c106256/c1654026/content.shtml")
        "1/5.1" -> AtlasSource("公开募集证券投资基金运作管理办法",
            "https://www.csrc.gov.cn/csrc/c106256/c1653978/content.shtml")
        "1/5.2" -> AtlasSource("私募资产管理计划运作管理规定",
            "https://www.csrc.gov.cn/csrc/c101954/c6987994/content.shtml")
        "1/5.4" -> AtlasSource("反洗钱法（2024 年修订）",
            "https://www.spp.gov.cn/spp/zdgz/202411/t20241109_671627.shtml")
        "1/6.3" -> AtlasSource("基金管理公司内部控制指导意见",
            "https://fg.amac.org.cn/governmentrules_3854/zcgz_gfxwj/gfxwj_gmjj/gmjj_gsjg/201912/t20191222_24707.html")
        "1/8.4" -> AtlasSource("证券期货市场诚信监督管理办法",
            "https://www.csrc.gov.cn/csrc/c106256/c1653941/content.shtml")
        "3/3.2", "3/8.3" -> AtlasSource("合伙企业法",
            "https://www.samr.gov.cn/zw/zfxxgk/fdzdgknr/fgs/art/2023/art_28f19c7b1d204e69a131292d0b793078.html")
        "3/4.3" -> AtlasSource("私募投资基金募集行为管理办法",
            "https://fg.amac.org.cn/governmentrules_3854/zcgz_zlgz/zlgz_smjj/zlgz_smjj_cpl/201912/t20191222_24544.html")
        "3/5.3", "3/9.3" -> AtlasSource("非上市股权投资估值指引（试行）",
            "https://fg.amac.org.cn/governmentrules_3854/zcgz_zlgz/jjtgjfw/zlgz_jjfw_gzyw/202408/P020240828617307422761.pdf")
        "3/8.1" -> AtlasSource("私募基金管理人内部控制指引",
            "https://www.amac.org.cn/fwdt/wyb/sjbs/smjjxxplbf/fwzn/202001/t20200101_20877.html")
        "3/9.7" -> disclosure
        else -> null
    }
}

internal fun AtlasCard.sources(): List<AtlasSource> = listOfNotNull(
    reference?.let { AtlasSource(it.title, it.url) },
    lab?.let { AtlasSource("实验参考 · ${it.title}", it.url) },
    furtherReading(), outlineSource(goal.course)
).distinctBy { it.url }
