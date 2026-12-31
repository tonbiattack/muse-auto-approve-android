package com.tonbiattack.museautoapprove.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tonbiattack.museautoapprove.R
import com.tonbiattack.museautoapprove.data.AppSettings
import com.tonbiattack.museautoapprove.data.ApprovalKind
import com.tonbiattack.museautoapprove.data.LogResult
import com.tonbiattack.museautoapprove.engine.Patterns
import com.tonbiattack.museautoapprove.engine.PolicyReason

@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            content()
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    description: String?,
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!description.isNullOrEmpty()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun RuleRow(
    title: String,
    subtitle: String?,
    enabled: Boolean,
    onToggle: ((Boolean) -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (onToggle != null) {
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (destructive) MaterialTheme.colorScheme.error else Color.Unspecified,
                )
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
fun StatusChip(settings: AppSettings, onClick: () -> Unit) {
    val textRes: Int
    val container: Color
    val content: Color
    if (settings.emergencyStopped) {
        textRes = R.string.status_emergency
        container = MaterialTheme.colorScheme.errorContainer
        content = MaterialTheme.colorScheme.onErrorContainer
    } else if (settings.enabled) {
        textRes = R.string.status_on
        container = MaterialTheme.colorScheme.primaryContainer
        content = MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        textRes = R.string.status_off
        container = MaterialTheme.colorScheme.surfaceVariant
        content = MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(container)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(content),
            )
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.labelMedium,
                color = content,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
fun PendingBadgeButton(count: Int, contentDescription: String, onClick: () -> Unit) {
    Box(modifier = Modifier.padding(horizontal = 2.dp)) {
        IconButton(onClick = onClick) {
            Icon(Icons.Filled.Notifications, contentDescription = contentDescription)
        }
        if (count > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-6).dp, y = 6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error)
                    .padding(horizontal = 5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = if (count > 99) "99+" else count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onError,
                )
            }
        }
    }
}

@Composable
fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
fun itemTitle(label: String, site: String): String =
    if (site.isNotEmpty()) {
        stringResource(R.string.upload_to, site)
    } else {
        label.ifEmpty { stringResource(R.string.label_unknown) }
    }

@Composable
fun reasonText(reason: PolicyReason): String = stringResource(
    when (reason) {
        PolicyReason.ALLOWED_ONCE -> R.string.reason_allowed_once
        PolicyReason.TRUSTED_CHAT -> R.string.reason_trusted_chat
        PolicyReason.TRUSTED_SITE -> R.string.reason_trusted_site
        PolicyReason.TRUSTED_ACTION -> R.string.reason_trusted_action
        PolicyReason.MODE_ALL -> R.string.reason_mode_all
        PolicyReason.DISABLED -> R.string.reason_disabled
        PolicyReason.EMERGENCY -> R.string.reason_emergency
        PolicyReason.PURCHASE -> R.string.reason_purchase
        PolicyReason.DESTRUCTIVE -> R.string.reason_destructive
        PolicyReason.SENSITIVE -> R.string.reason_sensitive
        PolicyReason.UNTRUSTED -> R.string.reason_untrusted
        PolicyReason.UNKNOWN -> R.string.reason_unknown
        PolicyReason.INSUFFICIENT -> R.string.reason_insufficient
        PolicyReason.AMBIGUOUS -> R.string.reason_ambiguous
        PolicyReason.RATE_LIMITED -> R.string.reason_rate_limited
        PolicyReason.RETRY_EXHAUSTED -> R.string.reason_retry_exhausted
    },
)

@Composable
fun kindText(kind: ApprovalKind): String = stringResource(
    when (kind) {
        ApprovalKind.NAVIGATION -> R.string.kind_navigation
        ApprovalKind.UPLOAD -> R.string.kind_upload
        ApprovalKind.ACTION -> R.string.kind_action
        ApprovalKind.UNKNOWN -> R.string.kind_unknown
    },
)

@Composable
fun resultText(result: LogResult): String = stringResource(
    when (result) {
        LogResult.ALLOWED -> R.string.result_allowed
        LogResult.PLANNED -> R.string.result_planned
        LogResult.WAITING -> R.string.result_waiting
        LogResult.BLOCKED -> R.string.result_blocked
        LogResult.HANDLED -> R.string.result_handled
        LogResult.FAILED -> R.string.result_failed
    },
)

@Composable
fun resultContainer(result: LogResult): Color = when (result) {
    LogResult.ALLOWED -> MaterialTheme.colorScheme.primaryContainer
    LogResult.PLANNED -> MaterialTheme.colorScheme.secondaryContainer
    LogResult.WAITING -> MaterialTheme.colorScheme.tertiaryContainer
    LogResult.BLOCKED -> MaterialTheme.colorScheme.errorContainer
    LogResult.FAILED -> MaterialTheme.colorScheme.errorContainer
    LogResult.HANDLED -> MaterialTheme.colorScheme.surfaceVariant
}

@Composable
fun resultContent(result: LogResult): Color = when (result) {
    LogResult.ALLOWED -> MaterialTheme.colorScheme.onPrimaryContainer
    LogResult.PLANNED -> MaterialTheme.colorScheme.onSecondaryContainer
    LogResult.WAITING -> MaterialTheme.colorScheme.onTertiaryContainer
    LogResult.BLOCKED -> MaterialTheme.colorScheme.onErrorContainer
    LogResult.FAILED -> MaterialTheme.colorScheme.onErrorContainer
    LogResult.HANDLED -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * 承認カードの「何が起きるか」を短く言い直す。生の文面より先に読めるようにするため。
 */
@Composable
fun riskText(host: String, action: String, title: String, policy: String, kind: ApprovalKind): String {
    val headline = title.ifEmpty { action }
    return if (Patterns.PURCHASE.containsMatchIn(headline)) {
        stringResource(R.string.risk_purchase)
    } else if (Patterns.DESTRUCTIVE.containsMatchIn(headline)) {
        stringResource(R.string.risk_destructive)
    } else if (Patterns.SENSITIVE.containsMatchIn(headline)) {
        stringResource(R.string.risk_sensitive)
    } else {
        stringResource(
            when {
                kind == ApprovalKind.UNKNOWN -> R.string.risk_unknown
                kind == ApprovalKind.UPLOAD -> R.string.risk_upload
                kind == ApprovalKind.ACTION || (policy.isNotEmpty() && host.isEmpty()) -> R.string.risk_action
                host.isNotEmpty() -> R.string.risk_navigation
                else -> R.string.risk_unknown
            },
        )
    }
}

@Composable
fun ResultChip(result: LogResult) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(resultContainer(result))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = resultText(result),
            style = MaterialTheme.typography.labelSmall,
            color = resultContent(result),
        )
    }
}
