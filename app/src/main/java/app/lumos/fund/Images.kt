package app.lumos.fund

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import androidx.core.view.WindowCompat
import kotlinx.coroutines.*

@Composable fun StudyImage(vm:StudyModel,part:PagePart,index:Int=0){
    var refresh by remember(part){mutableIntStateOf(0)}
    var failed by remember(part,refresh){mutableStateOf(false)}
    val bmp by key(part,refresh){ produceState<ImageBitmap?>(null,part,refresh){
        try{value=withContext(Dispatchers.IO){vm.library.picture(part)}}catch(e:CancellationException){throw e}
        catch(_:Exception){failed=true}
    }}
    val b=bmp
    var open by remember(part){mutableStateOf(false)}
    if(b==null)Box(Modifier.fillMaxWidth().height(65.dp),contentAlignment=Alignment.Center){
        if(failed)TextButton(onClick={refresh++}){Text("重新加载配图")} else Hint("正在读取配图…")
    }
    else {
        Image(bitmap=b,contentDescription="查看配图 "+(index+1),modifier=Modifier.fillMaxWidth()
            .aspectRatio(b.width.toFloat()/b.height).clip(RoundedCornerShape(5.dp)).clickable{open=true},contentScale=ContentScale.FillWidth)
        if(open)Dialog(onDismissRequest={open=false},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
            val view=LocalView.current
            SideEffect{
                (view.parent as? DialogWindowProvider)?.window?.let{window->
                    val system=WindowCompat.getInsetsController(window,view)
                    system.isAppearanceLightStatusBars=false
                    system.isAppearanceLightNavigationBars=false
                }
            }
            var zoom by remember{mutableFloatStateOf(1f)}
            var shift by remember{mutableStateOf(Offset.Zero)}
            Box(Modifier.fillMaxSize().background(Color(0xff112024)).safeDrawingPadding()){
                Image(bitmap=b,contentDescription="放大预览",contentScale=ContentScale.Fit,
                    modifier=Modifier.fillMaxSize().clip(RectangleShape).pointerInput(b){
                        detectTransformGestures { _,pan,delta,_->
                            zoom=(zoom*delta).coerceIn(1f,6f)
                            val fit = minOf(size.width.toFloat() / b.width, size.height.toFloat() / b.height)
                            val maxX = ((b.width * fit * zoom - size.width) / 2).coerceAtLeast(0f)
                            val maxY = ((b.height * fit * zoom - size.height) / 2).coerceAtLeast(0f)
                            shift=Offset((shift.x+pan.x).coerceIn(-maxX,maxX),(shift.y+pan.y).coerceIn(-maxY,maxY))
                        }
                    }.pointerInput(b){detectTapGestures(onDoubleTap={
                        zoom=if(zoom>1)1f else 2.7f;shift=Offset.Zero
                    })}.graphicsLayer {scaleX=zoom;scaleY=zoom;translationX=shift.x;translationY=shift.y})
                IconButton(onClick={open=false},modifier=Modifier.align(Alignment.TopEnd).padding(10.dp).background(Deep,CircleShape)){
                    Icon(Icons.Default.Close,"关闭大图",tint=Color.White)
                }
                Row(Modifier.align(Alignment.BottomCenter).padding(12.dp).clip(CircleShape).background(Deep)){
                    TextButton(onClick={zoom=1f;shift=Offset.Zero}){Text("还原",color=Color.White)}
                    TextButton(onClick={zoom=(zoom+.75f).coerceAtMost(6f)}){Text("放大",color=Color.White)}
                }
            }
        }
    }
}
