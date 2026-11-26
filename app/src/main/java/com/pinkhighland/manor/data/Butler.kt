package com.pinkhighland.manor.data

/**
 * AI 管家的「离线讲解」：照网页版 companion.js 的 localAnswer 移植。
 * 只引用馆方资料回答，不编造作者、年代和来历。
 */
object Butler {
    data class Reply(val text: String, val gotoKey: String? = null)

    private val OUT_OF_SCOPE = Regex(
        "(天气|气温|股票|基金|投资|理财|彩票|编程|代码|写程序|服务器|数据库|医疗|看病|症状|药物|法律|律师|合同|诉讼|做饭|菜谱|外卖|减肥|健身|旅游攻略|订票|酒店|恋爱|情感咨询|星座|讲笑话|写作业|数学题|新闻|时政|政治)"
    )
    // 常见的泛称不算点名
    private val STOP = Regex("^(古董|古籍|藏品|作品|手稿|陈设|黄铜|镀金|这件|那件|什么|哪里|一楼|二楼|三楼|大厅|庄园|拆信|木柄|石雕|瓷器|雕塑|地下|室内|欧洲|英式|落地)$")

    private val LOOK = mapOf(
        "work" to "先看器物与它的 1:1 手稿怎样对应：线稿里的弧度，落到实物上变成了哪一道反光。",
        "art" to "先退后一步看整体的明暗，再走近看笔触；这是复制品，看构图与色调最有收获。",
        "object" to "把它拿在手里转半圈：从侧面看结构怎样交接，正面看装饰，背光处看轮廓。",
    )

    val GREETING = "晚上好，我是庄园的管家 Reginald。问我任何一件藏品：它是什么、怎么看、在哪一层。"

    fun suggestions(r: Relic) = listOf("这件是古董吗？", "该怎么看它？", "它在哪一层？", "讲讲《${r.short}》")

    fun answer(q: String, current: Relic, all: List<Relic>): Reply {
        if (OUT_OF_SCOPE.containsMatchIn(q)) return Reply("这超出了我能讲解的范围。我可以陪你细看庄园里的藏品，或者告诉你某件东西在哪一层。")
        // 问题里点名了别的藏品？按名字的最长公共片段找
        var best: Relic? = null
        var bestLen = 1
        for (e in all) {
            val t = e.short.replace(Regex("\\s"), "")
            for (i in t.indices) {
                var j = i + bestLen + 1
                while (j <= t.length) {
                    val piece = t.substring(i, j)
                    if (!q.contains(piece)) break
                    if (!STOP.matches(piece)) { best = e; bestLen = j - i }
                    j++
                }
            }
        }
        val e = if (best != null && bestLen >= 2) best else current
        val kind = e.kind.replace(Regex("\\s"), "")
        if (Regex("在哪|哪里|哪儿|怎么去|几楼|哪一层|位置").containsMatchIn(q))
            return Reply("《${e.short}》在${e.floor}。点下面的按钮，我带你走进那一层。", gotoKey = e.key)
        if (Regex("古董|真品|真的|年代|多少年|几百年").containsMatchIn(q)) {
            return Reply(when {
                e.type == "art" -> "《${e.short}》是公共领域藏画的复制品，原作" +
                    (e.by?.let { "出自 $it" } ?: "") + (e.year?.let { "，$it 年" } ?: "") + (e.at?.let { "，现藏$it" } ?: "") +
                    "。挂在这里作为参照陈列，不是本馆藏品。"
                e.type == "work" -> "《${e.short}》是创始人 ${ManorData.FOUNDER} 的作品${e.year?.let { "（$it）" } ?: ""}。${e.text}"
                Regex("古董|藏品").containsMatchIn(e.kind) -> "《${e.short}》是${e.floor}的$kind。馆方资料是这样写的：${e.text} 资料里没有写它的年代和来历，我不替它编。"
                else -> "《${e.short}》是庄园里照样式新做的陈设，不是古董。馆方资料是这样写的：${e.text}"
            })
        }
        if (Regex("细节|怎么看|角度|耐看|欣赏").containsMatchIn(q))
            return Reply("看《${e.short}》，${LOOK[e.type] ?: LOOK["object"]} 馆方资料里提到：${e.text}")
        return Reply("关于《${e.short}》（${e.floor}${if (e.kind.isNotBlank()) " · ${e.kind}" else ""}），馆方资料是这样写的：${e.text}" +
            if (e.type == "work") " 作者是 ${ManorData.FOUNDER}。" else "")
    }

    /** 纪念卡的本地手记（与网页版相同的四句） */
    val NOTES: List<(String) -> String> = listOf(
        { t -> "在《$t》前，脚步轻下来。让目光沿着轮廓缓缓游走，把这一刻的宁静，折进今天的书页。" },
        { t -> "与《$t》相遇，像在一页未读完的诗里停留。光影无声，而细看的片刻，已有回响。" },
        { t -> "把匆忙留在《$t》之外。眼前的一次凝视，是写给日常的温柔旁注，也是今天悄悄收藏的一束光。" },
        { t -> "《$t》让这一刻有了形状。不急着给美一个答案，只把目光停过的地方，留作心里的书签。" },
    )
}
