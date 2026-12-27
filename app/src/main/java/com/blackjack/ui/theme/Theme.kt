package com.blackjack.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.blackjack.R
import com.blackjack.data.TableStyle
import com.blackjack.data.ThemeMode

@Immutable
data class TableColors(
    val isDark: Boolean,
    val felt: Color,
    val feltCenter: Color,
    val feltLine: Color,
    val onFelt: Color,
    val onFeltMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val panel: Color,
    val cardFace: Color,
    val cardEdge: Color,
    val cardBack: Color,
    val cardBackLine: Color,
    val suitRed: Color,
    val suitBlack: Color,
    val win: Color,
    val lose: Color,
    val push: Color,
)

/** The colours that make a table style; everything else in [TableColors] is derived from them. */
private data class Palette(
    val felt: Color,
    val center: Color,
    val accent: Color,
    val onAccent: Color,
    val panel: Color,
    val cardBack: Color,
)

private fun darkPalette(style: TableStyle): Palette = when (style) {
    TableStyle.CLASSIC -> Palette(Color(0xFF0B3324), Color(0xFF14573C), Color(0xFFE9C46A), Color(0xFF2B2100), Color(0xFF0A2A1E), Color(0xFF9E2A2B))
    TableStyle.OCEAN -> Palette(Color(0xFF0A2540), Color(0xFF15426E), Color(0xFFF2C14E), Color(0xFF2B2100), Color(0xFF081D33), Color(0xFF8B1E2D))
    TableStyle.CRIMSON -> Palette(Color(0xFF3A0C12), Color(0xFF6B1A24), Color(0xFFE8C07A), Color(0xFF2E1B00), Color(0xFF2C080D), Color(0xFF1F3A5F))
    TableStyle.MIDNIGHT -> Palette(Color(0xFF111315), Color(0xFF272B31), Color(0xFFCFD6DE), Color(0xFF15181C), Color(0xFF0B0C0E), Color(0xFF7A1F1F))
    TableStyle.ROYAL -> Palette(Color(0xFF25123F), Color(0xFF452371), Color(0xFFF0C75E), Color(0xFF2B2100), Color(0xFF1B0D2F), Color(0xFF0F5C3E))
}

private fun lightPalette(style: TableStyle): Palette = when (style) {
    TableStyle.CLASSIC -> Palette(Color(0xFFE6EEE8), Color(0xFFF7FAF8), Color(0xFF0F6B47), Color.White, Color.White, Color(0xFF1F4E79))
    TableStyle.OCEAN -> Palette(Color(0xFFE4ECF5), Color(0xFFF7FAFD), Color(0xFF1C5D99), Color.White, Color.White, Color(0xFF8B1E2D))
    TableStyle.CRIMSON -> Palette(Color(0xFFF4E8E9), Color(0xFFFCF7F7), Color(0xFF9A1F2E), Color.White, Color.White, Color(0xFF1F3A5F))
    TableStyle.MIDNIGHT -> Palette(Color(0xFFEDEEF0), Color(0xFFFAFAFB), Color(0xFF2B3036), Color.White, Color.White, Color(0xFF7A1F1F))
    TableStyle.ROYAL -> Palette(Color(0xFFEEE8F6), Color(0xFFFAF7FD), Color(0xFF5B2A91), Color.White, Color.White, Color(0xFF0F5C3E))
}

fun tableColors(style: TableStyle, dark: Boolean): TableColors {
    val p = if (dark) darkPalette(style) else lightPalette(style)
    val onFelt = if (dark) Color(0xFFF2F5F3) else lerp(Color(0xFF101418), p.accent, 0.25f)
    return TableColors(
        isDark = dark,
        felt = p.felt,
        feltCenter = p.center,
        feltLine = onFelt.copy(alpha = if (dark) 0.2f else 0.13f),
        onFelt = onFelt,
        onFeltMuted = lerp(onFelt, p.center, if (dark) 0.32f else 0.38f),
        accent = p.accent,
        onAccent = p.onAccent,
        panel = p.panel,
        cardFace = if (dark) Color(0xFFFBF8F1) else Color.White,
        cardEdge = Color(if (dark) 0x33000000 else 0x40000000),
        cardBack = p.cardBack,
        cardBackLine = Color(if (dark) 0x66F6E7CB else 0x66FFFFFF),
        suitRed = Color(0xFFC62828),
        suitBlack = Color(0xFF1B1B1F),
        win = if (dark) Color(0xFF7BE0A4) else Color(0xFF1B7F45),
        lose = if (dark) Color(0xFFFF8A80) else Color(0xFFC0352B),
        push = if (dark) Color(0xFFD7DED9) else Color(0xFF55615A),
    )
}

val LocalTableColors = staticCompositionLocalOf { tableColors(TableStyle.CLASSIC, dark = true) }

/** True when the system "Remove animations" setting is on, or the user picked Instant dealing. */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Base duration for card and chip motion, scaled by the deal speed. */
val LocalMotionMillis = staticCompositionLocalOf { 320 }

/** Cinzel (OFL, see licenses/Cinzel-OFL.txt): one variable font file, weights 400–900. */
private fun cinzel(weight: FontWeight) =
    Font(R.font.cinzel, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

val Cinzel = FontFamily(
    cinzel(FontWeight.Normal),
    cinzel(FontWeight.Medium),
    cinzel(FontWeight.SemiBold),
    cinzel(FontWeight.Bold),
    cinzel(FontWeight.Black),
)

private fun Typography.withFont(f: FontFamily): Typography {
    fun TextStyle.ff() = copy(fontFamily = f)
    return copy(
        displayLarge = displayLarge.ff(), displayMedium = displayMedium.ff(), displaySmall = displaySmall.ff(),
        headlineLarge = headlineLarge.ff(), headlineMedium = headlineMedium.ff(), headlineSmall = headlineSmall.ff(),
        titleLarge = titleLarge.ff(), titleMedium = titleMedium.ff(), titleSmall = titleSmall.ff(),
        bodyLarge = bodyLarge.ff(), bodyMedium = bodyMedium.ff(), bodySmall = bodySmall.ff(),
        labelLarge = labelLarge.ff(), labelMedium = labelMedium.ff(), labelSmall = labelSmall.ff(),
    )
}

private val AppTypography = Typography().withFont(Cinzel)

@Composable
fun BlackjackTheme(
    mode: ThemeMode,
    style: TableStyle = TableStyle.CLASSIC,
    reduceMotion: Boolean = false,
    motionMillis: Int = 320,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val t = tableColors(style, dark)
    val surface = if (dark) lerp(t.felt, t.feltCenter, 0.35f) else Color.White
    val scheme = if (dark) {
        darkColorScheme(
            primary = t.accent, onPrimary = t.onAccent,
            secondary = lerp(t.onFelt, t.feltCenter, 0.2f), onSecondary = t.felt,
            background = t.felt, onBackground = t.onFelt,
            surface = surface, onSurface = t.onFelt,
            surfaceVariant = lerp(t.felt, t.feltCenter, 0.8f), onSurfaceVariant = t.onFeltMuted,
            surfaceContainerHigh = lerp(t.felt, t.feltCenter, 0.5f), surfaceContainer = lerp(t.felt, t.feltCenter, 0.3f),
            outline = lerp(t.onFelt, t.felt, 0.5f), error = Color(0xFFFFB4AB),
        )
    } else {
        lightColorScheme(
            primary = t.accent, onPrimary = t.onAccent,
            secondary = lerp(t.accent, Color.Gray, 0.4f), onSecondary = Color.White,
            background = t.felt, onBackground = t.onFelt,
            surface = surface, onSurface = t.onFelt,
            surfaceVariant = lerp(t.felt, t.accent, 0.08f), onSurfaceVariant = t.onFeltMuted,
            surfaceContainerHigh = lerp(t.feltCenter, t.felt, 0.5f), surfaceContainer = t.feltCenter,
            outline = lerp(t.onFelt, t.felt, 0.5f), error = Color(0xFFB3261E),
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(
        LocalTableColors provides t,
        LocalReduceMotion provides reduceMotion,
        LocalMotionMillis provides motionMillis,
    ) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
