package com.cyzer.cyzercalendar.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.ui.theme.CyzerColors
import com.cyzer.cyzercalendar.ui.theme.JetBrainsMonoFontFamily

/**
 * Suite wordmark: "Cyzer" in the accent, "Calendar" in soft white.
 *
 * Rendered as one Text node so the trailing "r" can never wrap onto a second line
 * and collide with the top-bar controls.
 */
@Composable
fun CyzerCalendarHeader(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 20.sp
) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = CyzerColors.Accent,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
            ) {
                append("Cyzer")
            }
            withStyle(
                SpanStyle(
                    color = CyzerColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
            ) {
                append("Calendar")
            }
        },
        modifier = modifier,
        fontSize = fontSize,
        fontFamily = JetBrainsMonoFontFamily,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}
