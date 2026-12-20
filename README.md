# Pengingat Sholat — APK v1.9

APK Android native Java murni (tanpa AndroidX, tanpa Gradle),
package `com.cj.pengingatsholat`, minSdk 26, targetSdk 34.
Spesifikasi: `~/workspace/proactivity/pengingat-sholat-kerja/projekbeta.md`.

## Perubahan v1.9 (2026-12-21)

- Katalog 10 provider AI benar-benar gratis terkoreksi (Gemini AI Studio,
  OpenRouter, Groq, Cloudflare Workers AI, NVIDIA NIM, Z.ai GLM Flash,
  Cohere, OVHcloud, Kilo Gateway, SambaNova; Cerebras dikeluarkan karena
  hanya kredit uji coba wajib metode pembayaran). Ketuk provider, tinggal
  isi API key (Cloudflare key + Account ID; Kilo/OVHcloud tanpa key dengan
  label peringatan), model gratis terlihat di bawah form, bisa dicari,
  sesuai tipe OpenAI/Anthropic, berlabel Gratis, tes koneksi termonitoring
  tanpa menutup form.
- Cek versi langsung terhubung GitHub
  (raw.githubusercontent.com/museoperator-ok/pengingat_sholat/main/versi.json),
  tanpa isi alamat manual.
- Alarm sekali bunyi untuk hari ini/besok/lusa/tanggal tertentu, berulang
  untuk setiap hari/daftar hari/hari kerja kecuali Sabtu Minggu/akhir
  pekan; kartu menampilkan hitung mundur, selesai masuk riwayat.
- Template pesan cepat alarm menggantikan aksi cepat lama; parser kata
  kunci besok/lusa/tanggal/jam angka dan kata/pesan penanda, nama dari
  ringkasan pendek, konfirmasi sebelum simpan, jam lewat dan pesan kosong
  ditanya, dobel diperingatkan, ubah/hapus/matikan/tanya alarm, waktu
  relatif (30 menit lagi).
- Pembersihan pesan: pengaturan di Pengaturan AI (kartu Pembersihan
  Pesan) dengan sakelar bersihkan otomatis, pilihan pengingat selesai
  saja atau semuanya (pengingat + percakapan AI), dan kapan langsung
  setelah berjalan dan dibaca / setelah 1 hari / setelah 7 hari.
  Bawaan otomatis nyala, pengingat selesai saja, setelah 1 hari;
  pengingat belum dibaca tidak pernah dihapus otomatis, percakapan AI
  hanya ikut terhapus bila pilihan Semuanya. Tombol Bersihkan manual
  di tab Pesan dengan pilihan yang sama dan konfirmasi sebelum hapus.
- versionCode 10, versionName 1.9, keystore sama (kata sandi diganti acak
  kuat 2026-12-21, sertifikat tidak berubah), bisa menimpa v1.8.

## Perubahan v1.8 (2026-12-20)

Keputusan kritik 1-8,10,11 + tanya jawab 13-19 + UI 20 pertanyaan.
Skip 9, 12, 20.

- **Suara**: semua pesan bicara diawali nada dering sambil mesin
  menyiapkan suara (menutup delay Supertonic, nada dipotong maks
  8 detik), suara disiapkan 2 menit sebelum pengingat, baca per
  kalimat penuh tanpa batas.
- **Alarm azan** pas waktu sholat tiba (sakelar di Pengingat
  Lokal), anti dobel lokal/server dijelaskan, senyap manual.
- **Hadits 5 per sholat** terkunci di kode (25 entri, perawi +
  status). Update berkala lewat AI provider dengan interval hari
  di Pengaturan AI: hanya kandidat ber-tautan Sunnah.com, Dorar,
  Lidwa, Shamela, API Quran Kemenag, Quran.com, Tanzil yang
  diterima, sisanya ditolak dan dilaporkan jujur. Perpustakaan
  terstruktur ringan tanpa pembersihan, tercatat di Cadangan
  .md, bisa dicari offline di chat/Pengaturan AI. Motivasi
  templat + AI, motivasi AI dibersihkan berkala (diganti baru).
  Batas jujur: aplikasi memvalidasi domain sumber + kelengkapan
  entri; tidak bisa memastikan AI benar-benar membuka web,
  tautan sumber tampil untuk diperiksa sendiri.
- **20 skill AI** disimpan di aplikasi (Skills.java), ikut prompt
  sistem dan Cadangan .md, daftar tampil di Pengaturan AI.
- **Tes provider termonitoring**: form tidak tertutup, isian
  tidak hilang, panel status berhasil (ms + jawaban) atau gagal
  (error di mana). Copy/paste/edit chat tekan lama gelembung.
  Contoh perintah AI di tombol + bar penulisan.
- **Cek versi otomatis + manual** dari URL file versi yang
  diatur pengguna (belum ada alamat bawaan; isi di Pengaturan AI).
- **UI**: 5 template tema siap pakai (Hijau Zamrud Emas, Biru
  Malam Langit, Putih Minimalis, Cokelat Pasir Gurun, Hitam
  Emas), header variasi template (gradien/solid/minimalis),
  chip Berikutnya pengaturan khusus bawah template
  (emas/hijau/tanpa), Dashboard langsung Jadwal Sholat + bar
  alarm 24 jam, font bawaan ikut HP, kartu membulat sedang,
  gelembung chat membulat besar, bar penulisan melayang,
  sakelar kotak centang, tombol solid, ikon dalam lingkaran,
  transisi memudar, layar kosong ilustrasi+fitur, notifikasi
  ringkas tombol Sudah dibaca, panduan awal ilustrasi besar,
  Pengaturan per bagian, contoh kalibrasi + tombol kembali nol.
- **Ikon Asisten**: hanya gambar mic melayang, bisa digeser ke
  mana-mana, sembunyi geser ke tepi samping (ketuk untuk
  muncul), tidak tampil di Pengaturan, pengaturan tampil/tidak
  + bar seret ukuran di Pengaturan Tampilan. Ketuk = ke Pesan
  dan mulai bicara. Pesan tetap rumah riwayat chat.
- versionCode 9, versionName 1.8, keystore sama, bisa menimpa
  v1.7 tanpa kehilangan pengaturan/model suara.
- Batas jujur: belum diuji di HP fisik; verifikasi build,
  apksigner v2+v3, badging, string dex. Firebase FCM + enkripsi
  jalur server tetap belum mengalir (kritik 12 diskip).

## Perubahan v1.7 (2026-12-19)

- **Mesin suara tertanam (pilihan A)**: library native
  sherpa-onnx v2.0.4 resmi (libsherpa-onnx-jni.so +
  libonnxruntime.so) untuk arm64-v8a dan armeabi-v7a
  ditanam di APK (disimpan tanpa kompresi, sejajar
  halaman, extractNativeLibs=false). APK membesar
  menjadi ±48 MB.
- **Ekstrak model di HP**: arsip supertonic-3.tar.bz2
  yang sudah terunduh diekstrak sekali di internal
  dengan ekstraktor bzip2/tar Java murni (Apache
  Commons Compress, Apache-2.0) saat pertama dipakai
  atau lewat tombol "Ekstrak dan nyalakan mesin
  suara", lengkap dengan progres persen. Selesai unduh
  model langsung ekstrak otomatis.
- **Suara benar-benar berbunyi**: OfflineTts
  Supertonic bahasa Indonesia (extra lang=id), nomor
  UI 1-10 = sid 0-9 sama seperti contoh kemarin,
  bawaan suara 5. Uji suara, alarm tambahan,
  pengingat sholat lokal, dan Putar suara notifikasi
  memakai mesin ini bila model siap; diputar lewat
  AudioTrack jalur alarm. TTS Android hanya cadangan
  bila model/mesin gagal.
- **Status mesin** tampil di layar Model Suara
  (siap/belum diekstrak/belum diunduh + galat
  terakhir). Catatan lama "mesin belum tertanam"
  dihapus. Hapus model ikut menghapus hasil ekstrak
  dan mematikan mesin.
- Batas jujur: belum diuji di HP fisik; verifikasi
  sebatas build, tanda tangan, badging, isi APK, dan
  uji ekstraktor bzip2 terhadap arsip model asli di
  sandbox. Ekstrak pertama di HP bisa memakan waktu
  puluhan detik. Firebase FCM + enkripsi jalur server
  tetap belum mengalir.

## Perubahan v1.6 (2026-12-19)

- **Dashboard**: kartu Status Pengingat tidak lagi berisi
  statistik, selisih GPS, dan tombol; isinya hanya bar
  alarm terdekat dalam rentang 24 jam dari sekarang,
  format sama seperti jadwal sholat (ikon, nama,
  keterangan sisa waktu, chip Berikutnya, jam).
- **UI dinamis dan jelas**: mode blur dan kaca semi
  transparan dibuang; warna solid tegas, transisi geser
  mengikuti arah tab, kartu masuk bertahap.
- **Model Suara (1)**: layar Model Suara di Pengaturan
  Dasar, unduh model Supertonic-3 ±128 MB dari rilis
  sherpa-onnx GitHub dengan progres dan batal, pilih
  suara 1-10, uji suara, hapus model. APK tetap kecil.
  Batas jujur: mesin sherpa-onnx native belum tertanam,
  suara aktif masih TTS bawaan Android sebagai cadangan;
  model terunduh tersimpan siap dipakai.
- **Alarm sholat lokal (2)**: pengingat -30/-20/-10
  menit (motivasi/hadits) dan alarm -5 menit dibacakan,
  dari jadwal + kalibrasi, exact alarm, dijadwalkan
  ulang tiap berbunyi, saat boot, dan saat aplikasi
  dibuka. Sakelar di Pengaturan Dasar; matikan bila
  server juga mengirim supaya tidak dobel.
- **Cukup lokal (3)**: dasar APK berjalan lokal tanpa
  server; Sambungan Server tetap ada sebagai tambahan
  opsional di kelompok Lanjutan.
- **Hadits terverifikasi (4)**: daftar terkunci di kode
  per sholat dengan perawi dan status, bergantian
  dengan motivasi di pengingat -30/-20/-10; AI tidak
  mengarang hadits.
- **Pemeriksaan Kesehatan (5)**: status izin notifikasi,
  alarm tepat waktu, baterai tanpa batasan, dan Jangan
  Ganggu, masing-masing dengan tombol perbaiki ke
  pengaturan Android.
- **Pengaturan Dasar dan Lanjutan (8)**: tema, font,
  bunyi, pengingat lokal, model suara, kesehatan, dan
  panduan di Dasar; server, AI, dan GPS di Lanjutan.
- **Panduan awal (9)**: tiga layar saat pertama dibuka,
  tanpa login, bisa dilewati dan dibuka lagi dari
  Pengaturan Dasar.
- **Pengaturan Jadwal Sholat**: layar Jadwal berisi
  Sumber Jadwal, Kalibrasi, dan Mode Senyap saja;
  pengulangan alarm -5 pindah ke Pengaturan Dasar.
- Skip dulu sesuai keputusan: uji cadangan (6), contoh
  perintah AI (7), pemberitahuan versi baru (10).
- versionCode 7, versionName 1.6, keystore sama.

## Perubahan v1.5 (2026-12-19)

- **Dashboard**: judul kartu "Jadwal Hari Ini" menjadi
  "Jadwal Sholat"; kartu Status Pengingat diisi daftar
  alarm tambahan format baris sama seperti jadwal sholat
  (ikon, nama, chip Berikutnya untuk terdekat, jam kanan),
  kosong tampil keterangan.
- **Notifikasi**: tombol aksi "Sudah dibaca" (menandai
  selesai + menghentikan pengulangan tanpa membuka APK)
  dan "Putar suara". Pengulangan tiap 30 detik sesuai
  pengaturan per alarm dan jadwal sholat (tab Jadwal),
  jeda dan batas maksimum bisa diatur, berhenti setelah
  Sudah dibaca.
- **Layar Alarm**: tanda tekan/chevron di akhir baris
  Alarm sekali, Nada & getar, Mode senyap dihapus.
- **Tambah Alarm**: pilihan nada dering (pemilih nada
  Android atau file sendiri), urutan nada dering berbunyi
  dulu lalu pesan dibacakan, bagian pengulangan
  (sakelar, jeda 30 detik, batas maksimum).
- **Cadangan .md**: satu file .md sangat ringan di
  penyimpanan internal HP, Markdown terbaca manusia/AI
  plus blok data terstruktur untuk pemulihan akurat.
  Berisi progres percakapan AI (konteks ikut dikirim ke
  model, sinkron walau berganti model), jadwal sholat,
  alarm, pengaturan. Di Pengaturan AI ada bar nama file,
  tombol Upload (ekspor) dan Download (impor/pulihkan),
  simpan manual, dan pembaruan otomatis tiap perubahan.
  Kata sandi dan kunci API tidak ikut cadangan.
- **UI fresh**: latar gradasi, kartu dan menu bawah kaca
  semi transparan, blur latar dialog bila perangkat
  mendukung (API 31+, cadangan ringan), transisi geser
  mengikuti arah tab + memudar + kartu masuk bertahap.

## Perubahan v1.4 (2026-12-19)

- **UI modern mengikuti mockup kolase**: kartu lokasi
  Tanjungpandan, hero "Menuju Sholat" + bilah progres emas,
  baris sholat berikutnya kuning emas lembut berchip
  Berikutnya, layar Alarm kosong dengan baris fitur
  (sekali/berulang, nada & getar, mode senyap), header
  lebih ringkas.
- **Menu bawah lima sejajar**: tombol + bulat besar
  dihilangkan; tambah alarm hanya di layar Alarm.
- **Bar penulisan chat seperti muse.ai**: membulat
  melayang, tombol tambah (aksi cepat) di kiri, mikrofon
  dan tombol kirim bulat di kanan di dalam bar.
- **Mikrofon tanpa popup Google**: pengenalan suara
  SpeechRecognizer di dalam APK, gelombang suara + teks
  parsial langsung di bar penulisan, hasil masuk kolom
  ketik untuk diperiksa sebelum kirim. Ketuk = bicara,
  tekan lama = panel pengaturan suara (bahasa,
  jawaban dibacakan, uji mikrofon). Izin mikrofon hanya
  diminta saat tombol ditekan.
- **Sambungan Server bar klik terkunci**: di Pengaturan
  hanya bar klik seperti Pengaturan AI; diklik muncul
  antarmuka kata sandi seperti 9RouterX. Pertama kali
  pengguna membuat kata sandi kunci (disimpan hash
  PBKDF2 terenkripsi AndroidKeyStore), kata sandi benar
  baru tampil alamat server, ID perangkat, login, kata
  sandi server, kunci enkripsi. Ada ganti kata sandi
  kunci dan tombol Kunci lagi; meninggalkan tab
  Pengaturan mengunci kembali.
- versionCode 5, versionName 1.4, keystore sama
  (update menimpa v1.3 tanpa kehilangan pengaturan).

## Perubahan v1.3 (2026-12-19)

- **Login + kata sandi sambungan server**: kartu Sambungan
  Server di Pengaturan kini punya kolom **Login (nama
  pengguna)** dan **Kata sandi** di antara ID perangkat dan
  Kunci enkripsi, supaya sambungan ke server lebih aman.
- Kata sandi tampil titik-titik, ada **tombol mata** untuk
  lihat/sembunyi saat mengetik, disimpan **terenkripsi
  AndroidKeyStore** (AES-256-GCM, sama seperti kunci
  enkripsi), dan **tidak pernah ditampilkan kembali** —
  kolom kosong berarti kata sandi lama tetap dipakai, isi
  hanya untuk mengganti.
- **Uji sambungan** memakai login + kata sandi sebagai
  **HTTP Basic Auth** bila keduanya terisi (kata sandi yang
  baru diketik atau yang sudah tersimpan).
- Aplikasi tetap **tanpa layar login**, langsung Dashboard.
- versionCode 4, versionName 1.3, keystore sama
  (update menimpa v1.2 tanpa kehilangan pengaturan).

## Perubahan v1.2 (2026-12-19)

- **Font UI lebih kecil** (bawaan skala 0,88 dari v1.1) +
  pengaturan **Ukuran Font** di Pengaturan tepat di bawah
  pilihan tema: pilihan Kecil/Sedang/Besar + slider + contoh
  teks, tersimpan dan berlaku ke seluruh UI.
- **Tab Pesan = chat terpadu**: riwayat pesan pengingat
  (kartu berlabel Pengingat + Dibacakan/Pesan saja, tombol
  Putar suara dan Sudah) bercampur percakapan AI dalam satu
  aliran urut waktu; kolom ketik + mikrofon + kirim.
  Log AI lama otomatis dimigrasikan ke riwayat chat.
- **Ikon gear di header** tab Pesan membuka layar
  **Pengaturan Khusus AI** (penanda aktif menu bawah tetap
  Pesan): provider AI banyak, tambah provider (jenis
  OpenAI/Anthropic compatible, nama, awalan, URL dasar,
  kunci API terenkripsi, model ID, tombol Periksa dan
  Simpan), routing round robin/fallback/prioritas, perilaku
  AI (jawaban dibacakan suara; konfirmasi Terapkan/Batal
  sebelum perintah alarm diterapkan).
- Pengaturan AI **terpisah** dari sambungan server;
  sambungan server tetap di Pengaturan utama.
- versionCode 3, versionName 1.2, keystore sama
  (update menimpa v1.1 tanpa kehilangan pengaturan).

## Perubahan UI v1.1 (2026-12-18)

- **Tidak ada layar login.** Aplikasi langsung membuka Dashboard.
  Kolom sambungan server + kunci enkripsi tetap di Pengaturan.
- UI mengikuti gambar acuan mockup: header gradasi hijau zamrud
  dengan pola bintang dan siluet kubah, kartu membulat berbayangan,
  aksen emas, menu bawah berikon dengan tombol tengah tambah alarm
  dan lencana pesan belum dibaca.
- Dashboard: kartu hero sholat berikutnya + cincin hitung mundur
  hidup per detik, baris jadwal dengan sorotan "Berikutnya",
  kartu status dan aksi cepat.
- Alarm: kartu jam besar, chip hari, chip Dibacakan/Pesan saja,
  tombol putar/ubah/hapus berikon, keadaan kosong berilustrasi,
  dialog tambah/ubah dengan chip hari yang bisa diketuk.
- Pesan: filter Semua/Belum Dibaca/Riwayat, kartu beravatar ikon,
  chip jenis pesan dan label Baru.
- Jadwal/Pengaturan: judul bagian berikon, pratinjau visual tiga
  tema, sakelar dan radio berwarna tema, gelembung log AI,
  animasi transisi antar tab, ripple dan animasi tekan tombol.
- versionCode 2, versionName 1.1, keystore sama dengan v1
  (update bisa menimpa v1 tanpa kehilangan pengaturan).

## Yang sudah jalan (tanpa server/Firebase)

- Menu bawah: Dashboard, Alarm, Pesan, Jadwal, Pengaturan.
- Dashboard: jadwal sholat Tanjungpandan dari Aladhan
  (koordinat -2.7333, 107.6333, metode 20 Kemenag) bila online,
  cache harian, jam perkiraan berlabel bila belum pernah online,
  hitung mundur sholat berikutnya.
- Alarm tambahan **awalnya kosong**: tambah/ubah/hapus, nama, jam,
  hari, pesan teks, sakelar aktif, bacakan pesan. Bunyi lewat
  AlarmManager exact + notifikasi + TTS Android Bahasa Indonesia.
  Terjadwal ulang setelah HP menyala ulang (BootReceiver).
- Pesan & riwayat lokal: alarm yang berbunyi tercatat, detail
  pesan, tombol Sudah, tombol Putar suara.
- Jadwal: 5 sholat, kalibrasi detik per sholat (tombol +/- dan
  kolom angka, 1 = 1 detik), mode senyap otomatis +5/+15 menit
  bisa diatur per sholat, menerapkan Jangan Ganggu bila izin ada.
- Pengaturan satu layar:
  - Tema 1 Hijau Zamrud Emas, 3 Putih Minimalis, 4 Cokelat Pasir
    Gurun (benar-benar mengganti warna).
  - Bunyi pesan saja: nada dering Android (pemilih nada HP), file
    suara sendiri, suara dari teks (bawaan "Ada pesan"), getar,
    senyap; kecepatan bicara TTS.
  - Sambungan server: alamat, ID perangkat, kunci enkripsi
    (disimpan terenkripsi AndroidKeyStore AES-256-GCM), uji sambungan.
  - Provider AI: tambah banyak provider (OpenAI/Anthropic
    compatible, nama, awalan, URL dasar, kunci API terenkripsi,
    model ID), routing round robin / fallback / prioritas.
  - Ngobrol AI teks + tombol mikrofon (pengenal suara bawaan);
    perintah alarm sederhana ("buatkan alarm berangkat jam 22.30
    pesannya ...") langsung membuat alarm tambahan; pertanyaan
    lain diteruskan ke provider AI terpilih bila kunci terisi.
  - Sinkronisasi waktu GPS: selisih jam HP vs GPS ditampilkan dan
    disimpan (izin lokasi hanya untuk waktu satelit).

## Yang BELUM selesai (jujur)

- **Piper tertanam belum ada.** Suara v1 memakai TTS bawaan
  Android sebagai jembatan. Piper (model id_ID-news_tts + runtime
  ONNX) adalah pekerjaan berikutnya; ukuran APK akan naik
  ±60–100 MB.
- **Firebase FCM + enkripsi AES-256 jalur server belum ada.**
  Kolom sambungan server dan kunci sudah tersedia dan tersimpan
  aman, tetapi pesan dari server Altare belum mengalir ke APK.
  Perlu proyek Firebase + penyesuaian skrip server.
- **Hadits terverifikasi** di pesan motivasi belum dicoding
  (daftar terkunci di kode, AI tidak mengarang).
- Pengulangan alarm belum dibuka + volume bertahap belum
  diterapkan di v1 (notifikasi + bacaan sekali per alarm).
- Motivasi sholat -30/-20/-10 dan alarm sholat -5 otomatis dari
  jadwal belum dijadwalkan lokal di v1; yang berbunyi adalah
  alarm tambahan yang dibuat pengguna/AI.

## Build ulang

Toolchain persisten di `~/workspace/android-toolchain/`
(JDK Temurin 17 di `jdk/`, Android SDK di `sdk/` dengan
platform android-34 dan build-tools 34.0.0; diunduh langsung
dari Adoptium dan dl.google.com karena apt/sdkmanager tidak
jalan di sandbox ini).

```bash
cd ~/workspace/pengingat-sholat-apk
./build.sh
```

`build.sh` menjalankan aapt2 + javac + d8 + zipalign + apksigner
secara manual dan memverifikasi tanda tangan.

## Keystore

- Lokasi: di luar repositori, `~/workspace/private-keys/pengingat-sholat/`
  (alias `pengingat`), kata sandinya di file terpisah di folder yang
  sama, dibaca build.sh dari sana atau env `PENGINGAT_KEYSTORE_PASS`.
  Keystore dan kata sandinya tidak pernah masuk GitHub.
  **Jangan hapus/ganti keystore ini**:
  APK pembaruan harus ditandatangani kunci yang sama agar bisa
  menimpa versi lama tanpa kehilangan pengaturan. Cadangkan file
  ini di luar sandbox.

## Pasang di HP

1. Salin `pengingat-sholat-v1.2.apk` ke HP, ketuk file-nya,
   izinkan pasang dari sumber ini bila diminta.
2. Buka aplikasi, izinkan notifikasi.
3. Di tab Alarm, bila ada peringatan izin alarm tepat waktu,
   buka pengaturan izin dan aktifkan.
4. Di tab Jadwal, beri izin Jangan Ganggu bila ingin mode
   senyap otomatis bekerja.
5. Atur penghemat baterai HP agar aplikasi tidak dibatasi
   (pengaturan baterai POCO/MIUI: tanpa batasan).
