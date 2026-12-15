# N-Gage Play (Android `arm64-v8a`)

Aplikasi Android khusus untuk memainkan game **Nokia N-Gage Classic & N-Gage QD** dengan lancar, dibangun di atas engine open-source **EKA2L1 (GPLv3)** dengan akselerasi **Dynarmic ARM64 JIT** dan **OpenGL ES 3.0+**.

---

## Fitur Utama yang Sudah Dikustomisasi

- **Target Optimal `arm64-v8a`**: Dikonfigurasi khusus untuk HP Android 64-bit modern (`applicationId: com.ngageplay.emu`) sehingga build cloud jauh lebih cepat dan performa JIT maksimal.
- **Preset Performa N-Gage Otomatis** (`Menu ⋮ → Preset Performa N-Gage`):
  - **N-Gage Lancar (Direkomendasikan)**: Dynarmic JIT + Hardware OpenGL ES + Nearest-Neighbor crisp pixel + RTOS Sedang + tanpa overhead logging.
  - **FPS Maksimal (HP Menengah/Rendah)**: Dynarmic JIT + RTOS Rendah + Screen Sync Cepat untuk frame rate maksimal.
  - **Akurasi Tinggi**: RTOS Tinggi + Strict Sync untuk game yang sensitif terhadap timing audio/video.
- **Tata Letak Tombol Virtual `N-Gage Handheld`**:
  - D-Pad 8-arah + tombol OK + Softkey Kiri/Kanan di sisi kiri.
  - Numpad N-Gage di sisi kanan dengan **sorotan hijau lime khusus pada tombol aksi `5` dan `7`** (tombol utama hampir semua game N-Gage).
  - Tema gelap *Obsidian & N-Gage Lime* dengan layar tetap menyala (*wakelock*) dan umpan balik getar aktif secara bawaan.
- **Panduan Setup Cepat & Menu Tambah Konten (`+`)**:
  - Tombol `+` langsung menawarkan opsi: *Pasang Game N-Gage (Folder)*, *Pasang Paket Prasetel (.zip)*, *Pasang `.sis/.sisx`*, dan *Mount Kartu MMC/SD*.
  - Mendukung Bahasa Indonesia & Bahasa Inggris.
- **Build APK Otomatis di Cloud (GitHub Actions)**:
  - Menghasilkan file `NGage-Play-arm64-v8a-<sha>.apk` yang **sudah `zipalign` dan ditandatangani (`apksigner`)**, sehingga bisa langsung diunduh dan di-install di HP Android tanpa perlu install Android Studio/NDK di Mac.

---

## Cara Build & Unduh APK Lewat GitHub Actions (Tanpa Install SDK di Mac)

### 1. Buat Repositori Kosong di GitHub
Buka [github.com/new](https://github.com/new) dan buat repositori baru (misalnya `ngage-play-android`, bisa *Private* atau *Public*). Jangan centang *Add a README*.

### 2. Push Proyek Ini ke Repositori GitHub Anda
Jalankan perintah berikut di Terminal Mac:

```bash
cd /Users/gusjayamac/.gemini/antigravity/scratch/ngage-android
git remote set-url origin https://github.com/<USERNAME_GITHUB_ANDA>/ngage-play-android.git
git push -u origin master
```

*(Jika repo GitHub Anda memakai branch `main`, gunakan `git push -u origin master:main`.)*

### 3. Unduh File `.apk` dari Tab Actions
1. Buka repositori Anda di GitHub lalu klik tab **Actions**.
2. Klik workflow **Build N-Gage Play Android (arm64-v8a)** yang sedang berjalan (estimasi waktu build pertama ±10–15 menit karena mengompilasi core C++ & FFmpeg; build berikutnya lebih cepat berkat cache).
3. Setelah selesai (centang hijau), gulir ke bagian **Artifacts** di bagian bawah halaman.
4. Klik **NGage-Play-arm64-v8a-xxxxxxx** untuk mengunduh file `.zip`, ekstrak, lalu pindahkan file `.apk` ke HP Android Anda dan install!

> **Tips Rilis**: Jika Anda membuat git tag seperti `git tag v1.0.0 && git push origin v1.0.0`, GitHub Actions otomatis membuat halaman **Releases** berisi file `.apk` siap unduh.

> **Opsional (Keystore Sendiri)**: Secara bawaan, workflow menandatangani APK memakai keystore otomatis agar langsung bisa di-install. Jika ingin memakai keystore rilis milik sendiri secara konsisten antar-update, tambahkan GitHub Secrets: `SIGNING_KEY` (base64 `.jks`), `ALIAS`, `KEY_STORE_PASSWORD`, dan `KEY_PASSWORD`.

---

## Cara Setup & Bermain Game N-Gage di HP Android

*(Aplikasi tidak menyertakan file ROM firmware maupun game komersial berhak cipta; gunakan dump ROM dan game N-Gage milik Anda sendiri.)*

1. Buka **N-Gage Play** di HP Android.
2. Pada layar awal, ketuk **Panduan Setup N-Gage**:
   - **Cara Tercepat**: Pilih **Pasang Paket (.zip)** jika Anda memiliki paket prasetel perangkat Nokia N-Gage Classic / QD.
   - **Cara Manual**: Pilih **Pasang ROM**, lalu pilih file dump ROM Nokia N-Gage (`NEM-4`) atau N-Gage QD (`RH-29`).
3. Setelah perangkat N-Gage aktif, ketuk tombol **`+`** di kanan bawah lalu pilih **Pasang Game N-Gage (Folder)** (arahkan ke folder kartu game yang berisi folder `System/Apps/...`) atau **Mount Kartu MMC / SD**.
4. Ketuk ikon game untuk mulai bermain! Putar HP ke mode **mendatar (landscape)** agar kontrol **N-Gage Handheld** (D-Pad di kiri, tombol `5` & `7` di kanan) terasa nyaman seperti konsol N-Gage asli.
5. Jika HP Anda terasa berat pada game 3D tertentu (mis. *Ashen*, *Pathway to Glory*, *Tony Hawk's Pro Skater*), buka **Menu ⋮ → Preset Performa N-Gage → FPS Maksimal**.

---

## Lisensi

Proyek ini adalah kustomisasi Android berbasis **EKA2L1** dan mengikuti lisensi **GNU General Public License v3.0 (GPLv3)**. Seluruh kredit core emulasi Symbian OS & N-Gage tetap milik **EKA2L1 Team** dan para kontributornya.
