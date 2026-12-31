package com.tonbiattack.museautoapprove.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tonbiattack.museautoapprove.BuildConfig
import com.tonbiattack.museautoapprove.MuseController
import com.tonbiattack.museautoapprove.R
import com.tonbiattack.museautoapprove.accessibility.OfficialAccessibilityStatus
import com.tonbiattack.museautoapprove.core.Hosts
import com.tonbiattack.museautoapprove.data.ActionRule
import com.tonbiattack.museautoapprove.data.AppSettings
import com.tonbiattack.museautoapprove.data.ApprovalMode
import com.tonbiattack.museautoapprove.data.ChatRule
import com.tonbiattack.museautoapprove.data.SettingsBackup
import com.tonbiattack.museautoapprove.data.SiteRule
import androidx.compose.material3.HorizontalDivider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.widget.Toast

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    controller: MuseController,
    settings: AppSettings,
    onToggleEnabled: (Boolean) -> Unit,
    onEmergencyStop: () -> Unit,
    onEmergencyResume: () -> Unit,
    onRequestNotifications: () -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var addSiteOpen by rememberSaveable { mutableStateOf(false) }
    var addChatOpen by rememberSaveable { mutableStateOf(false) }
    var resetOpen by rememberSaveable { mutableStateOf(false) }
    var signOutOpen by rememberSaveable { mutableStateOf(false) }
    var officialDialogOpen by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<(() -> Unit)?>(null) }

    val context = LocalContext.current
    var officialServiceEnabled by remember {
        mutableStateOf(OfficialAccessibilityStatus.isEnabled(context))
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        officialServiceEnabled = OfficialAccessibilityStatus.isEnabled(context)
    }
    // 通知権限の結果を待ってから端末のユーザー補助設定を開く。権限ダイアログと
    // 設定画面が重ならないようにするため、確認ダイアログから直接は開かない。
    val officialNotificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        if (!officialServiceEnabled) {
            OfficialAccessibilityStatus.openSettings(context)
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(controller.exportSettings().toByteArray())
            } ?: error("no output stream")
        }.isSuccess
        Toast.makeText(
            context,
            if (ok) R.string.settings_backup_exported else R.string.settings_backup_export_failed,
            Toast.LENGTH_SHORT,
        ).show()
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching { readBackupText(context, uri) }.getOrNull()
        val ok = text != null && controller.importSettings(text)
        Toast.makeText(
            context,
            if (ok) R.string.settings_backup_imported else R.string.settings_backup_import_failed,
            Toast.LENGTH_SHORT,
        ).show()
    }

    Surface(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionCard(title = stringResource(R.string.settings_auto_title)) {
                    SwitchRow(
                        title = stringResource(R.string.settings_enabled),
                        description = stringResource(R.string.settings_enabled_desc),
                        checked = settings.enabled,
                        onCheckedChange = onToggleEnabled,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = stringResource(R.string.settings_mode_title),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    ModeRow(
                        title = stringResource(R.string.settings_mode_trusted),
                        description = stringResource(R.string.settings_mode_trusted_desc),
                        selected = settings.mode == ApprovalMode.TRUSTED,
                        onSelect = { controller.update { it.copy(mode = ApprovalMode.TRUSTED) } },
                    )
                    ModeRow(
                        title = stringResource(R.string.settings_mode_all),
                        description = stringResource(R.string.settings_mode_all_desc),
                        selected = settings.mode == ApprovalMode.ALL,
                        onSelect = { controller.update { it.copy(mode = ApprovalMode.ALL) } },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SwitchRow(
                        title = stringResource(R.string.settings_include_actions),
                        description = stringResource(R.string.settings_include_actions_desc),
                        checked = settings.includeActions,
                        onCheckedChange = { value -> controller.update { it.copy(includeActions = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.settings_prefer_always),
                        description = stringResource(R.string.settings_prefer_always_desc),
                        checked = settings.preferAlways,
                        onCheckedChange = { value -> controller.update { it.copy(preferAlways = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.settings_open_background),
                        description = stringResource(R.string.settings_open_background_desc),
                        checked = settings.openBackground,
                        onCheckedChange = { value -> controller.update { it.copy(openBackground = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.settings_dry_run),
                        description = stringResource(R.string.settings_dry_run_desc),
                        checked = settings.dryRun,
                        onCheckedChange = { value -> controller.update { it.copy(dryRun = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.settings_keep_screen_on),
                        description = stringResource(R.string.settings_keep_screen_on_desc),
                        checked = settings.keepScreenOn,
                        onCheckedChange = { value -> controller.update { it.copy(keepScreenOn = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.settings_notify),
                        description = stringResource(R.string.settings_notify_desc),
                        checked = settings.notifyPending,
                        onCheckedChange = { value ->
                            controller.update { it.copy(notifyPending = value) }
                            if (value) onRequestNotifications()
                        },
                    )
                    SwitchRow(
                        title = stringResource(R.string.settings_remind),
                        description = stringResource(R.string.settings_remind_desc),
                        checked = settings.remindRepeatedly,
                        onCheckedChange = { value -> controller.update { it.copy(remindRepeatedly = value) } },
                    )
                    SwitchRow(
                        title = stringResource(R.string.settings_notify_completed),
                        description = stringResource(R.string.settings_notify_completed_desc),
                        checked = settings.notifyCompleted,
                        onCheckedChange = { value ->
                            controller.update { it.copy(notifyCompleted = value) }
                            if (value) onRequestNotifications()
                        },
                    )
                    SwitchRow(
                        title = stringResource(R.string.settings_notify_failed),
                        description = stringResource(R.string.settings_notify_failed_desc),
                        checked = settings.notifyFailed,
                        onCheckedChange = { value ->
                            controller.update { it.copy(notifyFailed = value) }
                            if (value) onRequestNotifications()
                        },
                    )
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_sites_title)) {
                    if (settings.trustedSites.isEmpty()) {
                        EmptyHint(stringResource(R.string.settings_sites_empty))
                    }
                    settings.trustedSites.forEach { rule ->
                        RuleRow(
                            title = siteRuleTitle(rule),
                            subtitle = siteRuleSubtitle(rule),
                            enabled = rule.enabled,
                            onToggle = { value ->
                                controller.update { current ->
                                    current.copy(
                                        trustedSites = current.trustedSites.map {
                                            if (it.id == rule.id) it.copy(enabled = value) else it
                                        },
                                    )
                                }
                            },
                            onDelete = {
                                deleteTarget = {
                                    controller.update { current ->
                                        current.copy(trustedSites = current.trustedSites.filterNot { it.id == rule.id })
                                    }
                                }
                            },
                        )
                    }
                    TextButton(onClick = { addSiteOpen = true }) {
                        Text(stringResource(R.string.settings_site_add))
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_actions_title)) {
                    if (settings.trustedActions.isEmpty()) {
                        EmptyHint(stringResource(R.string.settings_actions_empty))
                    }
                    settings.trustedActions.forEach { rule ->
                        RuleRow(
                            title = actionRuleTitle(rule),
                            subtitle = actionRuleSubtitle(rule),
                            enabled = rule.enabled,
                            onToggle = { value ->
                                controller.update { current ->
                                    current.copy(
                                        trustedActions = current.trustedActions.map {
                                            if (it.id == rule.id) it.copy(enabled = value) else it
                                        },
                                    )
                                }
                            },
                            onDelete = {
                                deleteTarget = {
                                    controller.update { current ->
                                        current.copy(trustedActions = current.trustedActions.filterNot { it.id == rule.id })
                                    }
                                }
                            },
                        )
                    }
                    Text(stringResource(R.string.settings_actions_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_chats_title)) {
                    if (settings.trustedChats.isEmpty()) {
                        EmptyHint(stringResource(R.string.settings_chats_empty))
                    }
                    settings.trustedChats.forEach { rule ->
                        RuleRow(
                            title = rule.name,
                            subtitle = null,
                            enabled = rule.enabled,
                            onToggle = { value ->
                                controller.update { current ->
                                    current.copy(
                                        trustedChats = current.trustedChats.map {
                                            if (it.id == rule.id) it.copy(enabled = value) else it
                                        },
                                    )
                                }
                            },
                            onDelete = {
                                deleteTarget = {
                                    controller.update { current ->
                                        current.copy(trustedChats = current.trustedChats.filterNot { it.id == rule.id })
                                    }
                                }
                            },
                        )
                    }
                    TextButton(onClick = { addChatOpen = true }) {
                        Text(stringResource(R.string.settings_chat_add))
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_language_title)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LanguageChip("auto", R.string.settings_language_auto, settings, controller)
                        LanguageChip("ja", R.string.settings_language_ja, settings, controller)
                        LanguageChip("en", R.string.settings_language_en, settings, controller)
                        LanguageChip("zh-TW", R.string.settings_language_zh_tw, settings, controller)
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_account_title)) {
                    Text(
                        text = stringResource(R.string.settings_sign_out_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = { signOutOpen = true }) {
                        Text(stringResource(R.string.settings_sign_out))
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_official_title)) {
                    SwitchRow(
                        title = stringResource(R.string.settings_official_switch),
                        description = stringResource(R.string.settings_official_desc),
                        checked = settings.officialDetectionEnabled,
                        onCheckedChange = { value ->
                            if (value) {
                                officialDialogOpen = true
                            } else {
                                controller.update { it.copy(officialDetectionEnabled = false) }
                                com.tonbiattack.museautoapprove.notify.OfficialNotifier(context).cancel()
                            }
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = stringResource(
                            if (officialServiceEnabled) {
                                R.string.settings_official_status_on
                            } else {
                                R.string.settings_official_status_off
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (officialServiceEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    TextButton(onClick = { OfficialAccessibilityStatus.openSettings(context) }) {
                        Text(stringResource(R.string.settings_official_open_settings))
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_danger_title)) {
                    Text(
                        text = stringResource(R.string.settings_emergency_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (settings.emergencyStopped) {
                        Button(
                            onClick = onEmergencyResume,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Text(stringResource(R.string.settings_emergency_resume))
                        }
                    } else {
                        Button(
                            onClick = onEmergencyStop,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                        ) {
                            Text(stringResource(R.string.settings_emergency_stop))
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    OutlinedButton(onClick = { resetOpen = true }) {
                        Text(stringResource(R.string.settings_reset))
                    }
                    Text(
                        text = stringResource(R.string.settings_reset_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                val diagnostics by controller.diagnostics.collectAsState()
                SectionCard(title = stringResource(R.string.settings_diagnostics_title)) {
                    Text(
                        text = stringResource(R.string.settings_diagnostics_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val lastSeen = if (diagnostics.lastReportAt == 0L) {
                        stringResource(R.string.settings_diagnostics_never)
                    } else {
                        val seconds = ((System.currentTimeMillis() - diagnostics.lastReportAt) / 1000).coerceAtLeast(0)
                        if (seconds < 60) {
                            stringResource(R.string.settings_diagnostics_seconds_ago, seconds.toInt())
                        } else {
                            stringResource(R.string.settings_diagnostics_minutes_ago, (seconds / 60).toInt())
                        }
                    }
                    DiagnosticRow(stringResource(R.string.settings_diagnostics_last), lastSeen)
                    DiagnosticRow(stringResource(R.string.settings_diagnostics_cards), diagnostics.cards.toString())
                    DiagnosticRow(stringResource(R.string.settings_diagnostics_pending), diagnostics.pending.toString())
                    DiagnosticRow(stringResource(R.string.settings_diagnostics_reports), diagnostics.reports.toString())
                    diagnostics.lastError?.let { error ->
                        DiagnosticRow(stringResource(R.string.settings_diagnostics_error), error)
                    }
                    OutlinedButton(onClick = { controller.requestScanNow() }) {
                        Text(stringResource(R.string.settings_diagnostics_rescan))
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_backup_title)) {
                    Text(
                        text = stringResource(R.string.settings_backup_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportLauncher.launch("muse-auto-approve-settings.json") }) {
                            Text(stringResource(R.string.settings_backup_export))
                        }
                        OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                            Text(stringResource(R.string.settings_backup_import))
                        }
                    }
                }
            }

            item {
                SectionCard(title = stringResource(R.string.settings_about_title)) {
                    Text(
                        text = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.settings_about_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    val uriHandler = LocalUriHandler.current
                    LinkRow(
                        label = stringResource(R.string.settings_about_repo),
                        onClick = {
                            runCatching { uriHandler.openUri("https://github.com/tonbiattack/muse-auto-approve-android") }
                        },
                    )
                    LinkRow(
                        label = stringResource(R.string.settings_about_readme_ja),
                        onClick = {
                            runCatching { uriHandler.openUri("https://github.com/tonbiattack/muse-auto-approve-android/blob/main/README.md") }
                        },
                    )
                    LinkRow(
                        label = stringResource(R.string.settings_about_readme_en),
                        onClick = {
                            runCatching { uriHandler.openUri("https://github.com/tonbiattack/muse-auto-approve-android/blob/main/README.en.md") }
                        },
                    )
                    LinkRow(
                        label = stringResource(R.string.settings_about_readme_zh_tw),
                        onClick = {
                            runCatching { uriHandler.openUri("https://github.com/tonbiattack/muse-auto-approve-android/blob/main/README.zh-TW.md") }
                        },
                    )
                    LinkRow(
                        label = stringResource(R.string.settings_about_faq),
                        onClick = {
                            val page = when (java.util.Locale.getDefault().language) {
                                "ja" -> "README.md"
                                "zh" -> "README.zh-TW.md"
                                else -> "README.en.md"
                            }
                            runCatching { uriHandler.openUri("https://github.com/tonbiattack/muse-auto-approve-android/blob/main/$page#faq") }
                        },
                    )
                    Text(
                        text = stringResource(R.string.settings_about_license),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (addSiteOpen) {
        AddSiteDialog(
            onAdd = { host, subdomains ->
                controller.trustSite(host, subdomains)
                addSiteOpen = false
            },
            onDismiss = { addSiteOpen = false },
        )
    }

    if (addChatOpen) {
        AddChatDialog(
            suggestions = settings.observedChats,
            onAdd = { name ->
                controller.trustChat(name)
                addChatOpen = false
            },
            onDismiss = { addChatOpen = false },
        )
    }

    if (officialDialogOpen) {
        ConfirmDialog(
            title = stringResource(R.string.settings_official_dialog_title),
            message = stringResource(R.string.settings_official_dialog_body),
            confirmLabel = stringResource(R.string.settings_official_dialog_confirm),
            onConfirm = {
                controller.update { it.copy(officialDetectionEnabled = true) }
                officialDialogOpen = false
                val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                if (needsNotificationPermission) {
                    officialNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else if (!officialServiceEnabled) {
                    OfficialAccessibilityStatus.openSettings(context)
                }
            },
            onDismiss = { officialDialogOpen = false },
        )
    }

    if (signOutOpen) {
        ConfirmDialog(
            title = stringResource(R.string.settings_sign_out_dialog_title),
            message = stringResource(R.string.settings_sign_out_dialog_body),
            confirmLabel = stringResource(R.string.settings_sign_out),
            destructive = true,
            onConfirm = {
                signOutOpen = false
                onSignOut()
            },
            onDismiss = { signOutOpen = false },
        )
    }

    if (resetOpen) {
        ConfirmDialog(
            title = stringResource(R.string.settings_reset_dialog_title),
            message = stringResource(R.string.settings_reset_dialog_body),
            confirmLabel = stringResource(R.string.settings_reset),
            destructive = true,
            onConfirm = {
                controller.resetSettings()
                resetOpen = false
                onBack()
            },
            onDismiss = { resetOpen = false },
        )
    }

    deleteTarget?.let { delete ->
        ConfirmDialog(
            title = stringResource(R.string.settings_rule_delete_title),
            message = stringResource(R.string.settings_rule_delete_body),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                delete()
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun ModeRow(
    title: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Column(modifier = Modifier.padding(start = 4.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LanguageChip(
    code: String,
    labelRes: Int,
    settings: AppSettings,
    controller: MuseController,
) {
    FilterChip(
        selected = settings.language == code,
        onClick = { controller.update { it.copy(language = code) } },
        label = { Text(stringResource(labelRes)) },
    )
}

@Composable
private fun siteRuleTitle(rule: SiteRule): String =
    if (rule.includeSubdomains) {
        stringResource(R.string.settings_site_title_with_subdomains, rule.host)
    } else {
        rule.host
    }

@Composable
private fun siteRuleSubtitle(rule: SiteRule): String? =
    if (rule.chats.isEmpty()) {
        null
    } else {
        stringResource(R.string.settings_rule_chat_scope, rule.chats.joinToString(", "))
    }

@Composable
private fun actionRuleTitle(rule: ActionRule): String =
    rule.title.ifEmpty { rule.policy.ifEmpty { stringResource(R.string.label_unknown) } }

@Composable
private fun actionRuleSubtitle(rule: ActionRule): String {
    val scope = rule.site.ifEmpty { stringResource(R.string.settings_rule_any_site) }
    return if (rule.policy.isNotEmpty() && rule.title.isNotEmpty()) {
        "$scope · ${rule.policy}"
    } else {
        scope
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    )
}

@Composable
private fun AddSiteDialog(
    onAdd: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var host by rememberSaveable { mutableStateOf("") }
    var subdomains by rememberSaveable { mutableStateOf(false) }
    val normalized = Hosts.normalize(host)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_site_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text(stringResource(R.string.settings_site_host_label)) },
                    placeholder = { Text("example.com") },
                    singleLine = true,
                    isError = host.isNotBlank() && normalized.isEmpty(),
                )
                Text(
                    text = stringResource(R.string.settings_site_host_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { subdomains = !subdomains },
                ) {
                    Checkbox(checked = subdomains, onCheckedChange = { subdomains = it })
                    Text(
                        text = stringResource(R.string.settings_site_subdomains),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = normalized.isNotEmpty(),
                onClick = { onAdd(normalized, subdomains) },
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun AddChatDialog(
    suggestions: List<String>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_chat_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.settings_chat_name_label)) },
                    singleLine = true,
                )
                Text(
                    text = stringResource(R.string.settings_chat_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (suggestions.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_chat_suggestions),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    suggestions.take(10).forEach { suggestion ->
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { name = suggestion }
                                .padding(vertical = 4.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onAdd(name) },
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * バックアップファイルを上限つきで読む。壊れた・巨大なファイルで固まらないように。
 */
private fun readBackupText(context: android.content.Context, uri: android.net.Uri): String? {
    val input = context.contentResolver.openInputStream(uri) ?: return null
    return input.use { stream ->
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        while (buffer.size() <= SettingsBackup.MAX_BYTES) {
            val read = stream.read(chunk)
            if (read <= 0) break
            buffer.write(chunk, 0, read)
        }
        if (buffer.size() > SettingsBackup.MAX_BYTES) return null
        buffer.toString("UTF-8")
    }
}
