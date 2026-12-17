package app.lumos.fund

/** A reversible, local-only thought experiment; never an answer, question-bank attempt or rating. */
internal data class MiniCase(
    val images: List<String>, val prompt: String, val choices: List<String>, val answer: Int, val why: String
)

internal val AtlasScene.case get() = IslandStories.cases.getValue(uid)
internal val AtlasScene.uid get() = "$course/$code"

internal object IslandStories {
    fun chapter(course: Int, number: Int) = chapters.getValue(course)[number - 1]
    private val chapters = mapOf(
        1 to "sail fund bank partners certificate shield scales sprout".split(' '),
        3 to "summit partners issuer certificate chart review sail scales ledger".split(' ')
    )
    val cases: Map<String, MiniCase> by lazy {
        (law + equity).trim().lineSequence().filter(String::isNotBlank).associate { line ->
            val item = line.split('|')
            require(item.size == 7 && item.all(String::isNotBlank))
            val answer = item[5].toInt() - 1
            require(answer in 0..1 && item[3] != item[4])
            item.first() to MiniCase(item[1].split(' '), item[2], item.subList(3, 5), answer, item[6])
        }
    }
    private const val law = """
1/1.1|investor certificate issuer buyer|小周从小林手里买下债券。谁拿到这笔钱？|发行企业|原持有人小林|2|债券没多发一张，只是换了持有人。转手价款归卖方。
1/1.2|investor partners fund chart|组合净值跌了，谁承担正常的市场损失？|委托人|管理人补足|1|管理人按约管理，不是保本方。要区分市场风险与失职责任。
1/2.1|bank issuer certificate fund|买了股票基金，能直接参加持仓公司的股东大会吗？|能，等于买了股票|不能凭份额直接参加|2|你持有的是基金份额，不是被投公司的股票。
1/2.2|buyer compass safe bank|选哪只股票，通常由谁依约决定？|基金管理人|基金托管人|1|管理人作投资决策，托管人保管财产并履行监督复核职责。
1/2.3|safe sail ledger scales|首只开放式基金出现时，封闭式基金试点开始了吗？|已经开始|还没开始|1|先记住 1998 年的封闭式试点，再接上 2001 年的开放式基金。
1/3.1|book partners calendar scales|新规则已经发布，能直接套到昨天的业务上吗？|直接套用|先核适用时间|2|发布日期和施行日期可能不同，还要看过渡安排。
1/3.2|scales bank coins|题干说的是外汇收支管理，首先该想哪类职责？|基金自律|外汇管理|2|先从业务类型定位主管职责，再查具体规则和权限。
1/3.3|partners investor chart|基金业协会办理私募备案，属于什么性质？|行业自律管理|投资收益背书|1|备案不是对管理能力、投资价值或收益的承诺。
1/4.1|key partners ledger sail|取得准入资格，就算完成合规任务了吗？|是，只看入口|否，还要持续履职|2|机构运行中的治理、风控和退出交接同样重要。
1/4.2|partners folder ledger|同一管理人新发第二只私募基金，新增对象是什么？|另一只基金|另一家管理人|1|先看对象：机构办理管理人登记，产品按要求办理基金备案。
1/4.3|safe coins review shield|托管人发现指令异常，下一步是替基金选一只股票吗？|改买其他股票|按规定核查处置|2|托管监督与投资决策分开。异常指令要依规则、合同及执行状态处理。
1/4.4|key certificate review shield|外包合同签好后，管理人可以完全不再过问吗？|仍需监督|可以不管|1|服务机构承担自身职责，委托人原有的法定职责不会因此自动消失。
1/4.5|review ledger safe|员工离职后，可以带走未公开客户名单吗？|保密义务仍在|离职即可带走|1|劳动关系结束不等于保密要求一并结束。
1/4.6|investor partners coins shield|交易对手送购物卡，希望优先成交。如何处理？|收下后再评估|拒绝并按规定报告|2|把请托和利益放在一起看，不能让个人好处影响公正履职。
1/5.1|coins certificate fund sail|开放式基金成立后，在开放日买入通常叫什么？|申购|认购|1|募集期买入称认购；基金成立后按开放安排申请买入称申购。
1/5.2|issuer partners chart sail|看到“私募”二字，所有产品就套同一组规则吗？|套同一套|先查产品和主体|2|私募资管计划与私募投资基金不是同一概念，先明确适用范围。
1/5.3|compass partners folder ledger|先向所有路人推介私募产品，再筛选投资者，可以吗？|先推介也可以|先确定特定对象|2|私募募集不能面向不特定对象公开推介，还要核实资格和适当性。
1/5.4|review scales shield folder|客户交易与其已知经营情况明显不符，先做什么？|核对并评估异常|直接认定违法|1|异常是线索，不是结论。依制度核查、处置和留存，并遵守保密要求。
1/6.1|partners issuer investor shield|业务岗发现越权操作，能否只等合规部门来管？|可以只等|业务岗也有责任|2|业务执行与合规监督分工不同，岗位责任不能整体转交。
1/6.2|review scales shield chart|采取风险应对措施之后，还需要看什么？|风险有没有变化|流程已经结束|1|持续监测残余风险和新信号，必要时重新评估与调整。
1/6.3|ledger key coins review|同一个人申请付款、批准、划款并对账，缺了什么？|多一张复印件|独立制衡|2|分开不相容岗位，才能让授权、执行与复核真正相互校验。
1/7.1|book scales compass ledger|两笔客户委托与自己的交易有冲突，先做什么？|识别并处理冲突|先成交自己的|1|把原则落到顺序安排和可复核的记录上。
1/7.2|book shield ledger|上级要求越权下单，说稍后补手续。该怎么做？|先执行再补签|停止并按制度反映|2|职级和口头承诺不能替代有效授权。
1/7.3|key chart buyer partners|利用未公开的重大内幕信息交易，核心问题在哪？|不当信息优势|单纯服务不佳|1|识别题干中的信息来源、性质和使用方式，别与一般服务纠纷混淆。
1/7.4|folder chart review book|只有一条未经核实的传闻，可以写成研究结论吗？|先核验依据|直接写成事实|1|区分已核事实、假设和观点，再说明不确定性。
1/7.5|scales shield book ledger|披露了利益冲突，就能把好机会都留给自己吗？|披露即可|仍须公平处理|2|披露不是免责。还要控制影响、执行回避或其他适当安排。
1/7.6|ledger shield coins|忠诚是否意味着无条件执行违法指令？|有合法边界|必须执行|1|忠诚尽责不能替代守法合规。
1/7.7|folder key shield ledger|同事说赶时间，要求把全部客户资料发到私人邮箱。|先发再审批|先核权限和范围|2|请求人是同事也不代表有权取得全部资料，要走合适渠道并留痕。
1/8.1|certificate partners shield sprout|新产品带来新风险，创新能替代合规检查吗？|不能，仍要核查|可以先跳过|1|创新应在规则边界内进行，还要匹配风险管理能力。
1/8.2|compass scales investor chart|制度只奖励短期销量，观察什么能判断其真实影响？|只看宣传口号|看销售行为和结果|2|激励会改变一线选择，客户体验和风险结果还会反过来检验制度。
1/8.3|partners ledger book scales|看到纪律情境，能只凭行为名称直接定处理方式吗？|直接定性|先核对象与依据|2|先弄清适用对象和事实，再区分不同制度下的责任与处理方式。
1/8.4|ledger review safe|为加强诚信监督，能公开所有个人信用资料吗？|须受权限和用途限制|全部公开|1|记录和使用信用信息也要依法保护信息主体的权益。
"""
    private const val equity = """
3/1.1|key coins clock sail|创业公司今年没有分红，是否因此一定欠股东一笔利息？|一定欠息|并不当然欠息|2|普通股权不是贷款，分红和退出价差都存在不确定性。
3/1.2|partners sprout compass sail|基金已入股，团队开始帮助企业建立预算制度。属于哪一步？|投后管理|募集资金|1|完成投资后持续跟踪并在授权内提供支持，属于“管”。
3/1.3|investor compass fund bank|投资者认购基金后，就直接成了每家被投企业的股东吗？|不等于直接持股|等于直接持股|1|沿着出资和持股路径看，投资者持有的基金权益与底层企业权益不同。
3/1.4|sprout sail chart shield|建立登记备案制度，主要对应哪条发展线索？|早期技术验证|行业治理规范化|2|行业发展既有资金和退出渠道的扩展，也有制度建设。
3/1.5|sprout coins partners summit|技术还在验证期，为什么长期股权资金可能更匹配？|能保证创新成功|可分担长期风险|2|股权资本可与企业共同承担不确定性，但不能保证技术或市场成功。
3/2.1|issuer key partners ledger|机构只有注册地址和宣传册，足以证明经营能力吗？|还要核对实际经营|已有地址就够|1|团队、控制关系、经营场所和履职记录要相互印证。
3/2.2|scales review folder|经理为个人好处把项目机会让给亲友，最直接损害哪项义务？|忠实义务|只是调查不充分|1|为自身或关联方谋取不当利益首先是忠实问题，疏于调查更偏向勤勉。
3/2.3|partners ledger book|核心人员离开后，新团队怎样更快理解旧项目？|只靠口头回忆|复用记录与复盘|2|标准流程和可查的决策依据让个人经验变成组织能力。
3/2.4|issuer partners scales review|项目经理有推荐权，就一定能单独批准投资吗？|先核决策授权|推荐等于批准|1|提出建议、批准交易、监督执行不是同一项权限。
3/3.1|issuer compass fund bank|“合伙型”和“创业投资”能同时描述一只基金吗？|互相排斥|可以同时成立|2|前者说法律载体，后者说投资策略，分类维度不同。
3/3.2|issuer partners certificate|题干反复提到普通合伙人、有限合伙人，先查什么？|合伙协议|公司章程|1|先识别合伙型载体，再结合适用法律和合伙协议核对权责。
3/3.3|sprout issuer review|通过控股收购整合成熟企业的渠道，哪种策略更贴近？|早期创投|并购投资|2|重点是取得控制或重要影响、整合业务和提升价值，不只是企业年龄。
3/3.4|investor fund chart coins|买下老投资者持有的存量基金份额，价款通常给谁？|出让份额的老投资者|底层企业|1|这是份额转让，不是给底层企业直接增资。另看未缴出资等约定。
3/3.5|compass bank partners chart|评价政府投资基金，能否只看某一年的账面浮盈？|只看这一年|还要看政策目标等|2|结合基金定位、生命周期和综合绩效，不宜只盯短期账面结果。
3/4.1|partners issuer coins folder|签了认缴协议，资金是否已经实际到账？|已经到账|还需看实缴|2|承诺出资和实际缴款是两个环节，要核对缴款凭证和到账时间。
3/4.2|investor key scales ledger|投资者满足准入条件，就能认定任何产品都适合他吗？|还要做风险匹配|准入即适合|1|资格核验与适当性匹配回答的是两个不同问题。
3/4.3|investor scales certificate folder|确定特定对象之后，可以略去风险匹配直接签约吗？|还需匹配与揭示|可以直接签|1|确定对象只是起点，不代替后续的适当性和风险揭示要求。
3/4.4|coins fund chart partners|同样写管理费率 2%，金额就一定相同吗？|一定相同|还要看基数和期间|2|费率相同，按认缴、实缴或其他约定基数计算的结果可能不同。
3/5.1|compass review scales certificate|投决会已经同意，是否代表资金和股权都已交割？|已经完成|还要核交割条件|2|批准是一项内部决策，交割还要满足约定条件和履行交易手续。
3/5.2|issuer ledger scales review|合同显示销售额很高，哪项证据能进一步检验回款？|银行流水和应收账款|另一份销售预测|1|交叉核对合同、履约、收入确认和资金流水，别把签约额当现金。
3/5.3|coins chart clock sprout|同业利润可比、估值倍数资料充分，可以优先研究什么？|只看历史成本|市场乘数法|2|可比性是关键，还应调整成长、风险、口径等差异。
3/5.4|certificate coins key sail|重大事项需要投资人同意，这主要保护哪类权利？|治理权利|分红金额|1|表决和否决安排影响谁能决定，分配和清偿安排偏向经济权利。
3/5.5|investor issuer certificate coins|两层持股平台之间，先怎样看清钱最后流向谁？|只认名称|逐层追踪出资与持有|2|资金流、权利归属和退出回收路径都要能对应。
3/6.1|ledger chart shield folder|交割后有一项承诺半年后到期，现在怎么办？|现在登记责任与期限|到期再找文件|1|交接时把承诺列入跟踪清单，才便于后续核验和干预。
3/6.2|investor partners key ledger|经办人看到风险信号但无处置权限，该如何推进？|越权签署承诺|核实并报授权主体|2|收集事实、寻求专业支持并按权限升级，批准后再执行。
3/6.3|sprout fund chart compass|两项目规模接近，一个现金消耗陡增，应如何安排跟踪？|重点关注异常项目|一律相同频率|1|阶段、敞口和变化决定优先级，异常信号可能需要加密跟踪。
3/6.4|chart review clock ledger|收入上升而回款放慢，下一步看什么？|应收账款与现金流|只看收入增幅|1|收入确认和现金到账不完全同步，账期拉长可能带来流动性压力。
3/7.1|chart certificate coins scales|基金直接与第三方约定价格并出售老股，属于哪类退出？|企业清算|协议转让|2|出让已持股权与企业终止经营、清算剩余财产不同。
3/7.2|compass issuer clock coins|持有的公司今天上市，基金今天就收回投资了吗？|还要看实际出售交收|上市即可确认回款|1|锁定、减持限制和市场成交都会影响回款时间。
3/7.3|issuer certificate coins|刚刚完成挂牌，尚未成交。账户中有转让款了吗？|已经有了|尚未形成实际回款|2|挂牌提供交易条件，成交和资金交收仍是后续步骤。
3/7.4|buyer investor issuer|合同写的是创始人回购，能直接要求目标公司付款吗？|先查义务人与依据|当然由公司付款|1|创始人与公司是不同主体，责任、条件和适用程序都要分别核实。
3/7.5|book ledger scales coins|公司清算时，股东能先按持股比例拿走全部现金吗？|按比例马上分|先按法定顺序清偿|2|可供股东分配的是依法清偿后的剩余财产，不是账上全部现金。
3/8.1|fund compass partners shield|管理人内部会议能当然代替基金层面的表决吗？|可以替代|须看各自权限|2|管理人治理和基金治理是两层规则，不能混用授权。
3/8.2|review book scales ledger|两只基金都符合投资条件，能把项目全给收费更高的一只吗？|按制度公平处理|按管理费高低分|1|先识别利益冲突，再依据事前规则合理分配并记录理由。
3/8.3|issuer partners certificate|契约型基金召开持有人会议，表决门槛去哪里核对？|只查管理人章程|适用规则与基金合同|2|先识别基金载体，不能直接照搬公司型基金的治理安排。
3/9.1|issuer ledger folder|合伙人发生变化，最先考虑哪类登记事项？|变更|新设|1|已有主体发生变化，先核对变更事项及相应程序。
3/9.2|book certificate safe ledger|基金已聘托管人，谁来判断某项目值不值得投？|托管人替代判断|管理人按授权决策|2|财产保管和监督复核不等于投资决策，职责要分清。
3/9.3|coins fund chart clock|实缴 100 万，已分 60 万，剩余净值 80 万，TVPI 是多少？|1.4 倍|0.6 倍|1|0.6 倍是 DPI，另有 0.8 倍 RVPI。两者相加才是 TVPI。
3/9.4|partners coins clock book|同一笔钱到公司与个人手中，可以直接套同一税率吗？|直接套用|先辨主体与收入性质|2|先找纳税主体、收入类型和具体环节，再核实适用政策。
3/9.5|coins book scales ledger|约定先返本，实缴 100 万、仅回款 80 万，此时有超额利润吗？|没有|有 80 万|1|按这个简化约定，80 万都用于返还本金，尚有 20 万本金未收回。
3/9.6|issuer buyer sail|老投资者把基金份额卖给新人，底层项目一定退出了吗？|一定退出|项目可继续持有|2|份额持有人变了，不代表基金已经卖掉底层股权。
3/9.7|investor scales folder|给投资者发了报告，等于完成向监管或自律机构的报送吗？|不等于|等于|1|接收对象不同，内容、时点和提交渠道也可能不同。
3/9.8|partners certificate review scales|投资者对分配金额有异议，先找什么材料？|分配条款与实际流水|其他基金宣传册|1|先查当事人约定，再核实计算与支付事实，最后选择适用的解决路径。
"""
}
