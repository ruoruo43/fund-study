package app.lumos.fund

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

val Deep=Color(0xff254db6)
val Sun=Color(0xffffca60)
private val LocalNight=staticCompositionLocalOf{false}
val isNight:Boolean @Composable get()=LocalNight.current
val Paper:Color @Composable get()=MaterialTheme.colorScheme.background
val SurfaceBase:Color @Composable get()=MaterialTheme.colorScheme.surface
val Ink:Color @Composable get()=MaterialTheme.colorScheme.onSurface
val OnPine:Color @Composable get()=MaterialTheme.colorScheme.onPrimary
val Pine:Color @Composable get()=MaterialTheme.colorScheme.primary
val Muted:Color @Composable get()=MaterialTheme.colorScheme.onSurfaceVariant
val Line:Color @Composable get()=MaterialTheme.colorScheme.outlineVariant
val Mist:Color @Composable get()=MaterialTheme.colorScheme.primaryContainer
val Wash:Color @Composable get()=MaterialTheme.colorScheme.surfaceVariant
val Amber:Color @Composable get()=if(isNight)Color(0xffffcb88) else Color(0xffa45205)
val Coral:Color @Composable get()=if(isNight)Color(0xffffa7aa) else Color(0xffc03248)
val Good:Color @Composable get()=if(isNight)Color(0xff75e2bc) else Color(0xff087955)
val RightBg:Color @Composable get()=if(isNight)Color(0xff173d36) else Color(0xffe6f8f0)
val Plum:Color @Composable get()=if(isNight)Color(0xffccadff) else Color(0xff7a42c5)
val Peach:Color @Composable get()=if(isNight)Color(0xff47262f) else Color(0xffffecf0)
val Sky:Color @Composable get()=if(isNight)Color(0xff172f51) else Color(0xffe9f3ff)
val Ocean:Color @Composable get()=if(isNight)Color(0xff8bcbff) else Color(0xff1766b9)
val cream:Color @Composable get()=if(isNight)Color(0xff463321) else Color(0xfffff3dd)
val lilac:Color @Composable get()=if(isNight)Color(0xff34254b) else Color(0xfff3edff)
val cardShape = RoundedCornerShape(20.dp)
val controlShape = RoundedCornerShape(14.dp)
val Seaglass: Color @Composable get() = if (isNight) Color(0xff72ddd2) else Color(0xff00746e)
val Lagoon: Color @Composable get() = if (isNight) Color(0xff143b42) else Color(0xffddf6f1)
val neutralInsets=WindowInsets(0,0,0,0)
private val studyType=Typography(
    headlineLarge=TextStyle(fontSize=29.sp,lineHeight=38.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.35).sp),
    headlineMedium=TextStyle(fontSize=24.sp,lineHeight=33.sp,fontWeight=FontWeight.Bold),
    titleLarge=TextStyle(fontSize=20.sp,lineHeight=29.sp,fontWeight=FontWeight.SemiBold),
    titleMedium=TextStyle(fontSize=17.sp,lineHeight=25.sp,fontWeight=FontWeight.SemiBold),
    bodyLarge=TextStyle(fontSize=17.sp,lineHeight=28.sp),
    bodyMedium=TextStyle(fontSize=15.sp,lineHeight=24.sp),
    labelLarge=TextStyle(fontSize=15.sp,lineHeight=21.sp,fontWeight=FontWeight.Medium)
)
private fun palette(dark:Boolean):ColorScheme {
    val paper=if(dark)Color(0xff0c1627) else Color(0xfff3f7fc)
    val panel=if(dark)Color(0xff15243b) else Color.White
    val wash=if(dark)Color(0xff1d304b) else Color(0xffedf3fa)
    val ink=if(dark)Color(0xffedf4ff) else Color(0xff102846)
    val muted=if(dark)Color(0xffafc2de) else Color(0xff52667e)
    val border=if(dark)Color(0xff2b415d) else Color(0xffdeE7f2)
    val accent=if(dark)Color(0xff99beff) else Color(0xff3159ce)
    val soft=if(dark)Color(0xff203e6b) else Color(0xffe5efff)
    val onAccent=if(dark)Color(0xff092350) else Color.White
    val base=if(dark)darkColorScheme() else lightColorScheme()
    return base.copy(primary=accent,onPrimary=onAccent,primaryContainer=soft,onPrimaryContainer=accent,
        secondary=accent,onSecondary=onAccent,secondaryContainer=soft,onSecondaryContainer=accent,
        background=paper,onBackground=ink,surface=panel,onSurface=ink,surfaceVariant=wash,onSurfaceVariant=muted,
        surfaceContainer=panel,surfaceContainerLow=panel,surfaceContainerHigh=panel,surfaceContainerHighest=wash,
        surfaceBright=panel,surfaceTint=Color.Transparent,outline=muted,outlineVariant=border,
        error=if(dark)Color(0xffffa7aa)else Color(0xffbd273f))
}

@Composable
internal fun StudyTheme(dark: Boolean, pack: FontPack?, spacing: Int, content: @Composable () -> Unit) {
    val scheme = remember(dark) { palette(dark) }
    val type = remember(pack) { studyType.withStudyFont(pack) }
    MaterialTheme(colorScheme = scheme, typography = type) {
        CompositionLocalProvider(
            LocalSpacing provides spacing,
            LocalNight provides dark,
            LocalContentColor provides scheme.onBackground,
            LocalPack provides pack,
            content = content
        )
    }
}
