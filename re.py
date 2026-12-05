#!/usr/bin/env python3
"""
make_batch21.py
Membuat folder dan file kosong (hanya baris `package ...`) untuk Batch 21 (tugas multi-track: video, audio, subtitle).
File yang sudah ada TIDAK PERNAH ditimpa.

Jalankan dari akar repo (folder yang berisi settings.gradle.kts):
    python3 make_batch21.py --dry    # lihat dulu apa yang akan dibuat
    python3 make_batch21.py          # buat
"""
import os
import sys

PKG = "id.yomi.app"
MAIN = "app/src/main/java/id/yomi/app"
TEST = "app/src/test/java/id/yomi/app"

FILES = [
    (MAIN, "download/tracks/TaggedLinks.kt"),
    (MAIN, "download/tracks/TrackPlan.kt"),
    (MAIN, "download/tracks/TrackFailurePolicy.kt"),
    (MAIN, "download/tracks/MultiTrackProgress.kt"),
    (TEST, "download/tracks/TaggedLinkParserTest.kt"),
    (TEST, "download/tracks/TrackPlannerTest.kt"),
    (TEST, "download/tracks/TrackFailurePolicyTest.kt"),
    (TEST, "download/tracks/MultiTrackProgressTest.kt"),
]


def package_of(rel_path):
    folder = os.path.dirname(rel_path).replace("/", ".")
    return PKG + ("." + folder if folder else "")


def main():
    dry = "--dry" in sys.argv
    if not os.path.isfile("settings.gradle.kts"):
        print("Jalankan dari akar repo (folder yang berisi settings.gradle.kts).")
        sys.exit(1)

    created, existing = [], []
    for base, rel in FILES:
        path = os.path.join(base, rel)
        if os.path.exists(path):
            existing.append(path)
            continue
        created.append(path)
        if dry:
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            f.write("package %s\n" % package_of(rel))

    print(("[dry] " if dry else "") + "Dibuat: %d, sudah ada (tidak disentuh): %d" % (len(created), len(existing)))
    for p in created:
        print("  + " + p)
    for p in existing:
        print("  = " + p)


if __name__ == "__main__":
    main()
