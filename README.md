# dlagia/backupxksu (All-in-One: Kernel Rosemary + xxKSU Manager)

Repositori mandiri terpadu untuk membangun **Kernel Xiaomi Rosemary** (Redmi Note 10S / MT6785, Linux `4.14.357` LTS OpenELA dengan `uname -r` `4.14.186-perf`) **dan** **xxKSU Manager APK** (`arm64-v8a` non-GKI) dalam **satu pipeline GitHub Actions paralel** dan **satu halaman GitHub Releases** yang selalu sinkron.

## Fitur Utama

- **xxKSU murni** (cabang `final`, berbasis `backslashxx/KernelSU` `9a02a5c1e` dan tersinkronisasi dengan `tiann/KernelSU:main` `0a032391a` termasuk `#4000`, `#4030`, `#4032`, `#4040`, `#4046`, `#4057`, `#4067`, `#4081`, `#4122`, `#4124`, `#4125`, `#4128`, `#4133`, `#4137`, `#4140` & `#4148`): mode `CONFIG_KSU_TAMPER_SYSCALL_TABLE=y` + `CONFIG_KSU_LSM_SECURITY_HOOKS=y`, tanpa hook manual dan tanpa BakaSU.
- **SUSFS v2.4.0 ala Najip**: patch kernel 4.14 `JackA1ltman/NonGKI_Kernel_Build_2nd` + glue parent-kernel + 6 hook lifecycle `0002-susfs-lifecycle-calls.patch` + perbaikan `TIF_PROC_UMOUNTED` untuk setup NoMount.
- **Penyaringan tipe SELinux native**: menandai tipe baru dari `add_type()` lewat `type_datum.ksu_hidden` dan menyaringnya langsung di `security/selinux/ss/services.c:string_to_context_struct()` — bebas deteksi timing A-B Duck Detector (`/sys/fs/selinux/context` & `/proc/self/attr/current`) dan melewati race boot `ksu_vfs_read_hook`.
- **NoMount (`CONFIG_NOMOUNT=y`)**: driver master `cd1cc931b` (rilis v2.4.0) + tambalan build-time untuk 4.14: readdir memegang ref node dan cek opaque di bawah RCU (tanpa UAF maupun entri ganda), `i_link` pinjaman tidak ikut di-`kfree()`, inode virtual di sysfs dilepas lewat `d_iput`, ref `node->parent` basi dilepas, `SEEK_CUR` memakai posisi berkas virtual, `setattr` tanpa `ATTR_FILE`, entri asli tmpfs yang tertutup rule dikembalikan saat rule dihapus, dan revalidate dipasang sebelum dentry terlihat uid lain (termasuk hook satu baris di lookup ext4, f2fs, dan sdcardfs), serta rename, link, dan pencarian nomor inode yang tidak pernah menyerahkan inode virtual ke ext4/f2fs + CLI statis `nm`.
- **Optimasi & keamanan 4.14**: BBR + `fq`, `vm_swappiness=100` (`0644`), zram `lz4`, tambalan CVE-2026-43499 (`rtmutex`) dan `WARN flush_work` (`blk-core`).
- **Manager APK `arm64-v8a` non-GKI terverifikasi otomatis**: `me.weishu.kernelsu`, UAPI v7, `KSU_VERSION=32733`, tanda tangan v2-only kunci rilis privat (`0x2d9` / `d46749c91663b7fb5db873a8ef0ff791647fccffd870b436dd129f15a7f349c9`, sertifikat publik `manager/release-cert.der`) cocok langsung dengan `kernel/manager/apk_sign.c`. Kunci privatnya hanya ada di GitHub Secrets `MANAGER_KEYSTORE_B64` / `MANAGER_KEYSTORE_PASSWORD` / `MANAGER_KEY_ALIAS`; `dummy.keystore` lama (publik) tidak lagi dipercaya kernel.
- **Pengamanan mandiri di CI**:
  - **9/9 verifikasi kode mesin ARM64** (termasuk kallsyms bersih dari nama xxKSU/SUSFS/NoMount) langsung pada `Image.gz-dtb` sebelum rilis terbit.
  - **Pemantauan pin harian** (`Pantau pin upstream`), tombol 1-klik **Naikkan pin**, **Tandai terbukti boot**, **Kembali ke titik**, **Audit & Cek Kesehatan Mandiri**, pembersih mingguan **Bersihkan**, dan cadangan otomatis **`arsip-sumber`**.

## Cara Unduh & Pasang

Buka halaman **[Releases](https://github.com/dlagia/backupxksu/releases)** dan pilih rilis `Latest` (atau yang berjudul `TERBUKTI BOOT - ...`). Setiap rilis berisi sekaligus:

1. `KernelSU_v*.apk` — pasang langsung di HP.
2. `rosemary-xxksu-susfs-nomount-*.zip` — flash langsung lewat TWRP / KernelSU (format AnyKernel3, tidak perlu ekstrak).
3. `ksud-aarch64-linux-android` & `SHA256SUMS.txt` & `ringkasan-log.txt`.

Panduan lengkap operasional mandiri (tanpa bantuan AI): baca **[PANDUAN.md](PANDUAN.md)**.

## Kredit & Lisensi

- **backslashxx** — kode dasar xxKSU (`KernelSU`).
- **[Najip](https://github.com/Najip/KernelSU_SUSFS_Samsung_SM-A325X)** — arsitektur glue parent-kernel SUSFS di atas xxKSU & `0002-susfs-lifecycle-calls.patch` (GPL-2.0).
- **JackA1ltman**, **simonpunk (SUSFS)**, **maxsteeel (NoMount)**, **kdrag0n (proton-clang)**, **vlxlxlv (AnyKernel3)**.

Lisensi: **GPL-3.0** (lihat [LICENSE](LICENSE)); modul kernel `kernel/` dan header `uapi/` mengikuti lisensi hulu **GPL-2.0-only** yang kompatibel dengan kernel Linux; header `uapi/` juga membawa [Linux-syscall-note](https://spdx.org/licenses/Linux-syscall-note.html) sehingga boleh di-include program userspace.
