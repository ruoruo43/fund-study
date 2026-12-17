package app.lumos.fund

import org.json.JSONArray
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** All offsets are half-open UTF-16 ranges in the existing transcript. */
data class InkSpan(val from:Int,val until:Int,val tone:Int,val highlighted:Boolean=false)
data class InkStyle(val ranges:List<InkSpan> = emptyList(),val shade:Int=0)
internal const val RED_INK=2
internal const val BLUE_INK=3
internal const val GREEN_INK=4
internal const val MARKER=5
internal const val HEADER_GREEN=6
internal const val HEADER_BLUE=7
internal const val HEADER_ROSE=8

/** One byte per pixel, cached only in RAM. All extraction is performed off the UI thread. */
internal class InkPage(
    private val width:Int,private val height:Int,private val bounds:DoubleArray,private val mask:ByteArray
){
    init{require(width in 1..4096&&height in 1..6100&&mask.size==width*height)}
    private val sx=width/(bounds[2]-bounds[0])
    private val sy=height/(bounds[3]-bounds[1])
    private data class Band(val top:Int,val bottom:Int,val start:Int,val end:Int){
        val size get()=end-start
    }
    private fun typeAt(x:Int,y:Int)=mask[y*width+x].toInt()

    fun style(text:String,rect:JSONArray,cell:Boolean=false):InkStyle{
        val trim=if(cell)2 else 0
        val l=(((rect.getDouble(0)-bounds[0])*sx).roundToInt()+trim).coerceIn(0,width)
        val t=(((rect.getDouble(1)-bounds[1])*sy).roundToInt()+trim).coerceIn(0,height)
        val r=(((rect.getDouble(2)-bounds[0])*sx).roundToInt()-trim).coerceIn(0,width)
        val b=(((rect.getDouble(3)-bounds[1])*sy).roundToInt()-trim).coerceIn(0,height)
        if(r-l<3||b-t<3||text.isBlank()||text.length>9000)return InkStyle()
        val area=(r-l)*(b-t)
        val hist=IntArray(9)
        val rows=IntArray(b-t)
        for(y in t until b){
            val off=y*width
            var count=0
            for(x in l until r){
                val k=mask[off+x].toInt()
                hist[k]++
                if(k in 1..4)count++
            }
            // Discard thin table borders. A line of text has gaps between glyphs.
            if(count*10<(r-l)*9)rows[y-t]=count
        }
        val shade=when{
            hist[HEADER_GREEN]>.47*area->HEADER_GREEN
            hist[HEADER_BLUE]>.47*area->HEADER_BLUE
            hist[HEADER_ROSE]>.47*area->HEADER_ROSE
            else->0
        }
        val accented=hist[2]+hist[3]+hist[4]+hist[5]
        if(accented<7)return InkStyle(shade=shade)
        val ink=hist[1]+hist[2]+hist[3]+hist[4]
        if(ink<5)return InkStyle(shade=shade)
        val bands=ArrayList<Band>()
        var y=t
        while(y<b){
            if(rows[y-t]<2){y++;continue}
            val first=y
            var last=y
            while(y<b&&y-last<=3){
                if(rows[y-t]>=2)last=y
                y++
            }
            if(last-first<3)continue
            var start=r;var end=l
            for(x in l until r){
                var hits=0
                for(yy in first..last)if(typeAt(x,yy) in 1..4)hits++
                if(hits<1)continue
                if(cell&&(x-l<3||r-x<=3)&&hits*10>(last-first+1)*8)continue
                start=min(start,x);end=max(end,x+1)
            }
            if(end-start>=3)bands.add(Band(first,last+1,start,end))
        }
        if(bands.isEmpty())return InkStyle(shade=shade)
        // Fit each detected baseline to the transcript. Only use unambiguous colored pixels.
        val advance=FloatArray(text.length+1)
        for(i in text.indices)advance[i+1]=advance[i]+weight(text[i])
        val sum=advance.last()
        val px=bands.sumOf{it.size}
        if(sum<=0f||px<=0||bands.size>text.length)return InkStyle(shade=shade)
        val fitted=px/sum
        val codes=IntArray(text.length)
        var offset=0
        var pixels=0
        for((index,band)in bands.withIndex()){
            pixels+=band.size
            val remaining=bands.lastIndex-index
            var cut=text.length
            if(remaining>0){
                cut=offset+1
                val goal=pixels/fitted
                while(cut<text.length-remaining&&abs(advance[cut+1]-goal)<abs(advance[cut]-goal))cut++
            }
            if(cut<=offset||cut>text.length)break
            val units=advance[cut]-advance[offset]
            val h=band.bottom-band.top
            val estimate=band.size/units
            val leading=when(text[offset]){'【','（','“','「'->.45f;else->0f}
            val trailing=when(text[cut-1]){'。','，','、','；','：','！','？'->.62f;'”','」','）'->.36f;else->0f}
            val origin=band.start-estimate*leading
            val step=(band.size+estimate*(leading+trailing))/units
            if(h<4||step<3||step>h*2.7f){offset=cut;continue}
            for(i in offset until cut){
                if(text[i].isWhitespace()||text[i].isLowSurrogate())continue
                val left=(origin+(advance[i]-advance[offset])*step).roundToInt().coerceIn(l,r-1)
                val right=(origin+(advance[i+1]-advance[offset])*step).roundToInt().coerceIn(left+1,r)
                val gutter=((right-left)*.09f).roundToInt()
                var dark=0;var red=0;var blue=0;var green=0;var yellow=0
                for(yy in band.top until band.bottom){
                    var pos=yy*width+left+gutter
                    val stop=yy*width+right-gutter
                    while(pos<stop){
                        when(mask[pos++].toInt()){
                            1->dark++
                            RED_INK->red++
                            BLUE_INK->blue++
                            GREEN_INK->green++
                            MARKER->yellow++
                        }
                    }
                }
                val total=dark+red+blue+green
                var tone=when{
                    red>=3&&red*10>=total*6->RED_INK
                    blue>=3&&blue*10>=total*6->BLUE_INK
                    green>=3&&green*10>=total*6->GREEN_INK
                    else->0
                }
                val sample=(right-left-2*gutter)*h
                val available=sample-total
                // Heavy strokes can cover nearly all of a small marker. Inspect the
                // remaining substrate separately from the foreground ink.
                val solid=yellow*100>=sample*32
                val dense=yellow>=8&&yellow*100>=sample*6&&yellow*100>=available*70
                if(yellow>=5&&(solid||dense))tone=tone or 16
                if(text[i] in "【】（）()“”‘’《》、，。；：")tone=tone and 15
                codes[i]=tone
                if(i+1<text.length&&text[i].isHighSurrogate())codes[i+1]=tone
            }
            offset=cut
        }
        for(i in 1 until codes.lastIndex){
            if((text[i].isWhitespace()||text[i] in "（）()、，：")&&codes[i-1]==codes[i+1])codes[i]=codes[i-1]
        }
        val ranges=mutableListOf<InkSpan>()
        var i=0
        while(i<codes.size){
            val code=codes[i]
            val from=i++
            while(i<codes.size&&codes[i]==code)i++
            if(code==0)continue
            if(i==from+1&&!text[from].isLetterOrDigit()&&code<16)continue
            ranges+=InkSpan(from,i,code and 15,code and 16!=0)
        }
        return InkStyle(ranges,shade)
    }

    companion object{
        fun classify(rgb:Int):Byte{
            val r=(rgb ushr 16) and 255
            val g=(rgb ushr 8) and 255
            val b=rgb and 255
            if(r>243&&g>243&&b>243)return 0
            return when{
                r>180&&g>146&&min(r,g)-b>63->MARKER
                g>150&&r>105&&g-r>15&&g-b>26->HEADER_GREEN
                b>178&&r>130&&g>154&&b-r>24->HEADER_BLUE
                r>214&&g>144&&b>147&&r-g>26->HEADER_ROSE
                r>112&&r-g>=53&&r-b>=43->RED_INK
                b>99&&b-r>=52&&b-g>=16->BLUE_INK
                g>82&&g-r>36&&g-b>18->GREEN_INK
                r+g+b<515->1
                else->0
            }.toByte()
        }
        fun create(w:Int,h:Int,box:DoubleArray,reader:(Int,IntArray)->Unit):InkPage{
            require(w in 1..4096&&h in 1..6100&&box.size==4)
            val mask=ByteArray(w*h)
            val row=IntArray(w)
            for(y in 0 until h){
                reader(y,row)
                val pos=y*w
                for(x in 0 until w)mask[pos+x]=classify(row[x])
            }
            return InkPage(w,h,box,mask)
        }
        private fun weight(c:Char):Float=when{
            c.isLowSurrogate()->0f
            c==' '->.38f
            c in '0'..'9'->.58f
            c in 'a'..'z'->.52f
            c in 'A'..'Z'->.66f
            c in ".,:;!|'"->.32f
            c in "()[]{}（）"->if(c.code<128).40f else .94f
            c.code<128->.55f
            c in "ⅠⅡⅢⅣⅤⅥⅦⅧ"->.82f
            else->1f
        }
    }
}
