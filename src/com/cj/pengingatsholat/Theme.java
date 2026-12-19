package com.cj.pengingatsholat;

import android.graphics.Color;

/** Lima template tema siap pakai v1.8. */
public class Theme {
    public int bg, surface, primary, accent, text, muted, onPrimary;
    public int heroStart, heroEnd, heroText, heroMuted, stroke, chipBg, navBg, soft;
    public String name;

    public static Theme of(int id) {
        Theme t = new Theme();
        switch (id) {
            case 2:
                t.name = "Biru Malam Langit";
                t.bg = Color.parseColor("#EEF2FB"); t.surface = Color.WHITE;
                t.primary = Color.parseColor("#274690"); t.accent = Color.parseColor("#8E7CC3");
                t.text = Color.parseColor("#17233F"); t.muted = Color.parseColor("#6B7794");
                t.onPrimary = Color.WHITE; t.heroStart = Color.parseColor("#3556A8");
                t.heroEnd = Color.parseColor("#1B2A52"); t.heroText = Color.WHITE;
                t.heroMuted = Color.parseColor("#C9D6F5"); t.stroke = Color.parseColor("#DCE4F4");
                t.chipBg = Color.parseColor("#E6ECFA"); t.navBg = Color.WHITE;
                t.soft = Color.parseColor("#EDF1FA"); break;
            case 5:
                t.name = "Hitam Emas Mode Gelap";
                t.bg = Color.parseColor("#101010"); t.surface = Color.parseColor("#1C1C1C");
                t.primary = Color.parseColor("#C9A227"); t.accent = Color.parseColor("#E8C95A");
                t.text = Color.parseColor("#F5EED8"); t.muted = Color.parseColor("#B8AE94");
                t.onPrimary = Color.parseColor("#211A05"); t.heroStart = Color.parseColor("#2A2412");
                t.heroEnd = Color.parseColor("#0B0B0B"); t.heroText = Color.parseColor("#FFF4CF");
                t.heroMuted = Color.parseColor("#D8C98F"); t.stroke = Color.parseColor("#3A3423");
                t.chipBg = Color.parseColor("#2C2718"); t.navBg = Color.parseColor("#181818");
                t.soft = Color.parseColor("#242424"); break;
            case 3:
                t.name = "Putih Minimalis";
                t.bg = Color.parseColor("#F6F8F5");
                t.surface = Color.WHITE;
                t.primary = Color.parseColor("#1F7A63");
                t.accent = Color.parseColor("#E8B84B");
                t.text = Color.parseColor("#1E2B27");
                t.muted = Color.parseColor("#71827B");
                t.onPrimary = Color.WHITE;
                t.heroStart = Color.parseColor("#2E8C72");
                t.heroEnd = Color.parseColor("#175C49");
                t.heroText = Color.WHITE;
                t.heroMuted = Color.parseColor("#CDE7DC");
                t.stroke = Color.parseColor("#E2EAE5");
                t.chipBg = Color.parseColor("#E7F2ED");
                t.navBg = Color.WHITE;
                t.soft = Color.parseColor("#EEF5F1");
                break;
            case 4:
                t.name = "Cokelat Pasir Gurun";
                t.bg = Color.parseColor("#F5ECDC");
                t.surface = Color.parseColor("#FFF9EE");
                t.primary = Color.parseColor("#8A5524");
                t.accent = Color.parseColor("#C96F4A");
                t.text = Color.parseColor("#3A2917");
                t.muted = Color.parseColor("#94765A");
                t.onPrimary = Color.WHITE;
                t.heroStart = Color.parseColor("#9A6228");
                t.heroEnd = Color.parseColor("#6E421A");
                t.heroText = Color.parseColor("#FFF6E6");
                t.heroMuted = Color.parseColor("#EBD9BE");
                t.stroke = Color.parseColor("#EADFC8");
                t.chipBg = Color.parseColor("#F1E3CB");
                t.navBg = Color.parseColor("#FFF9EE");
                t.soft = Color.parseColor("#F8EFE0");
                break;
            default:
                t.name = "Hijau Zamrud Emas";
                t.bg = Color.parseColor("#F7F3E8");
                t.surface = Color.WHITE;
                t.primary = Color.parseColor("#0B5D43");
                t.accent = Color.parseColor("#C9A227");
                t.text = Color.parseColor("#14352A");
                t.muted = Color.parseColor("#6E8378");
                t.onPrimary = Color.WHITE;
                t.heroStart = Color.parseColor("#0E6B4E");
                t.heroEnd = Color.parseColor("#073D2C");
                t.heroText = Color.parseColor("#FFF8E7");
                t.heroMuted = Color.parseColor("#BFE0D2");
                t.stroke = Color.parseColor("#E7DFC9");
                t.chipBg = Color.parseColor("#EAF2EC");
                t.navBg = Color.WHITE;
                t.soft = Color.parseColor("#F0EDE0");
                break;
        }
        return t;
    }
}
