package com.tonbiattack.museautoapprove.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tonbiattack.museautoapprove.R
import com.tonbiattack.museautoapprove.data.ApprovalKind
import com.tonbiattack.museautoapprove.engine.PendingApproval

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingSheet(
    pending: List<PendingApproval>,
    onDismiss: () -> Unit,
    onAllowOnce: (PendingApproval) -> Unit,
    onTrust: (PendingApproval) -> Unit,
    onTrustChat: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.pending_sheet_title, pending.size),
                style = MaterialTheme.typography.titleMedium,
            )
            if (pending.isEmpty()) {
                EmptyHint(stringResource(R.string.pending_empty))
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(pending, key = { it.key }) { item ->
                        PendingCard(
                            item = item,
                            onAllowOnce = { onAllowOnce(item) },
                            onTrust = { onTrust(item) },
                            onTrustChat = { onTrustChat(item.chat) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingCard(
    item: PendingApproval,
    onAllowOnce: () -> Unit,
    onTrust: () -> Unit,
    onTrustChat: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = itemTitle(item.label, item.site),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = kindText(item.kind),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val source = listOfNotNull(
                item.chat.takeIf { it.isNotEmpty() },
                item.host.takeIf { it.isNotEmpty() },
            ).joinToString(" · ")
            if (source.isNotEmpty()) {
                Text(
                    text = source,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = riskText(item.host, item.action, item.title, item.policy, item.kind),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = reasonText(item.reason),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onAllowOnce,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(stringResource(R.string.pending_allow_once))
                }
                TextButton(onClick = onTrust) {
                    Text(
                        stringResource(
                            if (item.kind == ApprovalKind.NAVIGATION) {
                                R.string.pending_trust_site
                            } else {
                                R.string.pending_trust_action
                            },
                        ),
                    )
                }
            }
            if (item.chat.isNotEmpty()) {
                TextButton(
                    onClick = onTrustChat,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.pending_trust_chat, item.chat))
                }
            }
        }
    }
}
