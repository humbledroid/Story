package com.humbledroid.story.presentation.board

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.humbledroid.story.domain.model.Entry
import com.humbledroid.story.navigation.LocalSharedTransitionScope
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime

private const val MIN_ENTRY_CHARS = 180

@Composable
fun BoardScreen(
    viewModel: BoardViewModel,
    date: LocalDate,
    dayNumber: Int,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val sharedTransitionScope = LocalSharedTransitionScope.current
    val animatedContentScope = LocalNavAnimatedContentScope.current

    LaunchedEffect(Unit) { viewModel.init(date, dayNumber) }

    val sharedBoundsModifier = if (sharedTransitionScope != null) {
        with(sharedTransitionScope) {
            Modifier.sharedBounds(
                rememberSharedContentState(key = "day-card-$dayNumber"),
                animatedVisibilityScope = animatedContentScope,
                enter = fadeIn(tween(450, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(450, easing = FastOutSlowInEasing)),
                boundsTransform = { _, _ ->
                    tween(durationMillis = 450, easing = FastOutSlowInEasing)
                },
            )
        }
    } else {
        Modifier
    }

    Column(
        modifier = sharedBoundsModifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        BoardHeader(
            dayNumber = state.dayNumber,
            date = state.date,
            isLocked = state.isLocked,
            isSyncing = state.isSyncing,
            isPartnerOnline = state.isPartnerOnline,
            onBack = onBack
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

        val entries = state.dailyLog?.entries ?: emptyList()
        val listState = rememberLazyListState()

        LaunchedEffect(entries.size) {
            if (entries.isNotEmpty()) listState.animateScrollToItem(entries.size - 1)
        }

        if (entries.isEmpty() && !state.isSyncing) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Nothing written today yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
                    val isMe = entry.authorPublicKey == state.myPublicKey
                    val plaintext = state.decryptedEntries[entry.id] ?: "…"
                    EntryCard(
                        entry = entry,
                        plaintext = plaintext,
                        isMe = isMe,
                        isFirst = index == 0
                    )
                }
            }
        }

        if (!state.isLocked) {
            Text(
                text = "Entries cannot be edited or deleted",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 4.dp)
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

        val error = state.error
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        if (state.isLocked) {
            LockedBanner()
        } else {
            EntryInput(
                text = state.inputText,
                isSubmitting = state.isSubmitting,
                onTextChange = viewModel::onInputChanged,
                onSubmit = viewModel::submitEntry
            )
        }
    }
}

// ── Entry card ────────────────────────────────────────────────────────────────

@Composable
private fun EntryCard(
    entry: Entry,
    plaintext: String,
    isMe: Boolean,
    isFirst: Boolean,
) {
    val timeStr = remember(entry.createdAt) {
        val local = entry.createdAt.toLocalDateTime(TimeZone.currentSystemDefault())
        "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}"
    }
    val label = if (isMe) "You" else "Partner"
    val labelColor = if (isMe)
        MaterialTheme.colorScheme.primary
    else
        MaterialTheme.colorScheme.secondary
    val statusLabel = if (entry.isPending) "$label · $timeStr · sending…" else "$label · $timeStr"

    Column(modifier = Modifier.fillMaxWidth()) {
        // Connector: floating label pill, with a connecting line for all but the first entry
        EntryConnector(
            label = statusLabel,
            labelColor = labelColor,
            showLine = !isFirst
        )

        // Card — light elevated for me, dark elevated for partner
        val (containerColor, contentColor) = if (isMe) {
            MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.inverseSurface to MaterialTheme.colorScheme.inverseOnSurface
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            colors = CardDefaults.cardColors(
                containerColor = containerColor,
                contentColor = contentColor
            )
        ) {
            Text(
                text = plaintext,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)
            )
        }
    }
}

@Composable
private fun EntryConnector(label: String, labelColor: Color, showLine: Boolean) {
    val bgColor = MaterialTheme.colorScheme.background
    val lineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (showLine) 52.dp else 28.dp),
        contentAlignment = Alignment.Center
    ) {
        if (showLine) {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(lineColor)
            )
        }
        // Label pill — opaque background punches through the line
        Box(
            modifier = Modifier
                .background(bgColor, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = labelColor.copy(alpha = 0.85f)
            )
        }
    }
}

// ── Header ────────────────────────────────────────────────────────────────────

@Composable
private fun BoardHeader(
    dayNumber: Int,
    date: LocalDate,
    isLocked: Boolean,
    isSyncing: Boolean,
    isPartnerOnline: Boolean,
    onBack: () -> Unit
) {
    val dateStr = remember(date) {
        date.format(LocalDate.Format {
            dayOfMonth()
            char(' ')
            monthName(MonthNames.ENGLISH_FULL)
            char(' ')
            year()
        })
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Text(
                text = "←",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Day $dayNumber",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = dateStr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            if (isLocked) {
                Text(
                    text = "READ ONLY",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }
        // Right-side indicators: presence dot + sync spinner
        Column(horizontalAlignment = Alignment.End) {
            if (isPartnerOnline) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50))
                    )
                    Text(
                        text = "Partner online",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF4CAF50)
                    )
                }
            }
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 1.5.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
            }
        }
    }
}

// ── Input ─────────────────────────────────────────────────────────────────────

@Composable
private fun EntryInput(
    text: String,
    isSubmitting: Boolean,
    onTextChange: (String) -> Unit,
    onSubmit: () -> Unit
) {
    val canSubmit = text.length >= MIN_ENTRY_CHARS && !isSubmitting

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(onSend = { if (canSubmit) onSubmit() }),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) {
                            Text(
                                text = "Write something…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                        }
                        inner()
                    }
                }
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (canSubmit) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    IconButton(onClick = onSubmit, enabled = canSubmit) {
                        Text(
                            text = "→",
                            style = MaterialTheme.typography.titleLarge,
                            color = if (canSubmit) MaterialTheme.colorScheme.onPrimary
                                    else Color.Transparent
                        )
                    }
                }
            }
        }

        // Character count — shown until the minimum is met
        if (text.isNotEmpty() && text.length < MIN_ENTRY_CHARS) {
            Text(
                text = "${text.length} / $MIN_ENTRY_CHARS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(end = 64.dp, bottom = 8.dp)
            )
        }
    }
}

// ── Locked banner ─────────────────────────────────────────────────────────────

@Composable
private fun LockedBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "This day is closed. Entries cannot be added.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        )
    }
}
