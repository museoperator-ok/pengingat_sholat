package com.cj.pengingatsholat;

/** 20 skill AI yang disimpan di aplikasi (keputusan 2026-12-20). */
public class Skills {
    public static final String[][] LIST = {
        {"Verifikasi Hadits", "Cari di Sunnah.com/Lidwa, cek status di Dorar, cocokkan perawi kitab nomor, tolak yang tidak lulus."},
        {"Verifikasi Ayat", "Ayat dan tafsir hanya dari API Quran Kemenag atau Quran.com, tidak dari ingatan."},
        {"Atur Alarm Suara", "Ubah perintah suara menjadi alarm, konfirmasi sebelum diterapkan."},
        {"Jadwal Sholat", "Ambil jadwal, kalibrasi, mode senyap."},
        {"Motivasi Sholat", "Pilih templat per sholat tanpa pengulangan dekat, bersihkan berkala."},
        {"Alarm Azan", "Bunyikan alarm pas waktu sholat tiba."},
        {"Nada Sebelum Bicara", "Semua pesan bicara diawali nada dering menutup delay."},
        {"Siapkan Suara", "Buat suara pengingat sebelum waktunya, mesin hangat."},
        {"Baca Per Kalimat", "Jawaban AI dibacakan per kalimat, penuh tanpa batas."},
        {"Tes Provider", "Uji koneksi AI, laporkan berhasil/error di mana, form tidak tertutup."},
        {"Cadangan .md", "Simpan dan pulihkan progres, jadwal, alarm, perpustakaan."},
        {"Sinkron Antar Model", "Konteks cadangan ikut ke model AI mana pun."},
        {"Pemeriksaan Kesehatan", "Izin, baterai, alarm tepat waktu, tombol perbaiki."},
        {"Anti Dobel Pengingat", "Lokal dan server tidak berbunyi bersamaan."},
        {"Pengulangan Notifikasi", "Ulang sampai Sudah dibaca, ada batas maksimum."},
        {"Update Berkala", "Hadits dan motivasi diperbarui sesuai interval pengaturan."},
        {"Copy Paste Edit Chat", "Kelola pesan percakapan AI."},
        {"Panduan Pengguna", "Jawab cara memakai aplikasi dari dalam chat."},
        {"Jaga Rahasia", "Kata sandi, kunci, token tidak masuk cadangan atau chat."},
        {"Lapor Jujur", "Kalau gagal atau tidak ditemukan, bilang apa adanya, tidak mengarang."},
    };

    public static String prompt() {
        StringBuilder sb = new StringBuilder("Skill yang wajib kamu jalankan:\n");
        for (int i = 0; i < LIST.length; i++) {
            sb.append(i + 1).append(". ").append(LIST[i][0]).append(": ")
                    .append(LIST[i][1]).append("\n");
        }
        sb.append("Rules hadits/ayat: dilarang menulis dari ingatan; wajib mencari "
                + "di Sunnah.com, Dorar, Lidwa, Shamela untuk hadits dan API Quran "
                + "Kemenag, Quran.com, Tanzil untuk ayat; sertakan perawi, kitab, "
                + "nomor, status, tautan sumber; yang tidak ditemukan jangan dikarang.");
        return sb.toString();
    }
}
