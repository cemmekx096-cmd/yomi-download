// path: app/src/main/java/id/yomi/app/ui/theme/YomiColorSchemes.kt
package id.yomi.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import id.yomi.app.contract.ColorSchemeId

/**
 * Dasar semua palet: satu pasang skema terang dan gelap, plus varian gelap hitam pekat.
 * [deriveContainers] true untuk palet yang tidak punya warna wadah (surfaceContainer), supaya
 * bilah navigasi dan kartu tidak jatuh ke warna ungu bawaan Material 3.
 */
internal abstract class BaseColorScheme(private val deriveContainers: Boolean = false) {

    abstract val darkScheme: ColorScheme
    abstract val lightScheme: ColorScheme

    // Tidak boleh hitam murni karena ada konten yang bergulir di belakangnya.
    private val surfaceContainer = Color(0xFF0C0C0C)
    private val surfaceContainerHigh = Color(0xFF131313)
    private val surfaceContainerHighest = Color(0xFF1B1B1B)

    fun getColorScheme(isDark: Boolean, isAmoled: Boolean): ColorScheme {
        val base = if (isDark) darkScheme else lightScheme
        val scheme = if (deriveContainers) base.withDerivedContainers() else base
        if (!isDark || !isAmoled) return scheme

        return scheme.copy(
            background = Color.Black,
            onBackground = Color.White,
            surface = Color.Black,
            onSurface = Color.White,
            surfaceVariant = surfaceContainer,
            surfaceContainerLowest = surfaceContainer,
            surfaceContainerLow = surfaceContainer,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
        )
    }
}

/** Wadah dibuat dengan mencampur warna permukaan ke warna teks sedikit demi sedikit. */
private fun ColorScheme.withDerivedContainers(): ColorScheme {
    fun mix(fraction: Float): Color = lerp(surface, onSurface, fraction)
    return copy(
        surfaceContainerLowest = mix(0.02f),
        surfaceContainerLow = mix(0.04f),
        surfaceContainer = mix(0.07f),
        surfaceContainerHigh = mix(0.10f),
        surfaceContainerHighest = mix(0.13f),
    )
}

/** Skema bawaan Yomi: biru ke ungu. Kontras teks sudah diperiksa (minimal 4,5). */
internal object YomiColorScheme : BaseColorScheme() {

    override val darkScheme = darkColorScheme(
        primary = Color(0xFFA6B5F2),
        onPrimary = Color(0xFF0A1543),
        primaryContainer = Color(0xFF132A86),
        onPrimaryContainer = Color(0xFFD2DAF9),
        inversePrimary = Color(0xFF1938B3),
        secondary = Color(0xFFBFC3D9),
        onSecondary = Color(0xFF1D1F30),
        secondaryContainer = Color(0xFF393E60),
        onSecondaryContainer = Color(0xFFDFE1EC),
        tertiary = Color(0xFFCEADEB),
        onTertiary = Color(0xFF280F3D),
        tertiaryContainer = Color(0xFF501F7A),
        onTertiaryContainer = Color(0xFFE7D6F5),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF121317),
        onBackground = Color(0xFFE4E5E7),
        surface = Color(0xFF121317),
        onSurface = Color(0xFFE4E5E7),
        surfaceVariant = Color(0xFF3A3C46),
        onSurfaceVariant = Color(0xFFC5C5C9),
        outline = Color(0xFF93969F),
        outlineVariant = Color(0xFF454854),
        inverseSurface = Color(0xFFE4E5E7),
        inverseOnSurface = Color(0xFF242529),
        surfaceContainerLowest = Color(0xFF0E0E11),
        surfaceContainerLow = Color(0xFF17181C),
        surfaceContainer = Color(0xFF1B1D22),
        surfaceContainerHigh = Color(0xFF262830),
        surfaceContainerHighest = Color(0xFF32343E),
    )

    override val lightScheme = lightColorScheme(
        primary = Color(0xFF1938B3),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD2DAF9),
        onPrimaryContainer = Color(0xFF09143E),
        inversePrimary = Color(0xFFA6B5F2),
        secondary = Color(0xFF4D5380),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDFE1EC),
        onSecondaryContainer = Color(0xFF1B1D2D),
        tertiary = Color(0xFF6A29A3),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFE7D6F5),
        onTertiaryContainer = Color(0xFF250E39),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        background = Color(0xFFF9F9FB),
        onBackground = Color(0xFF17181C),
        surface = Color(0xFFF9F9FB),
        onSurface = Color(0xFF17181C),
        surfaceVariant = Color(0xFFE2E3E9),
        onSurfaceVariant = Color(0xFF464953),
        outline = Color(0xFF747681),
        outlineVariant = Color(0xFFC8CAD0),
        inverseSurface = Color(0xFF2E3038),
        inverseOnSurface = Color(0xFFF2F2F3),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF3F4F6),
        surfaceContainer = Color(0xFFEEEEF2),
        surfaceContainerHigh = Color(0xFFE8E9ED),
        surfaceContainerHighest = Color(0xFFE2E3E9),
    )
}

/** Pintu tunggal ke semua skema warna. UI hanya memakai ini, bukan palet satu per satu. */
object YomiColorSchemes {

    /** Skema untuk [id], atau null bila DYNAMIC (warnanya dari wallpaper, ditangani YomiTheme). */
    fun colorSchemeFor(id: ColorSchemeId, dark: Boolean, pureBlack: Boolean): ColorScheme? =
        paletteOf(id)?.getColorScheme(isDark = dark, isAmoled = pureBlack)

    /** Seperti [colorSchemeFor], tetapi DYNAMIC jatuh ke Yomi (dipakai bila warna dinamis tidak tersedia). */
    fun staticColorScheme(id: ColorSchemeId, dark: Boolean, pureBlack: Boolean): ColorScheme =
        (paletteOf(id) ?: YomiColorScheme).getColorScheme(isDark = dark, isAmoled = pureBlack)

    /** Nama untuk ditampilkan. Palet bernama diri, jadi tidak diterjemahkan. */
    fun displayName(id: ColorSchemeId): String = when (id) {
        ColorSchemeId.DYNAMIC -> "Dinamis"
        ColorSchemeId.YOMI -> "Yomi"
        ColorSchemeId.COTTONCANDY -> "Cottoncandy"
        ColorSchemeId.CLOUDFLARE -> "Cloudflare"
        ColorSchemeId.DOOM -> "Doom"
        ColorSchemeId.GREEN_APPLE -> "Green Apple"
        ColorSchemeId.LAVENDER -> "Lavender"
        ColorSchemeId.MATRIX -> "Matrix"
        ColorSchemeId.MIDNIGHT_DUSK -> "Midnight Dusk"
        ColorSchemeId.MOCHA -> "Mocha"
        ColorSchemeId.MONOCHROME -> "Monokrom"
        ColorSchemeId.NORD -> "Nord"
        ColorSchemeId.SAPPHIRE -> "Sapphire"
        ColorSchemeId.TAKO -> "Tako"
        ColorSchemeId.TEAL_TURQUOISE -> "Teal Turquoise"
        ColorSchemeId.TIDAL_WAVE -> "Tidal Wave"
        ColorSchemeId.YIN_YANG -> "Yin & Yang"
        ColorSchemeId.YOTSUBA -> "Yotsuba"
    }

    private fun paletteOf(id: ColorSchemeId): BaseColorScheme? = when (id) {
        ColorSchemeId.DYNAMIC -> null
        ColorSchemeId.YOMI -> YomiColorScheme
        ColorSchemeId.COTTONCANDY -> CottoncandyColorScheme
        ColorSchemeId.CLOUDFLARE -> CloudflareColorScheme
        ColorSchemeId.DOOM -> DoomColorScheme
        ColorSchemeId.GREEN_APPLE -> GreenAppleColorScheme
        ColorSchemeId.LAVENDER -> LavenderColorScheme
        ColorSchemeId.MATRIX -> MatrixColorScheme
        ColorSchemeId.MIDNIGHT_DUSK -> MidnightDuskColorScheme
        ColorSchemeId.MOCHA -> MochaColorScheme
        ColorSchemeId.MONOCHROME -> MonochromeColorScheme
        ColorSchemeId.NORD -> NordColorScheme
        ColorSchemeId.SAPPHIRE -> SapphireColorScheme
        ColorSchemeId.TAKO -> TakoColorScheme
        ColorSchemeId.TEAL_TURQUOISE -> TealTurqoiseColorScheme
        ColorSchemeId.TIDAL_WAVE -> TidalWaveColorScheme
        ColorSchemeId.YIN_YANG -> YinYangColorScheme
        ColorSchemeId.YOTSUBA -> YotsubaColorScheme
    }
}
