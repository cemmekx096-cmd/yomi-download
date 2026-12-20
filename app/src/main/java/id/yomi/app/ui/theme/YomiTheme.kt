// path: app/src/main/java/id/yomi/app/ui/theme/YomiTheme.kt
package id.yomi.app.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import id.yomi.app.contract.ColorSchemeId
import id.yomi.app.contract.DisplaySettings

/** Sudut membulat sesuai arah visual (kartu dan lembar lebih bulat dari bawaan). */
val YomiShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Tema aplikasi. Membaca [DisplaySettings] dari kontrak: mode (Sistem, Terang, Gelap),
 * skema warna, dan sakelar gelap hitam pekat. Palet ada di [YomiColorSchemes].
 */
@Composable
fun YomiTheme(
    display: DisplaySettings,
    content: @Composable () -> Unit,
) {
    val dark = display.themeMode.resolveDark(isSystemInDarkTheme())
    val context = LocalContext.current
    val scheme = effectiveColorScheme(display.colorScheme, isDynamicColorAvailable(Build.VERSION.SDK_INT))
    val pureBlack = dark && display.pureBlackDark

    val colors: ColorScheme = if (scheme == ColorSchemeId.DYNAMIC) {
        val base = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        if (pureBlack) base.copy(background = Color.Black, surface = Color.Black) else base
    } else {
        YomiColorSchemes.staticColorScheme(scheme, dark, pureBlack)
    }
    val extras = yomiExtrasFor(scheme, dark, colors)

    // Ikon bilah status dan navigasi mengikuti tema aplikasi, bukan tema sistem.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
        }
    }

    CompositionLocalProvider(LocalYomiExtras provides extras) {
        MaterialTheme(
            colorScheme = colors,
            shapes = YomiShapes,
            content = content,
        )
    }
}
