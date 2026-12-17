package com.pawbytes.tracker.ui.screens

import android.content.Context
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.pawbytes.tracker.R
import com.pawbytes.tracker.data.AppUsage
import com.pawbytes.tracker.data.UsageRange
import com.pawbytes.tracker.ui.UiState
import com.pawbytes.tracker.ui.components.FurCard
import com.pawbytes.tracker.ui.components.ScreenHeader
import com.pawbytes.tracker.util.Permissions
import com.pawbytes.tracker.util.SizeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val FIRST_PAGE = 25

@Composable
fun AppsScreen(state: UiState, onSelectRange: (UsageRange) -> Unit) {
    val context = LocalContext.current
    val fmt = remember(state.settings) { state.settings.formatter }
    val apps = state.apps
    var showAll by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { ScreenHeader("Hungry Critters", "Which apps gobbled up your data") }

        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UsageRange.entries.forEach { r ->
                    FilterChip(selected = state.appRange == r, onClick = { onSelectRange(r) }, label = { Text(r.label) })
                }
            }
        }

        when {
            !state.perms.usageAccess -> item {
                FurCard(container = MaterialTheme.colorScheme.tertiaryContainer) {
                    Text(
                        "Android only shares per-app numbers with apps that have Usage access. " +
                            "Grant it and ${state.settings.name} will show which apps ate the most Wi-Fi and mobile data.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(onClick = { Permissions.openUsageAccessSettings(context) }) { Text("Grant Usage access") }
                }
            }
            apps == null && state.appsLoading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            apps.isNullOrEmpty() -> item {
                FurCard {
                    Text("*sniff sniff* No app has nibbled any data in this range yet.", style = MaterialTheme.typography.bodyLarge)
                }
            }
            else -> {
                val top = apps.first().total.coerceAtLeast(1L)
                item { Podium(apps.take(3), fmt) }
                val rows = if (showAll) apps else apps.take(FIRST_PAGE)
                items(rows, key = { "${it.uid}:${it.packageName}:${it.label}" }) { app -> AppRow(app, top, fmt) }
                if (apps.size > FIRST_PAGE) {
                    item {
                        TextButton(onClick = { showAll = !showAll }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (showAll) "Show fewer" else "Show all ${apps.size} apps")
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Per-app numbers come straight from Android's own counters. Mobile data per app needs Android 10 or newer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

/** The three hungriest apps, with medals. */
@Composable
private fun Podium(top: List<AppUsage>, fmt: SizeFormatter) {
    if (top.isEmpty()) return
    val medals = listOf("🥇", "🥈", "🥉")
    FurCard(title = "Top nibblers", icon = painterResource(R.drawable.ic_bowl)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            top.forEachIndexed { i, app ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                ) {
                    Box {
                        AppIcon(app, 52)
                        Text(medals[i], fontSize = 18.sp, modifier = Modifier.align(Alignment.BottomEnd))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        app.label,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(fmt.format(app.total), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: AppUsage, top: Long, fmt: SizeFormatter) {
    val wifiColor = MaterialTheme.colorScheme.primary
    val mobileColor = MaterialTheme.colorScheme.secondary
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app, 40)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        app.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(fmt.format(app.total), style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    "Wi-Fi ${fmt.format(app.wifi.total)} · Mobile ${fmt.format(app.mobile.total)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                // Bar length is relative to the hungriest app; colours split Wi-Fi and mobile.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(wifiColor.copy(alpha = 0.12f)),
                ) {
                    val share = app.total.toFloat() / top
                    val wifiPart = if (app.total > 0) app.wifi.total.toFloat() / app.total else 0f
                    Row(Modifier.fillMaxWidth(share.coerceIn(0.02f, 1f)).height(7.dp).clip(CircleShape)) {
                        if (wifiPart > 0f) Box(Modifier.weight(wifiPart).fillMaxSize().background(wifiColor))
                        if (wifiPart < 1f) Box(Modifier.weight(1f - wifiPart).fillMaxSize().background(mobileColor))
                    }
                }
            }
        }
    }
}

/** An app's launcher icon, loaded off the main thread and cached; a paw for system buckets. */
@Composable
private fun AppIcon(app: AppUsage, sizeDp: Int) {
    val context = LocalContext.current
    val pkg = app.packageName
    var bitmap by remember(pkg) { mutableStateOf(AppIcons.cached(pkg)) }
    LaunchedEffect(pkg) {
        if (bitmap == null && pkg != null) bitmap = AppIcons.load(context, pkg)
    }
    val img = bitmap
    if (img != null) {
        Image(img, contentDescription = null, modifier = Modifier.size(sizeDp.dp))
    } else {
        Box(
            Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_paw),
                null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size((sizeDp * 0.55f).dp),
            )
        }
    }
}

private object AppIcons {
    private val cache = LruCache<String, ImageBitmap>(80)

    fun cached(pkg: String?): ImageBitmap? = pkg?.let { cache.get(it) }

    suspend fun load(context: Context, pkg: String): ImageBitmap? = withContext(Dispatchers.IO) {
        cache.get(pkg) ?: try {
            context.packageManager.getApplicationIcon(pkg).toBitmap(144, 144).asImageBitmap().also { cache.put(pkg, it) }
        } catch (_: Exception) {
            null
        }
    }
}
