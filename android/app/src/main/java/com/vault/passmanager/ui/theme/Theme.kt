package com.vault.passmanager.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VaultLightColorScheme = lightColorScheme(
    primary = VaultPrimary,
    onPrimary = VaultWhite,
    background = VaultWhite,
    onBackground = VaultTextPrimary,
    surface = VaultWhite,
    onSurface = VaultTextPrimary,
    surfaceVariant = VaultSurface,
    onSurfaceVariant = VaultTextSecondary,
    outline = VaultBorder,
    error = VaultError,
    onError = VaultWhite,
)

private val VaultShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
)

@Composable
fun VaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VaultLightColorScheme,
        typography = VaultTypography,
        shapes = VaultShapes,
        content = content,
    )
}
