package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ContextMenuTarget
import com.example.ui.theme.LocalMeridianColors

@Composable
fun LinkContextDialog(
    target: ContextMenuTarget,
    onOpenInNewTab: (String) -> Unit,
    onOpenInPrivateTab: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onDownloadImage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ext = LocalMeridianColors.current
    val primaryUrl = target.linkUrl ?: target.imageUrl ?: return

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.borderStrong),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (target.imageUrl != null && target.linkUrl == null) "IMAGE ACTIONS" else "LINK ACTIONS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = primaryUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                HorizontalDivider(color = ext.borderSubtle)

                ContextActionRow(
                    icon = Icons.Default.Add,
                    label = "Open in New Tab",
                    onClick = { onOpenInNewTab(primaryUrl) },
                )
                ContextActionRow(
                    icon = Icons.Default.VisibilityOff,
                    label = "Open in Private Tab",
                    accent = true,
                    onClick = { onOpenInPrivateTab(primaryUrl) },
                )
                if (target.imageUrl != null) {
                    ContextActionRow(
                        icon = Icons.Default.Download,
                        label = "Download Image",
                        onClick = { onDownloadImage(target.imageUrl) },
                    )
                }
                ContextActionRow(
                    icon = Icons.Default.ContentCopy,
                    label = "Copy Address",
                    onClick = { onCopyUrl(primaryUrl) },
                )
                ContextActionRow(
                    icon = Icons.Default.Share,
                    label = "Share Address",
                    onClick = { onShareUrl(primaryUrl) },
                )

                HorizontalDivider(color = ext.borderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextActionRow(
    icon: ImageVector,
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
