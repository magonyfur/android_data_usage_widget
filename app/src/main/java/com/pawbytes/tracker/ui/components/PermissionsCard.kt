package com.pawbytes.tracker.ui.components

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.pawbytes.tracker.R
import com.pawbytes.tracker.util.PermState
import com.pawbytes.tracker.util.Permissions

/**
 * Checklist of what PawBytes can be granted. [onChanged] runs after any permission dialog so the
 * caller can re-read the state (settings pages are picked up on resume).
 */
@Composable
fun PermissionsCard(
    perms: PermState,
    mascotName: String,
    onChanged: () -> Unit,
    modifier: Modifier = Modifier,
    showGranted: Boolean = true,
) {
    val context = LocalContext.current
    // When Android answers "denied" instantly it showed nothing (the user said "don't ask again"),
    // so send them to the app's settings page instead of leaving the button dead.
    val askedAt = remember { mutableLongStateOf(0L) }
    fun autoDenied() = SystemClock.elapsedRealtime() - askedAt.longValue < 400
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.none { it } && autoDenied()) Permissions.openAppSettings(context)
        onChanged()
    }
    val backgroundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted && autoDenied()) Permissions.openAppSettings(context)
        onChanged()
    }

    FurCard(modifier = modifier, title = "Help $mascotName sniff better", icon = painterResource(R.drawable.ic_paw)) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PermissionRow(
                title = "Usage access",
                body = "Exact Wi-Fi & mobile totals straight from Android, including days before you installed PawBytes.",
                granted = perms.usageAccess,
                action = "Grant",
                showGranted = showGranted,
            ) { Permissions.openUsageAccessSettings(context) }

            PermissionRow(
                title = "Wi-Fi names (location)",
                body = "Android only tells apps the Wi-Fi name if they have location access. PawBytes never reads or stores where you are.",
                granted = perms.fineLocation,
                action = "Allow",
                showGranted = showGranted,
            ) {
                askedAt.longValue = SystemClock.elapsedRealtime()
                locationLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && perms.fineLocation) {
                PermissionRow(
                    title = "Wi-Fi names in the background",
                    body = "Choose \"Allow all the time\" so $mascotName can label networks while the app is closed.",
                    granted = perms.backgroundLocation,
                    action = "Allow all the time",
                    showGranted = showGranted,
                ) {
                askedAt.longValue = SystemClock.elapsedRealtime()
                backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
            }

            if (perms.fineLocation && !perms.locationServicesOn) {
                PermissionRow(
                    title = "Location is switched off",
                    body = "With Location off, Android hides Wi-Fi names from every app.",
                    granted = false,
                    action = "Turn on",
                    showGranted = showGranted,
                ) { Permissions.openLocationSettings(context) }
            }

            PermissionRow(
                title = "Unrestricted battery (optional)",
                body = "Keeps the hourly sniffing on schedule when the phone is dozing.",
                granted = perms.batteryUnrestricted,
                action = "Open",
                showGranted = showGranted,
            ) { Permissions.openBatterySettings(context) }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    body: String,
    granted: Boolean,
    action: String,
    showGranted: Boolean,
    onClick: () -> Unit,
) {
    if (granted && !showGranted) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        if (granted) {
            Icon(
                Icons.Filled.CheckCircle,
                contentDescription = "Granted",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp).padding(2.dp),
            )
        } else {
            FilledTonalButton(onClick = onClick) { Text(action) }
        }
    }
}
