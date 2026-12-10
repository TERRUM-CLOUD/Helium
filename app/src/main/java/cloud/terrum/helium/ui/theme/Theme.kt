package cloud.terrum.helium.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val HeliumColors = darkColorScheme(
    primary = Color(0xFF8DE0BD),
    secondary = Color(0xFF8DE0BD),
    background = Color(0xFF090B0E),
    surface = Color(0xFF12161C),
    onPrimary = Color(0xFF062016),
    onBackground = Color(0xFFF2F5F7),
    onSurface = Color(0xFFF2F5F7)
)

@Composable
fun HeliumTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = HeliumColors, typography = Typography, content = content)
}
