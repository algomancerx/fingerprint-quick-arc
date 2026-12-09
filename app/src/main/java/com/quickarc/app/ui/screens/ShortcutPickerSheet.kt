package com.quickarc.app.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quickarc.R
import com.quickarc.app.data.AppEntry
import com.quickarc.app.data.DirectShortcutEntry
import com.quickarc.app.data.ShortcutRepository
import com.quickarc.app.ui.components.DrawableOrFallback
import com.quickarc.app.ui.components.builtInIconRes
import com.quickarc.common.ShortcutAction

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutPickerSheet(
    slotIndex: Int,
    repository: ShortcutRepository,
    onSelect: (ShortcutAction?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var directShortcuts by remember { mutableStateOf<List<DirectShortcutEntry>>(emptyList()) }
    val builtIns = remember { repository.getBuiltInActions() }

    LaunchedEffect(Unit) {
        apps = repository.getInstalledApps()
        directShortcuts = repository.getDirectShortcuts()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Slot ${slotIndex + 1} Action",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = { onSelect(null) }) {
                    Text("Clear")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Quick") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Apps") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Shortcuts") }
                )
            }

            if (selectedTab != 0) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Filter") },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 420.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        items(builtIns) { builtIn ->
                            ListItem(
                                headlineContent = { Text(builtIn.label) },
                                leadingContent = {
                                    Icon(
                                        painter = painterResource(builtInIconRes(builtIn.action)),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelect(builtIn) }
                            )
                        }
                    }
                    1 -> {
                        val filtered = apps.filter {
                            searchQuery.isBlank() ||
                                it.action.label.contains(searchQuery, ignoreCase = true)
                        }
                        items(filtered, key = { "${it.action.packageName}:${it.action.activityName}" }) { app ->
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = app.action.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                supportingContent = {
                                    Text(
                                        text = app.action.packageName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingContent = {
                                    DrawableOrFallback(
                                        drawable = app.icon,
                                        fallbackRes = R.drawable.ic_apps,
                                        contentDescription = null,
                                        size = 32.dp,
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelect(app.action) }
                            )
                        }
                    }
                    2 -> {
                        val filtered = directShortcuts.filter {
                            searchQuery.isBlank() ||
                                it.action.label.contains(searchQuery, ignoreCase = true) ||
                                it.appLabel.contains(searchQuery, ignoreCase = true)
                        }
                        if (filtered.isEmpty()) {
                            item {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp)
                                ) {
                                    Text(
                                        text = "Direct shortcuts require launcher shortcut access",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { "${it.action.packageName}:${it.action.shortcutId}" }) { entry ->
                                ListItem(
                                    headlineContent = { Text(entry.action.label) },
                                    supportingContent = { Text(entry.appLabel) },
                                    leadingContent = {
                                        DrawableOrFallback(
                                            drawable = entry.icon,
                                            fallbackRes = R.drawable.ic_bolt,
                                            contentDescription = null,
                                            size = 32.dp,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onSelect(entry.action) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
