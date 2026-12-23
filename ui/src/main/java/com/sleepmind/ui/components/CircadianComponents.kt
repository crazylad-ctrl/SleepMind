package com.sleepmind.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.sleepmind.analytics.CircadianAndRegularityEngine
import com.sleepmind.analytics.CircadianAndRegularityEngine.NightWindow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Swiss-horological 24-hour polar sleep dial rendering concentric sleep arcs
 * for the last 7 nights plus radial MSW (workday) and MSF (free-day) midpoints.
 */
@Composable
fun PolarSleepDial(
    nights: List<NightWindow>,
    mctq: CircadianAndRegularityEngine.MctqResult,
    modifier: Modifier = Modifier
) {
    val hairline = MaterialTheme.colorScheme.outline
    val workColor = MaterialTheme.colorScheme.primary
    val freeColor = MaterialTheme.colorScheme.secondary
    val centerInk = MaterialTheme.colorScheme.onBackground
    val last7 = nights.takeLast(7)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .border(1.dp, hairline, RoundedCornerShape(8.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(240.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension / 2f - 12.dp.toPx()

            drawCircle(color = hairline, radius = outerR, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))

            // 8 horological ticks (00, 03, 06, 09, 12, 15, 18, 21)
            for (h in 0 until 24 step 3) {
                val rad = Math.toRadians((h / 24.0) * 360.0 - 90.0)
                val p1 = Offset(cx + (outerR - 6.dp.toPx()) * cos(rad).toFloat(), cy + (outerR - 6.dp.toPx()) * sin(rad).toFloat())
                val p2 = Offset(cx + outerR * cos(rad).toFloat(), cy + outerR * sin(rad).toFloat())
                drawLine(color = hairline, start = p1, end = p2, strokeWidth = 1.2.dp.toPx())
            }

            // Concentric 7-night arcs
            val step = (outerR - 36.dp.toPx()) / last7.size.coerceAtLeast(1)
            last7.forEachIndexed { idx, night ->
                val r = 34.dp.toPx() + idx * step
                drawCircle(color = hairline.copy(alpha = 0.55f), radius = r, center = Offset(cx, cy), style = Stroke(0.75.dp.toPx()))

                val startHour = ((night.onsetMinFromNoon + 720) % 1440) / 60f
                val durationHours = (night.wakeMinFromNoon - night.onsetMinFromNoon) / 60f
                val startAngle = (startHour / 24f) * 360f - 90f
                val sweepAngle = (durationHours / 24f) * 360f

                drawArc(
                    color = (if (night.isFreeDay) freeColor else workColor).copy(alpha = if (idx == last7.lastIndex) 1f else 0.45f + idx * 0.08f),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Butt)
                )
            }

            // Radial MSW & MSF dashed lines
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(mctq.mswMinFromNoon to workColor, mctq.msfMinFromNoon to freeColor).forEach { (mid, col) ->
                val h = (((mid + 720.0) % 1440.0 + 1440.0) % 1440.0) / 60.0
                val rad = Math.toRadians((h / 24.0) * 360.0 - 90.0)
                drawLine(
                    color = col,
                    start = Offset(cx, cy),
                    end = Offset(cx + (outerR - 4.dp.toPx()) * cos(rad).toFloat(), cy + (outerR - 4.dp.toPx()) * sin(rad).toFloat()),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = dash
                )
            }
            drawCircle(color = centerInk, radius = 3.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

/**
 * Classic circadian 14-night actogram raster with Modified Z-Score outlier flagging.
 */
@Composable
fun ActogramRaster(
    nights: List<NightWindow>,
    modifier: Modifier = Modifier
) {
    val hairline = MaterialTheme.colorScheme.outline
    val workColor = MaterialTheme.colorScheme.primary
    val freeColor = MaterialTheme.colorScheme.secondary
    val outlierColor = MaterialTheme.colorScheme.error
    val zScores = CircadianAndRegularityEngine.modifiedZScores(nights.map { it.tstMin.toDouble() })

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
            .border(1.dp, hairline, RoundedCornerShape(8.dp))
            .padding(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("12:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("00:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("12:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = hairline)
        Spacer(Modifier.height(6.dp))

        nights.forEachIndexed { idx, night ->
            val isOutlier = abs(zScores.getOrElse(idx) { 0.0 }) > 3.5
            val barColor = when {
                isOutlier -> outlierColor
                night.isFreeDay -> freeColor
                else -> workColor
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = night.dateIso.takeLast(5),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Canvas(modifier = Modifier.weight(1f).height(10.dp)) {
                    drawLine(
                        color = hairline,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 1.dp.toPx()
                    )
                    val leftX = (night.onsetMinFromNoon / 1440f) * size.width
                    val barW = ((night.wakeMinFromNoon - night.onsetMinFromNoon) / 1440f) * size.width
                    drawRect(
                        color = barColor,
                        topLeft = Offset(leftX, 1.dp.toPx()),
                        size = Size(barW.coerceAtLeast(4f), size.height - 2.dp.toPx())
                    )
                }
            }
        }
    }
}

/**
 * Apple-Vitals-inspired personal baseline track: 2px hairline with shaded typical IQR band
 * and a crisp marker dot paired with explicit text status (never color-only).
 */
@Composable
fun BaselineRangeTrack(
    label: String,
    valueText: String,
    value: Float,
    typicalLow: Float,
    typicalHigh: Float,
    axisMin: Float,
    axisMax: Float,
    modifier: Modifier = Modifier
) {
    val status = when {
        value > typicalHigh -> "Above typical"
        value < typicalLow -> "Below typical"
        else -> "Typical"
    }
    val dotColor: Color = when {
        value > typicalHigh -> MaterialTheme.colorScheme.secondary
        value < typicalLow -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }
    val hairline = MaterialTheme.colorScheme.outline

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("$valueText · $status", style = MaterialTheme.typography.labelMedium, color = dotColor)
        }
        Spacer(Modifier.height(6.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
            val cy = size.height / 2f
            drawLine(color = hairline, start = Offset(0f, cy), end = Offset(size.width, cy), strokeWidth = 1.5.dp.toPx())
            val span = (axisMax - axisMin).coerceAtLeast(1f)
            val xLow = ((typicalLow - axisMin) / span).coerceIn(0f, 1f) * size.width
            val xHigh = ((typicalHigh - axisMin) / span).coerceIn(0f, 1f) * size.width
            drawRect(
                color = hairline.copy(alpha = 0.6f),
                topLeft = Offset(xLow, cy - 3.dp.toPx()),
                size = Size((xHigh - xLow).coerceAtLeast(4f), 6.dp.toPx())
            )
            val xVal = ((value - axisMin) / span).coerceIn(0.02f, 0.98f) * size.width
            drawCircle(color = dotColor, radius = 4.dp.toPx(), center = Offset(xVal, cy))
        }
    }
}
