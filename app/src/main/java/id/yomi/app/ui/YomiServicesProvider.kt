package id.yomi.app.ui

import androidx.compose.runtime.staticCompositionLocalOf
import id.yomi.app.contract.YomiServices

/**
 * Satu-satunya jalur UI mendapat [YomiServices] (sesuai aturan kontrak). Dipasang di akar UI:
 * APK UI memasang FakeServices, APK Yomi nanti memasang implementasi nyata.
 */
val LocalYomiServices = staticCompositionLocalOf<YomiServices> {
    error("YomiServices belum dipasang. Bungkus UI dengan CompositionLocalProvider(LocalYomiServices provides ...).")
}
