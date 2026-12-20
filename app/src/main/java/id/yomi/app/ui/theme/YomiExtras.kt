package id.yomi.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import id.yomi.app.contract.ColorSchemeId

/**
 * Warna tambahan di luar Material 3, dipakai bar progres unduhan:
 * gradasi (mengunduh), hijau (selesai), kuning (dijeda), abu-abu (antre). Merah (gagal) memakai warna galat.
 */
@Immutable
data class YomiExtraColors(
    val gradientStart: Color,
    val gradientEnd: Color,
    val success: Color,
    val warning: Color,
    val queued: Color,
)

val LocalYomiExtras = staticCompositionLocalOf {
    YomiExtraColors(
        gradientStart = Color(0xFF3D6BFF),
        gradientEnd = Color(0xFF8B4DFF),
        success = Color(0xFF2E9B57),
        warning = Color(0xFFE0A800),
        queued = Color(0xFF8A8F98),
    )
}

/** Skema Yomi memakai gradasi biru ke ungu tetap, skema lain memakai warna utama ke warna tersier. */
fun yomiExtrasFor(scheme: ColorSchemeId, dark: Boolean, colors: ColorScheme): YomiExtraColors {
    val start = if (scheme == ColorSchemeId.YOMI) Color(0xFF3D6BFF) else colors.primary
    val end = if (scheme == ColorSchemeId.YOMI) Color(0xFF8B4DFF) else colors.tertiary
    return YomiExtraColors(
        gradientStart = start,
        gradientEnd = end,
        success = Color(ColorMath.hslToArgb(140f, 0.55f, if (dark) 0.62f else 0.32f)),
        warning = Color(ColorMath.hslToArgb(45f, 0.95f, if (dark) 0.60f else 0.42f)),
        queued = colors.outline,
    )
}
