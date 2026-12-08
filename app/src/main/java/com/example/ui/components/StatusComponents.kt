package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CheckStatus
import com.example.domain.model.RiskLevel
import com.example.ui.theme.LocalDiagnosticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StatusVisuals(
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val icon: ImageVector,
    val labelRes: Int
)

@Composable
fun statusVisuals(status: CheckStatus): StatusVisuals {
    val colors = LocalDiagnosticColors.current
    return when (status) {
        CheckStatus.PASS -> StatusVisuals(
            accent = colors.pass,
            container = colors.passContainer,
            onContainer = colors.onPassContainer,
            icon = Icons.Rounded.CheckCircle,
            labelRes = R.string.status_pass
        )
        CheckStatus.WARNING -> StatusVisuals(
            accent = colors.warning,
            container = colors.warningContainer,
            onContainer = colors.onWarningContainer,
            icon = Icons.Rounded.WarningAmber,
            labelRes = R.string.status_warning
        )
        CheckStatus.FAIL -> StatusVisuals(
            accent = colors.fail,
            container = colors.failContainer,
            onContainer = colors.onFailContainer,
            icon = Icons.Rounded.Error,
            labelRes = R.string.status_fail
        )
        CheckStatus.UNKNOWN -> StatusVisuals(
            accent = colors.unknown,
            container = colors.unknownContainer,
            onContainer = colors.onUnknownContainer,
            icon = Icons.Rounded.HelpOutline,
            labelRes = R.string.status_unknown
        )
    }
}

@Composable
fun StatusPill(
    status: CheckStatus,
    modifier: Modifier = Modifier
) {
    val visuals = statusVisuals(status)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(visuals.container)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = visuals.icon,
            contentDescription = null,
            tint = visuals.accent,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = stringResource(visuals.labelRes).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = visuals.onContainer
        )
    }
}

@Composable
fun RiskLevelBadge(
    riskLevel: RiskLevel,
    modifier: Modifier = Modifier
) {
    val colors = LocalDiagnosticColors.current
    val (dotColor, labelRes) = when (riskLevel) {
        RiskLevel.HIGH -> colors.fail to R.string.risk_high
        RiskLevel.MEDIUM -> colors.warning to R.string.risk_medium
        RiskLevel.LOW -> colors.pass to R.string.risk_low
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = stringResource(labelRes).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun formatScanTimestamp(timestampMillis: Long): String {
    val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return formatter.format(Date(timestampMillis))
}
