package app.lumos.fund

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.*
import androidx.compose.ui.unit.dp

/** One stroked icon family for learning, testing and recall. */
object StudyIcons {
    private fun draw(label:String, block:PathBuilder.()->Unit) =
        ImageVector.Builder(label,24.dp,24.dp,24f,24f).apply {
            path(stroke=SolidColor(Color.Black),strokeLineWidth=1.85f,
                strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round,pathBuilder=block)
        }.build()
    val book=draw("Book"){
        moveTo(12f,6f);quadTo(7f,3f,2f,4.5f);lineTo(2f,19f)
        quadTo(7f,17.5f,12f,20.5f);quadTo(17f,17.5f,22f,19f)
        lineTo(22f,4.5f);quadTo(17f,3f,12f,6f);lineTo(12f,20.5f)
    }
    val quiz=draw("Practice"){
        moveTo(5f,3f);lineTo(19f,3f);quadTo(21f,3f,21f,5f);lineTo(21f,19f)
        quadTo(21f,21f,19f,21f);lineTo(5f,21f);quadTo(3f,21f,3f,19f)
        lineTo(3f,5f);quadTo(3f,3f,5f,3f);close()
        moveTo(7f,8f);lineTo(8.3f,9.5f);lineTo(11f,6.7f)
        moveTo(14f,8f);lineTo(17f,8f)
        moveTo(7f,15f);lineTo(8.3f,16.5f);lineTo(11f,13.7f)
        moveTo(14f,15f);lineTo(17f,15f)
    }
    val review=draw("Review"){
        moveTo(3f,4f);lineTo(3f,9f);lineTo(8f,9f)
        moveTo(3.4f,9f);curveTo(6f,1f,18f,1f,20.6f,9.3f)
        curveTo(24f,20f,9.8f,26f,4f,16f)
        moveTo(12f,7.5f);lineTo(12f,12f);lineTo(15f,14f)
    }
    val timer=draw("Timer"){
        moveTo(9f,2f);lineTo(15f,2f);moveTo(12f,5f);lineTo(12f,2f)
        moveTo(18.4f,6.7f);lineTo(20f,5f);moveTo(12f,5f)
        curveTo(23.5f,5f,23.5f,22f,12f,22f);curveTo(.5f,22f,.5f,5f,12f,5f)
        moveTo(12f,13.5f);lineTo(15.5f,10f)
    }
    val cards=draw("Flashcards"){
        moveTo(8f,17f);lineTo(5.5f,17.5f);lineTo(2f,5f);lineTo(14f,2f);lineTo(14.6f,4f)
        moveTo(7f,8f);lineTo(19.5f,6f);lineTo(22f,19.5f);lineTo(9.5f,22f);close()
        moveTo(12f,12f);lineTo(17f,11f);moveTo(13f,16f);lineTo(16f,15.4f)
    }
    val graph=draw("Progress"){
        moveTo(3f,20f);lineTo(21f,20f);moveTo(5f,15f);lineTo(5f,11f)
        moveTo(11.8f,15f);lineTo(11.8f,6f);moveTo(19f,15f);lineTo(19f,3f)
    }
    val spark=draw("Explain"){
        moveTo(10f,4f);quadTo(10f,13f,2f,13f);quadTo(10f,13f,10f,22f)
        quadTo(10f,13f,18f,13f);quadTo(10f,13f,10f,4f)
        moveTo(19f,2f);lineTo(19f,8f);moveTo(16f,5f);lineTo(22f,5f)
    }
}
