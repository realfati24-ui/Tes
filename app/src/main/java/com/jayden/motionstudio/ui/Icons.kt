package com.jayden.motionstudio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Ic { Back, Right, Undo, Redo, Close, Star, StarOutline, Share, Save, Eye, Trash, Up, Down, Copy, Power, Dice, Plus, Search, Spark, Image, Reset, Book }

/** Ikon vektor digambar manual (tanpa dependensi material-icons). Grid 24x24. */
@Composable
fun Icon24(ic: Ic, modifier: Modifier = Modifier, tint: Color = C.TextHi, size: Dp = 22.dp) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val sw = 2f * u
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(tint, o(x1, y1), o(x2, y2), sw, StrokeCap.Round)
        fun poly(vararg p: Float) {
            val path = Path(); path.moveTo(p[0] * u, p[1] * u)
            var i = 2
            while (i + 1 < p.size) { path.lineTo(p[i] * u, p[i + 1] * u); i += 2 }
            drawPath(path, tint, style = st)
        }
        fun polyFill(vararg p: Float) {
            val path = Path(); path.moveTo(p[0] * u, p[1] * u)
            var i = 2
            while (i + 1 < p.size) { path.lineTo(p[i] * u, p[i + 1] * u); i += 2 }
            path.close(); drawPath(path, tint)
        }
        fun starPts(): FloatArray {
            val a = FloatArray(20)
            for (k in 0 until 10) {
                val r = if (k % 2 == 0) 9.5f else 4.2f
                val ang = (-Math.PI / 2 + k * Math.PI / 5).toFloat()
                a[k * 2] = 12f + r * kotlin.math.cos(ang); a[k * 2 + 1] = 12.5f + r * kotlin.math.sin(ang)
            }
            return a
        }
        when (ic) {
            Ic.Back -> poly(15f, 5f, 8f, 12f, 15f, 19f)
            Ic.Right -> poly(9f, 5f, 16f, 12f, 9f, 19f)
            Ic.Undo -> {
                poly(8f, 5.5f, 3.5f, 10f, 8f, 14.5f)
                val p = Path(); p.moveTo(4f * u, 10f * u); p.lineTo(14f * u, 10f * u); p.quadraticBezierTo(20f * u, 10f * u, 20f * u, 16f * u)
                drawPath(p, tint, style = st)
            }
            Ic.Redo -> {
                poly(16f, 5.5f, 20.5f, 10f, 16f, 14.5f)
                val p = Path(); p.moveTo(20f * u, 10f * u); p.lineTo(10f * u, 10f * u); p.quadraticBezierTo(4f * u, 10f * u, 4f * u, 16f * u)
                drawPath(p, tint, style = st)
            }
            Ic.Close -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
            Ic.Star -> polyFill(*starPts())
            Ic.StarOutline -> poly(*starPts(), starPts()[0], starPts()[1])
            Ic.Share -> {
                drawCircle(tint, 2.7f * u, o(6f, 12f)); drawCircle(tint, 2.7f * u, o(18f, 6f)); drawCircle(tint, 2.7f * u, o(18f, 18f))
                line(8.3f, 10.8f, 15.7f, 7.2f); line(8.3f, 13.2f, 15.7f, 16.8f)
            }
            Ic.Save -> { line(12f, 4f, 12f, 15f); poly(7f, 10.5f, 12f, 15.5f, 17f, 10.5f); line(5f, 20f, 19f, 20f) }
            Ic.Eye -> {
                drawOval(tint, o(2.5f, 7f), Size(19f * u, 10f * u), style = st)
                drawCircle(tint, 2.8f * u, o(12f, 12f))
            }
            Ic.Trash -> { poly(6f, 8f, 7f, 20f, 17f, 20f, 18f, 8f); line(4f, 6f, 20f, 6f); poly(9f, 6f, 9f, 4f, 15f, 4f, 15f, 6f) }
            Ic.Up -> poly(6f, 15f, 12f, 9f, 18f, 15f)
            Ic.Down -> poly(6f, 9f, 12f, 15f, 18f, 9f)
            Ic.Copy -> {
                drawRoundRect(tint, o(8f, 8f), Size(12f * u, 12f * u), CornerRadius(2.5f * u), style = st)
                poly(16f, 5f, 16f, 4f, 5f, 4f, 4f, 5f, 4f, 16f, 5f, 16f, 8f, 16f)
            }
            Ic.Power -> {
                drawArc(tint, -60f, 300f, false, o(5f, 5f), Size(14f * u, 14f * u), style = st)
                line(12f, 3f, 12f, 12f)
            }
            Ic.Dice -> {
                drawRoundRect(tint, o(4f, 4f), Size(16f * u, 16f * u), CornerRadius(3.5f * u), style = st)
                drawCircle(tint, 1.5f * u, o(9f, 9f)); drawCircle(tint, 1.5f * u, o(15f, 15f)); drawCircle(tint, 1.5f * u, o(12f, 12f))
            }
            Ic.Plus -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
            Ic.Search -> { drawCircle(tint, 6f * u, o(10.5f, 10.5f), style = st); line(15f, 15f, 20f, 20f) }
            Ic.Spark -> polyFill(12f, 3f, 14f, 10f, 21f, 12f, 14f, 14f, 12f, 21f, 10f, 14f, 3f, 12f, 10f, 10f)
            Ic.Image -> {
                drawRoundRect(tint, o(3f, 5f), Size(18f * u, 14f * u), CornerRadius(3f * u), style = st)
                drawCircle(tint, 1.7f * u, o(8.5f, 10f)); poly(4f, 18f, 10f, 12.5f, 14f, 16f, 17f, 13.5f, 20f, 17f)
            }
            Ic.Reset -> {
                drawArc(tint, 40f, 290f, false, o(5f, 5f), Size(14f * u, 14f * u), style = st)
                poly(18.5f, 3.5f, 18.7f, 8.5f, 13.8f, 8.7f)
            }
            Ic.Book -> {
                drawRoundRect(tint, o(5f, 4f), Size(14f * u, 16f * u), CornerRadius(2.5f * u), style = st)
                line(9f, 4f, 9f, 20f); line(12f, 9f, 16f, 9f); line(12f, 13f, 16f, 13f)
            }
        }
    }
}
