package uz.shohruh.planner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun AppLogo(logoSize: Dp = 40.dp) {
    Canvas(Modifier.size(logoSize)) {
        val s = size.minDimension
        drawRoundRect(
            brush = Brush.linearGradient(listOf(Indigo, Teal), start = Offset.Zero, end = Offset(s, s)),
            cornerRadius = CornerRadius(s * 0.28f)
        )
        val path = Path().apply {
            moveTo(s * 0.26f, s * 0.52f)
            lineTo(s * 0.44f, s * 0.70f)
            lineTo(s * 0.74f, s * 0.34f)
        }
        drawPath(
            path = path,
            color = Color.White,
            style = Stroke(width = s * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
