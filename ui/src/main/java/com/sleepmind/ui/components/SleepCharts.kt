package com.sleepmind.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sleepmind.analytics.ScreenSleepScatterPoint
import com.sleepmind.core.model.SleepSession
import com.sleepmind.core.model.SleepStageType
import com.sleepmind.core.util.TimeUtils
import com.sleepmind.ui.theme.SleepMindColors
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.max

@Composable
fun SleepScoreGauge(
    score: Int,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier = modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(116.dp)) {
            val stroke = 11.dp.toPx()
            drawArc(
                color = track,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(primary, tertiary, primary)),
                startAngle = 135f,
                sweepAngle = 270f * (score.coerceIn(0, 100) / 100f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Sleep Score",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SleepTimelineBar(
    session: SleepSession,
    zoneId: ZoneId = ZoneId.systemDefault(),
    modifier: Modifier = Modifier
) {
    var tooltip by remember(session.id) { mutableStateOf<String?>(null) }
    val totalSpan = (session.wakeUpEpochMs - session.bedtimeEpochMs).coerceAtLeast(60_000L).toFloat()
    val onsetFrac = ((session.estimatedSleepOnsetEpochMs - session.bedtimeEpochMs) / totalSpan).coerceIn(0f, 0.4f)

    Column(modifier = modifier.fillMaxWidth()) {
        tooltip?.let { tip ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Text(
                    text = tip,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .pointerInput(session.id) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width).coerceIn(0f, 1f)
                        val tappedMs = session.bedtimeEpochMs + (totalSpan * frac).toLong()
                        val nearestIntr = session.interruptions.minByOrNull { abs(it.timestampEpochMs - tappedMs) }
                        tooltip = if (nearestIntr != null && abs(nearestIntr.timestampEpochMs - tappedMs) < 20 * 60_000L) {
                            "Interruption at ${TimeUtils.formatClockTime(nearestIntr.timestampEpochMs, zoneId)} (${(nearestIntr.durationMs / 60_000L).coerceAtLeast(1)}m, ${nearestIntr.classification.name.lowercase().replace('_', ' ')})"
                        } else {
                            "Around ${TimeUtils.formatClockTime(tappedMs, zoneId)} — ${if (frac < onsetFrac) "Estimated wind-down/onset" else "Estimated sleep window"}"
                        }
                    }
                }
        ) {
            val h = size.height
            val w = size.width
            // Background bed bar
            drawRoundRect(
                color = Color(0xFF283354),
                topLeft = Offset(0f, h * 0.2f),
                size = Size(w, h * 0.6f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            if (session.stages.isNotEmpty()) {
                // Render genuine external sleep stages
                for (st in session.stages) {
                    val sFrac = ((st.startEpochMs - session.bedtimeEpochMs) / totalSpan).coerceIn(0f, 1f)
                    val eFrac = ((st.endEpochMs - session.bedtimeEpochMs) / totalSpan).coerceIn(sFrac, 1f)
                    val stageColor = when (st.stageType) {
                        SleepStageType.DEEP -> Color(0xFF6366F1)
                        SleepStageType.REM -> SleepMindColors.SubtleCyan
                        SleepStageType.LIGHT, SleepStageType.SLEEPING -> SleepMindColors.MutedBlue
                        SleepStageType.AWAKE, SleepStageType.OUT_OF_BED -> SleepMindColors.SoftAmber
                        else -> SleepMindColors.SoftLavender
                    }
                    drawRect(
                        color = stageColor,
                        topLeft = Offset(w * sFrac, h * 0.2f),
                        size = Size((w * (eFrac - sFrac)).coerceAtLeast(2f), h * 0.6f)
                    )
                }
            } else {
                // Passive estimate: onset band + continuous sleep band (never fabricating stages!)
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(SleepMindColors.SoftLavender, SleepMindColors.MutedBlue)),
                    topLeft = Offset(w * onsetFrac, h * 0.2f),
                    size = Size(w * (1f - onsetFrac), h * 0.6f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
            // Nighttime interruption markers
            for (intr in session.interruptions) {
                val frac = ((intr.timestampEpochMs - session.bedtimeEpochMs) / totalSpan).coerceIn(0.02f, 0.98f)
                drawRoundRect(
                    color = SleepMindColors.SoftAmber,
                    topLeft = Offset(w * frac - 3f, h * 0.08f),
                    size = Size(6f, h * 0.84f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(TimeUtils.formatClockTime(session.bedtimeEpochMs, zoneId), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Tap timeline to inspect", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(TimeUtils.formatClockTime(session.wakeUpEpochMs, zoneId), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun InteractiveBarChart(
    labels: List<String>,
    values: List<Float>,
    goalLineValue: Float? = null,
    unitFormatter: (Float) -> String,
    barColor: Color = SleepMindColors.SoftLavender,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(values) { mutableStateOf<Int?>(null) }
    val maxVal = max(values.maxOrNull() ?: 1f, goalLineValue ?: 1f).coerceAtLeast(1f) * 1.15f
    val outlineColor = MaterialTheme.colorScheme.outline

    Column(modifier = modifier.fillMaxWidth()) {
        selectedIdx?.let { idx ->
            if (idx in values.indices) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Text(
                        text = "${labels.getOrElse(idx) { "" }}: ${unitFormatter(values[idx])}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .pointerInput(values) {
                    detectTapGestures { offset ->
                        if (values.isNotEmpty()) {
                            val slotW = size.width.toFloat() / values.size
                            selectedIdx = (offset.x / slotW).toInt().coerceIn(0, values.lastIndex)
                        }
                    }
                }
        ) {
            if (values.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val slotW = w / values.size
            val barW = (slotW * 0.52f).coerceAtMost(36.dp.toPx())

            goalLineValue?.let { goal ->
                val y = h - (goal / maxVal) * h
                drawLine(
                    color = SleepMindColors.SubtleCyan,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }

            values.forEachIndexed { i, v ->
                val barH = ((v.coerceAtLeast(0f) / maxVal) * h).coerceAtLeast(4f)
                val x = i * slotW + (slotW - barW) / 2f
                val isSelected = selectedIdx == i
                drawRoundRect(
                    color = if (isSelected) SleepMindColors.SubtleCyan else barColor,
                    topLeft = Offset(x, h - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
            drawLine(outlineColor, Offset(0f, h), Offset(w, h), strokeWidth = 1.5f)
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            labels.forEach { lbl ->
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun InteractiveLineTrendChart(
    labels: List<String>,
    values: List<Float>,
    unitFormatter: (Float) -> String,
    lineColor: Color = SleepMindColors.MutedBlue,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(values) { mutableStateOf<Int?>(null) }
    val minV = (values.minOrNull() ?: 0f) * 0.85f
    val maxV = (values.maxOrNull() ?: 10f).coerceAtLeast(minV + 1f) * 1.1f

    Column(modifier = modifier.fillMaxWidth()) {
        selectedIdx?.let { idx ->
            if (idx in values.indices) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Text(
                        text = "${labels.getOrElse(idx) { "" }}: ${unitFormatter(values[idx])}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(values) {
                    detectTapGestures { offset ->
                        if (values.size >= 2) {
                            val step = size.width.toFloat() / (values.size - 1)
                            selectedIdx = (offset.x / step).toInt().coerceIn(0, values.lastIndex)
                        } else if (values.size == 1) {
                            selectedIdx = 0
                        }
                    }
                }
        ) {
            if (values.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val stepX = if (values.size > 1) w / (values.size - 1) else w / 2f
            val path = Path()
            val points = values.mapIndexed { i, v ->
                val x = if (values.size > 1) i * stepX else w / 2f
                val y = h - ((v - minV) / (maxV - minV)).coerceIn(0f, 1f) * (h - 16f) - 8f
                Offset(x, y)
            }
            points.forEachIndexed { i, pt ->
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }
            drawPath(path, color = lineColor, style = Stroke(width = 5f, cap = StrokeCap.Round))
            points.forEachIndexed { i, pt ->
                drawCircle(
                    color = if (selectedIdx == i) SleepMindColors.SubtleCyan else lineColor,
                    radius = if (selectedIdx == i) 8f else 5f,
                    center = pt
                )
            }
        }
    }
}

@Composable
fun ScreenVsSleepScatterChart(
    points: List<ScreenSleepScatterPoint>,
    modifier: Modifier = Modifier
) {
    var selectedPoint by remember(points) { mutableStateOf<ScreenSleepScatterPoint?>(null) }
    val outline = MaterialTheme.colorScheme.outline

    Column(modifier = modifier.fillMaxWidth()) {
        selectedPoint?.let { pt ->
            val clockMin = (18 * 60 + pt.lastPhoneMinutesAfter18h.toInt()) % 1440
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Text(
                    text = "${pt.dateIso}: Last phone ${TimeUtils.formatMinuteOfDay(clockMin)} → ${"%.1f".format(pt.sleepDurationHours)}h sleep",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isEmpty()) return@detectTapGestures
                        val minX = 180f // 21:00
                        val maxX = 540f // 03:00
                        val minY = 3f
                        val maxY = 10.5f
                        selectedPoint = points.minByOrNull { pt ->
                            val px = ((pt.lastPhoneMinutesAfter18h - minX) / (maxX - minX)).coerceIn(0f, 1f) * size.width
                            val py = size.height - ((pt.sleepDurationHours - minY) / (maxY - minY)).coerceIn(0f, 1f) * size.height
                            (px - offset.x) * (px - offset.x) + (py - offset.y) * (py - offset.y)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            // Axes
            drawLine(outline, Offset(0f, h), Offset(w, h), strokeWidth = 1.5f)
            drawLine(outline, Offset(0f, 0f), Offset(0f, h), strokeWidth = 1.5f)
            // Midnight reference line (360 min after 18:00)
            val midnightX = ((360f - 180f) / (540f - 180f)) * w
            drawLine(
                color = SleepMindColors.SoftAmber.copy(alpha = 0.5f),
                start = Offset(midnightX, 0f),
                end = Offset(midnightX, h),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
            )
            for (pt in points) {
                val x = ((pt.lastPhoneMinutesAfter18h - 180f) / 360f).coerceIn(0.03f, 0.97f) * w
                val y = h - ((pt.sleepDurationHours - 3f) / 7.5f).coerceIn(0.05f, 0.95f) * h
                val isSel = selectedPoint?.dateIso == pt.dateIso
                drawCircle(
                    color = if (isSel) SleepMindColors.SoftAmber else SleepMindColors.SubtleCyan,
                    radius = if (isSel) 10f else 7f,
                    center = Offset(x, y)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("9:00 PM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Midnight (dashed)", style = MaterialTheme.typography.labelSmall, color = SleepMindColors.SoftAmber)
            Text("3:00 AM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
