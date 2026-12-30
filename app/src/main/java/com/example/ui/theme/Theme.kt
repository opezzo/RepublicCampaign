package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PosterDarkColorScheme = darkColorScheme(
    primary = PosterBurntOrange,
    onPrimary = PosterAgedCream,
    primaryContainer = PosterDeepCrimson,
    onPrimaryContainer = PosterAgedCream,
    secondary = PosterAtmosphericBlue,
    onSecondary = PosterAgedCream,
    secondaryContainer = PosterSlateSurface,
    onSecondaryContainer = PosterAgedCream,
    tertiary = PosterGoldHighlight,
    onTertiary = PosterCharcoalInk,
    background = PosterMidnightNavy,
    onBackground = PosterAgedCream,
    surface = PosterPanelNavy,
    onSurface = PosterAgedCream,
    surfaceVariant = PosterSlateSurface,
    onSurfaceVariant = PosterMutedCream,
    outline = PosterBorderInk,
    error = PosterVermilion,
    onError = PosterAgedCream,
)

// Crisp chamfered poster-frame geometry echoing 1977 lithograph border plates
val PosterShapes = Shapes(
    extraSmall = CutCornerShape(2.dp),
    small = CutCornerShape(4.dp),
    medium = CutCornerShape(6.dp),
    large = CutCornerShape(8.dp),
)

@Composable
fun RepublicCampaignTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = PosterDarkColorScheme,
        typography = RepublicTypography,
        shapes = PosterShapes,
        content = content,
    )
}
