package app.lumos.fund

import java.util.Locale
import kotlin.math.ln

private val words=Regex("[a-z][a-z0-9-]*|[\\u3400-\\u9fff]+")
private val common=setOf("基金","投资","资基","权投","型基","下列","以下","关于","表述","说法","正确","错误","属于","可以","不得","其他","规定","的是",
    "包括","不同","内容","具体","主要","区分","相关","有关","概念","含义","要求","分类","类型","特点","原则","知识","考点")
private fun terms(value:String):Set<String> {
    val tokens=linkedSetOf<String>()
    for(match in words.findAll(value.lowercase(Locale.ROOT))){
        val word=match.value
        if(word[0] in 'a'..'z'){
            if(word.length>1)tokens.add(word)
        } else {
            for(i in 1 until word.length){
                if(word[i]=='的'||word[i-1]=='的')continue
                val pair=word.substring(i-1,i+1)
                if(pair !in common)tokens.add(pair)
            }
        }
    }
    return tokens
}

/** Compact posting lists. Positive IDs mark a heading hit, negative IDs mark body-only hits. */
private class Posting{
    private var ids=IntArray(4)
    var size=0; private set
    fun add(id:Int) {
        if(size==ids.size)ids=ids.copyOf(size*2)
        ids[size++]=id
    }
    operator fun get(index:Int)=ids[index]
}

internal data class Fragment(val id:String,val title:String,val body:String)
internal class Connections(private val items:List<Fragment>){
    private val index=hashMapOf<String,Posting>()
    init {
        items.forEachIndexed{i,doc->
            val headline=terms(doc.title)
            val extra=terms(doc.body.take(142))
            for(token in headline)index.getOrPut(token){Posting()}.add(i+1)
            for(token in extra)if(token !in headline)index.getOrPut(token){Posting()}.add(-i-1)
        }
    }
    fun near(title:String,details:String,skip:String?=null,limit:Int=10):List<String>{
        if(items.isEmpty()||limit<=0)return emptyList()
        val cleaned=title.removePrefix("根据").removeSuffix("的区分").removeSuffix("的区别")
            .removeSuffix("具体内容").replace("不同","").replace("各项","")
        val labels=terms(cleaned)
        val info=terms(details.take(235))
        val scores=DoubleArray(items.size)
        val shared=IntArray(items.size)
        val primary=IntArray(items.size)
        val inTitle=IntArray(items.size)
        val exact=BooleanArray(items.size)
        val focus=labels.any{it in index}
        for(k in labels+info){
            val list=index[k]?:continue
            val key=k in labels
            val weight=ln(1.0+(items.size+.5)/(list.size+.5))*(if(key)4.3 else if(focus).50 else 1.0)
            for(j in 0 until list.size){
                val slot=list[j]
                val i=kotlin.math.abs(slot)-1
                scores[i]+=weight*(if(slot>0)2.35 else 1.0)
                shared[i]++
                if(key){primary[i]++;if(slot>0)inTitle[i]++}
            }
        }
        val strong=primary.indices.any{items[it].id!=skip&&primary[it]>=2}
        val keyTitle=cleaned.lowercase(Locale.ROOT).trim()
        if(keyTitle.length>=2)for(i in items.indices){
            if(items[i].id==skip)continue
            val candidate=items[i].title.lowercase(Locale.ROOT).trim()
            if(keyTitle==candidate){scores[i]+=68.0;exact[i]=true}
            else if(primary[i]>0&&candidate.length>=3&&(keyTitle in candidate||candidate in keyTitle))scores[i]+=23.0
            if(focus&&inTitle[i]>0)scores[i]+=20.0*inTitle[i]/labels.size
        }
        val candidates=items.indices.filter { i->
            if(exact[i])return@filter true
            if(items[i].id==skip||shared[i]==0)return@filter false
            if(focus&&primary[i]==0&&(strong||shared[i]<4))return@filter false
            if(strong&&primary[i]<2&&shared[i]<3)return@filter false
            shared[i]>=2||primary[i]>0&&labels.size<=3
        }
        val best=candidates.maxOfOrNull{scores[it]}?:return emptyList()
        return candidates.asSequence().filter{exact[it]||scores[it]>=best*.50}
            .sortedWith(compareByDescending<Int>{exact[it]}.thenByDescending{scores[it]})
            .map{items[it].id}.distinct().take(limit).toList()
    }
}
