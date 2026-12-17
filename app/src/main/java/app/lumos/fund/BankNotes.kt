package app.lumos.fund

import org.json.JSONArray

internal data class StudyNote(val title:String,val body:String,val link:String)
internal fun supplement(q:Question):StudyNote?{
    if(q.note.isNotBlank()||q.noteImages.isNotEmpty())return null
    val text=q.stem
    return when{
        "合格投资者" in text && q.options.any{"合伙企业" in it}->StudyNote("核验最终投资者",
            "先查是否适用穿透核查，再查最终出资人。普通合伙安排不能使未达到资格要求的人自动取得资格。对依法备案的投资计划等，要另查豁免条款。",
            "https://www.csrc.gov.cn/csrc/c106256/c1653981/content.shtml")
        "销售协议" in text&&"分成" in text->StudyNote("旧题与现行规则分开看",
            "原题按旧销售费用口径处理。托管费对应托管服务，并非销售收入。2026 年起适用的公募销售费用新规明确赎回费全部计入基金财产，不能把旧答案直接用于现行规则。",
            "https://www.csrc.gov.cn/csrc/c100028/c7606047/content.shtml")
        "募集失败" in text&&"非发起式" in text->StudyNote("分别核对三项成立条件",
            "按题设的一般非发起式基金，募集份额不少于 2 亿份、筹得金额不少于 2 亿元、持有人至少 200 人。三个条件缺一不可。即使规模足够，人数低于门槛仍不能达标。",
            "https://www.csrc.gov.cn/csrc/c106256/c1653978/content.shtml")
        "认购费用" in text&&"认购份额" in text->StudyNote("先扣认购费，再加募集期利息",
            "按前端比例费率计算，净认购金额＝投入本金÷（1＋认购费率）。本金减净额得到认购费。将净额加募集期利息后，除以基金份额面值，才是最终份额。利息不纳入认购费基数。",
            "https://investor.amac.org.cn/investread/tzbdjczs/202304/P020230410430547949360.pdf#page=14")
        "合同生效" in text&&"定期报告" in text->StudyNote("从合同生效日算到报告期末",
            "合同生效不足两个月时，管理人可以不编制这一期的定期报告。题中六月初生效，到六月末尚不足两月，因此二季度和同期半年度可以豁免。到三季度末和年度末，期限已满足。",
            "https://www.csrc.gov.cn/csrc/c101877/c1029651/content.shtml")
        else->null
    }
}
internal fun ruleWarning(stem:String):String=when{
    "销售协议" in stem&&"分成" in stem&&"赎回费" in stem->"历史销售费口径，2026 年起赎回费归入基金财产。"
    "私募投资基金信息披露管理办法" in stem->"本题引用旧信披办法，请对照 2026 年 9 月实施的新规。"
    "开放式证券投资基金销售费用管理规定" in stem->"本题引用原销售费用规定，请核对 2026 年起适用的新规。"
    else->""
}
private val optionSpacing=Regex("[\\s　]+")
internal fun repeatChoices(raw:String):Boolean{
    val options=JSONArray(raw).strings()
    return options.size!=4||options.map{value->
        val v=value.trim()
        if(v.any{it.isWhitespace()})v.replace(optionSpacing,"")else v
    }.distinct().size!=4
}
internal fun issueOf(kind:String,stem:String,duplicate:Boolean):String=when{
    "过时" in kind->"原站已标记过时，仅供回看。"
    duplicate->"原题存在重复选项，建议核对题面。"
    else->ruleWarning(stem)
}
internal fun tagTitle(raw:String):String=raw.lineSequence().map{it.substringAfterLast('>').trim()}
    .firstOrNull{it.isNotBlank()}.orEmpty()

internal fun inferredLabel(stem:String):String{
    val hint=when{
        "认购费用" in stem->"认购份额计算"
        "定期报告" in stem->"公募信息披露"
        "募集失败" in stem->"公募募集与成立"
        "股东" in stem&&"公募基金管理公司" in stem->"公募管理人治理"
        "投资范围" in stem->"基金投资范围"
        "基金管理人" in stem&&"履行" in stem&&"职责" in stem->"基金管理人职责"
        "资产管理业务" in stem&&"期货公司" in stem->"资管机构业务比较"
        "廉洁自律" in stem||"四个廉洁" in stem->"党员廉洁自律"
        "八项规定" in stem->"八项规定与实施细则"
        "问责" in stem->"党内问责"
        "纪律处分" in stem->"党纪处分适用"
        listOf("贪污罪","受贿罪","行贿罪","挪用公款罪").any{it in stem}->"贪污贿赂罪构成"
        "考核" in stem||"跟投" in stem||"薪酬" in stem->"薪酬和绩效考核"
        "金融文化" in stem||"五要五不" in stem->"中国特色金融文化"
        "持有人大会" in stem->"基金份额持有人大会"
        "金融资产" in stem->"金融资产分类"
        "保本基金" in stem->"基金分类与策略"
        "主动型" in stem||"被动型" in stem->"基金投资策略"
        "保密" in stem||"隐私" in stem->"保密义务"
        "客户至上" in stem->"客户利益优先"
        "银行储蓄" in stem||"银行存款" in stem->"基金与其他品种辨析"
        "份额" in stem&&"转换" in stem->"基金转换"
        "基金管理业务资格" in stem->"公募管理人准入"
        "基金合同生效" in stem->"公募募集与成立"
        "投资比例" in stem||"证券投资，不得" in stem->"公募投资交易限制"
        "后台管理" in stem->"基金服务机构"
        "投研" in stem->"审慎执业"
        "营销" in stem||"直销" in stem->"公募销售规范"
        "基金份额持有人" in stem->"持有人权利"
        "认购" in stem&&"认购费用" !in stem->"公募募集"
        "资管计划" in stem||"资产管理计划" in stem->"私募资产管理计划"
        "信息披露" in stem->"信息披露"
        "竞争" in stem->"公平竞争"
        "反洗钱" in stem->"反洗钱"
        "从业人员" in stem->"人员执业规范"
        "宣传" in stem->"宣传推介"
        "托管" in stem->"托管职责"
        "销售" in stem->"基金销售"
        "道德" in stem->"职业道德"
        "合规" in stem->"合规管理"
        "风险" in stem->"风险管理"
        "监管" in stem->"监管职责"
        "注册" in stem->"公募注册"
        "交易" in stem->"投资交易"
        "证券投资基金对" in stem->"公募功能"
        "证券投资基金的介绍" in stem->"基金定义与分类"
        "私募" in stem->"私募基金"
        "募集" in stem->"基金募集"
        "投资者" in stem->"投资者保护"
        "赎回" in stem||"申购" in stem->"基金申赎"
        else->""
    }
    return hint
}
