package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FinanceExtendedColors(
    val isDark: Boolean,
    val income: Color,
    val onIncome: Color,
    val incomeContainer: Color,
    val expense: Color,
    val onExpense: Color,
    val expenseContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val goldAccent: Color,
    val categoryColors: List<Color>,
)

private val LightExtendedColors = FinanceExtendedColors(
    isDark = false,
    income = IncomeEmerald,
    onIncome = Color.White,
    incomeContainer = IncomeEmeraldContainer,
    expense = ExpenseRuby,
    onExpense = Color.White,
    expenseContainer = ExpenseRubyContainer,
    warning = WarningAmberGold,
    warningContainer = WarningAmberGoldContainer,
    goldAccent = ChampagneGold,
    categoryColors = CategoryColors,
)

private val DarkExtendedColors = FinanceExtendedColors(
    isDark = true,
    income = IncomeEmeraldLight,
    onIncome = Color(0xFF042116),
    incomeContainer = IncomeEmeraldContainerDark,
    expense = ExpenseRubyLight,
    onExpense = Color(0xFF360A0A),
    expenseContainer = ExpenseRubyContainerDark,
    warning = WarningAmberGoldLight,
    warningContainer = Color(0xFF3D2A07),
    goldAccent = ChampagneGoldLight,
    categoryColors = CategoryColorsDark,
)

val LocalFinanceColors = staticCompositionLocalOf { LightExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = JadeEmeraldLight,
    onPrimary = Color(0xFF04261B),
    primaryContainer = JadeContainerDark,
    onPrimaryContainer = WealthEmeraldContainer,
    secondary = SteelNavyLight,
    onSecondary = Color(0xFF0A1D38),
    secondaryContainer = SteelNavyContainerDark,
    onSecondaryContainer = MidnightNavyContainer,
    tertiary = ChampagneGoldLight,
    onTertiary = Color(0xFF2B1E02),
    tertiaryContainer = Color(0xFF423008),
    onTertiaryContainer = ChampagneGoldContainer,
    background = ObsidianPineBackground,
    onBackground = CrispJadeInk,
    surface = DeepPineSurface,
    onSurface = CrispJadeInk,
    surfaceVariant = PineSurfaceVariant,
    onSurfaceVariant = MutedPineText,
    outline = DarkPineBorder,
    outlineVariant = DarkPineBorder,
    error = ExpenseRubyLight,
    onError = Color(0xFF360A0A),
    errorContainer = ExpenseRubyContainerDark,
    onErrorContainer = ExpenseRubyContainer,
)

private val LightColorScheme = lightColorScheme(
    primary = WealthEmerald,
    onPrimary = Color.White,
    primaryContainer = WealthEmeraldContainer,
    onPrimaryContainer = WealthEmeraldDark,
    secondary = MidnightNavy,
    onSecondary = Color.White,
    secondaryContainer = MidnightNavyContainer,
    onSecondaryContainer = MidnightNavy,
    tertiary = ChampagneGold,
    onTertiary = Color.White,
    tertiaryContainer = ChampagneGoldContainer,
    onTertiaryContainer = Color(0xFF4A3503),
    background = IvoryMistBackground,
    onBackground = CharcoalInk,
    surface = PureAlabasterSurface,
    onSurface = CharcoalInk,
    surfaceVariant = SoftSageSurfaceVariant,
    onSurfaceVariant = SlateSageMuted,
    outline = HairlineSageBorder,
    outlineVariant = HairlineSageBorder,
    error = ExpenseRuby,
    onError = Color.White,
    errorContainer = ExpenseRubyContainer,
    onErrorContainer = Color(0xFF5D1313),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun MisGastosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalFinanceColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
