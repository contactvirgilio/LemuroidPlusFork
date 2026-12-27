package com.swordfish.lemuroid.app.mobile.shared.compose.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swordfish.lemuroid.app.shared.ui.CenterCards
import kotlinx.coroutines.delay

private val CARD_BACKGROUND = Color(0xFF0A0C0E).copy(alpha = 0.82f)
private val CARD_TITLE = Color(0xFF9AA4AD)
private val CARD_ACCENT: Color get() = SelectionStyle.gameColor

/**
 * The card in the middle of the screen: small title, big value and, when there are several
 * choices, one bar per choice with the current one lit.
 */
@Composable
fun CenterCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 0,
    hint: String? = null,
    swatch: Color? = null,
) {
    // Pixel theme: the card's text in the pixel font (owner, 2026-12-22).
    PixelTextScope {
        Column(
            modifier =
                modifier
                    .widthIn(max = 360.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(CARD_BACKGROUND)
                    .padding(horizontal = 22.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // No title: a one-line card (e.g. "Resuming").
            if (title.isNotBlank()) {
                Text(
                    text = title.uppercase(),
                    color = CARD_TITLE,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    textAlign = TextAlign.Center,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (swatch != null) {
                    Box(
                        modifier =
                            Modifier
                                .padding(end = 8.dp)
                                .size(width = 16.dp, height = 22.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(swatch),
                    )
                }
                Text(
                    text = value,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
            if (hint != null) {
                Text(
                    modifier = Modifier.padding(top = 4.dp),
                    text = hint,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
            if (count > 0) {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(count) { bar ->
                        Box(
                            modifier =
                                Modifier
                                    .size(width = 20.dp, height = 5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (bar == index) CARD_ACCENT else Color.White.copy(alpha = 0.22f)),
                        )
                    }
                }
            }
        }
    }
}

/** Draws the messages of [CenterCards] over the screen it is placed in. */
@Composable
fun CenterCardHost(modifier: Modifier = Modifier) {
    DisposableEffect(Unit) {
        CenterCards.hostAttached = true
        onDispose { CenterCards.hostAttached = false }
    }

    val message by CenterCards.messages.collectAsState()
    var lastShown by remember { mutableStateOf<CenterCards.Message?>(null) }
    if (message != null) lastShown = message

    LaunchedEffect(message?.id) {
        val current = message ?: return@LaunchedEffect
        delay(current.millis)
        CenterCards.clear(current.id)
    }

    val choice by CenterCards.choices.collectAsState()
    var lastChoice by remember { mutableStateOf<CenterCards.Choice?>(null) }
    if (choice != null) lastChoice = choice

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AnimatedVisibility(visible = message != null, enter = fadeIn(), exit = fadeOut()) {
            lastShown?.let { CenterCard(title = it.title, value = it.value) }
        }
        AnimatedVisibility(visible = choice != null, enter = fadeIn(), exit = fadeOut()) {
            lastChoice?.let { ChoiceCard(it) }
        }
    }
}

/** Two-button card over a dimmed screen (owner's mock, 2026-12-19: switching games). */
@Composable
private fun ChoiceCard(choice: CenterCards.Choice) {
    PixelTextScope {
        androidx.activity.compose.BackHandler {
            CenterCards.closeChoice()
            choice.onDismiss()
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        CenterCards.closeChoice()
                        choice.onDismiss()
                    },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier =
                    Modifier
                        .padding(horizontal = 24.dp)
                        .widthIn(max = 360.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0A0C0E).copy(alpha = 0.96f))
                        // Taps on the card itself don't cancel.
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = choice.title.uppercase(),
                    color = CARD_TITLE,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    textAlign = TextAlign.Center,
                )
                if (choice.value.isNotBlank()) {
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = choice.value,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
                Text(
                    modifier = Modifier.padding(top = 6.dp),
                    text = choice.hint,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (choice.secondary != null) {
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .border(1.5.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
                                .clickable {
                                    CenterCards.closeChoice()
                                    choice.onSecondary()
                                }
                                .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(choice.secondary, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    }
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(CARD_ACCENT)
                                .clickable {
                                    CenterCards.closeChoice()
                                    choice.onPrimary()
                                }
                                .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(choice.primary, color = Color(0xFF131410), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (choice.tertiary != null) {
                    Text(
                        modifier =
                            Modifier
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    CenterCards.closeChoice()
                                    choice.onTertiary()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        text = choice.tertiary,
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}
