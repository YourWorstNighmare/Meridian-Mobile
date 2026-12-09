package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.CustomRuleEntity
import com.example.data.model.BrowserSettings
import com.example.data.model.MeridianThemeMode
import com.example.data.model.RuleAction
import com.example.data.model.SearchEngine
import com.example.data.model.ToolbarPosition
import com.example.ui.theme.LocalMeridianColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: BrowserSettings,
    customRules: List<CustomRuleEntity>,
    onUpdateTheme: (MeridianThemeMode) -> Unit,
    onUpdateToolbarPosition: (ToolbarPosition) -> Unit,
    onUpdateCompactToolbar: (Boolean) -> Unit,
    onUpdateSearchEngine: (SearchEngine) -> Unit,
    onUpdateTrackerBlocking: (Boolean) -> Unit,
    onUpdateHttpsFirst: (Boolean) -> Unit,
    onUpdateBlockThirdPartyCookies: (Boolean) -> Unit,
    onUpdateJavaScriptEnabled: (Boolean) -> Unit,
    onUpdateStripTrackingParams: (Boolean) -> Unit,
    onUpdateSendGpcAndDnt: (Boolean) -> Unit,
    onUpdateSaveHistory: (Boolean) -> Unit,
    onUpdateClearDataOnExit: (Boolean) -> Unit,
    onUpdateTextZoom: (Int) -> Unit,
    onAddCustomRule: (String, RuleAction) -> Unit,
    onDeleteCustomRule: (String) -> Unit,
    onShredAllData: () -> Unit,
    signedInEmail: String?,
    onOpenAccountVault: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val ext = LocalMeridianColors.current
    var newRuleDomain by remember { mutableStateOf("") }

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
            Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "PRIVACY & CUSTOMIZATION",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "Every control below directly governs Meridian's runtime engine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close settings")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Presentation & Layout
                    item {
                        SettingsSectionCard(title = "PRESENTATION & WORKSPACE") {
                            Text(
                                text = "Surface Palette",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MeridianThemeMode.entries.forEach { mode ->
                                    val selected = settings.themeMode == mode
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onUpdateTheme(mode) }
                                            .testTag("theme_${mode.name.lowercase()}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) ext.crimsonSoft else ext.surfaceElevated,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else ext.borderSubtle,
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = mode.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = mode.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Omnibox Toolbar Position",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ToolbarPosition.entries.forEach { pos ->
                                    val selected = settings.toolbarPosition == pos
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onUpdateToolbarPosition(pos) }
                                            .testTag("toolbar_${pos.name.lowercase()}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) ext.crimsonSoft else ext.surfaceElevated,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else ext.borderSubtle,
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.size(6.dp))
                                            }
                                            Text(
                                                text = "${pos.label} Bar",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = ext.borderSubtle)
                            SettingsToggleRow(
                                title = "Compact Toolbar",
                                subtitle = "Hide secondary action row on the Start Page",
                                checked = settings.compactToolbar,
                                onCheckedChange = onUpdateCompactToolbar,
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Page Text Zoom", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${settings.textZoom}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Slider(
                                    value = settings.textZoom.toFloat(),
                                    onValueChange = { onUpdateTextZoom(((it / 5f).roundToInt() * 5).coerceIn(75, 175)) },
                                    valueRange = 75f..175f,
                                )
                            }
                        }
                    }

                    // Search Engine
                    item {
                        SettingsSectionCard(title = "DEFAULT SEARCH ENGINE") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SearchEngine.entries.forEach { engine ->
                                    val selected = settings.searchEngine == engine
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onUpdateSearchEngine(engine) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) ext.crimsonSoft else ext.surfaceElevated,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else ext.borderSubtle,
                                        ),
                                    ) {
                                        Text(
                                            text = engine.displayName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Active Network & Shield Protections
                    item {
                        SettingsSectionCard(title = "NETWORK & TRACKING PROTECTIONS") {
                            SettingsToggleRow(
                                title = "Tracker & Ad Host Shield",
                                subtitle = "Intercept and block known analytics, ad, and telemetry subresources",
                                checked = settings.trackerBlockingEnabled,
                                onCheckedChange = onUpdateTrackerBlocking,
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            SettingsToggleRow(
                                title = "HTTPS-First Upgrades",
                                subtitle = "Automatically upgrade http:// navigations to https://",
                                checked = settings.httpsFirstEnabled,
                                onCheckedChange = onUpdateHttpsFirst,
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            SettingsToggleRow(
                                title = "Strip URL Tracking Parameters",
                                subtitle = "Remove utm_*, fbclid, gclid, igshid, and referral tokens on load",
                                checked = settings.stripTrackingParams,
                                onCheckedChange = onUpdateStripTrackingParams,
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            SettingsToggleRow(
                                title = "Block Third-Party Cookies",
                                subtitle = "Prevent cross-site cookie storage across embedded frames",
                                checked = settings.blockThirdPartyCookies,
                                onCheckedChange = onUpdateBlockThirdPartyCookies,
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            SettingsToggleRow(
                                title = "Send Sec-GPC & DNT Headers",
                                subtitle = "Attach Global Privacy Control (Sec-GPC: 1) and DNT: 1 to navigations",
                                checked = settings.sendGpcAndDnt,
                                onCheckedChange = onUpdateSendGpcAndDnt,
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            SettingsToggleRow(
                                title = "Enable JavaScript by Default",
                                subtitle = "Can also be overridden per-tab inside the Shield Inspector",
                                checked = settings.javaScriptEnabled,
                                onCheckedChange = onUpdateJavaScriptEnabled,
                            )
                        }
                    }

                    // Custom Host Rules
                    item {
                        SettingsSectionCard(title = "CUSTOM HOST FILTER RULES") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = newRuleDomain,
                                    onValueChange = { newRuleDomain = it },
                                    placeholder = { Text("example-tracker.com") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = {
                                        if (newRuleDomain.isNotBlank()) {
                                            onAddCustomRule(newRuleDomain, RuleAction.BLOCK)
                                            newRuleDomain = ""
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                    ),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Block")
                                }
                            }
                            if (customRules.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    customRules.forEach { rule ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${rule.action}: ${rule.domain}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (rule.action == RuleAction.BLOCK.name) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    ext.secureGreen
                                                },
                                            )
                                            IconButton(
                                                onClick = { onDeleteCustomRule(rule.domain) },
                                                modifier = Modifier.size(32.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete rule",
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Local Data & Shredding
                    item {
                        SettingsSectionCard(title = "LOCAL DATA & SESSION LIFECYCLE") {
                            SettingsToggleRow(
                                title = "Record Local History (Standard Tabs)",
                                subtitle = "Private tabs never record history regardless of this setting",
                                checked = settings.saveHistory,
                                onCheckedChange = onUpdateSaveHistory,
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            SettingsToggleRow(
                                title = "Shred Session Data on Exit",
                                subtitle = "Clear GeckoView cookies, cache, and storage when Meridian closes",
                                checked = settings.clearDataOnExit,
                                onCheckedChange = onUpdateClearDataOnExit,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onShredAllData,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.primary,
                                ),
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null)
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Shred All Cookies, Cache & History Now", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // Account, Updates & Legal
                    item {
                        SettingsSectionCard(title = "ACCOUNT, UPDATES & LEGAL") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Meridian Sync & Password Vault", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = signedInEmail ?: "Sign in with Google to sync bookmarks, tabs & passwords",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onOpenAccountVault,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ext.borderStrong),
                                    modifier = Modifier.testTag("settings_open_vault_button"),
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Open")
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = ext.borderSubtle)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = "Meridian v${BuildConfig.VERSION_NAME} (GeckoView 134)",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = "Hosted on GitHub Releases & Uptodown",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                OutlinedButton(
                                    onClick = onCheckUpdates,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ext.borderStrong),
                                    modifier = Modifier.testTag("settings_check_updates_button"),
                                ) {
                                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Releases")
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onOpenTerms,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ext.borderSubtle),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("settings_terms_button"),
                                ) {
                                    Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Terms")
                                }
                                OutlinedButton(
                                    onClick = onOpenPrivacy,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, ext.borderSubtle),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("settings_privacy_button"),
                                ) {
                                    Icon(Icons.Default.Policy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Privacy")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val ext = LocalMeridianColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
