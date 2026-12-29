# Simulasi Kopling — APK Aja

Aplikasi Android offline buatan [APK Aja](https://apkaja.com/apk/simulasi-kopling/). Game edukasi ringan: fisika disederhanakan (bukan simulator mengemudi sungguhan) dan bukan pengganti latihan mengemudi di jalan raya. Tanpa iklan, tanpa pelacakan.

## Fitur

- **Game simulasi nyetir mobil manual 2D** di atas kanvas: pedal kopling, rem, gas, tuas persneling N–1–2–3–4–5, dan tombol starter.
- **4 level**: Start di Jalan Datar (80 m), Tanjakan 6° (60 m), Macet Merangkak (40 m, maksimal 15 km/jam), dan Malam Hari (100 m).
- **Fisika manual sederhana**: putaran mesin (rpm) naik-turun, kopling menyambung mesin ke roda, tanjakan menarik mobil ke belakang, dan mesin mati kalau kopling dilepas di gigi tanpa gas yang cukup.
- **Skor terbaik per level** (waktu dan jumlah mesin mati) disimpan di HP; bisa diulang kapan saja.
- **Tanpa iklan, tanpa izin, tanpa internet** — seluruh game berjalan offline di kanvas 2D tanpa mesin game eksternal.

## Patokan perhitungan

| Bagian | Patokan |
|---|---|
| Rasio gigi | 1 = 3,8 • 2 = 2,2 • 3 = 1,5 • 4 = 1,05 • 5 = 0,8 |
| Putaran pengatur | idle 850 rpm • redline 6.200 rpm • mesin mati di bawah 550 rpm |
| Kopling | ditekan = mesin terlepas dari roda (bisa digas bebas); dilepas = menyambung, di kecepatan rendah kopling masih setengah menyambung |
| Tanjakan | gravitasi −9,81 × sin(6°) ≈ −1,03 m/s²; di level Tanjakan mobil bisa mundur kalau gas kurang |
| Macet Merangkak | kecepatan di atas 15 km/jam = gagal; target 40 m tanpa mesin mati |
| Skor | waktu tempuh + jumlah mesin mati; skor tersimpan per level di SharedPreferences |

## Unduh

APK resmi hanya dirilis lewat **GitHub Releases** repositori ini:

- [Rilis terbaru](../../releases/latest) — `apkaja-kopling-1.0.0.apk` + `.sha256`
- Halaman informasi & tautan: https://apkaja.com/apk/simulasi-kopling/

Verifikasi file setelah diunduh:

```bash
sha256sum apkaja-kopling-1.0.0.apk
```

Bandingkan dengan isi `apkaja-kopling-1.0.0.apk.sha256` di halaman rilis.

## Kompatibilitas

| | |
|---|---|
| Paket | `com.apkaja.kopling` |
| Versi | 1.0.0 (versionCode 1) |
| Android minimal | 7.0 (API 24) |
| Target SDK | 35 (Android 15) |
| Lisensi | MIT |
| Izin | tidak ada |
| Ukuran APK | lihat aset rilis |

## Privasi

Skor dan level terakhir hanya disimpan lokal memakai `SharedPreferences`. Aplikasi tidak punya izin apa pun — tidak ada internet, tidak ada akses file, tidak ada iklan.

## Struktur proyek

```
AndroidManifest.xml          manifest
app.json                     metadata build (versionCode/versionName/minSdk/targetSdk)
res/values/strings.xml       nama aplikasi
res/mipmap-*/ic_launcher.png ikon peluncur
src/com/apkaja/kopling/
```

Aplikasi ini ditulis dengan **Java 8 murni + Android framework** (tanpa AndroidX, tanpa Gradle) agar mudah diaudit dan APK-nya kecil. UI disusun programatik di `MainActivity.java`.

## Cara build

Prasyarat: JDK 17, Android SDK build-tools 35.0.0 + platform `android-35`. Skrip yang dipakai APK Aja ada di `tools/build_apk.py` (aapt2 → javac → d8 → zipalign → apksigner):

```bash
python build_apk.py path/ke/proyek-ini
# hasil: dist/kopling-1.0.0.apk + dist/kopling-1.0.0.apk.sha256
```

APK publik ditandatangani dengan kunci rilis APK Aja (bukan kunci debug). Jika kamu build sendiri, tanda tangan akan berbeda sehingga harus uninstall dulu sebelum memasang build lain.

## English

**Simulasi Kopling** — offline 2D manual-gear driving game for Indonesia: hold the clutch, rev the gas, release the clutch, shift N–1–5 and beat four levels (flat start, 6° hill start, traffic crawl at ≤15 km/h, night drive). Simple rpm/clutch/torque physics, engine stalls below 550 rpm, best times saved locally. No ads, no permissions, no internet. MIT.

## Lisensi

[MIT](LICENSE) © 2026 APK Aja (apkaja.com)
