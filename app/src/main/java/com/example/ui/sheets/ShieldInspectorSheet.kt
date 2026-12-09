package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomRuleEntity
import com.example.data.model.BrowserSettings
import com.example.data.model.BrowserTab
import com.example.data.model.RuleAction
import com.example.data.model.SecurityState
import com.example.privacy.PrivacyEngine
import com.example.ui.theme.LocalMeridianColors

@Composable
fun ShieldInspectorSheet(
    tab: BrowserTab,
    settings: BrowserSettings,
    customRules: List<CustomRuleEntity>,
    onToggleTabJavaScript: () -> Unit,
    onToggleTabDesktopMode: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onSetCustomRule: (String, RuleAction) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val ext = LocalMeridianColors.current
    val groupedBlocked = tab.blockedRequests.groupBy { it.host }
    val effectiveJs = tab.jsOverride ?: settings.javaScriptEnabled

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "MERIDIAN SHIELD",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = if (tab.isHomePage) "meridian://home" else PrivacyEngine.extractHost(tab.url),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("shield_close_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close shield inspector")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Connection & TLS Certificate Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.borderSubtle),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val statusIcon = when (tab.securityState) {
                                        SecurityState.SECURE_HTTPS -> Icons.Default.Lock
                                        SecurityState.INSECURE_HTTP -> Icons.Default.GppBad
                                        else -> Icons.Default.Shield
                                    }
                                    val statusColor = when (tab.securityState) {
                                        SecurityState.SECURE_HTTPS -> ext.secureGreen
                                        SecurityState.INSECURE_HTTP -> ext.warningAmber
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = when (tab.securityState) {
                                            SecurityState.SECURE_HTTPS -> "TLS Encrypted Connection"
                                            SecurityState.INSECURE_HTTP -> "Unencrypted HTTP Connection"
                                            SecurityState.HOME -> "Local Meridian Start Page"
                                            SecurityState.LOCAL_OR_ABOUT -> "Local / Internal Document"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = statusColor,
                                    )
                                }

                                if (tab.sslIssuer != null) {
                                    Text(
                                        text = "Issuer: ${tab.sslIssuer}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (tab.sslValidUntil != null) {
                                    Text(
                                        text = "Certificate Valid Until: ${tab.sslValidUntil}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (tab.strippedParamCount > 0) {
                                    Text(
                                        text = "Tracking query parameters stripped in this tab: ${tab.strippedParamCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (tab.isPrivate) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VisibilityOff,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "Private Tab: isolated GeckoView private container; never saves history or syncs open tabs.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Per-Tab Site Controls
                    if (!tab.isHomePage) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.borderSubtle),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(Icons.Default.Code, contentDescription = null)
                                            Column {
                                                Text("JavaScript (This Tab)", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = if (effectiveJs) "Scripts allowed" else "Scripts disabled",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = effectiveJs,
                                            onCheckedChange = { onToggleTabJavaScript() },
                                        )
                                    }
                                    HorizontalDivider(color = ext.borderSubtle)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(Icons.Default.DesktopWindows, contentDescription = null)
                                            Column {
                                                Text("Desktop User-Agent", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = if (tab.desktopMode) "Requesting desktop layout" else "Mobile layout",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = tab.desktopMode,
                                            onCheckedChange = { onToggleTabDesktopMode() },
                                        )
                                    }
                                    HorizontalDivider(color = ext.borderSubtle)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(Icons.Default.FindInPage, contentDescription = null)
                                            Text("Find in Page", style = MaterialTheme.typography.titleSmall)
                                        }
                                        TextButton(onClick = onOpenFindInPage) {
                                            Text("Open")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Intercepted Trackers Header
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "INTERCEPTED TRACKERS (${tab.blockedRequests.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = if (settings.trackerBlockingEnabled) "Shield Active" else "Shield Paused",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.trackerBlockingEnabled) ext.secureGreen else ext.warningAmber,
                            )
                        }
                    }

                    if (groupedBlocked.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.borderSubtle),
                            ) {
                                Text(
                                    text = if (tab.isHomePage) {
                                        "No network requests on the local start page."
                                    } else {
                                        "No known tracker or telemetry hosts intercepted on this page."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                )
                            }
                        }
                    } else {
                        items(groupedBlocked.entries.toList(), key = { it.key }) { (host, logs) ->
                            val isExplicitlyAllowed = customRules.any {
                                it.domain == PrivacyEngine.normalizeDomain(host) &&
                                    it.action == RuleAction.ALLOW.name
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.borderSubtle),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = host,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${logs.size} blocked request${if (logs.size > 1) "s" else ""} • ${logs.last().resourceType}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!isExplicitlyAllowed) {
                                        TextButton(
                                            onClick = { onSetCustomRule(host, RuleAction.ALLOW) },
                                        ) {
                                            Text("Allow", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
