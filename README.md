# AnimeHub (tahap 1)

APK mandiri dengan extension yang menyatu langsung di dalamnya.

Tahap 1 hanya melakukan ini:
- Halaman utama: grid poster + judul dari KissKH (popular, otomatis lanjut ke halaman berikutnya saat scroll).
- Halaman detail: poster, judul, status, genre, deskripsi, dan seluruh episode.

Belum ada: player, parser HLS, downloader, pencarian, filter.

## Build

Push folder ini ke GitHub, lalu workflow `Build APK` (`.github/workflows/build.yml`) akan menghasilkan
artifact `AnimeHub-debug` berisi APK debug yang bisa langsung dipasang.

## Struktur

```
app/src/main/java/
  id/animehub/app/                      UI + daftar sumber (Sources.kt)
  eu/kanade/tachiyomi/animesource/      lapisan kompatibilitas API Aniyomi (SAnime, SEpisode, AnimeHttpSource, ...)
  eu/kanade/tachiyomi/network/          GET() dan OkHttp client
  eu/kanade/tachiyomi/compat/           AppContext (pengganti Injekt Application)
  uy/kohesive/injekt/                   Injekt tipis supaya Injekt.get<Application>() tetap jalan
  eu/kanade/tachiyomi/animeextension/id/kisskh/   extension KissKH (file asli, hanya dilepas bagian preferensi)
```

## Menambah extension baru

1. Salin file extension ke `app/src/main/java/eu/kanade/tachiyomi/animeextension/<lang>/<nama>/`.
2. Lepas `ConfigurableAnimeSource` dan `setupPreferenceScreen` bila ada (belum didukung).
3. Daftarkan di `Sources.kt`.

## Perubahan dari extension asli (KissKH.kt)

- Dihapus: `ConfigurableAnimeSource`, import `androidx.preference.*`, dan `setupPreferenceScreen()`.
- Yang lain tidak diubah. KissKHKey.kt, KissKHFilters.kt, ReportLog.kt identik dengan aslinya.
