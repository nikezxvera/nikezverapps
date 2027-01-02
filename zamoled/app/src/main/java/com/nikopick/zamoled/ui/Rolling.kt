package com.nikopick.zamoled.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.using
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

/** The number in a text, or null when it has none ("97%" is 97, "…" is null). */
internal fun numberIn(s: String): Double? = s.filter { it.isDigit() || it == '.' || it == '-' }.toDoubleOrNull()

/** True when the text's number went down, so its digits roll downwards instead of up. */
internal fun rollsDown(from: String, to: String): Boolean {
    val a = numberIn(from) ?: return false
    val b = numberIn(to) ?: return false
    return b < a
}

/**
 * A number that rolls: when the text changes, each character that changed slides out and the new one slides in, up when
 * the number grows and down when it shrinks, while the characters that stay the same keep still. Places are counted from
 * the right, so "9%" to "10%" rolls the 9 into a 0 and the 1 simply appears. Position and opacity only, in [Motion.switch]
 * time; with "Remove animations" on, the system makes it instant. It reads as one piece of text to TalkBack.
 */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    description: String = text,
) {
    var last by remember { mutableStateOf(text) }
    val down = rollsDown(last, text)
    SideEffect { last = text }
    Row(modifier.clearAndSetSemantics { contentDescription = description }) {
        val n = text.length
        for (i in 0 until n) {
            key(n - 1 - i) {
                AnimatedContent(
                    targetState = text[i],
                    transitionSpec = {
                        val dir = if (down) -1 else 1
                        (slideInVertically(Motion.switch()) { h -> h * dir } + fadeIn(Motion.switch())) togetherWith
                            (slideOutVertically(Motion.switch()) { h -> -h * dir } + fadeOut(Motion.switch())) using
                            SizeTransform(clip = true)
                    },
                    label = "roll",
                ) { ch -> Text(ch.toString(), style = style, color = color, fontWeight = fontWeight) }
            }
        }
    }
}
