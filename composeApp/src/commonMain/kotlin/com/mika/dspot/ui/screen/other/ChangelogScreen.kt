package com.mika.dspot.ui.screen.other

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.mika.dspot.extension.barBlurStyle
import com.mika.dspot.ui.component.RippleIconButton
import com.mika.dspot.ui.icon.ArrowBackIosNew
import com.mika.dspot.ui.icon.SimpIcons
import com.mika.dspot.ui.theme.typo
import com.mika.dspot.utils.VersionManager
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dspot.composeapp.generated.resources.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.stringResource

// ── Data model ───────────────────────────────────────────────────────────────

@Serializable
data class ChangelogEntry(
    val version: String,
    val date: String,
    val changes: List<ChangeItem>,
)

@Serializable
data class ChangeItem(
    val type: String, // "new" | "improvement" | "fix"
    val text: String,
)

private enum class ChangelogFilter(val label: String, val typeKey: String?) {
    ALL("All", null),
    NEW("New", "new"),
    IMPROVEMENT("Improved", "improvement"),
    FIX("Fixes", "fix"),
}

private val changelogJson = Json { ignoreUnknownKeys = true }

private fun parseSemVer(version: String): List<Int> =
    version
        .trimStart('v', 'V')
        .substringBefore('-')
        .split('.')
        .map { it.toIntOrNull() ?: 0 }

private fun compareSemVerDesc(a: ChangelogEntry, b: ChangelogEntry): Int {
    val va = parseSemVer(a.version)
    val vb = parseSemVer(b.version)
    val maxLen = maxOf(va.size, vb.size)
    for (i in 0 until maxLen) {
        val pa = va.getOrElse(i) { 0 }
        val pb = vb.getOrElse(i) { 0 }
        if (pa != pb) return pb.compareTo(pa)
    }
    return 0
}

suspend fun loadChangelogEntries(): List<ChangelogEntry> =
    runCatching {
        val raw = Res.readBytes("files/changelog.json").decodeToString()
        changelogJson.decodeFromString<List<ChangelogEntry>>(raw).sortedWith(::compareSemVerDesc)
    }.getOrDefault(emptyList())

// ── Screen ───────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogScreen(
    paddingValues: PaddingValues,
    navController: NavController,
) {
    val hazeState = rememberHazeState()
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var topAppBarHeight by remember { mutableStateOf(0.dp) }
    var selectedFilter by rememberSaveable { mutableStateOf(ChangelogFilter.ALL) }
    val currentVersion = remember { VersionManager.getVersionName() }

    val isAtTop by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }

    val changelog by produceState<List<ChangelogEntry>>(initialValue = emptyList()) {
        value = loadChangelogEntries()
    }

    val filteredChangelog = remember(changelog, selectedFilter) {
        if (selectedFilter.typeKey == null) {
            changelog
        } else {
            changelog.mapNotNull { entry ->
                val matching = entry.changes.filter { it.type == selectedFilter.typeKey }
                if (matching.isEmpty()) null else entry.copy(changes = matching)
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().hazeSource(hazeState),
    ) {
        LazyColumn(
            state = listState,
            contentPadding =
                PaddingValues(
                    top = topAppBarHeight + paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "filter_row") {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChangelogFilter.entries.forEach { filter ->
                        val selected = selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = filter.label,
                                    style = typo().labelMedium,
                                )
                            },
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                        )
                    }
                }
            }

            itemsIndexed(
                items = filteredChangelog,
                key = { _, entry -> entry.version },
            ) { index, entry ->
                ChangelogCard(
                    entry = entry,
                    isLatest = index == 0 && selectedFilter == ChangelogFilter.ALL,
                    isCurrent = entry.version == currentVersion,
                )
            }
        }
    }

    val barTint = MaterialTheme.colorScheme.background
    AnimatedContent(
        targetState = isAtTop,
        transitionSpec = {
            fadeIn(tween(300)).togetherWith(fadeOut(tween(300)))
        },
    ) { atTop ->
        Column(
            Modifier
                .then(
                    if (atTop) {
                        Modifier
                    } else {
                        Modifier.hazeBlur(HazeInput.Sources(hazeState), barBlurStyle(barTint, 0.3f))
                    },
                ).onGloballyPositioned { coordinates ->
                    topAppBarHeight = with(density) { coordinates.size.height.toDp() }
                },
        ) {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(Res.string.changelog),
                        style = typo().titleMedium,
                    )
                },
                navigationIcon = {
                    RippleIconButton(
                        imageVector = SimpIcons.ArrowBackIosNew,
                        tint = MaterialTheme.colorScheme.onSurface,
                    ) {
                        navController.navigateUp()
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                    ),
            )
        }
    }
}

// ── What's New pop-up dialog ─────────────────────────────────────────────────

@Composable
fun WhatsNewDialog(
    entry: ChangelogEntry,
    onDismiss: () -> Unit,
    onSeeAllChanges: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "What's New",
                    style = typo().titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "v${entry.version}",
                        style = typo().labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = entry.date,
                    style = typo().bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GroupedChangesList(changes = entry.changes)
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Got it")
            }
        },
        dismissButton = {
            TextButton(onClick = onSeeAllChanges) {
                Text("See all changes")
            }
        },
    )
}

// ── Changelog card ───────────────────────────────────────────────────────────

@Composable
private fun ChangelogCard(
    entry: ChangelogEntry,
    isLatest: Boolean,
    isCurrent: Boolean,
) {
    var expanded by rememberSaveable(entry.version) { mutableStateOf(isLatest || isCurrent) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 90f else -90f,
        animationSpec = tween(250),
        label = "chevron_rotation",
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header row — tap to expand/collapse
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                // Version badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color =
                        if (isLatest || isCurrent) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                ) {
                    Text(
                        text = "v${entry.version}",
                        style = typo().labelMedium.copy(fontWeight = FontWeight.Bold),
                        color =
                            if (isLatest || isCurrent) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                // Date
                Text(
                    text = entry.date,
                    style = typo().bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )

                // Current installed badge
                if (isCurrent) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = "Current",
                            style = typo().labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                // Latest pill
                if (isLatest) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "Latest",
                            style = typo().labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }

                // Chevron — ArrowBackIosNew rotated to act as expand/collapse indicator
                Icon(
                    imageVector = SimpIcons.ArrowBackIosNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp).rotate(rotation),
                )
            }

            // Collapsible change list
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(200)) + expandVertically(tween(250)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                    GroupedChangesList(changes = entry.changes)
                }
            }
        }
    }
}

@Composable
private fun GroupedChangesList(changes: List<ChangeItem>) {
    val sections =
        listOf(
            "new" to "What's New",
            "improvement" to "Improvements",
            "fix" to "Bug Fixes",
        )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        sections.forEach { (typeKey, header) ->
            val items = changes.filter { it.type == typeKey }
            if (items.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = header,
                        style = typo().labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    items.forEach { change ->
                        ChangeRow(change = change)
                    }
                }
            }
        }
    }
}

// ── Single change row ────────────────────────────────────────────────────────

@Composable
private fun ChangeRow(change: ChangeItem) {
    val (chipColor, chipText, chipTextColor) =
        when (change.type) {
            "new" ->
                Triple(
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f),
                    "New",
                    MaterialTheme.colorScheme.tertiary,
                )
            "improvement" ->
                Triple(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    "Improved",
                    MaterialTheme.colorScheme.primary,
                )
            else ->
                Triple(
                    MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    "Fix",
                    MaterialTheme.colorScheme.error,
                )
        }

    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = chipColor,
        ) {
            Text(
                text = chipText,
                style = typo().labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 10.sp),
                color = chipTextColor,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = change.text,
            style = typo().bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}
