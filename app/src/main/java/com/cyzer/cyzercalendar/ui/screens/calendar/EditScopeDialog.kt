package com.cyzer.cyzercalendar.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cyzer.cyzercalendar.R
import com.cyzer.cyzercalendar.ui.theme.*

@Composable
fun EditScopeDialog(
    onScopeSelected: (String) -> Unit, // "THIS", "ALL"
    onDismiss: () -> Unit,
    isEnglish: Boolean = true
) {
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.recurring_event),
                style = MaterialTheme.typography.headlineSmall,
                color = CyzerColors.TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.recurring_scope_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CyzerColors.TextSecondary
                )

                ScopeOption(stringResource(R.string.this_event_only), "THIS", onScopeSelected)
                ScopeOption(stringResource(R.string.all_events_series), "ALL", onScopeSelected)
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(
                    stringResource(R.string.cancel),
                    color = CyzerColors.TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        containerColor = CyzerColors.SurfaceElevated,
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun ScopeOption(
    label: String,
    value: String,
    onSelected: (String) -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(CyzerColors.GlassLayerFill)
            .border(1.dp, CyzerColors.GlassLayerBorder, shape)
            .clickable(role = Role.Button) { onSelected(value) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = CyzerColors.TextPrimary,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(AccentGreen)
        )
    }
}
