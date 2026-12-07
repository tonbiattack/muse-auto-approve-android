package com.tonbiattack.museautoapprove.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.tonbiattack.museautoapprove.MuseController
import com.tonbiattack.museautoapprove.R
import com.tonbiattack.museautoapprove.data.AppSettings
import com.tonbiattack.museautoapprove.monitor.MonitoringState

@Composable
fun BrowserContent(
    controller: MuseController,
    settings: AppSettings,
    loading: Boolean,
    pageError: Boolean,
    monitoring: MonitoringState,
    monitoringInterrupted: Boolean,
    onEnable: () -> Unit,
    onResume: () -> Unit,
    onDismissInterrupted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        when {
            settings.emergencyStopped -> WarningBanner(
                text = stringResource(R.string.banner_emergency_body),
                actionLabel = stringResource(R.string.banner_emergency_action),
                onAction = onResume,
                container = MaterialTheme.colorScheme.errorContainer,
                content = MaterialTheme.colorScheme.onErrorContainer,
            )

            !settings.enabled -> WarningBanner(
                text = stringResource(R.string.banner_off_body),
                actionLabel = stringResource(R.string.banner_off_action),
                onAction = onEnable,
                container = MaterialTheme.colorScheme.surfaceVariant,
                content = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // ドライラン中は「押さない」ことを画面上でも明示する。
        if (settings.enabled && !settings.emergencyStopped && settings.dryRun) {
            WarningBanner(
                text = stringResource(R.string.banner_dry_run_body),
                actionLabel = null,
                onAction = {},
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }

        // 消灯・バックグラウンドで止まっていたことを黙って隠さない。
        if (monitoringInterrupted && monitoring.isMonitoring) {
            WarningBanner(
                text = stringResource(R.string.banner_monitoring_paused_body),
                actionLabel = stringResource(R.string.banner_monitoring_paused_action),
                onAction = onDismissInterrupted,
                container = MaterialTheme.colorScheme.tertiaryContainer,
                content = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { context -> controller.createWebView(context) },
                modifier = Modifier.fillMaxSize(),
            )
            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                )
            }
            if (pageError) {
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.page_error),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = { controller.reload() }) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WarningBanner(
    text: String,
    actionLabel: String?,
    onAction: () -> Unit,
    container: Color,
    content: Color,
) {
    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null) {
                TextButton(onClick = onAction) {
                    Text(text = actionLabel, color = content)
                }
            }
        }
    }
}
