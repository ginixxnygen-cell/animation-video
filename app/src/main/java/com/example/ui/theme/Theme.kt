package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AnimationRendererDarkColorScheme = darkColorScheme(
    primary = PrimaryPurple,
    onPrimary = TextPrimary,
    primaryContainer = SoftLavenderTint,
    onPrimaryContainer = SecondaryLavender,
    secondary = SecondaryLavender,
    onSecondary = StudioBackground,
    secondaryContainer = StudioCardElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusSuccess,
    onTertiary = StudioBackground,
    background = StudioBackground,
    onBackground = TextPrimary,
    surface = StudioBackgroundSecondary,
    onSurface = TextPrimary,
    surfaceVariant = StudioCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioBackground,
    surfaceContainerLow = StudioBackgroundSecondary,
    surfaceContainer = StudioCard,
    surfaceContainerHigh = StudioCardElevated,
    surfaceContainerHighest = ColorTokens.SurfaceHighest,
    outline = StudioBorder,
    outlineVariant = StudioBorderSubtle,
    error = StatusError,
    onError = StudioBackground,
)

private object ColorTokens {
    val SurfaceHighest = androidx.compose.ui.graphics.Color(0xFF282540)
}

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AnimationRendererTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AnimationRendererDarkColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content,
    )
}
