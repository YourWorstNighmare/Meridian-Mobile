package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.local.HistoryEntity
import com.example.data.model.ActiveOverlay
import com.example.data.model.BrowserSettings
import com.example.data.model.BrowserTab
import com.example.data.model.SecurityState
import com.example.data.model.ToolbarPosition
import com.example.privacy.PrivacyEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMeridianColors
import com.example.ui.viewmodel.FindInPageState

@Composable
fun MeridianDesktopTabStrip(
    tabs: List<BrowserTab>,
    activeTabId: String,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewStandardTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalMeridianColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(tabs, key = { it.id }) { tab ->
                    val isActive = tab.id == activeTabId
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) MaterialTheme.colorScheme.surface else ext.surfaceElevated.copy(alpha = 0.6f),
                        border = BorderStroke(
                            1.dp,
                            when {
                                isActive && tab.isPrivate -> MaterialTheme.colorScheme.primary
                                isActive -> ext.borderStrong
                                else -> ext.borderSubtle
                            },
                        ),
                        modifier = Modifier
                            .widthIn(min = 140.dp, max = 210.dp)
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTab(tab.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (tab.isPrivate) Icons.Default.VisibilityOff else Icons.Default.Public,
                                contentDescription = null,
                                tint = if (tab.isPrivate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onCloseTab(tab.id) },
                                modifier = Modifier.size(22.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close tab ${tab.title}",
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
            IconButton(
                onClick = onNewStandardTab,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Tab", modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onNewPrivateTab,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.VisibilityOff,
                    contentDescription = "New Private Tab",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun MeridianBrowserBar(
    tab: BrowserTab,
    tabCount: Int,
    settings: BrowserSettings,
    omniboxText: String,
    isOmniboxFocused: Boolean,
    isBookmarked: Boolean,
    focusRequester: FocusRequester,
    onOmniboxTextChange: (String) -> Unit,
    onOmniboxFocusChange: (Boolean) -> Unit,
    onSubmitOmnibox: (String) -> Unit,
    onSwipeSwitchTab: (Int) -> Unit,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onReloadOrStop: () -> Unit,
    onOpenShield: () -> Unit,
    onOpenTabs: () -> Unit,
    onToggleBookmark: () -> Unit,
    onNewStandardTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onOpenReaderMode: () -> Unit,
    onSharePage: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onOpenOverlay: (ActiveOverlay) -> Unit,
    onShredAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalMeridianColors.current
    val focusManager = LocalFocusManager.current
    var menuExpanded by remember { mutableStateOf(false) }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    val progressFraction by animateFloatAsState(
        targetValue = if (tab.isLoading) (tab.progress / 100f).coerceIn(0.08f, 1f) else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "page_progress",
    )

    val containerColor = MaterialTheme.colorScheme.surface
    val borderColor = when {
        isOmniboxFocused -> MaterialTheme.colorScheme.primary
        tab.isPrivate -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        else -> ext.borderSubtle
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (settings.toolbarPosition == ToolbarPosition.BOTTOM) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(ext.borderSubtle),
                ) {
                    if (tab.isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(2.dp)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = 12.dp,
                        vertical = if (settings.compactToolbar) 6.dp else 8.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(if (settings.compactToolbar) 4.dp else 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .pointerInput(isOmniboxFocused, tabCount) {
                                if (!isOmniboxFocused && tabCount > 1) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragAccumulator = 0f },
                                        onHorizontalDrag = { _, dragAmount ->
                                            dragAccumulator += dragAmount
                                        },
                                        onDragEnd = {
                                            if (dragAccumulator > 90f) {
                                                onSwipeSwitchTab(-1)
                                            } else if (dragAccumulator < -90f) {
                                                onSwipeSwitchTab(1)
                                            }
                                            dragAccumulator = 0f
                                        },
                                    )
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = ext.surfaceElevated,
                        border = BorderStroke(1.dp, borderColor),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenShield)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("shield_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val shieldTint = when {
                                        tab.isPrivate -> MaterialTheme.colorScheme.primary
                                        tab.securityState == SecurityState.INSECURE_HTTP -> ext.warningAmber
                                        tab.securityState == SecurityState.SECURE_HTTPS -> ext.secureGreen
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    val icon = when {
                                        tab.isPrivate -> Icons.Default.VisibilityOff
                                        tab.securityState == SecurityState.INSECURE_HTTP -> Icons.Default.GppBad
                                        tab.securityState == SecurityState.SECURE_HTTPS -> Icons.Default.Lock
                                        else -> Icons.Default.Shield
                                    }
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = stringResource(R.string.cd_shield),
                                        tint = shieldTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    if (tab.blockedRequests.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(ext.crimsonSoft)
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = tab.blockedRequests.size.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                val displayHint = if (tab.isPrivate) {
                                    stringResource(R.string.private_search_hint)
                                } else {
                                    stringResource(R.string.search_hint)
                                }
                                if (omniboxText.isEmpty()) {
                                    Text(
                                        text = displayHint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = omniboxText,
                                    onValueChange = onOmniboxTextChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 13.sp,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Go,
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onGo = {
                                            focusManager.clearFocus()
                                            onSubmitOmnibox(omniboxText)
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .onFocusChanged { state ->
                                            onOmniboxFocusChange(state.isFocused)
                                        }
                                        .testTag("omnibox_input"),
                                )
                            }

                            if (isOmniboxFocused && omniboxText.isNotEmpty()) {
                                IconButton(
                                    onClick = { onOmniboxTextChange("") },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("omnibox_clear_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear address",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else if (!tab.isHomePage) {
                                IconButton(
                                    onClick = onReloadOrStop,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("reload_stop_button"),
                                ) {
                                    Icon(
                                        imageVector = if (tab.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                        contentDescription = stringResource(
                                            if (tab.isLoading) R.string.cd_stop else R.string.cd_reload,
                                        ),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = 1.5.dp,
                                color = if (tab.isPrivate) MaterialTheme.colorScheme.primary else ext.borderStrong,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .background(
                                if (tab.isPrivate) ext.crimsonSoft else ext.surfaceElevated,
                            )
                            .clickable(onClick = onOpenTabs)
                            .testTag("tabs_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tabCount.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (tab.isPrivate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("browser_menu_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.cd_menu),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier
                                .widthIn(min = 230.dp)
                                .background(MaterialTheme.colorScheme.surface),
                        ) {
                            DropdownMenuItem(
                                text = { Text("New Tab") },
                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onNewStandardTab()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "New Private Tab",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onNewPrivateTab()
                                },
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            if (!tab.isHomePage) {
                                DropdownMenuItem(
                                    text = { Text(if (isBookmarked) "Remove Bookmark" else "Bookmark Page") },
                                    leadingIcon = {
                                        Icon(
                                            if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                            contentDescription = null,
                                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleBookmark()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Reader View") },
                                    leadingIcon = { Icon(Icons.Default.MenuBook, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenReaderMode()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Find in Page") },
                                    leadingIcon = { Icon(Icons.Default.FindInPage, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenFindInPage()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share Clean URL") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onSharePage()
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(if (tab.desktopMode) "Mobile Site" else "Desktop Site")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.DesktopWindows,
                                            contentDescription = null,
                                            tint = if (tab.desktopMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleDesktopMode()
                                    },
                                )
                                HorizontalDivider(color = ext.borderSubtle)
                            }
                            DropdownMenuItem(
                                text = { Text("Bookmarks") },
                                leadingIcon = { Icon(Icons.Default.Bookmarks, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenOverlay(ActiveOverlay.BOOKMARKS)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Local History") },
                                leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenOverlay(ActiveOverlay.HISTORY)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Downloads") },
                                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenOverlay(ActiveOverlay.DOWNLOADS)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Account, Sync & Vault") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Key,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenOverlay(ActiveOverlay.ACCOUNT_VAULT)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Privacy & Customize") },
                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenOverlay(ActiveOverlay.SETTINGS)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("About Meridian") },
                                leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenOverlay(ActiveOverlay.ABOUT)
                                },
                            )
                            HorizontalDivider(color = ext.borderSubtle)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "Shred Browsing Data",
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.DeleteSweep,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onShredAll()
                                },
                            )
                        }
                    }
                }

                if (!settings.compactToolbar || !tab.isHomePage) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            enabled = !tab.isHomePage,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("nav_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = if (!tab.isHomePage) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = onForward,
                            enabled = tab.canGoForward && !tab.isHomePage,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("nav_forward_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.cd_forward),
                                tint = if (tab.canGoForward && !tab.isHomePage) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = onHome,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("nav_home_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = stringResource(R.string.cd_home),
                                tint = if (tab.isHomePage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = if (tab.isHomePage) {
                                { onOpenOverlay(ActiveOverlay.BOOKMARKS) }
                            } else {
                                onToggleBookmark
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("nav_bookmark_button"),
                        ) {
                            Icon(
                                imageVector = if (!tab.isHomePage && isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = stringResource(R.string.cd_bookmark),
                                tint = if (!tab.isHomePage && isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = onShredAll,
                            modifier = Modifier
                                .size(42.dp)
                                .testTag("nav_shred_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = stringResource(R.string.cd_shred),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (settings.toolbarPosition == ToolbarPosition.TOP) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(ext.borderSubtle),
                ) {
                    if (tab.isLoading) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(2.dp)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FindInPageBar(
    state: FindInPageState,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalMeridianColors.current
    AnimatedVisibility(
        visible = state.isActive,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.borderSubtle),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (state.query.isEmpty()) {
                        Text(
                            text = "Find in page...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("find_in_page_input"),
                    )
                }
                Text(
                    text = if (state.totalMatches > 0) "${state.activeIndex + 1}/${state.totalMatches}" else "0/0",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onPrev, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match")
                }
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match")
                }
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close find")
                }
            }
        }
    }
}

@Composable
fun OmniboxSuggestionsOverlay(
    query: String,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntity>,
    history: List<HistoryEntity>,
    onSelectUrl: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalMeridianColors.current
    val trimmed = query.trim()

    val matchedBookmarks = remember(trimmed, bookmarks) {
        if (trimmed.isEmpty()) bookmarks.take(4)
        else bookmarks.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.url.contains(trimmed, ignoreCase = true)
        }.take(4)
    }

    val matchedHistory = remember(trimmed, history) {
        if (trimmed.isEmpty()) emptyList()
        else history.filter {
            it.title.contains(trimmed, ignoreCase = true) ||
                it.url.contains(trimmed, ignoreCase = true)
        }.distinctBy { it.url }.take(4)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onDismiss),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.borderStrong),
            shadowElevation = 10.dp,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .padding(vertical = 6.dp),
            ) {
                if (trimmed.isNotEmpty()) {
                    val resolved = PrivacyEngine.resolveOmniboxInput(
                        rawInput = trimmed,
                        searchEngine = settings.searchEngine,
                        httpsFirstEnabled = settings.httpsFirstEnabled,
                    )
                    val isDirectUrl = !trimmed.contains(" ") && trimmed.contains(".")
                    item {
                        SuggestionRow(
                            icon = if (isDirectUrl) Icons.Default.Public else Icons.Default.Search,
                            title = if (isDirectUrl) "Open $trimmed" else "Search \"$trimmed\"",
                            subtitle = if (isDirectUrl) resolved else "via ${settings.searchEngine.displayName}",
                            isPrimary = true,
                            onClick = { onSelectUrl(resolved) },
                        )
                    }
                }

                items(matchedBookmarks, key = { "bm_${it.id}" }) { bm ->
                    SuggestionRow(
                        icon = Icons.Default.Bookmark,
                        title = bm.title,
                        subtitle = bm.url,
                        isPrimary = false,
                        onClick = { onSelectUrl(bm.url) },
                    )
                }

                items(matchedHistory, key = { "hs_${it.id}" }) { item ->
                    SuggestionRow(
                        icon = Icons.Default.History,
                        title = item.title,
                        subtitle = item.url,
                        isPrimary = false,
                        onClick = { onSelectUrl(item.url) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                    if (isPrimary) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
