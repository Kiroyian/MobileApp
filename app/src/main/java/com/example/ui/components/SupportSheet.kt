package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.BudgetNotificationHelper
import com.example.ui.theme.MoneySmallStyle

private data class TroubleshootingItem(
    val id: String,
    val icon: ImageVector,
    val title: String,
    val steps: List<String>,
    val actionLabel: String? = null,
    val onAction: ((Context) -> Unit)? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportSheet(
    userEmail: String,
    syncStatusLabel: String,
    onFeedbackMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val supportEmail = stringResource(R.string.support_email)
    val altSupportEmail = stringResource(R.string.support_email_alt)
    val hasNotifPermission = remember(context) {
        BudgetNotificationHelper.hasNotificationPermission(context)
    }

    var issueDescription by remember { mutableStateOf("") }
    var expandedItemId by remember { mutableStateOf<String?>("scanner") }

    val diagnosticsText = remember(userEmail, syncStatusLabel, hasNotifPermission, issueDescription) {
        buildString {
            appendLine("ClearSpend Support & Diagnostics")
            appendLine("--------------------------------")
            appendLine("App version: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Sync status: $syncStatusLabel")
            appendLine("Notifications: ${if (hasNotifPermission) "Allowed" else "Blocked / Off"}")
            if (userEmail.isNotBlank()) {
                appendLine("Account: $userEmail")
            }
            if (issueDescription.isNotBlank()) {
                appendLine()
                appendLine("Issue description:")
                appendLine(issueDescription.trim())
            }
        }
    }

    val troubleshootingItems = remember {
        listOf(
            TroubleshootingItem(
                id = "scanner",
                icon = Icons.Rounded.DocumentScanner,
                title = "Receipt scanner isn't reading details",
                steps = listOf(
                    "Place the receipt flat under bright, even lighting without harsh shadows.",
                    "Make sure the store name, date, and final total fit inside the frame.",
                    "If a camera shot is blurry, tap Pick photo to upload a sharper screenshot or image.",
                    "Verify you are online — scanning requires an active internet connection."
                )
            ),
            TroubleshootingItem(
                id = "alerts",
                icon = Icons.Rounded.NotificationsActive,
                title = "Budget alerts aren't appearing",
                steps = listOf(
                    "Confirm Budget alerts is toggled on inside Settings and on each target card.",
                    "Ensure Android notification permission is allowed for ClearSpend.",
                    "Alerts fire when an expense crosses your warning threshold or exceeds 100%."
                ),
                actionLabel = "Open notification settings",
                onAction = { ctx -> openAppNotificationSettings(ctx, onFeedbackMessage) }
            ),
            TroubleshootingItem(
                id = "sync",
                icon = Icons.Rounded.CloudSync,
                title = "Sign-in or cloud sync problems",
                steps = listOf(
                    "Check your Wi-Fi or mobile data connection.",
                    "If balances look stale, sign out from Settings and sign back in with Google.",
                    "Make sure your device date and time are set to automatic."
                )
            ),
            TroubleshootingItem(
                id = "export",
                icon = Icons.Rounded.FileDownload,
                title = "CSV export or sharing issues",
                steps = listOf(
                    "On the Activity tab, try Save file to store the CSV directly to Downloads or Drive.",
                    "Use Summary on Analytics to share a plain-text breakdown if no spreadsheet app is installed."
                )
            )
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SupportAgent,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.support_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Quick fixes or contact our team",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close)
                    )
                }
            }

            // Contact Support Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Reach out for help",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    OutlinedTextField(
                        value = issueDescription,
                        onValueChange = { issueDescription = it.take(500) },
                        placeholder = { Text("Describe what happened (optional)") },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_issue_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                launchSupportEmail(
                                    context = context,
                                    supportEmail = supportEmail,
                                    subject = "ClearSpend Support (v${BuildConfig.VERSION_NAME})",
                                    body = diagnosticsText,
                                    onError = onFeedbackMessage
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("support_email_button")
                        ) {
                            Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Email us")
                        }
                        OutlinedButton(
                            onClick = {
                                shareTextReport(context, diagnosticsText, onFeedbackMessage)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("support_share_report_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share report")
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Support emails",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f)
                    )
                    SupportEmailRow(
                        label = "Primary",
                        email = supportEmail,
                        onEmail = {
                            launchSupportEmail(
                                context = context,
                                supportEmail = supportEmail,
                                subject = "ClearSpend Support (v${BuildConfig.VERSION_NAME})",
                                body = diagnosticsText,
                                onError = onFeedbackMessage
                            )
                        },
                        onCopy = {
                            copyToClipboard(context, "Support email", supportEmail)
                            onFeedbackMessage("Support email copied")
                        },
                        testTagPrefix = "primary_support"
                    )
                    SupportEmailRow(
                        label = "Alternative",
                        email = altSupportEmail,
                        onEmail = {
                            launchSupportEmail(
                                context = context,
                                supportEmail = altSupportEmail,
                                subject = "ClearSpend Support (v${BuildConfig.VERSION_NAME})",
                                body = diagnosticsText,
                                onError = onFeedbackMessage
                            )
                        },
                        onCopy = {
                            copyToClipboard(context, "Alternative support email", altSupportEmail)
                            onFeedbackMessage("Alternative email copied")
                        },
                        testTagPrefix = "alt_support"
                    )
                }
            }

            // Troubleshooting Accordion
            Text(
                text = "Troubleshooting guide",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 2.dp)
            )

            troubleshootingItems.forEach { item ->
                val expanded = expandedItemId == item.id
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { expandedItemId = if (expanded) null else item.id }
                        .testTag("troubleshoot_${item.id}")
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (expanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = expanded) {
                            Column(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item.steps.forEachIndexed { index, step ->
                                    Text(
                                        text = "${index + 1}. $step",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (item.actionLabel != null && item.onAction != null) {
                                    Spacer(Modifier.height(2.dp))
                                    TextButton(
                                        onClick = { item.onAction.invoke(context) },
                                        modifier = Modifier.testTag("troubleshoot_action_${item.id}")
                                    ) {
                                        Text(item.actionLabel)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Diagnostics Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.BugReport,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Device diagnostics",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = {
                                copyToClipboard(context, "ClearSpend diagnostics", diagnosticsText)
                                onFeedbackMessage("Diagnostics copied")
                            },
                            modifier = Modifier.testTag("copy_diagnostics_button")
                        ) {
                            Text("Copy")
                        }
                    }
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} · ${Build.MODEL}",
                        style = MoneySmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Sync: $syncStatusLabel · Alerts: ${if (hasNotifPermission) "Allowed" else "Blocked"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun launchSupportEmail(
    context: Context,
    supportEmail: String,
    subject: String,
    body: String,
    onError: (String) -> Unit
) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$supportEmail")
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Contact Support"))
    } catch (_: ActivityNotFoundException) {
        onError("No email app found — use Copy or Share report instead.")
    } catch (_: Exception) {
        onError("Unable to open email app — use Copy or Share report instead.")
    }
}

private fun shareTextReport(
    context: Context,
    report: String,
    onError: (String) -> Unit
) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "ClearSpend Diagnostic Report")
        putExtra(Intent.EXTRA_TEXT, report)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Share Diagnostic Report"))
    } catch (_: Exception) {
        onError("Unable to open share sheet.")
    }
}

private fun openAppNotificationSettings(
    context: Context,
    onError: (String) -> Unit
) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        onError("Open Android Settings → Apps → ClearSpend → Notifications.")
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
private fun SupportEmailRow(
    label: String,
    email: String,
    onEmail: () -> Unit,
    onCopy: () -> Unit,
    testTagPrefix: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onEmail)
            .padding(start = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
            )
            Text(
                text = email,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onEmail,
                modifier = Modifier.testTag("${testTagPrefix}_email_icon")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Email,
                    contentDescription = "Email $email",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier.testTag("${testTagPrefix}_copy_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy $email",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

