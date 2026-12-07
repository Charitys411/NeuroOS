package com.neuroos.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Black,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
fun StatusPill(label: String) {
    Text(
        text = label,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
fun SettingSwitch(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
fun BulletPoint(label: String, desc: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("⚡", color = MaterialTheme.colorScheme.primary)
        Column {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

fun afterglowColorScheme() = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF050811),
    primaryContainer = Color(0xFF003B46),
    onPrimaryContainer = Color(0xFFE0F7FA),
    secondary = Color(0xFFA855F7),
    onSecondary = Color(0xFF0B0E1A),
    secondaryContainer = Color(0xFF1A1F2E),
    onSecondaryContainer = Color(0xFF00E5FF),
    tertiary = Color(0xFFFFD700),
    onTertiary = Color(0xFF050811),
    background = Color(0xFF050811),
    surface = Color(0xFF0B0E1A),
    onSurface = Color(0xFFF4F7FF),
    surfaceVariant = Color(0xFF111627),
    onSurfaceVariant = Color(0xFFE2E8F0),
    outline = Color(0xFF333D55),
    outlineVariant = Color(0xFF1C2439),
    error = Color(0xFFFF647C),
    scrim = Color(0xFF7E89A3)
)

fun daylightColorScheme() = lightColorScheme(
    primary = Color(0xFF007F9E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2EBF2),
    onPrimaryContainer = Color(0xFF006064),
    secondary = Color(0xFF7A44AD),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F7FA),
    onSecondaryContainer = Color(0xFF006064),
    tertiary = Color(0xFFB8860B),
    onTertiary = Color.White,
    background = Color(0xFFF8F9FA),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF1F4F9),
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFFD1D5DB),
    outlineVariant = Color(0xFFE5E7EB),
    error = Color(0xFFB4233B)
)

fun teensColorScheme() = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF1E1B4B),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFD946EF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF31103F),
    onSecondaryContainer = Color(0xFFA855F7),
    tertiary = Color(0xFFA855F7),
    onTertiary = Color.White,
    background = Color(0xFF030712),
    surface = Color(0xFF111827),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1F2937),
    onSurfaceVariant = Color(0xFFE5E7EB),
    error = Color(0xFFFF453A)
)

fun workColorScheme() = darkColorScheme(
    primary = Color(0xFF0EA5E9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0369A1),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF6366F1),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1E1B4B),
    onSecondaryContainer = Color(0xFFC7D2FE),
    tertiary = Color(0xFF10B981),
    onTertiary = Color.Black,
    background = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = Color(0xFFEF4444)
)

fun kidsColorScheme() = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color.Black,
    secondary = Color(0xFFA855F7),
    onSecondary = Color.Black,
    tertiary = Color(0xFFFFD700),
    onTertiary = Color.Black,
    background = Color(0xFF070A12),
    surface = Color(0xFF111627),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1E2439),
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = Color(0xFFFF5252)
)

fun colorSchemeFor(profile: NeuroProfile, darkTheme: Boolean): ColorScheme {
    when (profile.themeMode) {
        AppThemeMode.Kids -> return kidsColorScheme()
        AppThemeMode.Teens -> return teensColorScheme()
        AppThemeMode.Work -> return workColorScheme()
        else -> {}
    }

    return when (profile.sensoryProfile.id) {
        VisualProfiles.highContrast.id -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF00E5FF),
                onPrimary = Color.Black,
                primaryContainer = Color(0xFF003B46),
                secondary = Color(0xFFA855F7),
                secondaryContainer = Color(0xFF301B54),
                tertiary = Color(0xFFFFD700),
                background = Color.Black,
                surface = Color(0xFF080A10),
                onSurface = Color.White,
                onSurfaceVariant = Color(0xFFE2E8F0),
                outline = Color.White,
                outlineVariant = Color(0xFF68708A)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF00A3B5),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE0F7FA),
                secondary = Color(0xFF7A44AD),
                secondaryContainer = Color(0xFFF3E5F5),
                tertiary = Color(0xFFB8860B),
                background = Color.White,
                surface = Color.White,
                onSurface = Color.Black,
                onSurfaceVariant = Color(0xFF374151),
                outline = Color.Black,
                outlineVariant = Color(0xFF9CA3AF)
            )
        }

        VisualProfiles.readingComfort.id -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF00E5FF),
                onPrimary = Color(0xFF001014),
                primaryContainer = Color(0xFF12313D),
                secondary = Color(0xFFA855F7),
                secondaryContainer = Color(0xFF29213D),
                tertiary = Color(0xFFFFD700),
                background = Color(0xFF0A0D15),
                surface = Color(0xFF101522),
                onSurface = Color(0xFFF1F3F8),
                onSurfaceVariant = Color(0xFFD1D9EA),
                outlineVariant = Color(0xFF30394F)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF00A3B5),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFBFAF5),
                secondary = Color(0xFF7A44AD),
                secondaryContainer = Color(0xFFF4F3ED),
                tertiary = Color(0xFFB8860B),
                background = Color(0xFFF4F3ED),
                surface = Color(0xFFFBFAF5),
                onSurface = Color(0xFF1C1B1F),
                onSurfaceVariant = Color(0xFF4B5563),
                outline = Color(0xFF79747E)
            )
        }

        else -> if (darkTheme) afterglowColorScheme() else daylightColorScheme()
    }
}
