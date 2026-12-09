package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.BrowserSettings
import com.example.data.model.BrowserTab
import com.example.data.remote.PasswordVaultRepository
import com.example.data.remote.SavedPassword
import com.example.data.remote.SyncedDeviceSessionDoc
import com.example.data.remote.VaultLoadState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMeridianColors
import com.example.ui.viewmodel.SyncViewModel
import com.example.ui.viewmodel.VaultViewModel
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountVaultSheet(
    currentUser: FirebaseUser?,
    syncVm: SyncViewModel?,
    currentSettings: BrowserSettings,
    currentTabs: List<BrowserTab>,
    activeTabHost: String,
    activeTabTitle: String,
    isLivePage: Boolean,
    isAuthBusy: Boolean,
    authError: String?,
    vaultRepository: PasswordVaultRepository,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenSyncedTab: (String) -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onAutofillCredential: (username: String, password: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDismiss)
    val ext = LocalMeridianColors.current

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
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "ACCOUNT, SYNC & VAULT",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = if (currentUser == null) {
                                "Cross-platform Gecko sync & encrypted account vault"
                            } else {
                                "Syncing bookmarks, settings, rules, open tabs & passwords"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("vault_close_button"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close account and sync")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (currentUser == null) {
                    SignedOutAccountView(
                        isAuthBusy = isAuthBusy,
                        authError = authError,
                        onSignInClick = onSignInClick,
                        onOpenTerms = onOpenTerms,
                        onOpenPrivacy = onOpenPrivacy,
                    )
                } else {
                    key(currentUser.uid) {
                        val vaultVm: VaultViewModel = viewModel(
                            key = "vault_${currentUser.uid}",
                            factory = viewModelFactory {
                                initializer {
                                    VaultViewModel(
                                        userId = currentUser.uid,
                                        repository = vaultRepository,
                                    )
                                }
                            },
                        )
                        SignedInAccountContent(
                            user = currentUser,
                            syncVm = syncVm,
                            vaultVm = vaultVm,
                            currentSettings = currentSettings,
                            currentTabs = currentTabs,
                            activeTabHost = activeTabHost,
                            activeTabTitle = activeTabTitle,
                            isLivePage = isLivePage,
                            onSignOutClick = onSignOutClick,
                            onOpenSyncedTab = onOpenSyncedTab,
                            onCopyText = onCopyText,
                            onAutofillCredential = onAutofillCredential,
                            onShowMessage = onShowMessage,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedOutAccountView(
    isAuthBusy: Boolean,
    authError: String?,
    onSignInClick: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit,
) {
    val ext = LocalMeridianColors.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.borderStrong),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ext.crimsonSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Sign in to Meridian Sync",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = "Sync across Android GeckoView & Desktop Gecko",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = "Signing in with Google enables your per-user Meridian Sync profile and Password Vault. Choose exactly what syncs across devices: bookmarks, browser preferences, custom shield rules, open standard tabs, saved passwords, and opt-in history. Private tabs never leave your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (!authError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ext.crimsonSoft,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = authError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Button(
                    onClick = onSignInClick,
                    enabled = !isAuthBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("vault_google_sign_in_button"),
                ) {
                    if (isAuthBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Login,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Review before signing in",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onOpenTerms,
                        modifier = Modifier.testTag("vault_terms_link"),
                    ) {
                        Text("Terms")
                    }
                    TextButton(
                        onClick = onOpenPrivacy,
                        modifier = Modifier.testTag("vault_privacy_link"),
                    ) {
                        Text("Privacy")
                    }
                }
            }
        }
    }
}

@Composable
private fun SignedInAccountContent(
    user: FirebaseUser,
    syncVm: SyncViewModel?,
    vaultVm: VaultViewModel,
    currentSettings: BrowserSettings,
    currentTabs: List<BrowserTab>,
    activeTabHost: String,
    activeTabTitle: String,
    isLivePage: Boolean,
    onSignOutClick: () -> Unit,
    onOpenSyncedTab: (String) -> Unit,
    onCopyText: (label: String, value: String) -> Unit,
    onAutofillCredential: (username: String, password: String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalMeridianColors.current
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Browser Sync, 1 = Password Vault

    val vaultState by vaultVm.uiState.collectAsStateWithLifecycle()
    val syncState = syncVm?.uiState?.collectAsStateWithLifecycle()?.value

    var editingEntry by remember { mutableStateOf<SavedPassword?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var pendingDeleteEntry by remember { mutableStateOf<SavedPassword?>(null) }

    LaunchedEffect(vaultState.feedbackMessage, vaultState.errorMessage) {
        val msg = vaultState.feedbackMessage ?: vaultState.errorMessage
        if (msg != null) {
            onShowMessage(msg)
            vaultVm.clearMessages()
        }
    }

    LaunchedEffect(syncState?.feedbackMessage, syncState?.errorMessage) {
        val msg = syncState?.feedbackMessage ?: syncState?.errorMessage
        if (msg != null) {
            onShowMessage(msg)
            syncVm?.clearMessages()
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Account Profile Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val initial = (user.displayName?.firstOrNull()
                    ?: user.email?.firstOrNull()
                    ?: 'M').uppercaseChar().toString()
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ext.crimsonSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName?.takeIf { it.isNotBlank() } ?: "Meridian Account",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = user.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onSignOutClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ext.borderStrong),
                    modifier = Modifier.testTag("vault_sign_out_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Sign Out")
                }
            }
        }

        // Section Switcher: Browser Sync | Password Vault
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SectionChip(
                selected = selectedSection == 0,
                icon = Icons.Default.CloudSync,
                label = "Browser Sync",
                onClick = { selectedSection = 0 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("account_tab_sync"),
            )
            SectionChip(
                selected = selectedSection == 1,
                icon = Icons.Default.Key,
                label = "Password Vault",
                onClick = { selectedSection = 1 },
                modifier = Modifier
                    .weight(1f)
                    .testTag("account_tab_vault"),
            )
        }

        if (selectedSection == 0) {
            if (syncVm != null && syncState != null) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.borderStrong),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDone,
                                            contentDescription = null,
                                            tint = if (syncState.syncPreferences.syncEnabled) {
                                                ext.secureGreen
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Column {
                                            Text(
                                                text = "Cross-Platform Browser Sync",
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            val timeText = syncState.lastSyncedAtMillis?.let {
                                                "Last synced ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(it))}"
                                            } ?: "Ready to sync with your other Meridian devices"
                                            Text(
                                                text = timeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = syncState.syncPreferences.syncEnabled,
                                        onCheckedChange = syncVm::setSyncEnabled,
                                    )
                                }

                                Button(
                                    onClick = { syncVm.syncNow(currentSettings, currentTabs) },
                                    enabled = syncState.syncPreferences.syncEnabled && !syncState.isSyncing,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .testTag("sync_now_button"),
                                ) {
                                    if (syncState.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("Syncing...")
                                    } else {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text("Sync Now", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "SYNC CATEGORIES",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 8.dp),
                                )
                                SyncToggleRow(
                                    title = "Bookmarks & Quick Dials",
                                    subtitle = "Sync saved bookmarks and pinned start page shortcuts",
                                    checked = syncState.syncPreferences.syncBookmarks,
                                    enabled = syncState.syncPreferences.syncEnabled,
                                    onCheckedChange = syncVm::setSyncBookmarks,
                                )
                                HorizontalDivider(color = ext.borderSubtle)
                                SyncToggleRow(
                                    title = "Settings & Privacy Preferences",
                                    subtitle = "Sync palette, toolbar layout, search engine, and Gecko shields",
                                    checked = syncState.syncPreferences.syncSettings,
                                    enabled = syncState.syncPreferences.syncEnabled,
                                    onCheckedChange = syncVm::setSyncSettings,
                                )
                                HorizontalDivider(color = ext.borderSubtle)
                                SyncToggleRow(
                                    title = "Custom Shield Rules",
                                    subtitle = "Sync per-domain block and allow host exceptions",
                                    checked = syncState.syncPreferences.syncRules,
                                    enabled = syncState.syncPreferences.syncEnabled,
                                    onCheckedChange = syncVm::setSyncRules,
                                )
                                HorizontalDivider(color = ext.borderSubtle)
                                SyncToggleRow(
                                    title = "Open Standard Tabs",
                                    subtitle = "Share open non-private tabs across Android & Desktop Gecko",
                                    checked = syncState.syncPreferences.syncTabs,
                                    enabled = syncState.syncPreferences.syncEnabled,
                                    onCheckedChange = syncVm::setSyncTabs,
                                )
                                HorizontalDivider(color = ext.borderSubtle)
                                SyncToggleRow(
                                    title = "Standard History (Opt-in)",
                                    subtitle = "Off by default; Private tabs never sync or record history",
                                    checked = syncState.syncPreferences.syncHistory,
                                    enabled = syncState.syncPreferences.syncEnabled,
                                    onCheckedChange = syncVm::setSyncHistory,
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "OPEN TABS FROM OTHER DEVICES",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }

                    if (syncState.otherDevices.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, ext.borderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Devices,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "No other synced devices yet",
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = "Sign into Meridian on another phone or Desktop Gecko build to pick up open standard tabs here.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(syncState.otherDevices, key = { it.id }) { device ->
                            SyncedDeviceCard(
                                device = device,
                                onOpenTab = onOpenSyncedTab,
                            )
                        }
                    }
                }
            }
        } else {
            // Password Vault Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = vaultState.searchQuery,
                    onValueChange = vaultVm::updateSearchQuery,
                    placeholder = { Text("Search site or username") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("vault_search_input"),
                )
                Button(
                    onClick = {
                        editingEntry = null
                        showEditorDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("vault_add_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Add")
                }
            }

            when (val loadState = vaultState.loadState) {
                is VaultLoadState.Loading -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is VaultLoadState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ext.crimsonSoft,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = loadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                is VaultLoadState.Success -> {
                    val items = vaultState.filteredEntries
                    if (items.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, ext.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                                Text(
                                    text = if (vaultState.searchQuery.isBlank()) "No saved passwords yet" else "No matching logins",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Tap Add to store a site login and generate strong passwords.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(items, key = { it.id }) { entry ->
                                val matchesActiveHost = isLivePage &&
                                    activeTabHost.isNotBlank() &&
                                    (entry.siteHost.equals(activeTabHost, ignoreCase = true) ||
                                        activeTabHost.endsWith(".${entry.siteHost}", ignoreCase = true))

                                SavedPasswordCard(
                                    entry = entry,
                                    matchesActiveTab = matchesActiveHost,
                                    showAutofill = isLivePage,
                                    onCopyUsername = { onCopyText("Username", entry.username) },
                                    onCopyPassword = { onCopyText("Password", entry.passwordValue) },
                                    onAutofill = {
                                        onAutofillCredential(entry.username, entry.passwordValue)
                                    },
                                    onEdit = {
                                        editingEntry = entry
                                        showEditorDialog = true
                                    },
                                    onDelete = { pendingDeleteEntry = entry },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        PasswordEditorDialog(
            initialEntry = editingEntry,
            defaultHost = activeTabHost,
            defaultTitle = activeTabTitle,
            isBusy = vaultState.isBusy,
            onDismiss = { showEditorDialog = false },
            onSave = { host, title, userField, passField, notes ->
                vaultVm.saveCredential(
                    entryId = editingEntry?.id,
                    siteHost = host,
                    siteTitle = title,
                    username = userField,
                    passwordValue = passField,
                    notes = notes,
                    onSaved = { showEditorDialog = false },
                )
            },
        )
    }

    pendingDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEntry = null },
            title = { Text("Delete saved password?") },
            text = { Text("Remove login for ${entry.siteTitle} (${entry.username}) from your Meridian vault?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        vaultVm.deleteCredential(entry.id)
                        pendingDeleteEntry = null
                    },
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEntry = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun SectionChip(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalMeridianColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ext.crimsonSoft else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else ext.borderSubtle,
        ),
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun SyncToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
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
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SyncedDeviceCard(
    device: SyncedDeviceSessionDoc,
    onOpenTab: (String) -> Unit,
) {
    val ext = LocalMeridianColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Devices,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.deviceName.ifBlank { "Meridian Device" },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "${device.platform.ifBlank { "Gecko" }} • ${device.tabs.size} open tab(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (device.tabs.isNotEmpty()) {
                HorizontalDivider(color = ext.borderSubtle)
                device.tabs.forEach { tab ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenTab(tab.url) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = tab.title.ifBlank { tab.url },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = tab.url,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowOutward,
                            contentDescription = "Open synced tab",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedPasswordCard(
    entry: SavedPassword,
    matchesActiveTab: Boolean,
    showAutofill: Boolean,
    onCopyUsername: () -> Unit,
    onCopyPassword: () -> Unit,
    onAutofill: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val ext = LocalMeridianColors.current
    var revealPassword by remember(entry.id) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (matchesActiveTab) MaterialTheme.colorScheme.primary else ext.borderSubtle,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = entry.siteTitle,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (matchesActiveTab) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ext.crimsonSoft,
                            ) {
                                Text(
                                    text = "CURRENT SITE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = entry.siteHost,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit credential", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete credential",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = ext.borderSubtle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "USERNAME",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = entry.username,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onCopyUsername, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy username", modifier = Modifier.size(18.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PASSWORD",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (revealPassword) entry.passwordValue else "••••••••••••",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row {
                    IconButton(
                        onClick = { revealPassword = !revealPassword },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = if (revealPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (revealPassword) "Hide password" else "Show password",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onCopyPassword, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy password", modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (entry.notes.isNotBlank()) {
                Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showAutofill) {
                OutlinedButton(
                    onClick = onAutofill,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ext.borderStrong),
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                ) {
                    Text("Fill into Active Page", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun PasswordEditorDialog(
    initialEntry: SavedPassword?,
    defaultHost: String,
    defaultTitle: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (host: String, title: String, username: String, password: String, notes: String) -> Unit,
) {
    var host by remember(initialEntry) {
        mutableStateOf(initialEntry?.siteHost ?: defaultHost)
    }
    var title by remember(initialEntry) {
        mutableStateOf(
            initialEntry?.siteTitle ?: defaultTitle.takeIf { it.isNotBlank() && it != "New Tab" && it != "Private Tab" }.orEmpty(),
        )
    }
    var username by remember(initialEntry) { mutableStateOf(initialEntry?.username.orEmpty()) }
    var password by remember(initialEntry) { mutableStateOf(initialEntry?.passwordValue.orEmpty()) }
    var notes by remember(initialEntry) { mutableStateOf(initialEntry?.notes.orEmpty()) }
    var showPassword by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialEntry == null) "Save Site Password" else "Edit Saved Password")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it; localError = null },
                    label = { Text("Website Domain") },
                    placeholder = { Text("github.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Label / Site Name") },
                    placeholder = { Text("GitHub") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; localError = null },
                    label = { Text("Username or Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; localError = null },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            password = VaultViewModel.generateStrongPassword()
                            showPassword = true
                            localError = null
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Generate strong 18-character password",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (localError != null) {
                    Text(
                        text = localError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        host.isBlank() -> localError = "Enter the website domain."
                        username.isBlank() -> localError = "Enter a username or email."
                        password.isBlank() -> localError = "Enter or generate a password."
                        else -> onSave(host, title.ifBlank { host }, username, password, notes)
                    }
                },
                enabled = !isBusy,
            ) {
                Text(if (isBusy) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
