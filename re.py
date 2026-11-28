# rename_to_yomi.py
#!/usr/bin/env python3
"""
rename_to_yomi.py
Ganti AnimeHub (id.animehub.app) menjadi Yomi (id.yomi.app) di seluruh proyek.

Cara pakai (jalankan dari root repo, folder yang berisi settings.gradle.kts):
    python3 rename_to_yomi.py --dry    # lihat dulu apa yang akan berubah
    python3 rename_to_yomi.py          # terapkan

Aman dijalankan ulang: kalau sudah diganti, tidak ada yang berubah.
"""
import os
import sys

# Urutan penting: yang spesifik dulu.
REPLACEMENTS = [
    ("id.animehub.app", "id.yomi.app"),
    ("AnimeHub", "Yomi"),
    ("animehub", "yomi"),
]
TEXT_EXT = {".kt", ".kts", ".xml", ".yml", ".yaml", ".md", ".gradle", ".properties", ".pro", ".txt"}
SKIP_DIRS = {".git", ".gradle", "build", ".idea", ".kotlin"}


def apply(text: str) -> str:
    for old, new in REPLACEMENTS:
        text = text.replace(old, new)
    return text


def main() -> int:
    dry = "--dry" in sys.argv
    if not os.path.isfile("settings.gradle.kts"):
        print("ERROR: settings.gradle.kts tidak ditemukan. Jalankan script ini dari root repo.")
        return 1

    changed_files = []
    renamed_dirs = []

    # 1) Isi file
    for root, dirs, files in os.walk("."):
        dirs[:] = [d for d in dirs if d not in SKIP_DIRS]
        for name in files:
            if os.path.splitext(name)[1].lower() not in TEXT_EXT:
                continue
            path = os.path.join(root, name)
            try:
                with open(path, "r", encoding="utf-8", newline="") as f:
                    old = f.read()
            except UnicodeDecodeError:
                print(f"LEWATI (bukan UTF-8): {path}")
                continue
            new = apply(old)
            if new != old:
                changed_files.append(path)
                if not dry:
                    with open(path, "w", encoding="utf-8", newline="") as f:
                        f.write(new)

    # 2) Nama folder (dari yang terdalam dulu)
    for root, dirs, _ in os.walk(".", topdown=False):
        if any(part in SKIP_DIRS for part in root.split(os.sep)):
            continue
        for d in dirs:
            if d == "animehub":
                src = os.path.join(root, d)
                dst = os.path.join(root, "yomi")
                if os.path.exists(dst):
                    print(f"ERROR: {dst} sudah ada, rename dibatalkan untuk {src}")
                    return 1
                renamed_dirs.append((src, dst))
                if not dry:
                    os.rename(src, dst)

    label = "AKAN DIUBAH" if dry else "DIUBAH"
    print(f"\nFile {label}: {len(changed_files)}")
    for p in sorted(changed_files):
        print("  ", p)
    print(f"Folder {label}: {len(renamed_dirs)}")
    for s, d in renamed_dirs:
        print(f"   {s} -> {d}")
    if dry:
        print("\n(dry run: belum ada yang diubah)")
    return 0


if __name__ == "__main__":
    sys.exit(main())