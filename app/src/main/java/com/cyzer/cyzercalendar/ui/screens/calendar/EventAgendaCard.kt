package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.ui.theme.*
import java.util.Locale

/**
 * Flat Material 3 agenda row for the "Visão Mensal" list — replaces raw "[1] Title" text tags
 * with a bordered card: a day-number anchor, title (with optional search-match highlighting),
 * a formatted time, and a [MatrixTag] category label.
 */
@Composable
fun EventAgendaCard(
    dayNumber: Int,
    title: String,
    timeLabel: String?,
    tagText: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlightQuery: String = ""
) {
    val description = listOfNotNull(title, timeLabel, tagText).joinToString(", ")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "agendaCardScale"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(CyzerColors.SurfaceElevated)
            .border(1.dp, CyzerColors.Outline, RoundedCornerShape(14.dp))
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.14f))
                .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dayNumber.toString(),
                color = accentColor,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlightMatches(title, highlightQuery),
                color = CyzerColors.TextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (timeLabel != null) {
                    Text(
                        text = timeLabel,
                        color = CyzerColors.TextSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                MatrixTag(text = tagText, color = accentColor)
            }
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = CyzerColors.TextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** Bolds+colors every case-insensitive occurrence of [query] inside [source] for local search highlighting. */
fun highlightMatches(source: String, query: String): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(source)
    return buildAnnotatedString {
        var start = 0
        val lowerSource = source.lowercase(Locale.ROOT)
        val lowerQuery = query.lowercase(Locale.ROOT)
        while (start <= source.length) {
            val idx = lowerSource.indexOf(lowerQuery, start)
            if (idx == -1) {
                append(source.substring(start))
                break
            }
            append(source.substring(start, idx))
            withStyle(SpanStyle(color = AccentGreen, fontWeight = FontWeight.Bold)) {
                append(source.substring(idx, idx + query.length))
            }
            start = idx + query.length
        }
    }
}
