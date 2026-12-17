package com.pawbytes.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.pawbytes.tracker.R
import com.pawbytes.tracker.ui.UiState
import com.pawbytes.tracker.ui.components.CoatPicker
import com.pawbytes.tracker.ui.components.FurCard
import com.pawbytes.tracker.ui.components.MascotBubble
import com.pawbytes.tracker.ui.components.PermissionsCard
import com.pawbytes.tracker.ui.theme.isDark

@Composable
fun OnboardingScreen(state: UiState, actions: SettingsActions, onDone: () -> Unit) {
    val s = state.settings
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text("Welcome to PawBytes!", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Your furry little data tracker",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            MascotBubble(
                s.mascot,
                "${s.mascot.sound} Hi! I'm ${s.name}. I'll keep my nose on your Wi-Fi and mobile data: " +
                    "every hour, every day, and every network you visit. Add my widget to your home screen too!",
            )
        }
        item {
            FurCard(title = "Pick your sniffing buddy", icon = painterResource(R.drawable.ic_paw)) {
                MascotPicker(s.mascot, actions.onMascot)
                Spacer(Modifier.height(12.dp))
                NameField(s.name, actions.onName, actions.onNameDone)
            }
        }
        item {
            FurCard(title = "Pick a coat", icon = painterResource(R.drawable.ic_paw)) {
                CoatPicker(s.coat, s.themeMode.isDark(), actions.onCoat)
            }
        }
        item { PermissionsCard(state.perms, s.name, actions.onPermissionsChanged) }
        item {
            Text(
                "Everything is optional and can be changed later in Settings. All data stays on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                Text("Start sniffing! 🐾", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
