# Panduan Operasional Mandiri `dlagia/backupxksu`

Repositori ini menyatukan **build Kernel Xiaomi Rosemary** (Redmi Note 10S / MT6785, Linux `4.14.357` LTS OpenELA, `uname -r` `4.14.186-perf`) dan **build xxKSU Manager APK** (`arm64-v8a` non-GKI) di satu tempat pada cabang utama **`final`**.

Panduan ini disusun agar semua pekerjaan rutin—memantau upstream, menaikkan pin, membangun kernel & Manager, mengaudit kesehatan sistem, menandai rilis terbukti boot, hingga pulih dari bootloop—dapat Anda lakukan sendiri langsung dari tab **Actions** (bahkan dari HP), tanpa bantuan AI.

---

## 1. Struktur Berkas & Daftar Tombol (Tab Actions)

| Berkas / Tombol Actions | Fungsi |
|---|---|
| `pins.env` | 7 baris `NAMA_PIN=<SHA 40 huruf>` yang mengunci seluruh sumber eksternal (xxKSU sendiri ada langsung di repo ini). |
| **Bangun Kernel & Manager (All-in-One)** (`build-all.yml`) | Pipeline utama: `gerbang` cerdas -> build paralel Kernel + Manager -> 9/9 bukti biner ARM64 + verifikasi APK Sig Block 42 -> 1 rilis terpadu + banding log + `arsip-sumber`. |
| **Pantau pin upstream** (`pin-watch.yml`) | Robot harian (08:23 WIB) yang membandingkan 7 pin eksternal + semua GitHub Actions terhadap upstream, lalu memperbarui tepat 1 Issue `Pantau pin upstream`. |
| **Naikkan pin** (`naikkan-pin.yml`) | Tombol menaikkan 1 pin eksternal di `pins.env` dengan triase berkas sensitif + penjaga `# TAHAN`, menyegarkan Issue, dan otomatis membangun kernel baru (mewariskan APK Manager yang sudah sinkron). |
| **Tandai terbukti boot** (`tandai-boot.yml`) | Tombol menandai rilis yang sudah diflash & boot normal sebagai `titik-YYYYMMDD-HHMMSS` (judul menjadi `TERBUKTI BOOT - build-...`, kebal dari penghapusan). |
| **Kembali ke titik** (`kembali-ke-titik.yml`) | Tombol rollback 1-klik: mencetak tautan langsung `.zip` kernel dan `.apk` Manager dari `titik-*`, serta mengembalikan `pins.env`. |
| **Audit & Cek Kesehatan Mandiri** (`cek-kesehatan.yml`) | Pemeriksaan mandiri 1-klik atas `pins.env`, 8 workflow, sertifikat `manager/release-cert.der` vs `apk_sign.c`, UAPI v7, dry-run Najip `0002` + anchor SELinux timing, `arsip-sumber`, dan rilis `Latest`, plus unit test Manager. |
| **Bersihkan** (`bersihkan.yml`) | Pembersih otomatis tiap Minggu (09:41 WIB) untuk rilis uji > 14 hari (tidak pernah menghapus `titik-*`, `Latest`, 3 rilis terbaru, `v*`, `arsip-sumber`, maupun 1 `ccache` terbaru milik `final`). |

### Tujuh Pin Eksternal (`pins.env`)

| Pin | Upstream | Branch |
|---|---|---|
| `KERNEL_PIN` | `dlagia/android_kernel_xiaomi_rosemary` | `rosemary-13` |
| `SUSFS_PIN` | `JackA1ltman/NonGKI_Kernel_Build_2nd` | `mainline` |
| `NAJIP_PIN` | `Najip/KernelSU_SUSFS_Samsung_SM-A325X` | `main` (`# TAHAN NAJIP_PIN SELALU` di `d1c4cca96` — repo Samsung SM-A325X, bukan untuk Redmi Note 10S rosemary MIUI 14.0.11 kernel 4.14) |
| `NOMOUNT_PIN` | `maxsteeel/nomount` | `master` |
| `NOMOUNT_LOADER_PIN` | `maxsteeel/nomount` | `master` |
| `CLANG_PIN` | `kdrag0n/proton-clang` | `master` |
| `AK3_PIN` | `vlxlxlv/AnyKernel3` | `mt6781` |

---

## 2. Mode Build di "Bangun Kernel & Manager (All-in-One)"

Saat menekan **Run workflow** di **Bangun Kernel & Manager (All-in-One)**, tersedia 4 pilihan `mode`:

- **`otomatis`** *(bawaan)*: membandingkan commit sekarang dengan rilis `Latest`, lalu hanya membangun sisi yang berubah (kernel, Manager, atau keduanya).
- **`lengkap`**: membangun ulang **Kernel + Manager + ksud** secara paralel (~5 menit) dalam satu rilis baru.
- **`kernel-saja`**: membangun ulang kernel saja (~3,5 menit) dan mewariskan APK Manager + `ksud` dari rilis `Latest` (tetap diverifikasi ulang tanda tangan v2 `0x2d9`-nya).
- **`manager-saja`**: membangun ulang Manager APK + `ksud` saja dan mewariskan `.zip` kernel dari rilis `Latest`.

Centang **`debug`** untuk kernel uji bug: KASAN (generic, outline) + lockdep (`PROVE_LOCKING`, `PROVE_RCU`, `DEBUG_ATOMIC_SLEEP`). Kernel selalu dibangun, `.zip` bernama `...-debug-kasan-lockdep-...`, dan rilisnya **prerelease** sehingga `Latest` tidak berubah. Kernel ini lambat dan boros RAM: flash, pakai seperti biasa (root, modul, SUSFS, NoMount), lalu cek `dmesg | grep -E "KASAN|lockdep|possible .*deadlock|sleeping function|suspicious RCU"`. Lockdep mati sendiri setelah laporan pertama, jadi laporan dari driver vendor MTK bisa menutupi laporan berikutnya. Kembali ke `.zip` dari `Latest` setelah selesai.

> **Catatan keamanan rilis**: Setiap rilis terpadu (`build-YYYYMMDD-HHMMSS`) **selalu** membawa lengkap `.zip` kernel, `.apk` Manager, `ksud-aarch64-linux-android`, `SHA256SUMS.txt`, dan `ringkasan-log.txt`. Jika suatu sisi belum ada di `Latest`, `gerbang` otomatis menaikkannya untuk dibangun.

---

## 3. Alur Rutin (Dari Notifikasi Sampai HP)

1. **Baca Issue `Pantau pin upstream`.**
   - **di HEAD**: sudah terbaru, tidak perlu apa-apa.
   - **DITAHAN**: audit sebelumnya menolak commit upstream (`# TAHAN` di `pins.env`). Biarkan sampai upstream memperbaiki atau diaudit ulang.
   - **AMAN dinaikkan**: buka **Actions -> Naikkan pin -> pilih komponen -> kosongkan SHA -> centang bangun -> Run workflow**.
   - **PERLU AUDIT / ORPHAN**: baca tautan `diff:` di Issue dulu (lihat Bagian 4).
2. **Tunggu build hijau** (~3,5–5 menit).
   - Build kernel wajib lolos **9/9 bukti biner ARM64** pada `Image.gz-dtb`.
   - Build Manager wajib lolos verifikasi **APK Sig Block 42** (`0x2d9` / `d46749c9...`), ABI `arm64-v8a`, dan UAPI v7.
3. **Cek bagian "Banding log dengan titik terbukti boot"** di halaman Releases:
   - **SAMA**: aman untuk diuji.
   - Ada **`error`** atau **`rej`** **NAIK**: baca log run sebelum flash.
4. **Siapkan jalan pulang di HP**: simpan `.zip` rilis `TERBUKTI BOOT` terbaru di memori HP/SD card (atau buat Backup *Boot* di TWRP).
5. **Pasang**:
   - Install `KernelSU_v*.apk` di HP (update langsung tanpa uninstall).
   - Reboot ke TWRP -> Install -> pilih `rosemary-xxksu-susfs-nomount-*.zip` -> Swipe -> Reboot System.
6. **Uji & Tandai**:
   - Pastikan HP boot normal, Manager mendeteksi kernel (`KSU_VERSION=32733`), modul & aplikasi harian normal, Duck Detector bersih.
   - Buka **Actions -> Tandai terbukti boot -> kosongkan kolom tag (= Latest) -> isi catatan -> Run workflow**.

---

## 4. Menilai Sendiri Vonis `PERLU AUDIT`

Buka tautan `diff:` pada Issue `Pantau pin upstream`:

1. Apakah perubahan hanya menyentuh `#if LINUX_VERSION_CODE >= KERNEL_VERSION(5,...)`, `#ifdef MODULE`, dokumentasi, atau arsitektur non-arm64? -> Umumnya aman.
2. Apakah perubahan menyentuh jalur kritis boot (`d_revalidate`, `evict_inode`, `refcount` `path_get`/`dput`, `selinux`, `umount`, `kfree_rcu`)? -> Periksa hati-hati apakah ada potensi kebocoran refcount atau `NULL` dereference di kernel 4.14.
3. Naikkan **satu komponen per satu kali build & flash** (centang `paksa` di **Naikkan pin**) agar jika terjadi masalah penyebabnya langsung ketahuan.
4. Jalankan **Actions -> Audit & Cek Kesehatan Mandiri** kapan saja untuk memastikan seluruh repo masih sinkron 100%.

---

## 5. Pulih dari Bootloop

1. Tahan **Power + Volume Atas** untuk masuk TWRP.
2. Flash ulang `.zip` dari rilis `TERBUKTI BOOT` yang tersimpan di HP (atau via PC: TWRP -> Advanced -> ADB Sideload -> `adb sideload <file.zip>`).
3. Reboot System -> HP pulih.
4. Di GitHub: buka **Actions -> Kembali ke titik -> Run workflow** (kosongkan kolom `titik` untuk titik terbaru, atau isi `2` untuk jaring kedua). Tombol ini mengembalikan `pins.env` dan mencetak tautan langsung `.zip` + `.apk` titik aman tersebut.

---

## 6. Pemulihan Jika Upstream Hilang

Setiap build hijau otomatis menyimpan tarball 6 pin eksternal ke rilis **`arsip-sumber`** (jangan pernah dihapus), dan workflow `build-all.yml` memiliki **fallback otomatis** ke `arsip-sumber` jika `dlagia/android_kernel_xiaomi_rosemary`, `SUSFS`, `Najip`, `NoMount`, atau `AnyKernel3` mendadak tidak terjangkau.

Untuk pemulihan permanen jika suatu repo upstream dihapus total:
1. Unduh `<komponen>-<sha12>.tar.gz` dari rilis `arsip-sumber`.
2. Ekstrak, dorong ke repo cadangan milik Anda sendiri (`git init && git add -A && git commit && git push`).
3. Perbarui URL repo di `.github/workflows/build-all.yml`, `pin-watch.yml`, `naikkan-pin.yml`, `cek-kesehatan.yml` (khusus Najip), dan SHA barunya di `pins.env`.
4. Jalankan **Audit & Cek Kesehatan Mandiri** untuk memastikan semua cocok sebelum membangun.

---

## 7. Pengelolaan Dari PC

```bash
git clone https://github.com/dlagia/backupxksu.git
cd backupxksu
git config core.autocrlf false
# lakukan perubahan
git add -A
git commit -m "deskripsi singkat"
git push origin final
```
