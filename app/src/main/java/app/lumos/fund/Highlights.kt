package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.unit.*

/**
 * Range conversion follows the foreground/background layering of Aghajari/AnnotatedText
 * (Apache 2.0). Style runs remain separate from the underlying searchable text.
 */
internal object ReadingEmphasis {
    private val rule=Regex("""(?:(?:不得超过|不低于|不得少于|不少于|至少|最多|高于|低于|超过|不超过|不满|满|达到|每)?\s*[0-9０-９]+(?:[.,，．][0-9０-９]+)?\s*(?:个工作日|个交易日|个自然日|个季度|个月|工作日|交易日|自然日|小时|亿元|万元|万人|万份|亿份|元|人|倍|日|天|年|周|%|％|‰|笔)(?:以内|以上|以下|前|后|内)?|不得|严禁|禁止|必须|应当|仅限|除外|不包括|至少|至多|IRR|DPI|RVPI|TVPI|NAV)""")
    private val heading=Regex("""^(?:【[^】]{1,7}】|案例(?:分析)?\s*\d*[：:]?|(?:解析|举例|提示|注意|备注|公式|例|答)[：:]|[（(]?[一二三四五六七八九十\d]{1,3}[、)）]|[①-⑳])""")
    fun prefix(text:String):Int{
        val token=heading.find(text)
        if(token!=null)return token.value.length
        val end=text.indexOfAny(charArrayOf('：',':'))
        return if(end in 2..10&&text.take(end).none{it in "，。！？、"})end+1 else 0
    }
    fun helpers(text:String):List<IntRange>{
        if(text.length<4)return emptyList()
        var budget=(text.length/4).coerceIn(5,38)
        val runs=mutableListOf<IntRange>()
        for(hit in rule.findAll(text)){
            val count=hit.value.trimStart().length
            if(count>budget||runs.size==4)break
            runs+=hit.range.last-count+1..hit.range.last
            budget-=count
        }
        return runs
    }
}

@Composable internal fun ReadingText(
    value:String,marks:InkStyle,font:Int,modifier:Modifier=Modifier,
    base:Color=Ink,strong:Boolean=false,inGrid:Boolean=false
){
    val night=isNight
    val pack=LocalPack.current
    val red=if(night)Color(0xffffac9f) else Color(0xffb02538)
    val blue=if(night)Color(0xff9dcaff) else Color(0xff1d5799)
    val green=if(night)Color(0xff7ae3c3) else Color(0xff11694e)
    val highlight=if(night)Color(0xff60471b) else Color(0xffffed9c)
    val emphasis=if(night)Color(0xffffe591) else Color(0xff83231e)
    val label=Pine
    val query = LocalPageQuery.current
    val content=remember(value,marks,pack,night,inGrid,strong,base,query){
        val original=if(pack?.english!=null)legacySpans(value,pack)else AnnotatedString(value)
        val out=AnnotatedString.Builder(original)
        val prefix=ReadingEmphasis.prefix(value)
        if(prefix>0)out.addStyle(SpanStyle(color=label,fontWeight=FontWeight.Bold),0,prefix)
        if(marks.ranges.isEmpty()&&!strong){
            for(part in ReadingEmphasis.helpers(value)){
                out.addStyle(SpanStyle(color=blue,fontWeight=FontWeight.SemiBold),part.first,part.last+1)
            }
        }
        marks.ranges.forEach{r->
            val fg=when{
                r.highlighted->emphasis
                r.tone==RED_INK->red
                r.tone==BLUE_INK->blue
                r.tone==GREEN_INK->green
                else->base
            }
            if(r.from>=0&&r.until<=value.length&&r.until>r.from)
                out.addStyle(SpanStyle(color=fg,background=if(r.highlighted)highlight else Color.Unspecified,
                    fontWeight=FontWeight.SemiBold),r.from,r.until)
        }
        query?.ranges(value)?.forEach { range ->
            out.addStyle(SpanStyle(
                background = if (night) Color(0xff344d75) else Color(0xffd6e9ff),
                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
            ), range.first, range.last + 1)
        }
        out.toAnnotatedString()
    }
    androidx.compose.material3.Text(content,modifier,color=base,fontSize=font.sp,
        style = LocalTextStyle.current.copy(lineBreak = LineBreak.Paragraph),
        letterSpacing = if (inGrid) 0.sp else .25.sp,
        lineHeight = readingLine(font, inGrid),
        fontWeight=if(strong)FontWeight.SemiBold else FontWeight.Normal)
}

@Composable internal fun ReadingParagraph(section:Passage,font:Int){
    val text=section.text
    val memory=text.startsWith("【口诀")||text.startsWith("口诀：")
    val example=text.startsWith("案例分析")||text.startsWith("【例")
    val formula= !memory&&text.length<=155&&("=" in text||"＝" in text)&&
        text.any{it in "+-×÷Σ∑^*/±"}
    val bg=when{
        memory->if(isNight)Color(0xff342d25)else Color(0xfffff8e4)
        formula->Wash
        else->Color.Transparent
    }
    val heading = !memory && !formula && text.length <= 28 &&
        (text.startsWith("【") && text.endsWith("】") || text.endsWith("："))
    val padded=memory||formula
    SelectionContainer{
        ReadingText(text,section.ink,font+if(example||memory||heading)1 else 0,
            Modifier.fillMaxWidth().then(if(padded)Modifier.background(bg,RoundedCornerShape(15.dp))
                .padding(horizontal=15.dp,vertical=13.dp) else Modifier),
            base = if (heading) Pine else Ink, strong=example||memory||heading)
    }
}
