package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

data class SomChatExtendedColors(
    val goldAccent: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val sentBubble: Color,
    val onSentBubble: Color,
    val receivedBubble: Color,
    val onReceivedBubble: Color,
    val onlineIndicator: Color
)

val LocalSomChatColors = staticCompositionLocalOf {
    SomChatExtendedColors(
        goldAccent = Gold500,
        goldContainer = Gold100,
        onGoldContainer = Gold700,
        sentBubble = SentBubbleLight,
        onSentBubble = Color.White,
        receivedBubble = ReceivedBubbleLight,
        onReceivedBubble = LightOnSurface,
        onlineIndicator = OnlineGreen
    )
}

private val LightColorScheme = lightColorScheme(
    primary = Emerald700,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = Gold600,
    onSecondary = Color.White,
    secondaryContainer = Gold100,
    onSecondaryContainer = Gold700,
    tertiary = Emerald500,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = ErrorRedLight
)

private val DarkColorScheme = darkColorScheme(
    primary = Emerald400,
    onPrimary = Emerald900,
    primaryContainer = Emerald800,
    onPrimaryContainer = Emerald100,
    secondary = Gold400,
    onSecondary = Emerald900,
    secondaryContainer = Color(0xFF33280B),
    onSecondaryContainer = Gold200,
    tertiary = Emerald300,
    onTertiary = Emerald900,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = ErrorRedDark
)

private val SomChatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SomChatTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val extendedColors = if (isDark) {
        SomChatExtendedColors(
            goldAccent = Gold400,
            goldContainer = Color(0xFF2D2309),
            onGoldContainer = Gold200,
            sentBubble = SentBubbleDark,
            onSentBubble = Color.White,
            receivedBubble = ReceivedBubbleDark,
            onReceivedBubble = DarkOnSurface,
            onlineIndicator = OnlineGreen
        )
    } else {
        SomChatExtendedColors(
            goldAccent = Gold600,
            goldContainer = Gold100,
            onGoldContainer = Gold700,
            sentBubble = SentBubbleLight,
            onSentBubble = Color.White,
            receivedBubble = ReceivedBubbleLight,
            onReceivedBubble = LightOnSurface,
            onlineIndicator = OnlineGreen
        )
    }

    CompositionLocalProvider(LocalSomChatColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SomChatTypography,
            shapes = SomChatShapes,
            content = content
        )
    }
}
