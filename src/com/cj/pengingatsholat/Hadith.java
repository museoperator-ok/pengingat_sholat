package com.cj.pengingatsholat;

import java.util.Calendar;

/**
 * Hadits terverifikasi terkunci di kode, per waktu sholat.
 * AI tidak mengarang hadits; aplikasi hanya memilih bergantian
 * dari daftar ini. Setiap entri menyebut perawi dan statusnya.
 */
public class Hadith {
    // [sholat][entri] = teks, perawi, status
    private static final String[][][] DATA = {
        { // Subuh
            {"Dua rakaat fajar (Subuh) lebih baik daripada dunia dan seisinya.", "HR. Muslim", "sahih"},
            {"Barang siapa sholat Subuh berjamaah, seakan ia sholat semalam suntuk.", "HR. Muslim", "sahih"},
            {"Barang siapa sholat dua waktu dingin (Subuh dan Ashar) akan masuk surga.", "HR. Bukhari dan Muslim", "sahih"},
            {"Sholat yang paling berat bagi orang munafik adalah Isya dan Subuh.", "HR. Bukhari dan Muslim", "sahih"},
            {"Berilah kabar gembira kepada orang yang berjalan dalam gelap menuju masjid dengan cahaya sempurna pada hari kiamat.", "HR. Abu Dawud dan Tirmidzi", "hasan"},
        },
        { // Dzuhur
            {"Pintu-pintu langit dibuka pada waktu Dzuhur, maka aku suka amal salehku naik saat itu.", "HR. Tirmidzi", "hasan"},
            {"Sholat lima waktu menghapus dosa-dosa di antara waktu-waktunya selama dosa besar dijauhi.", "HR. Muslim", "sahih"},
            {"Perumpamaan sholat lima waktu seperti sungai di depan pintu yang dipakai mandi lima kali sehari, tidak tersisa kotoran.", "HR. Bukhari dan Muslim", "sahih"},
            {"Amal yang paling dicintai Allah adalah sholat pada waktunya.", "HR. Bukhari dan Muslim", "sahih"},
            {"Jagalah sholat-sholat dan sholat wustha, dan berdirilah untuk Allah dengan khusyuk (Al-Baqarah 238).", "Al-Qur'an", "ayat"},
        },
        { // Ashar
            {"Barang siapa meninggalkan sholat Ashar, gugurlah amalnya.", "HR. Bukhari", "sahih"},
            {"Sholat wustha (pertengahan) adalah sholat Ashar.", "HR. Muslim", "sahih"},
            {"Barang siapa sholat dua waktu dingin (Subuh dan Ashar) akan masuk surga.", "HR. Bukhari dan Muslim", "sahih"},
            {"Malaikat malam dan malaikat siang bergantian menjaga kalian dan berkumpul pada sholat Subuh dan Ashar.", "HR. Bukhari dan Muslim", "sahih"},
            {"Amal yang paling dicintai Allah adalah sholat pada waktunya.", "HR. Bukhari dan Muslim", "sahih"},
        },
        { // Maghrib
            {"Umatku senantiasa dalam kebaikan selama menyegerakan Maghrib.", "HR. Ahmad dan Abu Dawud", "sahih menurut ahli hadits"},
            {"Apabila malam telah datang dan siang telah pergi, orang yang berpuasa boleh berbuka.", "HR. Bukhari dan Muslim", "sahih"},
            {"Sholat lima waktu menghapus dosa-dosa di antara waktu-waktunya selama dosa besar dijauhi.", "HR. Muslim", "sahih"},
            {"Dirikanlah sholat untuk mengingat-Ku (Thaha 14).", "Al-Qur'an", "ayat"},
            {"Amal yang paling dicintai Allah adalah sholat pada waktunya.", "HR. Bukhari dan Muslim", "sahih"},
        },
        { // Isya
            {"Barang siapa sholat Isya berjamaah, seakan ia sholat setengah malam.", "HR. Muslim", "sahih"},
            {"Sholat yang paling berat bagi orang munafik adalah Isya dan Subuh.", "HR. Bukhari dan Muslim", "sahih"},
            {"Seandainya mereka tahu keutamaan Isya dan Subuh, mereka akan mendatanginya walau merangkak.", "HR. Bukhari dan Muslim", "sahih"},
            {"Sholat lima waktu menghapus dosa-dosa di antara waktu-waktunya selama dosa besar dijauhi.", "HR. Muslim", "sahih"},
            {"Dirikanlah sholat untuk mengingat-Ku (Thaha 14).", "Al-Qur'an", "ayat"},
        },
    };

    private static final String[][] MOTIVASI = {
        {"Sambut Subuh dengan semangat, keberkahan ada di waktu pagi.",
         "Bangun untuk Subuh, menangkan harimu sejak awal.",
         "Subuh adalah awal kemenangan hari ini, jangan kalah oleh kantuk.",
         "Cahaya Subuh menanti, langkah ke masjid bernilai besar."},
        {"Berhenti sejenak dari kesibukan, Dzuhur memanggil untuk tenang.",
         "Istirahatkan hati dengan Dzuhur di tengah hari.",
         "Dzuhur jeda terbaik di tengah pekerjaan.",
         "Tenangkan pikiran, Dzuhur tepat waktu menenangkan hati."},
        {"Jangan tunda Ashar, jaga amalmu hari ini.",
         "Ashar adalah penanda, selesaikan hari dengan ketaatan.",
         "Sebelum sore habis, tunaikan Ashar dengan khusyuk.",
         "Jaga Ashar, jaga amalmu."},
        {"Maghrib tiba, segerakan berbuka dan sholat tepat waktu.",
         "Sambut Maghrib dengan syukur atas hari ini.",
         "Maghrib singkat waktunya, segerakan jangan ditunda.",
         "Tutup sore dengan Maghrib berjamaah."},
        {"Tutup hari dengan Isya, istirahat dengan hati tenang.",
         "Isya berjamaah pahalanya besar, jangan lewatkan.",
         "Isya penutup hari, tidurlah setelah menunaikannya.",
         "Malam tenang dimulai dengan Isya tepat waktu."},
    };

    public static String message(Store store, int prayerIndex, int offsetMin, String jam) {
        int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        boolean hadithTurn = ((day + offsetMin) % 2 == 0);
        if (!hadithTurn) {
            try {
                org.json.JSONArray ai = store.getArray("motivasi_ai");
                java.util.List<String> pool = new java.util.ArrayList<>();
                for (int i = 0; i < ai.length(); i++) {
                    org.json.JSONObject e = ai.optJSONObject(i);
                    if (e != null && PrayerTimes.NAMES[Math.max(0,Math.min(4,prayerIndex))]
                            .equalsIgnoreCase(e.optString("tema"))) {
                        pool.add(e.optString("motivasi"));
                    }
                }
                if (!pool.isEmpty()) {
                    return offsetMin + " menit lagi " + PrayerTimes.NAMES[prayerIndex]
                            + " pukul " + jam + ". " + pool.get(day % pool.size());
                }
            } catch (Exception ignored) {}
        }
        return message(prayerIndex, offsetMin, jam);
    }

    /** Pesan pengingat: bergantian hadits dan motivasi menurut hari. */
    public static String message(int prayerIndex, int offsetMin, String jam) {
        int i = Math.max(0, Math.min(4, prayerIndex));
        String name = PrayerTimes.NAMES[i];
        String head = offsetMin + " menit lagi " + name + " pukul " + jam + ". ";
        int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        boolean hadithTurn = ((day + offsetMin) % 2 == 0);
        if (hadithTurn) {
            String[] h = DATA[i][(day / 2) % DATA[i].length];
            return head + "Rasulullah bersabda: \"" + h[0] + "\" ("
                    + h[1] + ", " + h[2] + ").";
        }
        return head + MOTIVASI[i][day % MOTIVASI[i].length];
    }

    public static String azanMessage(int prayerIndex, String jam) {
        int i = Math.max(0, Math.min(4, prayerIndex));
        return "Waktu " + PrayerTimes.NAMES[i] + " telah tiba pukul " + jam
                + ". Segerakan sholat.";
    }

    /** Cari offline di hadits terkunci. */
    public static String searchLocked(String q) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            for (String[] h : DATA[i]) {
                if ((h[0] + " " + PrayerTimes.NAMES[i]).toLowerCase(java.util.Locale.ROOT).contains(q)) {
                    sb.append("- ").append(h[0]).append(" (").append(h[1])
                            .append(", ").append(h[2]).append(")\n");
                }
            }
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    public static int countLocked() {
        int n = 0; for (String[][] d : DATA) n += d.length; return n;
    }

    public static String alarmMessage(int prayerIndex, String jam) {
        int i = Math.max(0, Math.min(4, prayerIndex));
        return "5 menit lagi " + PrayerTimes.NAMES[i] + " pukul " + jam
                + ". Segerakan bersiap dan menuju tempat sholat.";
    }
}
