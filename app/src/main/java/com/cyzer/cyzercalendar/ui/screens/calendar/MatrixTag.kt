package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.ui.theme.InterFontFamily
import java.util.Locale

/**
 * Soft tinted category pill, e.g. "WORK" or "FACULTATIVO".
 * Carries the calendar's colour at low alpha so it stays legible without shouting.
 */
@Composable
fun MatrixTag(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    Text(
        text = text.uppercase(Locale.ROOT),
        color = color,
        fontSize = 9.5.sp,
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        modifier = modifier
            .clip(shape)
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.35f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
