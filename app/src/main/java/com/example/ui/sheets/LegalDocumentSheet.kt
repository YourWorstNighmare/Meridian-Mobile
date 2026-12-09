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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.LocalMeridianColors

enum class LegalDocumentType {
    TERMS,
    PRIVACY_POLICY,
}

@Composable
fun LegalDocumentSheet(
    documentType: LegalDocumentType,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val scroll = rememberScrollState()
    val isTerms = documentType == LegalDocumentType.TERMS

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
            Column(
                modifier = Modifier
                    .widthIn(max = 740.dp)
                    .fillMaxSize(),
            ) {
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
                            imageVector = if (isTerms) Icons.Default.Gavel else Icons.Default.Policy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                        Column {
                            Text(
                                text = if (isTerms) "TERMS OF SERVICE" else "PRIVACY POLICY",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Text(
                                text = "Meridian v${BuildConfig.VERSION_NAME} (GeckoView) • WraithForge Studios",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("legal_close_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close legal document")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (isTerms) {
                        LegalSectionCard(
                            heading = "1. Acceptance & Independent Scope",
                            body = "By using Meridian Browser ('Meridian'), developed by WraithForge Studios under the WraithLink Network umbrella, you agree to these Terms of Service. Meridian is an independent project powered by Mozilla GeckoView on Android and is not an official Mozilla product.",
                        )
                        LegalSectionCard(
                            heading = "2. Acceptable Use & Web Content",
                            body = "Meridian acts solely as a user-controlled client for navigating public and private web resources. You are solely responsible for the websites you visit, the files you download, and compliance with applicable laws and the terms of third-party websites you access.",
                        )
                        LegalSectionCard(
                            heading = "3. Meridian Accounts, Sync & Saved Credentials",
                            body = "Signing in with Google is optional and enables cross-platform Browser Sync (bookmarks, preferences, shield rules, open standard tabs, and opt-in history) plus your saved Password Vault. You are responsible for securing your Google account and device lock screen, and verifying credentials before submitting external forms.",
                        )
                        LegalSectionCard(
                            heading = "4. Privacy Protections Disclaimer",
                            body = "Meridian enforces Mozilla Enhanced Tracking Protection, custom host rules, HTTPS-Only upgrades, URL tracking-parameter stripping, third-party cookie blocking, and Global Privacy Control. No browser software can guarantee absolute anonymity against every network observer or external fingerprinting vector.",
                        )
                        LegalSectionCard(
                            heading = "5. Distribution, Updates & No Warranty",
                            body = "Meridian releases are published on GitHub Releases and Uptodown. Meridian is provided 'as is' without warranties of uninterrupted availability, merchantability, or fitness for a particular purpose. WraithForge Studios is not liable for data loss or third-party site failures.",
                        )
                    } else {
                        LegalSectionCard(
                            heading = "1. Local-First Browsing Architecture",
                            body = "Without signing in, Meridian keeps all browsing history, bookmarks, downloads, preferences, and custom host filter rules strictly on your device in Android Room and DataStore. No browsing data is collected or sold to WraithForge Studios.",
                        )
                        LegalSectionCard(
                            heading = "2. GeckoView Private Tab Isolation",
                            body = "Private Tabs run inside GeckoView's private browsing context (usePrivateMode), isolating session cookies, cache, and storage from standard tabs, never recording browsing history, and never syncing open Private Tabs to the cloud.",
                        )
                        LegalSectionCard(
                            heading = "3. Optional Meridian Account, Sync & Password Vault",
                            body = "If you choose to sign in with Google via Android Credential Manager, Meridian stores your profile info, saved passwords, and the sync categories you enable (bookmarks, preferences, shield rules, standard open tabs, and opt-in history) in a per-user Firebase Firestore database isolated to your UID. You can disable any sync category, delete entries, or sign out at any time.",
                        )
                        LegalSectionCard(
                            heading = "4. Third-Party Websites & Search Providers",
                            body = "Requests and search queries go directly from GeckoView on your device to your selected search provider (DuckDuckGo, Startpage, Brave Search, Qwant, or Wikipedia) or destination server under their respective policies.",
                        )
                        LegalSectionCard(
                            heading = "5. Zero Advertising & Telemetry Policy",
                            body = "Meridian includes no advertising SDKs, marketing beacons, or third-party behavioral analytics. You can shred GeckoView storage, cookies, cache, and local history in one tap from the browser menu or settings.",
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun LegalSectionCard(
    heading: String,
    body: String,
) {
    val ext = LocalMeridianColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
