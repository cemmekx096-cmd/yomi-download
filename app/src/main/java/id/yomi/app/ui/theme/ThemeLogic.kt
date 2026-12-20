package id.yomi.app.ui.theme

import id.yomi.app.contract.ColorSchemeId
import id.yomi.app.contract.ThemeMode

/** Logika tema yang murni, dipisah dari Compose agar bisa dites. */

/** Apakah tampilan harus gelap, mengingat pilihan pengguna dan keadaan sistem. */
fun ThemeMode.resolveDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** Warna dinamis hanya ada di Android 12 (API 31) ke atas. */
fun isDynamicColorAvailable(sdkInt: Int): Boolean = sdkInt >= 31

/** Skema yang benar-benar dipakai: bila Dinamis dipilih tetapi tidak tersedia, jatuh ke Yomi. */
fun effectiveColorScheme(requested: ColorSchemeId, dynamicAvailable: Boolean): ColorSchemeId =
    if (requested == ColorSchemeId.DYNAMIC && !dynamicAvailable) ColorSchemeId.YOMI else requested
