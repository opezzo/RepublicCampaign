package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val RepublicDarkColorScheme = darkColorScheme(
    primary = RepublicCrimson,
    onPrimary = CloneArmorWhite,
    primaryContainer = RepublicCrimsonDark,
    onPrimaryContainer = CloneArmorWhite,
    secondary = HoloCyan,
    onSecondary = ObsidianNight,
    secondaryContainer = HoloCyanDeep,
    onSecondaryContainer = CloneArmorWhite,
    tertiary = TacticalAmber,
    onTertiary = ObsidianNight,
    background = ObsidianNight,
    onBackground = CloneArmorWhite,
    surface = CharcoalPanel,
    onSurface = CloneArmorWhite,
    surfaceVariant = GunmetalSurface,
    onSurfaceVariant = CloneArmorMuted,
    outline = SlateBorder,
    error = SeparatistDanger,
    onError = CloneArmorWhite,
)

// Angular cut-corner shapes echoing 2003 Clone Wars graphic geometry
val RepublicShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(10.dp),
    large = CutCornerShape(14.dp),
)

@Composable
fun RepublicCampaignTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RepublicDarkColorScheme,
        typography = RepublicTypography,
        shapes = RepublicShapes,
        content = content,
    )
}
