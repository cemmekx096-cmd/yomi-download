// app/src/main/java/id/yomi/app/settings/SettingsCodec.kt
package id.yomi.app.settings

import id.yomi.app.contract.AppSettings

/**
 * Pengaturan app <-> peta teks datar (kunci seperti "player.skipSeconds") untuk SharedPreferences.
 * Murni dan toleran: data rusak atau dari versi lain tidak pernah membuat app gagal membaca.
 */
object SettingsCodec {

    fun encode(s: AppSettings): Map<String, String> {
        val w = KvWriter()
        GeneralSettingsCodec.encodeDisplay(s.display, w)
        GeneralSettingsCodec.encodeHome(s.home, w)
        DownloadSettingsCodec.encode(s.downloads, w)
        PlayerSettingsCodec.encode(s.player, w)
        GeneralSettingsCodec.encodeStorage(s.storage, w)
        GeneralSettingsCodec.encodeAdvanced(s.advanced, w)
        w.put("incognito", s.incognito)
        return w.map
    }

    fun decode(map: Map<String, String>): AppSettings {
        val r = KvReader(map)
        return AppSettings(
            display = GeneralSettingsCodec.decodeDisplay(r),
            home = GeneralSettingsCodec.decodeHome(r),
            downloads = DownloadSettingsCodec.decode(r),
            player = PlayerSettingsCodec.decode(r),
            storage = GeneralSettingsCodec.decodeStorage(r),
            advanced = GeneralSettingsCodec.decodeAdvanced(r),
            incognito = r.bool("incognito", AppSettings().incognito),
        )
    }

    /** Memangkas nilai di luar rentang (hasil edit sembarang) dengan jalan pergi-pulang lewat peta. */
    fun normalize(s: AppSettings): AppSettings = decode(encode(s))
}
