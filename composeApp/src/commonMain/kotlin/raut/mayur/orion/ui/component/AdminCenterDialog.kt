package raut.mayur.orion.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import okio.ByteString.Companion.encodeUtf8
import raut.mayur.domain.manager.DataStoreManager
import raut.mayur.orion.BuildKonfig
import raut.mayur.orion.expect.openUrl
import raut.mayur.orion.getPlatform
import raut.mayur.orion.ui.theme.typo
import raut.mayur.orion.utils.OrionUserStats
import raut.mayur.orion.utils.VersionManager

private const val ADMIN_CREDENTIAL_HASH =
    "47dad3bfda1017507c7b459c4b6fbfd1b36de0b9fa6afb7df47c15446324db9d"

@Composable
fun AdminCenterDialog(
    isUnlocked: Boolean,
    onUnlockSuccess: () -> Unit,
    onLock: () -> Unit,
    onDismiss: () -> Unit,
    accountCount: Int,
    localTrackingEnabled: Boolean,
    shareUsageStatsEnabled: Boolean,
    cacheSummary: String,
    statsWorkerUrl: String,
    statsAdminSecret: String,
    userStats: OrionUserStats?,
    userStatsLoading: Boolean,
    userStatsError: String?,
    onSaveAndRefreshStats: (workerUrl: String, adminSecret: String) -> Unit,
    onRefreshStats: () -> Unit,
    remoteAppIcon: String,
    remoteAppIconLoading: Boolean,
    remoteAppIconStatus: String?,
    onUpdateRemoteAppIcon: (String) -> Unit,
    onOpenAppLogs: () -> Unit,
    onCheckUpdate: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var workerUrlInput by remember(statsWorkerUrl) { mutableStateOf(statsWorkerUrl) }
    var adminSecretInput by remember(statsAdminSecret) { mutableStateOf(statsAdminSecret) }

    LaunchedEffect(isUnlocked) {
        if (isUnlocked && statsWorkerUrl.isNotBlank() && statsAdminSecret.isNotBlank()) {
            onRefreshStats()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isUnlocked) "ORiON Admin Center" else "Admin Verification",
                style = typo().titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            if (!isUnlocked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Enter administrator credentials to unlock diagnostic and management controls.",
                        style = typo().bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorText = null
                        },
                        label = { Text("Admin Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorText = null
                        },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    errorText?.let { err ->
                        Text(
                            text = err,
                            style = typo().bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            } else {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Live Users (Cloudflare)",
                                style = typo().labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (userStatsLoading) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else if (userStats != null) {
                                AdminInfoRow("Total Users", userStats.totalUsers.toString())
                                AdminInfoRow("Active (24h)", userStats.active24h.toString())
                                AdminInfoRow("Active (7d)", userStats.active7d.toString())
                            } else {
                                Text(
                                    text = userStatsError ?: "Configure Worker URL & Admin Secret below to load live user counts.",
                                    style = typo().bodySmall,
                                    color = if (userStatsError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedTextField(
                                value = workerUrlInput,
                                onValueChange = { workerUrlInput = it },
                                label = { Text("Worker URL") },
                                placeholder = { Text("https://orion-stats-worker....workers.dev") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                value = adminSecretInput,
                                onValueChange = { adminSecretInput = it },
                                label = { Text("Admin Secret") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedButton(
                                onClick = { onSaveAndRefreshStats(workerUrlInput, adminSecretInput) },
                                enabled = !userStatsLoading,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (userStats == null) "Connect & Fetch Users" else "Refresh User Count")
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Build & System",
                                style = typo().labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            AdminInfoRow("App", "ORiON v${VersionManager.getVersionName()}")
                            AdminInfoRow("Version Code", BuildKonfig.versionCode.toString())
                            AdminInfoRow("Platform", getPlatform().osName())
                            AdminInfoRow("Signed Accounts", accountCount.toString())
                            AdminInfoRow("Local Tracking", if (localTrackingEnabled) "ON" else "OFF")
                            AdminInfoRow("Usage Stats", if (shareUsageStatsEnabled) "ON" else "OFF")
                            AdminInfoRow("Cache", cacheSummary)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Event App Icon (Remote)",
                                style = typo().labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Changes the launcher icon for all users on next app open without an update.",
                                style = typo().bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    DataStoreManager.APP_ICON_CHRISTMAS to "Christmas",
                                    DataStoreManager.APP_ICON_DEFAULT to "Default",
                                    DataStoreManager.APP_ICON_DARK_GOLD to "Dark Gold",
                                    DataStoreManager.APP_ICON_PURPLE to "Purple",
                                    DataStoreManager.APP_ICON_NAVY to "Navy",
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = remoteAppIcon == key,
                                        onClick = { onUpdateRemoteAppIcon(key) },
                                        enabled = !remoteAppIconLoading,
                                        label = { Text(label) },
                                    )
                                }
                            }
                            remoteAppIconStatus?.let { status ->
                                Text(
                                    text = status,
                                    style = typo().bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Admin Actions",
                        style = typo().labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    Button(
                        onClick = {
                            onDismiss()
                            onOpenAppLogs()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("View App & Error Logs")
                    }

                    OutlinedButton(
                        onClick = {
                            onCheckUpdate()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Check for App Update")
                    }

                    OutlinedButton(
                        onClick = {
                            openUrl("https://github.com/Mayurraut3231/ORiON/releases")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Open GitHub Releases")
                    }

                    OutlinedButton(
                        onClick = {
                            openUrl("https://github.com/Mayurraut3231/ORiON/blob/main/announcements.json")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Manage Announcements JSON")
                    }
                }
            }
        },
        confirmButton = {
            if (!isUnlocked) {
                Button(
                    onClick = {
                        val candidateHash = "${email.trim().lowercase()}|$password".encodeUtf8().sha256().hex()
                        if (candidateHash == ADMIN_CREDENTIAL_HASH) {
                            errorText = null
                            password = ""
                            onUnlockSuccess()
                        } else {
                            errorText = "Invalid email or password"
                        }
                    },
                ) {
                    Text("Unlock")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
        dismissButton = {
            if (!isUnlocked) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            } else {
                TextButton(
                    onClick = {
                        onLock()
                        onDismiss()
                    },
                ) {
                    Text("Lock")
                }
            }
        },
    )
}

@Composable
private fun AdminInfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = typo().bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = value,
            style = typo().bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
