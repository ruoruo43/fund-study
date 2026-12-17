package app.lumos.fund

import kotlin.random.Random

/** The official identifiers and ability levels are facts. Labels are our short study cues.
 * The association does not prescribe the sampling ratios used here. */
internal data class Objective(val course:Int,val code:String,val level:Int,val label:String){
    val chapter get()=code.substringBefore('.').toInt()
    val section get()=code.substringAfter('.').substringBefore('.').toInt()
    val ability get()=when(level){3->"掌握";2->"理解";else->"了解"}
    val key get()="$course/$code"
}
internal data class Bulletin(val course:Int,val codes:Set<String>,val title:String,val text:String,val url:String)

internal object Outline {
    val years=listOf(2026,2025)
    val latest get()=years.first()
    const val examNotice="https://www.amac.org.cn/xwfb/tzgg/202611/t20261103_28194.html"
    fun notice(year:Int)=when(year){
        2026->"https://www.amac.org.cn/fwdt/wyb/rygl/cyks/cyksjcdg/jcksdg/202606/t20260630_27896.html"
        2025->"https://www.amac.org.cn/xwfb/tzgg/202509/t20250919_26918.html"
        else->error("unknown edition")
    }
    private val added=setOf("4.6.e","4.6.f","8.3.b","8.3.c","8.3.d")
    private val levels=listOf(
        1 to """
1.1|3322|金融市场构成|市场分类依据|市场如何发挥作用|市场在经济中的位置
1.2|3212|资管业务定义|国内资管现状|国内资管沿革|资管趋势
2.1|322|基金定义与分类|基金特性|基金与其他品种辨析
2.2|32|基金业务流程|市场主体分工
2.3|11122|公募沿革|私募资管计划沿革|私募发展脉络|公募功能|私募功能
3.1|33|规则效力和边界|法规构成
3.2|332|监管目标和原则|证监会履职工具|央行与外汇管理分工
3.3|322|基金业协会自律|证券业协会自律|交易场所自律
4.1|223323|公募管理人准入|公募管理人退出|公募管理人履职|公募管理人治理|跨境业务|风险准备金和财务约束
4.2|232|私募管理人登记与退出|私募管理人履职|私募治理
4.3|232|托管准入|托管职责边界|托管人监管和退出
4.4|12|服务机构准入|服务机构行为约束
4.5|333|人员入离职|人员执业边界|薪酬和绩效考核
4.6|223223|廉洁从业内涵|机构廉洁管理职责|廉洁行为边界|廉洁事项报告|党员廉洁自律|贪污贿赂罪构成
5.1|333333333|公募产品限制|公募募集与成立|份额交易和申赎|公募销售规范|适当性匹配|公募宣传边界|公募投资交易限制|公募信披|公募终止清算
5.2|323333|资管计划募集|资管计划备案|资管计划投资限制|资管计划分级与运作|资管计划关联交易|资管计划变更与终止
5.3|32333|私募募集对象|私募备案|私募投资交易|私募申赎登记|私募估值信披与清算
5.4|23|反洗钱总则|反洗钱具体措施
6.1|2233|合规管理原则|合规分工与责任|合规考核保障|合规工作内容
6.2|2333|风险管理目标|风险管理流程|风险管理分工|风险类别与应对
6.3|2233|内控层次|内控目标与原则|内控要素|内部控制实务
7.1|1223|职业道德概念|基金职业道德|职业道德的作用|职业道德建设
7.2|3|守法与合规
7.3|23333|诚信原则|内幕与未公开信息交易|市场操纵|欺诈客户|不正当竞争及法律责任
7.4|23|专业审慎内涵|审慎执业
7.5|3|客户利益优先
7.6|3|忠诚与尽责
7.7|23|保密义务内涵|保密实务
8.1|13|行业文化辨析|中国特色金融文化
8.2|2|行业文化价值
8.3|2222|行业文化落地|八项规定与实施细则|党纪处分适用|党内问责
8.4|22|社会信用体系|行业诚信监督
""",
        3 to """
1.1|2|股权基金特性
1.2|22|运作架构与环节|运作关键要素
1.3|2211|当事人权利义务|基金服务机构|监管框架|行业自律
1.4|111|海外发展史|国内发展史|国内发展趋势
1.5|2|股权基金的经济价值
2.1|13333|管理人定义|管理人经营条件|股东及实控人合规|从业人员合规|管理人职责
2.2|113|信义义务概念|信义义务作用|信义义务履行
2.3|11|专业能力要求|专业化制度保障
2.4|1131|管理人内部治理定义|管理人治理原则|管理人治理结构|管理人决策激励监督
3.1|121|产品要素|按组织与投资阶段分类|备案与特殊主体分类
3.2|2312|公司型运作|合伙型运作|契约型运作|组织形式比较
3.3|212|创业投资运作|创投优惠|并购基金运作
3.4|12122|母基金概念|母基金业务|母基金功能|母基金风险收益成本|S基金与二手份额
3.5|2121|政府基金概念|政府基金定位|政府基金运作|政府基金考核
4.1|2|募集设立概览
4.2|121332|境外投资人|境内投资人|合格与适当性制度|合格投资者门槛|适当性实务|专业与普通投资者
4.3|333323|募集顺序|募集文件|募集方式|设立条件|备案要素|备案合规
4.4|122222|合同框架|出资安排|费用条款|投资条款|内部组织条款|不同组织形式的合同
5.1|2|投资步骤
5.2|2321|尽调目的与主体|业务财务法律尽调|尽调方法|尽调报告
5.3|233223|企业价值和股权价值|近期融资与市场乘数|折现现金流|成本法|风投估值|估值模型适用性
5.4|323333|交易文件框架|增资协议|优先权辨析|经济权利安排|公司治理条款|投资方退出条款
5.5|322|交易架构|离岸架构|股债组合
6.1|121|投后期间|投后工作范围|投后管理价值
6.2|13112|管理模式与团队|投后决策|投后部门分工|考核与制度|投后风险
6.3|21|产品投后策略|项目分层管理
6.4|22112|项目信息渠道|监测信息内容|风险监测机制|增值服务|并购整合重点
7.1|113|退出概念|退出作用|退出渠道对比
7.2|1322|上市市场分类|境内上市|境外上市|上市后减持
7.3|121|挂牌转让|股转系统挂牌|挂牌后的退出
7.4|22|第三方协议转让|股份回购
7.5|12|企业清算类别|清算退出步骤
8.1|11|基金治理概念|基金治理框架
8.2|33331|利益一致|公平对待|审慎履职|信息透明|参与原则
8.3|111|基金内部治理范围|组织结构差异|决策与激励约束
9.1|222|设立登记|变更登记|清算登记
9.2|2321|托管原则与功能|国内托管要求|托管人职责|托管报告
9.3|2132333|账户用途|会计核算|基金估值|财务报告|内部收益率 IRR|已分配倍数 DPI|剩余和总收益倍数 RVPI TVPI
9.4|1111|税种与纳税主体|基金和投资者税务|创投税收优惠|管理人税务
9.5|332|分配概念|分配模式|资本账户与分摊
9.6|11113|投资人退出|两类退出区别|份额转让|实物分配|基金清算流程
9.7|22|私募信息披露|私募信息报送
9.8|22|争议解决路径|纠纷焦点
"""
    ).associate{(course,text)->
        course to text.trim().lines().flatMap{line->
            val fields=line.split('|')
            check(fields.size==fields[1].length+2)
            fields[1].mapIndexed{i,c->Objective(course,fields[0]+"."+('a'+i),c.digitToInt(),fields[i+2])}
        }
    }
    private val previous=levels.getValue(1).filterNot{it.code in added}.map{
        if(it.code=="7.3.e")it.copy(label="不正当竞争行为辨析")else it
    }
    fun all(course:Int,year:Int):List<Objective>{
        require(year in years)
        return if(course==1&&year==2025)previous else levels.getValue(course)
    }
    fun isNew(o:Objective)=o.course==1&&o.code in added
    fun updated(o:Objective)=o.course==1&&o.code=="7.3.e"
    fun notes(course:Int,year:Int)=if(year==2026)bulletins.filter{it.course==course}else emptyList()
    fun note(o:Objective,year:Int)=notes(o.course,year).firstOrNull{o.code in it.codes}

    private val foundations by lazy {listOf(
        Bulletin(1,setOf("1.2.c"),"资产管理规则的统一",
            "以 2018 年资管新规为节点。原有的多层嵌套、刚性兑付与监管套利是需要治理的问题，同类产品适用更统一的标准是改革方向。","https://www.amac.org.cn/fwdt/wyb/jgdjhcpbeian/zcglcpba/xgzc/201912/t20191222_19893.html"),
        Bulletin(1,setOf("1.2.d"),"资产管理行业的发展导向",
            "以公募行业为例，2025 年行动方案把投资者利益放到更突出的位置，要求改进考核和激励，引导行业更关注回报与服务质量。规模扩张不能替代持有人获得感。","https://www.csrc.gov.cn/csrc/c100028/c7555824/content.shtml"),
        Bulletin(1,setOf("2.3.a"),"从封闭式试点到开放式产品",
            "1998 年的开元和金泰属于封闭式基金试点。2001 年出现华安创新，标志我国开放式基金的发展起点。复习时把产品名称与能否日常申赎相联系。","https://investor.amac.org.cn/investread/tzbdjczs/202404/P020240409508751356941.pdf#page=10"),
        Bulletin(1,setOf("2.3.b"),"私募资管规则演进",
            "2018 年 4 月资管新规出台，同年 10 月证监会发布配套资管规定。2023 年又对证券期货经营机构私募资管业务规则作修订。先分清统一框架与行业配套制度。","https://www.csrc.gov.cn/csrc/c100028/c6987996/content.shtml"),
        Bulletin(1,setOf("2.3.c"),"私募证券基金登记备案的起点",
            "修订后的证券投资基金法于 2013 年 6 月实施。2014 年 2 月开始，协会开展私募管理人登记与基金备案。登记对应机构，备案对应基金。","https://www.amac.org.cn/hyyj/hjtj/201806/P020231126399611806996.pdf#page=4"),
        Bulletin(3,setOf("1.4.a"),"海外创投机构化",
            "以美国 ARD 为例，1946 年出现了以公司形式运作的专门创业投资机构。要把美国公司化创投的这一节点与我国创业投资的起步分开。","https://www.amac.org.cn/fwdt/wyb/jgdjhcpbeian/smjjglrdjhcpba/fwtz/202001/t20200120_19543.html"),
        Bulletin(3,setOf("1.4.b"),"我国创投的早期发展",
            "我国本土创投在 20 世纪 80 年代科技体制改革中萌芽。进入 90 年代后，科技风险投资公司相继出现，服务高新技术企业是这一阶段的重要线索。","https://www.amac.org.cn/hyyj/hjtj/201906/P020231126399623727398.pdf#page=12"),
        Bulletin(3,setOf("3.3.b"),"创投政策中的抵扣对象",
            "税务总局示例中，符合条件的公司制创投企业直接股权投资初创科技企业满两年，按投资额的 70% 抵扣应纳税所得额，不能把它理解成税款直接减少 70%。适用时须核对全部限制条件。","https://www.chinatax.gov.cn/chinatax/c102175/c5178942/content.html"),
        Bulletin(3,setOf("3.5.d"),"政府投资基金的绩效考核",
            "评估应覆盖基金全生命周期，允许正常投资风险。某一个项目亏损或某一年度亏损，并不能单独作为否定基金整体绩效的依据。","https://app.www.gov.cn/govdata/gov/202501/07/523418/article.html"),
        Bulletin(3,setOf("6.2.e"),"投后风险管理",
            "投后管理同时包含跟踪监控和增值支持。风险判断要持续关注被投企业实际运行，提供增值服务不能取代对项目的持续监测。","https://investor.amac.org.cn/investread/tzbdjczs/202006/t20200603_9630.html")
    )}
    fun referenceNote(o:Objective,year:Int)=note(o,year)?:foundations.firstOrNull{it.course==o.course&&o.code in it.codes}
    fun basics(course:Int)=foundations.filter{it.course==course}

    val bulletins by lazy {listOf(
        Bulletin(1,setOf("4.5.c"),"公募绩效考核的时间口径",
            "2026 年指引把投资业绩与持有人实际盈亏放在一起考察。基金投资收益指标内部，至少 80% 的权重看三年及以上表现。分母是这类指标的权重，不是全部薪酬。","https://fg.amac.org.cn/governmentrules_3854/zcgz_zlgz/zlgz_gmjj/zlgz_gmjj_zhl/202606/t20260616_27835.html"),
        Bulletin(1,setOf("4.6.e"),"区分党员与党员领导干部要求",
            "普通党员的判断重点包括公私取舍、廉洁操守、节俭和吃苦在前。题干如果给出领导职务，还要对应履职、用权、修身、治家方面的更高要求。","https://www.ccdi.gov.cn/special/ljzl/zz_ljzl/201510/t20151022_63872.html"),
        Bulletin(1,setOf("4.6.f"),"从主体与财物辨析贪贿犯罪",
            "先看行为人身份，再查职务便利与财物来源。利用职务便利非法占有公共财物和收受他人财物为其谋利是两条不同的分析路径。涉及新解释的案例应核对 2026 年 5 月 1 日起施行的司法解释（二）。","https://www.spp.gov.cn/xwfbh/wsfbt/202604/t20260410_725586.shtml"),
        Bulletin(1,setOf("5.1.c","5.1.d"),"公募销售费用的新口径",
            "2026 年 1 月 1 日起，按新规收取的赎回费全部归入基金财产。题目若沿用旧销售费用分成口径，应先核对适用日期。超过一年份额的销售服务费规则另有货币市场基金例外。","https://www.csrc.gov.cn/csrc/c100028/c7606047/content.shtml"),
        Bulletin(1,setOf("7.3.e"),"不正当竞争的责任判断",
            "先识别具体行为，再判断责任。造成他人损害可能产生民事赔偿，监管处罚与民事赔偿可以并存。符合犯罪构成的还需依法追究刑事责任。不能只判断职业道德是否失范。","https://www.samr.gov.cn/zw/zfxxgk/fdzdgknr/fgs/art/2023/art_3737890d856a4e44a8ea07c50c90c116.html"),
        Bulletin(1,setOf("8.3.b"),"改进作风的情境题",
            "从实际行为辨认要求，例如调研要深入基层、避免走过场，会议和文件要精简，出访和接待要规范，同时注意新闻报道和厉行节约方面的要求。","https://www.audit.gov.cn/n4/n18/c10509271/content.html"),
        Bulletin(1,setOf("8.3.c"),"党纪处分先区分对象",
            "党员个人受到的处分从警告、严重警告、撤销党内职务、留党察看到开除党籍。针对党组织的改组、解散不能当成个人处分的种类。","https://www.nia.gov.cn/n794014/n1050181/n1050479/c1632525/content.html"),
        Bulletin(1,setOf("8.3.d"),"问责对象与处理方式",
            "问责须认定具体职责和失责事实，区分主体责任、监督责任及领导责任。对党组织可以检查、通报、改组，对领导干部可采用诫勉、组织调整或处理、纪律处分等方式。","https://www.samr.gov.cn/jjz/djfg/dnfgzd/art/2023/art_4a53fd451d9b40988b6a106ea0898cb9.html"),
        Bulletin(3,setOf("1.3.c","2.1.b","3.5.c"),"私募监管与风险防范",
            "国办函〔2026〕54 号强调规范发展和风险防范并行。结合准入、管理人治理、出资人责任、部门与地方协作等环节复习，不能把行业指导意见直接当成单只基金的合同条款。","https://www.csrc.gov.cn/csrc/c100028/c7637247/content.shtml"),
        Bulletin(3,setOf("9.7.a"),"私募信息披露的时间与主体",
            "证监会第 233 号令自 2026 年 9 月 1 日施行。私募股权基金年度报告应当在年度结束后六个月内向投资者披露。对比旧题时先确认基金类型及规则生效时间。","https://www.csrc.gov.cn/csrc/c101953/c7616837/content.shtml"),
        Bulletin(3,setOf("9.7.b"),"披露、报送和备份要分开",
            "协会配套实施细则和重要内容模板自 2026 年 9 月起适用。先辨别接收方是投资者还是监管、自律机构，再核验报告种类、提交途径和适用期限。面向投资者履行披露与按规则进行备份是不同动作。","https://www.amac.org.cn/xwfb/tzgg/202606/t20260605_27780.html")
    )}
}

internal fun lessonUpdates(chapter:Chapter,unit:LessonUnit):List<Bulletin>{
    val chapterNumber=Regex("第\\s*([一二三四五六七八九十0-9]+)\\s*章").find(chapter.paper.title)?.groupValues?.get(1)?:return emptyList()
    val c=chapterNumber.toIntOrNull()?:listOf("","一","二","三","四","五","六","七","八","九","十").indexOf(chapterNumber)
    val section=chapter.units.map{it.section}.distinct().indexOf(unit.section)+1
    return (Outline.notes(chapter.course,Outline.latest)+Outline.basics(chapter.course)).filter{notice->
        notice.codes.any{it.startsWith("$c.$section.")}
    }
}

internal enum class ItemStyle(val label:String){Basic("知识判断"),Scenario("案例单选"),Combination("组合单选"),Calculation("计算单选")}
internal data class Blueprint(val goal:Objective,val style:ItemStyle)

internal fun blueprint(course:Int,year:Int,size:Int,seed:Long,focus:Set<String> = emptySet()):List<Blueprint>{
    require(size in setOf(5,10,20,50,100))
    val random=Random(seed)
    val catalog=Outline.all(course,year)
    val selected=if(focus.isEmpty())catalog else catalog.filter{it.code in focus}
    require(selected.isNotEmpty())
    val groups=selected.groupBy{it.chapter}
    val planned=mutableListOf<Objective>()
    val used=mutableMapOf<Int,Int>()
    // Give every chapter a seat first if there is room, then balance by objective count.
    val queues=groups.mapValues{(_,goals)->goals.shuffled(random).toMutableList()}
    for(i in 0 until size){
        val chapter=groups.keys.shuffled(random).minBy{(used[it]?:0).toDouble()/groups.getValue(it).size}
        val bucket=queues.getValue(chapter)
        if(bucket.isEmpty())bucket.addAll(groups.getValue(chapter).shuffled(random))
        planned+=bucket.removeAt(bucket.lastIndex)
        used[chapter]=(used[chapter]?:0)+1
    }
    val numeric=setOf("5.3.b","5.3.c","5.3.e","9.3.e","9.3.f","9.3.g","9.5.b","9.5.c")
    return planned.shuffled(random).mapIndexed{i,goal->
        val style=when{
            course==3&&goal.code in numeric&&i%2==0->ItemStyle.Calculation
            course==1&&goal.code=="5.1.c"&&i%2==0->ItemStyle.Calculation
            i%5==2->ItemStyle.Combination
            goal.level==3||i%3==1->ItemStyle.Scenario
            else->ItemStyle.Basic
        }
        Blueprint(goal,style)
    }
}
