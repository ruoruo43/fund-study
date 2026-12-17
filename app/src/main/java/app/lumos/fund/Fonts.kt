package app.lumos.fund

import android.content.Context
import androidx.core.content.edit
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import androidx.annotation.RequiresApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.core.content.res.ResourcesCompat
import kotlinx.coroutines.*
import java.io.File
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/** Read a bounded family-name table. A document's file name does not establish its type. */
internal fun isNewRoman(input:ByteBuffer,index:Int=0):Boolean=runCatching{
    val buf=input.duplicate().order(ByteOrder.BIG_ENDIAN)
    fun u16(i:Int)=buf.getShort(i).toInt() and 0xffff
    fun offset(i:Int)=buf.getInt(i).also{require(it in 0 until buf.limit())}
    val start=if(buf.getInt(0)==0x74746366){
        require(index in 0..255&&index<buf.getInt(8));offset(12+4*index)
    }else 0
    require(buf.getInt(start) in listOf(0x00010000,0x4f54544f,0x74727565))
    val count=u16(start+4)
    require(count in 1..256)
    val name=(0 until count).map{start+12+it*16}.first{buf.getInt(it)==0x6e616d65}
    val base=offset(name+8)
    val len=buf.getInt(name+12)
    require(len in 6..(buf.limit()-base))
    val records=u16(base+2)
    val strings=u16(base+4)
    require(records in 1..2048&&strings in (6+records*12)..len)
    (0 until records).any{i->
        val p=base+6+i*12
        val platform=u16(p)
        val size=u16(p+8)
        val at=strings+u16(p+10)
        if(u16(p+6) !in listOf(1,16,6,4)||size !in 2..220||at+size>len)return@any false
        val bytes=ByteArray(size)
        buf.position(base+at);buf.get(bytes)
        val value=String(bytes,if(platform==1)Charsets.US_ASCII else Charsets.UTF_16BE)
            .lowercase(Locale.ROOT).filter{it in 'a'..'z'}
        value in listOf("timesnewroman","timesnewromanregular","timesnewromanpsmt","timesnewromanpsregularmt")
    }
}.getOrDefault(false)

internal data class FontPack(val main:FontFamily,val english:FontFamily?,val legacyCjk:FontFamily?,val source:String,val installed:Boolean)
internal val LocalPack=staticCompositionLocalOf<FontPack?>{null}

internal class StudyFonts(private val context:Context,private val scope:CoroutineScope,private val message:(String)->Unit){
    private val flags=context.getSharedPreferences("font-check",Context.MODE_PRIVATE)
    private val saved=AtomicFile(File(context.noBackupFilesDir,"personal-roman.ttf"))
    var pack by mutableStateOf<FontPack?>(null);private set
    var busy by mutableStateOf(false);private set
    init{reload()}
    fun detect(){reload{flags.edit{clear()}}}
    private fun reload(change:suspend ()->Unit={}){
        if(busy)return
        busy=true
        scope.launch{
            try{
                pack=withContext(Dispatchers.IO){
                    change()
                    val bytes=runCatching{saved.openRead().use{it.readBytes()}}.getOrNull()
                        ?.takeIf{it.size in 1..MAX&&isNewRoman(ByteBuffer.wrap(it))}
                    if(Build.VERSION.SDK_INT>=29)newPack(bytes) else oldPack(bytes)
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){message(if(e is UserError)e.explanation else "无法读取字形，已保留可用字体。")}
            finally{busy=false}
        }
    }
    private fun oldPack(custom:ByteArray?):FontPack{
        val kai=FontFamily(requireNotNull(ResourcesCompat.getFont(context,R.font.kaiti)))
        val builtIn=File("/system/fonts").listFiles()?.firstOrNull{f->
            f.name.contains("times",true)&&f.length() in 1L..MAX.toLong()&&runCatching{isNewRoman(ByteBuffer.wrap(f.readBytes()))}.getOrDefault(false)
        }
        val face=when{
            custom!=null->Typeface.createFromFile(saved.baseFile)
            builtIn!=null->Typeface.createFromFile(builtIn)
            else->requireNotNull(ResourcesCompat.getFont(context,R.font.roman))
        }
        return FontPack(kai,FontFamily(face),kai,source(custom!=null,builtIn!=null),custom!=null)
    }
    private fun source(imported:Boolean,device:Boolean)=when{
        imported->"Times New Roman · 已导入"
        device->"Times New Roman · 手机字体"
        else->"Tinos · 新罗马兼容字体"
    }
    @RequiresApi(29)
    private fun newPack(bytes:ByteArray?):FontPack{
        val today=java.time.LocalDate.now().toEpochDay()
        val cached=flags.getLong("absent",-1)==today&&flags.getString("system",null)==Build.FINGERPRINT
        val local=if(bytes==null&&!cached)runCatching{
            android.graphics.fonts.SystemFonts.getAvailableFonts().firstOrNull{font->
                font.style.slant==0&&font.style.weight in 300..500&&
                    isNewRoman(font.buffer,font.ttcIndex)
            }.also{found->if(found==null)flags.edit{putLong("absent",today);putString("system",Build.FINGERPRINT)}}
        }.getOrNull()else null
        val roman=when{
            bytes!=null->android.graphics.fonts.Font.Builder(saved.baseFile).setWeight(400).build()
            local!=null->local
            else->android.graphics.fonts.Font.Builder(context.resources,R.font.roman).build()
        }
        val latin=android.graphics.fonts.FontFamily.Builder(roman)
        if(bytes==null&&local==null)latin.addFont(android.graphics.fonts.Font.Builder(context.resources,R.font.roman_bold).build())
        val chinese=android.graphics.fonts.Font.Builder(context.resources,R.font.kaiti).build()
        val combined=Typeface.CustomFallbackBuilder(latin.build())
            .addCustomFallback(android.graphics.fonts.FontFamily.Builder(chinese).build())
            .setSystemFallback("sans-serif").build()
        return FontPack(FontFamily(combined),null,null,source(bytes!=null,local!=null),bytes!=null)
    }
    fun importRoman(uri:Uri){
        if(uri.scheme!="content")return
        reload{
            val out=ByteArrayOutputStream()
            val stream=context.contentResolver.openInputStream(uri)?:throw UserError("无法打开字体文件")
            stream.use{copyChecked(it,out,MAX.toLong())}
            val bytes=out.toByteArray()
            if(!isNewRoman(ByteBuffer.wrap(bytes))||ByteBuffer.wrap(bytes).int==0x74746366)
                throw UserError("请选择正版 Times New Roman 常规体的 TTF 或 OTF 文件")
            val check=File.createTempFile("font-check-", ".ttf",context.cacheDir)
            try{
                check.writeBytes(bytes)
                if(Typeface.Builder(check).build()==null)throw UserError("系统无法加载此字体")
                if(Build.VERSION.SDK_INT>=29)android.graphics.fonts.Font.Builder(check).build()
            }finally{check.delete()}
            val dest=saved.startWrite()
            try{dest.write(bytes);saved.finishWrite(dest)}catch(e:Exception){saved.failWrite(dest);throw e}
        }
    }
    fun remove(){reload{saved.delete();flags.edit{clear()}}}
    companion object{private const val MAX=8*1024*1024}
}

internal fun Typography.withStudyFont(pack:FontPack?):Typography{
    val family=pack?.main?:return this
    fun TextStyle.face()=copy(fontFamily=family)
    return copy(displayLarge=displayLarge.face(),displayMedium=displayMedium.face(),displaySmall=displaySmall.face(),
        headlineLarge=headlineLarge.face(),headlineMedium=headlineMedium.face(),headlineSmall=headlineSmall.face(),
        titleLarge=titleLarge.face(),titleMedium=titleMedium.face(),titleSmall=titleSmall.face(),
        bodyLarge=bodyLarge.face(),bodyMedium=bodyMedium.face(),bodySmall=bodySmall.face(),
        labelLarge=labelLarge.face(),labelMedium=labelMedium.face(),labelSmall=labelSmall.face())
}

/** Android 9 lacks CustomFallbackBuilder. Give Latin runs an explicit family there. */
internal fun legacySpans(input:String,pack:FontPack):AnnotatedString{
    val roman=pack.english?:return AnnotatedString(input)
    val result=AnnotatedString.Builder(input)
    fun latin(ch:Char)=ch.code in 0x20..0x24f||ch.code in 0x2000..0x22ff
    var start=-1
    for(i in 0..input.length){
        val found=i<input.length&&latin(input[i])
        if(found&&start<0)start=i
        if(!found&&start>=0){result.addStyle(SpanStyle(fontFamily=roman),start,i);start=-1}
    }
    return result.toAnnotatedString()
}
@Composable internal fun Text(text:String,modifier:Modifier=Modifier,color:Color=Color.Unspecified,
    fontSize:TextUnit=TextUnit.Unspecified,fontWeight:FontWeight?=null,letterSpacing:TextUnit=TextUnit.Unspecified,
    textAlign:TextAlign?=null,lineHeight:TextUnit=TextUnit.Unspecified,overflow:TextOverflow=TextOverflow.Clip,
    softWrap:Boolean=true,maxLines:Int=Int.MAX_VALUE,style:TextStyle=LocalTextStyle.current){
    if(Build.VERSION.SDK_INT<29){
        val pack=LocalPack.current
        val label=remember(text,pack){if(pack==null)AnnotatedString(text)else legacySpans(text,pack)}
        androidx.compose.material3.Text(label,modifier,color=color,fontSize=fontSize,fontWeight=fontWeight,
            letterSpacing=letterSpacing,textAlign=textAlign,lineHeight=lineHeight,overflow=overflow,softWrap=softWrap,maxLines=maxLines,style=style)
    }else androidx.compose.material3.Text(text,modifier,color=color,fontSize=fontSize,fontWeight=fontWeight,
        letterSpacing=letterSpacing,textAlign=textAlign,lineHeight=lineHeight,overflow=overflow,softWrap=softWrap,maxLines=maxLines,style=style)
}
