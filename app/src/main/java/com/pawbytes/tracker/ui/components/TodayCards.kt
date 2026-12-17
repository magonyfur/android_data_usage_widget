package com.pawbytes.tracker.ui.components

import android.net.TrafficStats
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pawbytes.tracker.R
import com.pawbytes.tracker.data.DayUsage
import com.pawbytes.tracker.data.PlanStatus
import com.pawbytes.tracker.data.Traffic
import com.pawbytes.tracker.util.SizeFormatter
import kotlinx.coroutines.delay
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

/** Big summary card: a Wi-Fi / mobile ring with the day's total in the middle. */
@Composable
fun UsageHero(
    wifi: Traffic?,
    mobile: Traffic?,
    caption: String,
    yesterday: DayUsage?,
    fmt: SizeFormatter,
    modifier: Modifier = Modifier,
) {
    val wifiColor = MaterialTheme.colorScheme.primary
    val mobileColor = MaterialTheme.colorScheme.secondary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val w = wifi?.total ?: 0L
    val m = mobile?.total ?: 0L
    val total = w + m
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val wifiShare by animateFloatAsState(if (total > 0) w.toFloat() / total else 0f, tween(600), label = "share")

    val bg = Brush.linearGradient(
        listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.surfaceContainerLow),
    )
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(bg)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 15.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(inset, inset)
                drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                if (total > 0) {
                    val g = grow.value
                    val wifiSweep = 360f * wifiShare
                    // A small gap between the two parts when both are visible.
                    val gap = if (wifiShare in 0.01f..0.99f) 3f else 0f
                    if (wifiSweep > gap) {
                        drawArc(wifiColor, -90f + gap / 2, (wifiSweep - gap) * g, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                    }
                    val mobileSweep = 360f - wifiSweep
                    if (mobileSweep > gap) {
                        drawArc(
                            mobileColor, -90f + wifiSweep * g + gap / 2, (mobileSweep - gap) * g, false, topLeft, arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Butt),
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (wifi == null) "—" else fmt.format(total),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
                Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroLine(painterResource(R.drawable.ic_wifi), "Wi-Fi", wifi, fmt, wifiColor)
            HeroLine(painterResource(R.drawable.ic_cell), "Mobile", mobile, fmt, mobileColor)
            if (yesterday != null) {
                Text(
                    "Yesterday: ${fmt.format(yesterday.wifi.total + yesterday.mobile.total)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HeroLine(icon: Painter, label: String, t: Traffic?, fmt: SizeFormatter, color: Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(t?.let { fmt.format(it.total) } ?: "— MB", style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
        if (t != null) {
            Text(
                "↓ ${fmt.format(t.rx)}  ↑ ${fmt.format(t.tx)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Where the mobile plan stands: progress, days left and a daily budget. */
@Composable
fun PlanCard(plan: PlanStatus, fmt: SizeFormatter, mascotName: String, modifier: Modifier = Modifier) {
    val s = plan.settings
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    FurCard(modifier = modifier, title = "Mobile plan", icon = painterResource(R.drawable.ic_cell)) {
        if (s.hasCycle) {
            val pct = (plan.cycleFraction * 100).roundToInt()
            Row(verticalAlignment = Alignment.Bottom) {
                Text(fmt.format(plan.cycleUsed), style = MaterialTheme.typography.titleLarge, color = planColor(plan.cycleFraction))
                Text(" of ${fmt.format(s.cycleBytes)}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("$pct%", style = MaterialTheme.typography.titleMedium, color = planColor(plan.cycleFraction))
            }
            Spacer(Modifier.height(8.dp))
            PlanBar(plan.cycleFraction)
            Spacer(Modifier.height(8.dp))
            val tail = when {
                plan.cycleFraction >= 1f -> "$mascotName says: plan's all gone, stick to Wi-Fi dens for now!"
                else -> "About ${fmt.format(plan.dailyBudget)} a day keeps you on track."
            }
            Text(
                "Resets ${plan.cycleEnd.format(date)} · ${plan.daysLeft} day${if (plan.daysLeft == 1) "" else "s"} left. $tail",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (s.hasDaily) {
            if (s.hasCycle) Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("Today ", style = MaterialTheme.typography.bodyMedium)
                Text(fmt.format(plan.todayUsed), style = MaterialTheme.typography.titleMedium, color = planColor(plan.dailyFraction))
                Text(" of ${fmt.format(s.dailyBytes)} daily", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(8.dp))
            PlanBar(plan.dailyFraction)
        }
    }
}

@Composable
private fun planColor(fraction: Float): Color = when {
    fraction >= 1f -> MaterialTheme.colorScheme.error
    fraction >= 0.8f -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.secondary
}

@Composable
private fun PlanBar(fraction: Float) {
    val color = planColor(fraction)
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(700), label = "plan")
    Box(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .height(12.dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

/**
 * Current download / upload speed for the whole phone, measured once a second while the
 * screen is visible.
 */
@Composable
fun rememberLiveSpeed(): State<Traffic> {
    val speed = remember { mutableStateOf(Traffic.ZERO) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var lastRx = TrafficStats.getTotalRxBytes()
            var lastTx = TrafficStats.getTotalTxBytes()
            var lastT = SystemClock.elapsedRealtime()
            while (true) {
                delay(1_000)
                val rx = TrafficStats.getTotalRxBytes()
                val tx = TrafficStats.getTotalTxBytes()
                val t = SystemClock.elapsedRealtime()
                val dt = (t - lastT).coerceAtLeast(1)
                if (rx >= lastRx && tx >= lastTx) {
                    speed.value = Traffic((rx - lastRx) * 1000 / dt, (tx - lastTx) * 1000 / dt)
                }
                lastRx = rx
                lastTx = tx
                lastT = t
            }
        }
    }
    return speed
}
