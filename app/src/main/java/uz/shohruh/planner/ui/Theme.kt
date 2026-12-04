package uz.shohruh.planner.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Indigo = Color(0xFF4F46E5)
val Teal = Color(0xFF14B8A6)
val Amber = Color(0xFFF59E0B)
val Rose = Color(0xFFE11D48)

private val LightScheme = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    secondary = Teal,
    onSecondary = Color.White,
    tertiary = Amber,
    error = Rose,
    onError = Color.White,
    background = Color(0xFFF3F5FB),
    onBackground = Color(0xFF1B2030),
    surface = Color.White,
    onSurface = Color(0xFF1B2030),
    surfaceVariant = Color(0xFFE8EBF7),
    onSurfaceVariant = Color(0xFF5B6275)
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF9EA8FF),
    onPrimary = Color(0xFF0E1222),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF0E1222),
    tertiary = Color(0xFFFCD34D),
    error = Color(0xFFFB7185),
    onError = Color(0xFF0E1222),
    background = Color(0xFF0E1222),
    onBackground = Color(0xFFE7EBF3),
    surface = Color(0xFF171D33),
    onSurface = Color(0xFFE7EBF3),
    surfaceVariant = Color(0xFF1F2742),
    onSurfaceVariant = Color(0xFF8B93A7)
)

@Composable
fun PlannerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkScheme else LightScheme,
        content = content
    )
}
