package dev.jeffstahlnecker.launcher.ui.island

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jeffstahlnecker.launcher.domain.agent.AgentIslandEngine
import dev.jeffstahlnecker.launcher.domain.model.AgentIslandPlacement
import dev.jeffstahlnecker.launcher.domain.model.AgentPromptKind
import dev.jeffstahlnecker.launcher.domain.model.AgentProvider
import dev.jeffstahlnecker.launcher.domain.model.AgentSession
import dev.jeffstahlnecker.launcher.domain.model.AgentSessionStatus
import dev.jeffstahlnecker.launcher.domain.model.AppCategory
import dev.jeffstahlnecker.launcher.ui.theme.LauncherColors

private data class StatusVisual(
    val dot: Color,
    val container: Color,
    val border: Color,
    val text: Color,
    val pulse: Boolean
)

private fun statusVisual(status: AgentSessionStatus): StatusVisual = when (status) {
    AgentSessionStatus.NEEDS_YOU -> StatusVisual(
        dot = LauncherColors.WarningAccent,
        container = LauncherColors.WarningContainer,
        border = LauncherColors.WarningBorder,
        text = LauncherColors.WarningText,
        pulse = true
    )

    AgentSessionStatus.ERROR -> StatusVisual(
        dot = LauncherColors.DangerAccent,
        container = LauncherColors.ErrorContainer,
        border = LauncherColors.ErrorBorder,
        text = LauncherColors.ErrorText,
        pulse = false
    )

    AgentSessionStatus.DONE -> StatusVisual(
        dot = LauncherColors.HomeAccent,
        container = LauncherColors.DoneContainer,
        border = LauncherColors.DoneBorder,
        text = LauncherColors.DoneText,
        pulse = false
    )

    AgentSessionStatus.RUNNING -> StatusVisual(
        dot = LauncherColors.WorkAccent,
        container = LauncherColors.AntigravityContainer,
        border = LauncherColors.AntigravityBorder,
        text = LauncherColors.AntigravityText,
        pulse = true
    )
}

private fun providerColors(provider: AgentProvider): Triple<Color, Color, Color> = when (provider) {
    AgentProvider.ANTIGRAVITY -> Triple(
        LauncherColors.AntigravityContainer,
        LauncherColors.AntigravityBorder,
        LauncherColors.AntigravityText
    )

    AgentProvider.CLAUDE -> Triple(
        LauncherColors.ClaudeContainer,
        LauncherColors.ClaudeBorder,
        LauncherColors.ClaudeText
    )
}

@Composable
private fun StatusDot(visual: StatusVisual, sizeDp: Int = 8) {
    val alpha = if (visual.pulse) {
        val transition = rememberInfiniteTransition(label = "islandPulse")
        val animated by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.42f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "islandPulseAlpha"
        )
        animated
    } else {
        1f
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(visual.dot)
    )
}

@Composable
private fun ProviderBadge(provider: AgentProvider) {
    val (bg, border, fg) = providerColors(provider)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(0.75.dp, border, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = provider.shortLabel,
            color = fg,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun AgentIslandPill(
    sessions: List<AgentSession>,
    placement: AgentIslandPlacement,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val top = sessions.firstOrNull() ?: return
    val extraCount = (sessions.size - 1).coerceAtLeast(0)
    val visual = statusVisual(top.status)

    when (placement) {
        AgentIslandPlacement.TOP_CUTOUT -> {
            Row(
                modifier = modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(LauncherColors.IslandCutoutBg)
                    .border(1.dp, visual.border, RoundedCornerShape(999.dp))
                    .clickable(onClick = onClick)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                StatusDot(visual, sizeDp = 7)
                val (_, _, pText) = providerColors(top.provider)
                Text(
                    text = top.provider.shortLabel,
                    color = pText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = top.repo,
                    color = LauncherColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = top.shortLabel.ifBlank { AgentIslandEngine.statusDisplayLabel(top.status) },
                    color = visual.text,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (extraCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "+$extraCount",
                            color = LauncherColors.TextPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        AgentIslandPlacement.TOP_GLANCE,
        AgentIslandPlacement.BOTTOM_THUMB -> {
            val shape = if (placement == AgentIslandPlacement.BOTTOM_THUMB) {
                RoundedCornerShape(999.dp)
            } else {
                RoundedCornerShape(16.dp)
            }
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(LauncherColors.GlassElevated)
                    .border(1.dp, visual.border, shape)
                    .clickable(onClick = onClick)
                    .padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusDot(visual, sizeDp = 8)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ProviderBadge(top.provider)
                        Text(
                            text = top.repo,
                            color = LauncherColors.TextPrimary,
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (extraCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "+$extraCount",
                                    color = LauncherColors.TextPrimary,
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Text(
                        text = AgentIslandEngine.glanceLine(top),
                        color = visual.text,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(visual.container)
                        .border(1.dp, visual.border, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = AgentIslandEngine.ctaLabel(top),
                        color = visual.text,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AgentIslandSheet(
    sessions: List<AgentSession>,
    selectedSessionId: String?,
    placement: AgentIslandPlacement,
    relayError: String?,
    installedPackages: Set<String> = emptySet(),
    onSelectSession: (String) -> Unit,
    onRetryRelay: () -> Unit,
    onApprove: (AgentSession) -> Unit,
    onDeny: (AgentSession) -> Unit,
    onReply: (AgentSession, String) -> Unit,
    onToggleNextStep: (String, Int) -> Unit,
    onRunNextStep: (AgentSession, Int) -> Unit,
    onRetryStep: (AgentSession) -> Unit,
    onOpenInApp: (AgentSession) -> Unit,
    onDismissSession: (AgentSession) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val anchorBottom = placement == AgentIslandPlacement.BOTTOM_THUMB
    val active = sessions.firstOrNull { it.id == selectedSessionId } ?: sessions.firstOrNull()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LauncherColors.IslandScrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .padding(horizontal = 14.dp, vertical = 18.dp),
        contentAlignment = if (anchorBottom) Alignment.BottomCenter else Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(LauncherColors.IslandSheetBg)
                .border(1.dp, LauncherColors.GlassBorder, RoundedCornerShape(26.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            // Grab handle
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 34.dp, height = 4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                )
            }

            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (active != null) {
                    StatusDot(statusVisual(active.status), sizeDp = 8)
                }
                Text(
                    text = "Agent Island",
                    color = LauncherColors.TextPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (active != null && active.source.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = active.source,
                            color = LauncherColors.TextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Agent Island",
                        tint = LauncherColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            if (!relayError.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LauncherColors.WarningContainer)
                        .border(1.dp, LauncherColors.WarningBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Relay offline · $relayError",
                        color = LauncherColors.WarningText,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetryRelay) {
                        Text("Retry", color = LauncherColors.WarningText, fontSize = 11.sp)
                    }
                }
            }

            if (active == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "All clear — 0 active sessions",
                        color = LauncherColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "When idle, Agent Island collapses to 0 dp so nothing pulls you in without a task.",
                        color = LauncherColors.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                return@Column
            }

            if (sessions.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sessions.forEach { session ->
                        val sm = statusVisual(session.status)
                        val (_, pBorder, _) = providerColors(session.provider)
                        val selected = session.id == active.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) sm.container else Color.White.copy(alpha = 0.05f))
                                .border(
                                    1.dp,
                                    if (selected) sm.border else Color.White.copy(alpha = 0.12f),
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable { onSelectSession(session.id) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(sm.dot)
                                    .border(1.dp, pBorder, CircleShape)
                            )
                            Text(
                                text = session.repo,
                                color = if (selected) LauncherColors.TextPrimary else LauncherColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Body
            val visual = statusVisual(active.status)
            var replyDraft by remember(active.id) { mutableStateOf("") }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Identity row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = active.repo,
                                color = LauncherColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            ProviderBadge(active.provider)
                            val tagBg = if (active.tag == AppCategory.WORK) {
                                LauncherColors.AntigravityContainer
                            } else {
                                LauncherColors.DoneContainer
                            }
                            val tagFg = if (active.tag == AppCategory.WORK) {
                                LauncherColors.AntigravityText
                            } else {
                                LauncherColors.DoneText
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(tagBg)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = if (active.tag == AppCategory.WORK) "WORK" else "HOME",
                                    color = tagFg,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (active.model.isNotBlank()) {
                            Text(
                                text = active.model,
                                color = LauncherColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(visual.container)
                            .border(1.dp, visual.border, RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = AgentIslandEngine.statusDisplayLabel(active.status),
                            color = visual.text,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Prompt + response summary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (active.prompt.isNotBlank()) {
                        Text(
                            text = "Prompt · \"${active.prompt}\"",
                            color = LauncherColors.TextSecondary,
                            fontSize = 10.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (active.summary.isNotBlank()) {
                        Text(
                            text = active.summary,
                            color = LauncherColors.TextPrimary,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                // Action core by state
                when {
                    active.status == AgentSessionStatus.NEEDS_YOU && active.kind == AgentPromptKind.APPROVAL -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(visual.container)
                                .border(1.dp, visual.border, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Approval requested",
                                color = visual.text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (!active.command.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LauncherColors.IslandCodeBg)
                                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Text(
                                        text = active.command,
                                        color = LauncherColors.TextPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApprove(active) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = LauncherColors.HomeAccent,
                                        contentColor = Color(0xFF05140E)
                                    )
                                ) {
                                    Text("Approve", fontWeight = FontWeight.SemiBold)
                                }
                                Button(
                                    onClick = { onDeny(active) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = LauncherColors.ErrorContainer,
                                        contentColor = LauncherColors.ErrorText
                                    )
                                ) {
                                    Text("Deny", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Text(
                                text = "Falls back to terminal on timeout — never auto-approves.",
                                color = LauncherColors.WarningText.copy(alpha = 0.85f),
                                fontSize = 10.sp
                            )
                        }
                    }

                    active.status == AgentSessionStatus.NEEDS_YOU && active.kind == AgentPromptKind.QUESTION -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(visual.container)
                                .border(1.dp, visual.border, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = active.question ?: "Input needed",
                                color = LauncherColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (active.choices.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    active.choices.forEach { choice ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(LauncherColors.IslandSheetBg.copy(alpha = 0.9f))
                                                .border(1.dp, visual.border, RoundedCornerShape(999.dp))
                                                .clickable { onReply(active, choice) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = choice,
                                                color = visual.text,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = replyDraft,
                                    onValueChange = { replyDraft = it },
                                    placeholder = { Text("Quick reply…", fontSize = 12.sp) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(onSend = {
                                        if (replyDraft.isNotBlank()) {
                                            onReply(active, replyDraft.trim())
                                            replyDraft = ""
                                        }
                                    }),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = visual.dot,
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                        focusedTextColor = LauncherColors.TextPrimary,
                                        unfocusedTextColor = LauncherColors.TextPrimary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (replyDraft.isNotBlank()) {
                                            onReply(active, replyDraft.trim())
                                            replyDraft = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = LauncherColors.WarningAccent,
                                        contentColor = Color(0xFF1A1204)
                                    )
                                ) {
                                    Text("Send", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    active.status == AgentSessionStatus.DONE && active.nextSteps.isNotEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(LauncherColors.SurfaceCard)
                                .border(1.dp, visual.border, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "NEXT STEPS",
                                    color = visual.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${active.nextSteps.count { it.done }}/${active.nextSteps.size} done",
                                    color = LauncherColors.TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                            active.nextSteps.forEachIndexed { idx, step ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.04f))
                                        .border(0.75.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(19.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (step.done) LauncherColors.HomeAccent else Color.Transparent)
                                            .border(
                                                1.dp,
                                                if (step.done) LauncherColors.HomeAccent else Color.White.copy(alpha = 0.34f),
                                                RoundedCornerShape(5.dp)
                                            )
                                            .clickable { onToggleNextStep(active.id, idx) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (step.done) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = "Done",
                                                tint = Color(0xFF05140E),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${idx + 1}. ${step.text}",
                                        color = if (step.done) LauncherColors.TextSecondary else LauncherColors.TextPrimary,
                                        textDecoration = if (step.done) TextDecoration.LineThrough else TextDecoration.None,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!step.done) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(LauncherColors.AntigravityContainer)
                                                .clickable { onRunNextStep(active, idx) }
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "Run",
                                                color = LauncherColors.AntigravityText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Icon(
                                                imageVector = Icons.Outlined.PlayArrow,
                                                contentDescription = null,
                                                tint = LauncherColors.AntigravityText,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    active.status == AgentSessionStatus.RUNNING -> {
                        val progress = if (active.stepTotal > 0) {
                            (active.stepCurrent.toFloat() / active.stepTotal.toFloat()).coerceIn(0.08f, 1f)
                        } else {
                            0.35f
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(LauncherColors.SurfaceCard)
                                .border(1.dp, visual.border, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (active.stepTotal > 0) "Step ${active.stepCurrent} of ${active.stepTotal}" else "In progress",
                                    color = visual.text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = active.currentTool.orEmpty(),
                                    color = LauncherColors.TextSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 8.dp)
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = LauncherColors.WorkAccent,
                                trackColor = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            active.steps.forEachIndexed { idx, stepLabel ->
                                val isDone = idx < active.stepCurrent - 1
                                val isCurrent = idx == active.stepCurrent - 1
                                val mark = when {
                                    isDone -> "✓"
                                    isCurrent -> "●"
                                    else -> "○"
                                }
                                Text(
                                    text = "$mark  $stepLabel",
                                    color = when {
                                        isDone -> LauncherColors.DoneText
                                        isCurrent -> LauncherColors.TextPrimary
                                        else -> LauncherColors.TextSecondary
                                    },
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    active.status == AgentSessionStatus.ERROR -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(visual.container)
                                .border(1.dp, visual.border, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Action paused or failed",
                                color = visual.text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(LauncherColors.IslandCodeBg)
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = active.errorText ?: "Execution stopped unexpectedly.",
                                    color = LauncherColors.ErrorText,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                            Button(
                                onClick = { onRetryStep(active) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Retry step", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Footer
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
            val (openBg, openBorder, openFg) = providerColors(active.provider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(openBg)
                        .border(1.dp, openBorder, RoundedCornerShape(12.dp))
                        .clickable { onOpenInApp(active) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = AgentIslandEngine.openButtonLabel(active, installedPackages),
                        color = openFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        tint = openFg,
                        modifier = Modifier.size(14.dp)
                    )
                }
                TextButton(onClick = { onDismissSession(active) }) {
                    Text(
                        text = "Dismiss",
                        color = LauncherColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
