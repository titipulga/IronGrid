package com.irongrid.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irongrid.app.domain.hypertrophy.VolumeZone

object IronColors {
    val Background = Color(0xFF000000)
    val Card = Color(0xFF0F1624)
    val Border = Color(0xFF1E293B)
    val Elevated = Color(0xFF1A2333)

    val Green = Color(0xFF22C55E)
    val GreenPill = Color(0xFF14291F)
    val Blue = Color(0xFF38BDF8)
    val Amber = Color(0xFFF59E0B)
    val Red = Color(0xFFEF4444)

    val TextPrimary = Color(0xFFF8FAFC)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val Silhouette = Color(0xFF111827)
    val SilhouetteOutline = Color(0xFF334155)
    val MuscleUntrained = Color(0xFF1E293B)
    val MuscleOutline = Color(0xFF3B4A61)

    fun zone(zone: VolumeZone): Color = when (zone) {
        VolumeZone.UNTRAINED -> MuscleUntrained
        VolumeZone.LOW -> Blue
        VolumeZone.MODERATE -> Amber
        VolumeZone.OPTIMAL -> Green
        VolumeZone.HIGH -> Red
    }
}

val CardShape = RoundedCornerShape(14.dp)
val FieldShape = RoundedCornerShape(10.dp)
val PillShape = RoundedCornerShape(50)

private const val TABULAR = "tnum"

/** Text styles for everything that is a number, digits never change their width. */
object NumberStyles {
    val Hero = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR)
    val Large = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = TABULAR)
    val Medium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR)
    val Small = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TABULAR)
    val Tiny = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TABULAR)
}

private val colors = darkColorScheme(
    primary = IronColors.Green,
    onPrimary = Color(0xFF04130A),
    primaryContainer = IronColors.GreenPill,
    onPrimaryContainer = IronColors.Green,
    secondary = IronColors.Blue,
    onSecondary = Color(0xFF03141D),
    secondaryContainer = IronColors.Elevated,
    onSecondaryContainer = IronColors.TextPrimary,
    tertiary = IronColors.Amber,
    onTertiary = Color(0xFF1C1200),
    error = IronColors.Red,
    onError = Color(0xFF1B0505),
    background = IronColors.Background,
    onBackground = IronColors.TextPrimary,
    surface = IronColors.Background,
    onSurface = IronColors.TextPrimary,
    surfaceVariant = IronColors.Elevated,
    onSurfaceVariant = IronColors.TextSecondary,
    surfaceContainerLowest = IronColors.Background,
    surfaceContainerLow = IronColors.Card,
    surfaceContainer = IronColors.Card,
    surfaceContainerHigh = IronColors.Card,
    surfaceContainerHighest = IronColors.Elevated,
    outline = IronColors.SilhouetteOutline,
    outlineVariant = IronColors.Border,
    scrim = Color(0xFF000000),
)

private val sans = FontFamily.SansSerif

private val typography = Typography().run {
    copy(
        titleLarge = TextStyle(fontFamily = sans, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontFamily = sans, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontFamily = sans, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(fontFamily = sans, fontFeatureSettings = TABULAR),
        bodyMedium = TextStyle(fontFamily = sans, fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = TABULAR),
        bodySmall = TextStyle(fontFamily = sans, fontSize = 12.sp, lineHeight = 17.sp, fontFeatureSettings = TABULAR),
        labelLarge = TextStyle(fontFamily = sans, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR),
        labelMedium = TextStyle(fontFamily = sans, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TABULAR),
        labelSmall = TextStyle(fontFamily = sans, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TABULAR),
    )
}

@Composable
fun IronGridTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colors,
        typography = typography,
        shapes = Shapes(small = FieldShape, medium = CardShape, large = CardShape),
        content = content,
    )
}
