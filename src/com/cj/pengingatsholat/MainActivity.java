package com.cj.pengingatsholat;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.content.res.ColorStateList;
import android.view.animation.DecelerateInterpolator;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.MotionEvent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pengingat Sholat v1: satu Activity, lima tab programatis
 * (Dashboard, Alarm, Pesan, Jadwal, Pengaturan), tanpa AndroidX.
 */
public class MainActivity extends Activity {
    private Store store;
    private Theme theme;
    private LinearLayout content;
    private LinearLayout tabBar;
    private ScrollView scrollView;
    private TextView headerTitle;
    private TextView headerSub;
    private final java.util.List<LinearLayout> tabViews = new ArrayList<>();
    private final java.util.List<Ui.IconView> tabIcons = new ArrayList<>();
    private final java.util.List<TextView> tabLabels = new ArrayList<>();
    private TextView pesanBadge;
    private int pesanFilter = 0; // 0 semua, 1 belum dibaca, 2 riwayat terbaca
    private float fontScale = 0.88f;
    private boolean aiSettingsOpen = false;
    private boolean serverSettingsOpen = false;
    private boolean healthOpen = false;
    private boolean voiceOpen = false;
    private volatile boolean voiceDownloading = false;
    private volatile boolean voiceCancel = false;
    private ProgressBar voiceProgress;
    private TextView voiceStatus;
    private boolean serverUnlocked = false;
    private SpeechRecognizer speechRecognizer;
    private boolean listening = false;
    private Ui.WaveView micWave;
    private TextView micStatus;
    private FrameLayout micButton;
    private Ui.IconView micIcon;
    private FrameLayout headerGear;
    private String pendingAlarmText = null;
    private String pendingRingtoneUri = "";
    private String pendingRingtoneName = "";
    private TextView ringtoneLabel;
    private int prevTab = 0;
    private FrameLayout rootFrame;
    private FrameLayout asistenFab;
    private boolean asistenHidden = false;
    private static final int[] TAB_ICONS = {Ui.IconView.HOME, Ui.IconView.BELL,
            Ui.IconView.MAIL, Ui.IconView.CALENDAR, Ui.IconView.GEAR};
    private static final String[] TAB_SUBS = {
            "Assalamu'alaikum, semoga harimu berkah",
            "Alarm tambahan yang bisa ditambah terus",
            "Chat pengingat dan asisten AI dalam satu aliran",
            "Sumber jadwal, kalibrasi, dan mode senyap",
            "Semua pengaturan dalam satu layar"};
    private int currentTab = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private TextView countdownView;
    private Runnable countdownTick;
    private static final String[] TABS = {"Dashboard", "Alarm", "Pesan", "Jadwal", "Pengaturan"};
    private static final String[] DAY_NAMES = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        // Pembersihan pesan otomatis sesuai Pengaturan AI, sekali
        // saat aplikasi dibuka (pengingat belum dibaca tidak dihapus).
        store.autoCleanMessages();
        theme = Theme.of(store.getInt("tema", 1));
        fontScale = fontScaleOf(store.getInt("font_ukuran", 0)); // 0 = ikut HP
        AlarmReceiver.ensureChannel(this);
        requestRuntimePermissions();
        buildShell();
        int tab = getIntent() != null ? getIntent().getIntExtra("tab", 0) : 0;
        showTab(tab);
        Scheduler.scheduleAll(this);
        Backup.schedule(this);
        if (!store.getBool("panduan_selesai", false)) {
            handler.postDelayed(() -> showOnboarding(0), 600);
        }
        refreshPrayerOnline(false);
        io.execute(() -> {
            Library.update(this, store, false);
            if (store.getBool("cek_versi_otomatis", true)) {
                Library.checkVersion(store);
            }
        });
    }

    @Override
    protected void onDestroy() {
        stopListening(false);
        if (speechRecognizer != null) speechRecognizer.destroy();
        stopCountdown();
        io.shutdownNow();
        super.onDestroy();
    }

    private void requestRuntimePermissions() {
        List<String> need = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            need.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 10);
    }

    // ---------- kerangka & pembantu tampilan ----------

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void buildShell() {
        rootFrame = new FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable rootBg = new GradientDrawable();
        rootBg.setColors(new int[]{theme.bg, theme.soft, theme.bg});
        rootBg.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        root.setBackground(rootBg);

        // Header gradasi dengan siluet kubah; aplikasi langsung membuka
        // Dashboard, tidak ada layar login.
        FrameLayout header = new FrameLayout(this);
        Ui.HeaderView headerBg = new Ui.HeaderView(this, theme, store.getInt("header_gaya", 0));
        header.addView(headerBg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout headerText = new LinearLayout(this);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(dp(20), dp(18), dp(90), dp(20));
        TextView appName = tv("PENGINGAT SHOLAT", 11, true, theme.accent);
        appName.setLetterSpacing(0.18f);
        headerText.addView(appName);
        headerTitle = tv("Dashboard", 24, true, theme.heroText);
        headerTitle.setPadding(0, dp(2), 0, 0);
        headerText.addView(headerTitle);
        headerSub = tv(TAB_SUBS[0], 13, false, theme.heroMuted);
        headerSub.setPadding(0, dp(1), 0, 0);
        headerText.addView(headerSub);
        header.addView(headerText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        headerGear = new FrameLayout(this);
        headerGear.setBackground(ripple(rounded(theme.heroEnd, 14, 0), 0x44FFFFFF));
        Ui.IconView gearIcon = new Ui.IconView(this, Ui.IconView.GEAR, Color.WHITE);
        FrameLayout.LayoutParams gilp = new FrameLayout.LayoutParams(dp(22), dp(22));
        gilp.gravity = Gravity.CENTER;
        headerGear.addView(gearIcon, gilp);
        FrameLayout.LayoutParams hglp = new FrameLayout.LayoutParams(dp(42), dp(42));
        hglp.gravity = Gravity.TOP | Gravity.END;
        hglp.setMargins(0, dp(16), dp(16), 0);
        headerGear.setLayoutParams(hglp);
        headerGear.setVisibility(View.GONE);
        headerGear.setContentDescription("Pengaturan AI");
        headerGear.setOnClickListener(v -> {
            pressAnim(headerGear);
            aiSettingsOpen = !aiSettingsOpen;
            showTab(2);
        });
        header.addView(headerGear);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(104)));

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(12), dp(16), dp(20));
        scrollView.addView(content);
        root.addView(scrollView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Menu bawah lima sejajar, tanpa tombol tambah besar.
        FrameLayout navWrap = new FrameLayout(this);
        LinearLayout navCard = new LinearLayout(this);
        navCard.setOrientation(LinearLayout.HORIZONTAL);
        navCard.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable navBg = new GradientDrawable();
        navBg.setColor(theme.navBg); // warna solid, tanpa blur/kaca
        navBg.setCornerRadius(dp(26));
        navBg.setStroke(dp(1), theme.stroke);
        navCard.setBackground(navBg);
        navCard.setElevation(dp(8));
        navCard.setPadding(dp(6), dp(6), dp(6), dp(6));
        tabBar = navCard;
        tabViews.clear(); tabIcons.clear(); tabLabels.clear();
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            LinearLayout tab = new LinearLayout(this);
            tab.setOrientation(LinearLayout.VERTICAL);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(2), dp(5), dp(2), dp(5));
            FrameLayout iconWrap = new FrameLayout(this);
            Ui.IconView icon = new Ui.IconView(this, TAB_ICONS[i], theme.muted);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(24), dp(24));
            ilp.gravity = Gravity.CENTER;
            iconWrap.addView(icon, ilp);
            if (i == 2) {
                pesanBadge = tv("", 10, true, Color.WHITE);
                pesanBadge.setGravity(Gravity.CENTER);
                GradientDrawable bd = new GradientDrawable();
                bd.setShape(GradientDrawable.OVAL);
                bd.setColor(0xFFD64545);
                pesanBadge.setBackground(bd);
                FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(dp(18), dp(18));
                blp.gravity = Gravity.TOP | Gravity.END;
                iconWrap.addView(pesanBadge, blp);
            }
            tab.addView(iconWrap, new LinearLayout.LayoutParams(dp(34), dp(26)));
            TextView label = tv(TABS[i], 11, false, theme.muted);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(1), 0, 0);
            tab.addView(label);
            tab.setOnClickListener(v -> showTab(idx));
            tabViews.add(tab);
            tabIcons.add(icon);
            tabLabels.add(label);
            navCard.addView(tab, new LinearLayout.LayoutParams(0, dp(58), 1f));
        }
        FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.setMargins(dp(12), dp(4), dp(12), dp(12));
        navWrap.addView(navCard, nlp);
        root.addView(navWrap);
        rootFrame.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildAsistenFab();
        setContentView(rootFrame);
        updateBadge();
    }

    /** Ikon Asisten hanya gambar mic: melayang, bisa digeser ke mana-mana,
     *  disembunyikan geser ke tepi samping, kecuali di Pengaturan. */
    private void buildAsistenFab() {
        int size = Math.max(40, Math.min(88, store.getInt("asisten_ukuran", 56)));
        asistenFab = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(theme.accent);
        bg.setStroke(dp(2), theme.surface);
        asistenFab.setBackground(bg);
        asistenFab.setElevation(dp(10));
        asistenFab.setContentDescription("Asisten suara: ketuk untuk bicara, geser untuk memindah, geser ke tepi untuk menyembunyikan");
        Ui.IconView mic = new Ui.IconView(this, Ui.IconView.MIC, 0xFF3A2E05);
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(dp(size * 55 / 100), dp(size * 55 / 100));
        ml.gravity = Gravity.CENTER;
        asistenFab.addView(mic, ml);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(size), dp(size));
        lp.gravity = Gravity.BOTTOM | Gravity.END;
        lp.setMargins(0, 0, dp(18), dp(104));
        asistenFab.setLayoutParams(lp);
        asistenFab.setVisibility(store.getBool("asisten_tampil", true) && currentTab != 4
                ? View.VISIBLE : View.GONE);
        final float[] down = new float[4];
        final boolean[] dragged = {false};
        asistenFab.setOnTouchListener((v, e) -> {
            int screenW = getResources().getDisplayMetrics().widthPixels;
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    down[0] = e.getRawX(); down[1] = e.getRawY();
                    down[2] = v.getX(); down[3] = v.getY(); dragged[0] = false;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - down[0], dy = e.getRawY() - down[1];
                    if (Math.abs(dx) + Math.abs(dy) > dp(8)) dragged[0] = true;
                    if (dragged[0]) {
                        v.setX(Math.max(-v.getWidth() / 2f,
                                Math.min(screenW - v.getWidth() / 2f, down[2] + dx)));
                        v.setY(Math.max(0, down[3] + dy));
                    }
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (!dragged[0]) {
                        if (asistenHidden) {
                            asistenHidden = false;
                            v.animate().translationX(0).setDuration(180).start();
                            v.setX(Math.min(v.getX(), screenW - v.getWidth() - dp(12)));
                        } else {
                            pressAnim(v);
                            showTab(2);
                            handler.postDelayed(this::startVoiceInput, 350);
                        }
                    } else if (v.getX() < dp(24)) {
                        asistenHidden = true;
                        v.setX(-v.getWidth() / 2f);
                        toast("Asisten disembunyikan di tepi, ketuk untuk memunculkan.");
                    } else if (v.getX() > screenW - v.getWidth() - dp(24)) {
                        asistenHidden = true;
                        v.setX(screenW - v.getWidth() / 2f);
                        toast("Asisten disembunyikan di tepi, ketuk untuk memunculkan.");
                    } else {
                        asistenHidden = false;
                    }
                    return true;
            }
            return false;
        });
        rootFrame.addView(asistenFab);
    }

    private void updateBadge() {
        if (pesanBadge == null) return;
        int unread = 0;
        JSONArray msgs = store.messages();
        for (int i = 0; i < msgs.length(); i++) {
            JSONObject m = msgs.optJSONObject(i);
            if (m != null && !m.optBoolean("read", false)) unread++;
        }
        pesanBadge.setText(unread > 9 ? "9+" : String.valueOf(unread));
        pesanBadge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
    }

    private void pressAnim(View v) {
        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(80)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f)
                        .setDuration(140).start()).start();
    }

    private void showTab(int idx) {
        currentTab = idx;
        if (idx != 2) { aiSettingsOpen = false; stopListening(false); }
        if (idx != 4) { serverSettingsOpen = false; serverUnlocked = false; healthOpen = false; voiceOpen = false; }
        stopCountdown();
        if (headerGear != null) {
            headerGear.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
        }
        if (headerTitle != null) {
            if (idx == 2 && aiSettingsOpen) {
                headerTitle.setText("Pengaturan AI");
                headerSub.setText("Provider, routing, dan perilaku AI");
            } else if (idx == 3) {
                headerTitle.setText("Pengaturan Jadwal Sholat");
                headerSub.setText(TAB_SUBS[idx]);
            } else if (idx == 4 && healthOpen) {
                headerTitle.setText("Pemeriksaan Kesehatan");
                headerSub.setText("Izin dan kesiapan alarm");
            } else if (idx == 4 && voiceOpen) {
                headerTitle.setText("Model Suara");
                headerSub.setText("Mesin sherpa-onnx tertanam, model unduhan");
            } else if (idx == 4 && serverSettingsOpen) {
                headerTitle.setText("Sambungan Server");
                headerSub.setText(serverUnlocked
                        ? "Hubungkan perangkat Anda" : "Akses terkunci kata sandi");
            } else {
                headerTitle.setText(TABS[idx]);
                headerSub.setText(TAB_SUBS[idx]);
            }
        }
        for (int i = 0; i < tabViews.size(); i++) {
            boolean sel = i == idx;
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(dp(18));
            pill.setColor(sel ? theme.chipBg : Color.TRANSPARENT);
            tabViews.get(i).setBackground(pill);
            tabIcons.get(i).setColor(sel ? theme.primary : theme.muted);
            tabLabels.get(i).setTextColor(sel ? theme.primary : theme.muted);
            tabLabels.get(i).setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            if (sel) pressAnim(tabIcons.get(i));
        }
        updateBadge();
        content.removeAllViews();
        if (scrollView != null) scrollView.scrollTo(0, 0);
        switch (idx) {
            case 1: buildAlarmTab(); break;
            case 2: if (aiSettingsOpen) buildAiSettingsTab(); else buildPesanTab(); break;
            case 3: buildJadwalTab(); break;
            case 4: if (healthOpen) buildHealthTab(); else if (voiceOpen) buildVoiceTab(); else if (serverSettingsOpen) buildServerTab(); else buildPengaturanTab(); break;
            default: buildDashboardTab(); break;
        }
        if (asistenFab != null) {
            asistenFab.setVisibility(store.getBool("asisten_tampil", true) && idx != 4
                    ? View.VISIBLE : View.GONE);
        }
        // Transisi memudar lembut (UI B), tanpa blur.
        prevTab = idx;
        content.setAlpha(0f);
        content.animate().alpha(1f).setDuration(240)
                .setInterpolator(new DecelerateInterpolator()).start();
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            child.setTranslationY(dp(14));
            child.animate().translationY(0)
                    .setDuration(240)
                    .setStartDelay(Math.min(i, 8) * 35L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private static float fontScaleOf(int idx) {
        // 0 ikut pengaturan HP, 1 kecil, 2 sedang, 3 besar.
        return idx == 1 ? 0.88f : idx == 3 ? 1.15f : 1.0f;
    }

    private float fs(float size) { return size * fontScale; }

    private TextView tv(String text, int size, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(fs(size));
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    private GradientDrawable rounded(int color, int radiusDp, int strokeColor) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) bg.setStroke(dp(1), strokeColor);
        return bg;
    }

    private Drawable ripple(Drawable base, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), base, null);
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(theme.surface, 14, theme.stroke));
        c.setElevation(dp(3));
        c.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lp);
        content.addView(c);
        return c;
    }

    private LinearLayout cardIn(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(theme.surface, 14, theme.stroke));
        c.setElevation(dp(3));
        c.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lp);
        parent.addView(c);
        return c;
    }

    /** Judul bagian dengan ikon dalam lingkaran lembut. */
    private void sectionTitle(LinearLayout parent, int icon, String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout badge = new FrameLayout(this);
        GradientDrawable bd = new GradientDrawable();
        bd.setShape(GradientDrawable.OVAL);
        bd.setColor(theme.chipBg);
        badge.setBackground(bd);
        Ui.IconView iv = new Ui.IconView(this, icon, theme.primary);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(19), dp(19));
        ilp.gravity = Gravity.CENTER;
        badge.addView(iv, ilp);
        row.addView(badge, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView t = tv(text, 17, true, theme.text);
        t.setPadding(dp(10), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(2), 0, dp(6));
        row.setLayoutParams(lp);
        parent.addView(row);
    }

    private TextView chip(String text, int bgColor, int fgColor) {
        TextView t = tv(text, 11, true, fgColor);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(3), dp(10), dp(3));
        t.setBackground(rounded(bgColor, 20, 0));
        return t;
    }

    private Button btn(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(fs(14));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(theme.onPrimary);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(theme.primary); // tombol solid (UI B)
        bg.setCornerRadius(dp(14));
        b.setBackground(ripple(bg, 0x44FFFFFF));
        b.setElevation(dp(2));
        b.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(lp);
        if (click != null) b.setOnClickListener(v -> { pressAnim(b); click.onClick(v); });
        return b;
    }

    private Button btnSecondary(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(fs(13));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(theme.primary);
        b.setBackground(ripple(rounded(theme.chipBg, 16, theme.stroke), 0x33000000));
        b.setPadding(dp(12), dp(9), dp(12), dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(lp);
        if (click != null) b.setOnClickListener(v -> { pressAnim(b); click.onClick(v); });
        return b;
    }

    /** Tombol ikon kecil membulat. */
    private FrameLayout iconButton(int icon, int color, View.OnClickListener click) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(ripple(rounded(theme.soft, 14, theme.stroke), 0x33000000));
        Ui.IconView iv = new Ui.IconView(this, icon, color);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(20), dp(20));
        ilp.gravity = Gravity.CENTER;
        f.addView(iv, ilp);
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(42)));
        f.setOnClickListener(v -> { pressAnim(f); click.onClick(v); });
        return f;
    }

    private EditText input(String hint, String value, boolean number) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(fs(14));
        e.setTextColor(theme.text);
        e.setHintTextColor(theme.muted);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setBackground(rounded(theme.soft, 14, theme.stroke));
        e.setPadding(dp(14), dp(11), dp(14), dp(11));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(8));
        e.setLayoutParams(lp);
        return e;
    }

    private Switch switchRow(LinearLayout parent, String label, boolean checked,
                             java.util.function.Consumer<Boolean> onChange) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        TextView t = tv(label, 15, false, theme.text);
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        CheckBox s = new CheckBox(this); // sakelar kotak centang (UI C)
        s.setChecked(checked);
        s.setButtonTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{theme.primary, theme.muted}));
        s.setOnCheckedChangeListener((v, isChecked) -> onChange.accept(isChecked));
        row.addView(s);
        parent.addView(row);
        return null;
    }

    /** Keadaan kosong dengan ilustrasi + tombol aksi. */
    private void emptyState(String title, String desc, String buttonText,
                            View.OnClickListener click) {
        LinearLayout c = card();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        Ui.EmptyView illo = new Ui.EmptyView(this, theme);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(130), dp(130));
        ilp.setMargins(0, dp(8), 0, dp(4));
        c.addView(illo, ilp);
        TextView t = tv(title, 17, true, theme.text);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        TextView d = tv(desc, 14, false, theme.muted);
        d.setGravity(Gravity.CENTER);
        c.addView(d);
        if (buttonText != null) c.addView(btn(buttonText, click));
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void speak(String text) {
        Intent svc = new Intent(this, SpeakService.class);
        svc.putExtra("text", text);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
        else startService(svc);
    }

    // ---------- Dashboard ----------

    private void refreshPrayerOnline(boolean announce) {
        io.execute(() -> {
            try {
                PrayerTimes.fetch(store);
                runOnUiThread(() -> {
                    if (announce) toast("Jadwal sholat diperbarui dari internet.");
                    if (currentTab == 0 || currentTab == 3) showTab(currentTab);
                    Scheduler.scheduleSilent(this, store);
                    Scheduler.schedulePrayer(this, store);
                });
            } catch (Exception e) {
                if (announce) runOnUiThread(() ->
                        toast("Gagal mengambil jadwal online, memakai cache. " + e.getMessage()));
            }
        });
    }

    private void stopCountdown() {
        if (countdownTick != null) handler.removeCallbacks(countdownTick);
        countdownTick = null;
        countdownView = null;
    }

    private TextView chipBerikutnya() {
        int style = store.getInt("chip_berikutnya", 0); // 0 emas 1 hijau 2 tanpa chip
        if (style == 2) { TextView t = tv("", 1, false, theme.text); t.setVisibility(View.GONE); return t; }
        return chip("Berikutnya", style == 1 ? theme.primary : theme.accent, Color.WHITE);
    }

    private void buildDashboardTab() {
        PrayerTimes.Result r = PrayerTimes.cached(store);
        String dateLabel = new SimpleDateFormat("EEEE, d MMMM yyyy", new Locale("id", "ID"))
                .format(new Date());

        // Kartu lokasi seperti mockup.
        LinearLayout locCard = card();
        LinearLayout locRow = new LinearLayout(this);
        locRow.setOrientation(LinearLayout.HORIZONTAL);
        locRow.setGravity(Gravity.CENTER_VERTICAL);
        Ui.IconView pin = new Ui.IconView(this, Ui.IconView.PIN, theme.accent);
        locRow.addView(pin, new LinearLayout.LayoutParams(dp(24), dp(24)));
        LinearLayout locCol = new LinearLayout(this);
        locCol.setOrientation(LinearLayout.VERTICAL);
        locCol.setPadding(dp(10), 0, 0, 0);
        locCol.addView(tv("Tanjungpandan", 15, true, theme.text));
        locCol.addView(tv("Belitung \u2022 Indonesia", 12, false, theme.muted));
        locRow.addView(locCol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        locRow.addView(iconButton(Ui.IconView.REFRESH, theme.primary,
                v -> refreshPrayerOnline(true)));
        locCard.addView(locRow);
        TextView dateLine = tv(dateLabel, 12, false, theme.muted);
        dateLine.setPadding(dp(34), dp(4), 0, 0);
        locCard.addView(dateLine);

        // Kartu hero gradasi: sholat berikutnya + cincin hitung mundur.
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable heroBg = new GradientDrawable();
        heroBg.setColors(new int[]{theme.heroStart, theme.heroEnd});
        heroBg.setOrientation(GradientDrawable.Orientation.TL_BR);
        heroBg.setCornerRadius(dp(24));
        hero.setBackground(heroBg);
        hero.setElevation(dp(5));
        hero.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(0, dp(2), 0, dp(8));
        hero.setLayoutParams(hlp);

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView loc = tv("Menuju Sholat", 13, true, theme.accent);
        heroTop.addView(loc, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        heroTop.addView(chip("Kemenag", theme.heroEnd, theme.heroText));
        hero.addView(heroTop);

        LinearLayout heroMid = new LinearLayout(this);
        heroMid.setOrientation(LinearLayout.HORIZONTAL);
        heroMid.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout heroLeft = new LinearLayout(this);
        heroLeft.setOrientation(LinearLayout.VERTICAL);
        heroLeft.addView(tv("Sholat berikutnya", 13, false, theme.heroMuted));
        TextView nextName = tv("-", 34, true, theme.heroText);
        nextName.setPadding(0, 0, 0, 0);
        heroLeft.addView(nextName);
        countdownView = tv("-", 15, true, theme.accent);
        heroLeft.addView(countdownView);
        heroMid.addView(heroLeft, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout ringWrap = new FrameLayout(this);
        Ui.RingView ring = new Ui.RingView(this, theme);
        ringWrap.addView(ring, new FrameLayout.LayoutParams(dp(96), dp(96)));
        TextView ringText = tv("--:--", 16, true, theme.heroText);
        ringText.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams rtlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        rtlp.gravity = Gravity.CENTER;
        ringWrap.addView(ringText, rtlp);
        heroMid.addView(ringWrap, new LinearLayout.LayoutParams(dp(96), dp(96)));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.setMargins(0, dp(10), 0, dp(4));
        heroMid.setLayoutParams(mlp);
        hero.addView(heroMid);
        // Bilah progres emas menuju sholat berikutnya.
        FrameLayout progWrap = new FrameLayout(this);
        progWrap.setBackground(rounded(theme.heroEnd, 6, 0));
        View progFill = new View(this);
        progFill.setBackground(rounded(theme.accent, 6, 0));
        progWrap.addView(progFill, new FrameLayout.LayoutParams(dp(40),
                ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams pglp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(7));
        pglp.setMargins(0, dp(8), 0, dp(2));
        progWrap.setLayoutParams(pglp);
        hero.addView(progWrap);
        content.addView(hero);

        // Jadwal hari ini, sholat berikutnya disorot.
        LinearLayout list = card();
        sectionTitle(list, Ui.IconView.CALENDAR, "Jadwal Sholat");
        long nowMs = System.currentTimeMillis();
        int nextIdx = -1;
        long nextAt = Long.MAX_VALUE;
        for (int i = 0; i < 5; i++) {
            Calendar cal = PrayerTimes.prayerCalendar(
                    r.times[i], PrayerTimes.calibration(store, i), true);
            if (cal.getTimeInMillis() < nextAt) {
                nextAt = cal.getTimeInMillis();
                nextIdx = i;
            }
        }
        int[] prayerIcons = {Ui.IconView.MOON, Ui.IconView.SUN, Ui.IconView.SUN,
                Ui.IconView.MOON, Ui.IconView.MOON};
        for (int i = 0; i < 5; i++) {
            boolean isNext = i == nextIdx;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(9), dp(12), dp(9));
            if (isNext) {
                row.setBackground(rounded(0xFFF6E7C8, 16, theme.accent));
                row.setElevation(dp(3));
            } else {
                row.setBackground(rounded(theme.soft, 16, 0));
            }
            Ui.IconView iv = new Ui.IconView(this, prayerIcons[i],
                    theme.primary);
            row.addView(iv, new LinearLayout.LayoutParams(dp(22), dp(22)));
            TextView n = tv(PrayerTimes.NAMES[i], 16, isNext,
                    theme.text);
            n.setPadding(dp(10), 0, 0, 0);
            row.addView(n, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (isNext) row.addView(chipBerikutnya());
            Calendar cal = PrayerTimes.prayerCalendar(
                    r.times[i], PrayerTimes.calibration(store, i), false);
            String jam = new SimpleDateFormat("HH.mm", Locale.US).format(cal.getTime());
            TextView jt = tv(jam, 17, true, theme.text);
            jt.setPadding(dp(10), 0, 0, 0);
            row.addView(jt);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, dp(4), 0, dp(4));
            row.setLayoutParams(rlp);
            final int rowIdx = i;
            row.setOnClickListener(v -> {
                pressAnim(row);
                toast(PrayerTimes.NAMES[rowIdx] + " pukul " + jam
                        + " (kalibrasi " + PrayerTimes.calibration(store, rowIdx) + " detik)");
            });
            list.addView(row);
        }
        String sumber = "online".equals(r.source) ? "Sumber: Aladhan (Kemenag)"
                : "cache".equals(r.source) ? "Sumber: cache jadwal " + r.dateLabel
                : "cache lama".equals(r.source) ? "Sumber: cache lama " + r.dateLabel + ", belum diperbarui"
                : "Sumber: jam perkiraan, belum pernah online";
        LinearLayout srcRow = new LinearLayout(this);
        srcRow.setOrientation(LinearLayout.HORIZONTAL);
        srcRow.setGravity(Gravity.CENTER_VERTICAL);
        srcRow.addView(chip(sumber, theme.chipBg, theme.primary),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        srcRow.addView(iconButton(Ui.IconView.REFRESH, theme.primary,
                v -> refreshPrayerOnline(true)));
        list.addView(srcRow);

        // Kartu Status Pengingat: hanya bar alarm terdekat dalam
        // rentang 24 jam dari sekarang, format sama jadwal sholat.
        LinearLayout status = card();
        sectionTitle(status, Ui.IconView.BELL, "Status Pengingat");
        JSONArray alarms = store.alarms();
        long now = System.currentTimeMillis();
        long horizon = now + 24L * 3600000L;
        java.util.List<JSONObject> upcoming = new ArrayList<>();
        java.util.Map<Integer, Long> nextAtMap = new java.util.HashMap<>();
        for (int i = 0; i < alarms.length(); i++) {
            JSONObject a = alarms.optJSONObject(i);
            if (a == null || !a.optBoolean("active", true)) continue;
            long at = Scheduler.nextOccurrence(a);
            if (at > now && at <= horizon) {
                upcoming.add(a);
                nextAtMap.put(a.optInt("id"), at);
            }
        }
        upcoming.sort((x, y) -> Long.compare(
                nextAtMap.get(x.optInt("id")), nextAtMap.get(y.optInt("id"))));
        if (upcoming.isEmpty()) {
            status.addView(tv("Tidak ada alarm dalam 24 jam ke depan. "
                    + "Tambahkan alarm dari layar Alarm.",
                    13, false, theme.muted));
        }
        for (int u = 0; u < upcoming.size(); u++) {
            JSONObject a = upcoming.get(u);
            boolean isNext = u == 0;
            long at = nextAtMap.get(a.optInt("id"));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(9), dp(12), dp(9));
            row.setBackground(isNext
                    ? rounded(0xFFF6E7C8, 16, theme.accent)
                    : rounded(theme.soft, 16, 0));
            if (isNext) row.setElevation(dp(3));
            Ui.IconView iv = new Ui.IconView(this, Ui.IconView.BELL_RING, theme.primary);
            row.addView(iv, new LinearLayout.LayoutParams(dp(22), dp(22)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(10), 0, 0, 0);
            col.addView(tv(a.optString("name", "Alarm"), 16, isNext, theme.text));
            long diffMin = Math.max(1, (at - now) / 60000L);
            String rel = diffMin >= 60
                    ? (diffMin / 60) + " jam " + (diffMin % 60) + " menit lagi"
                    : diffMin + " menit lagi";
            Calendar ac = Calendar.getInstance();
            ac.setTimeInMillis(at);
            boolean tomorrow = ac.get(Calendar.DAY_OF_YEAR)
                    != Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
            col.addView(tv(rel + (tomorrow ? " \u2022 besok" : " \u2022 hari ini"),
                    12, false, theme.muted));
            row.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (isNext) row.addView(chipBerikutnya());
            String jamA = new SimpleDateFormat("HH.mm", Locale.US).format(new Date(at));
            TextView jt = tv(jamA, 17, true, theme.text);
            jt.setPadding(dp(10), 0, 0, 0);
            row.addView(jt);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, dp(4), 0, dp(4));
            row.setLayoutParams(rlp);
            row.setOnClickListener(v -> showTab(1));
            status.addView(row);
        }

        // Dashboard B: Jadwal Sholat langsung, hero hitung mundur sesudahnya.
        content.removeView(hero);
        content.addView(hero, Math.min(2, content.getChildCount()));
        // Hitung mundur hidup tiap detik + cincin progres.
        final long[] span = {nextAt - nowMs};
        countdownTick = new Runnable() {
            @Override public void run() {
                if (countdownView == null) return;
                PrayerTimes.Result rr = PrayerTimes.cached(store);
                long now = System.currentTimeMillis();
                int bestIdx = -1;
                long bestAt = Long.MAX_VALUE;
                long prevAt = 0;
                for (int i = 0; i < 5; i++) {
                    Calendar cal = PrayerTimes.prayerCalendar(
                            rr.times[i], PrayerTimes.calibration(store, i), true);
                    if (cal.getTimeInMillis() < bestAt) {
                        bestAt = cal.getTimeInMillis();
                        bestIdx = i;
                    }
                    Calendar today = PrayerTimes.prayerCalendar(
                            rr.times[i], PrayerTimes.calibration(store, i), false);
                    if (today.getTimeInMillis() <= now
                            && today.getTimeInMillis() > prevAt) {
                        prevAt = today.getTimeInMillis();
                    }
                }
                long diff = Math.max(0, bestAt - now);
                long h = diff / 3600000, m = (diff % 3600000) / 60000, s = (diff % 60000) / 1000;
                String jam = new SimpleDateFormat("HH.mm", Locale.US).format(new Date(bestAt));
                nextName.setText(PrayerTimes.NAMES[bestIdx] + " " + jam);
                countdownView.setText(h + " jam " + m + " menit " + s + " detik lagi");
                ringText.setText(String.format(Locale.US, "%d:%02d:%02d", h, m, s));
                long total = prevAt > 0 ? bestAt - prevAt : span[0];
                if (total > 0) {
                    float frac = 1f - (float) diff / total;
                    ring.setFraction(frac);
                    int pw = progWrap.getWidth();
                    if (pw > 0) {
                        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                                Math.max(dp(10), Math.round(pw * Math.max(0f,
                                        Math.min(1f, frac)))),
                                ViewGroup.LayoutParams.MATCH_PARENT);
                        progFill.setLayoutParams(flp);
                    }
                }
                handler.postDelayed(this, 1000);
            }
        };
        handler.post(countdownTick);
    }

    // ---------- Alarm tambahan ----------

    private String daysLabel(JSONArray days) {
        if (days == null || days.length() == 0 || days.length() == 7) return "Setiap hari";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < days.length(); i++) {
            int d = days.optInt(i);
            if (d >= 1 && d <= 7) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(DAY_NAMES[d - 1]);
            }
        }
        return sb.toString();
    }

    private String alarmScheduleLabel(JSONObject a) {
        if (a.optBoolean("done", false)) return "Selesai (riwayat) \u2022 sekali bunyi";
        if (a.optBoolean("once", false)) {
            long at = a.optLong("once_at", 0);
            if (at <= 0) return "Sekali bunyi saja";
            String when = new SimpleDateFormat("EEE d MMM HH.mm", new Locale("id", "ID"))
                    .format(new Date(at));
            long diff = at - System.currentTimeMillis();
            String cd;
            if (diff <= 0) cd = "sudah lewat";
            else if (diff < 3600000L) cd = (diff / 60000L) + " menit lagi";
            else if (diff < 86400000L) cd = (diff / 3600000L) + " jam lagi";
            else cd = (diff / 86400000L) + " hari lagi";
            return "Sekali bunyi \u2022 " + when + " \u2022 " + cd;
        }
        return daysLabel(a.optJSONArray("days"));
    }

    private void buildAlarmTab() {
        JSONArray alarms = store.alarms();
        if (alarms.length() == 0) {
            emptyState("Belum ada alarm tambahan",
                    "Alarm sholat adalah alarm utama. Alarm lain, termasuk "
                            + "pengingat shift, dibuat di sini atau lewat perintah AI.",
                    "+ Tambah Alarm", v -> showAlarmDialog(null));
            LinearLayout feat = card();
            String[][] feats = {
                    {"Alarm sekali / berulang", "Atur hari dan waktu"},
                    {"Nada & getar", "Pilih suara pengingat"},
                    {"Mode senyap", "Ikuti jadwal senyap"}};
            int[] featIcons = {Ui.IconView.CLOCK, Ui.IconView.BELL_RING, Ui.IconView.MOON};
            for (int f = 0; f < feats.length; f++) {
                LinearLayout fr = new LinearLayout(this);
                fr.setOrientation(LinearLayout.HORIZONTAL);
                fr.setGravity(Gravity.CENTER_VERTICAL);
                fr.setPadding(dp(6), dp(9), dp(6), dp(9));
                Ui.IconView fi = new Ui.IconView(this, featIcons[f], theme.primary);
                fr.addView(fi, new LinearLayout.LayoutParams(dp(22), dp(22)));
                LinearLayout fc = new LinearLayout(this);
                fc.setOrientation(LinearLayout.VERTICAL);
                fc.setPadding(dp(12), 0, 0, 0);
                fc.addView(tv(feats[f][0], 14, true, theme.text));
                fc.addView(tv(feats[f][1], 12, false, theme.muted));
                fr.addView(fc, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                feat.addView(fr);
            }
        }
        String[] dayShort = {"S", "S", "R", "K", "J", "S", "M"};
        for (int i = 0; i < alarms.length(); i++) {
            JSONObject a = alarms.optJSONObject(i);
            if (a == null) continue;
            boolean active = a.optBoolean("active", true);
            LinearLayout c = card();
            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            String jam = String.format(Locale.US, "%02d.%02d",
                    a.optInt("hour"), a.optInt("minute"));
            TextView time = tv(jam, 30, true, active ? theme.primary : theme.muted);
            time.setPadding(0, 0, dp(12), 0);
            top.addView(time);
            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.addView(tv(a.optString("name", "Alarm"), 17, true, theme.text));
            mid.addView(tv(alarmScheduleLabel(a), 13, false, theme.muted));
            top.addView(mid, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final int id = a.optInt("id");
            CheckBox sw = new CheckBox(this);
            sw.setChecked(active);
            sw.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{theme.primary, theme.muted}));
            sw.setOnCheckedChangeListener((v, on) -> {
                updateAlarmField(id, "active", on);
                showTab(1);
            });
            top.addView(sw);
            c.addView(top);

            // Chip hari Senin..Minggu.
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            JSONArray days = a.optJSONArray("days");
            for (int d = 1; d <= 7; d++) {
                boolean on = days == null || days.length() == 0;
                if (days != null) {
                    for (int j = 0; j < days.length(); j++) {
                        if (days.optInt(j) == d) on = true;
                    }
                }
                TextView dc = tv(dayShort[d - 1], 12, true,
                        on ? theme.onPrimary : theme.muted);
                dc.setGravity(Gravity.CENTER);
                GradientDrawable dbg = new GradientDrawable();
                dbg.setShape(GradientDrawable.OVAL);
                dbg.setColor(on ? theme.primary : theme.soft);
                if (!on) dbg.setStroke(dp(1), theme.stroke);
                dc.setBackground(dbg);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(30), dp(30));
                dlp.setMargins(0, dp(8), dp(6), dp(4));
                dc.setLayoutParams(dlp);
                chips.addView(dc);
            }
            c.addView(chips);

            String msg = a.optString("message", "");
            if (!msg.isEmpty()) {
                LinearLayout msgRow = new LinearLayout(this);
                msgRow.setOrientation(LinearLayout.HORIZONTAL);
                msgRow.setGravity(Gravity.CENTER_VERTICAL);
                msgRow.addView(chip(a.optBoolean("speak", true) ? "Dibacakan" : "Pesan saja",
                        theme.chipBg, theme.primary));
                TextView mt = tv(msg, 14, false, theme.text);
                mt.setPadding(dp(10), 0, 0, 0);
                msgRow.addView(mt, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                c.addView(msgRow);
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.END);
            row.addView(iconButton(Ui.IconView.PLAY, theme.primary,
                    v -> speak(msg.isEmpty() ? a.optString("name", "Alarm") : msg)));
            FrameLayout edit = iconButton(Ui.IconView.EDIT, theme.primary,
                    v -> showAlarmDialog(a));
            LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(dp(42), dp(42));
            elp.setMargins(dp(8), 0, dp(8), 0);
            edit.setLayoutParams(elp);
            row.addView(edit);
            row.addView(iconButton(Ui.IconView.TRASH, 0xFFC0392B, v -> {
                new AlertDialog.Builder(this)
                        .setTitle("Hapus alarm?")
                        .setMessage(a.optString("name", "Alarm") + " " + jam)
                        .setPositiveButton("Hapus", (d, w) -> {
                            deleteAlarm(id);
                            showTab(1);
                        })
                        .setNegativeButton("Batal", null)
                        .show();
            }));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.setMargins(0, dp(8), 0, 0);
            row.setLayoutParams(rlp);
            c.addView(row);
            c.setOnClickListener(v -> showAlarmDialog(a));
        }
        if (alarms.length() > 0) {
            content.addView(btn("+ Tambah Alarm", v -> showAlarmDialog(null)));
        }
        if (!Scheduler.canExact(this)) {
            LinearLayout warn = card();
            sectionTitle(warn, Ui.IconView.BELL, "Izin Alarm Tepat Waktu");
            warn.addView(tv("Izin belum diberikan, alarm bisa terlambat berbunyi.",
                    14, false, theme.text));
            warn.addView(btn("Buka pengaturan izin alarm", v -> {
                if (Build.VERSION.SDK_INT >= 31) {
                    startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName())));
                }
            }));
        }
    }

    private void updateAlarmField(int id, String field, boolean value) {
        JSONArray alarms = store.alarms();
        for (int i = 0; i < alarms.length(); i++) {
            JSONObject a = alarms.optJSONObject(i);
            if (a != null && a.optInt("id") == id) {
                try { a.put(field, value); } catch (Exception ignored) {}
                store.saveAlarms(alarms);
                Scheduler.scheduleAlarm(this, a);
                return;
            }
        }
    }

    private void deleteAlarm(int id) {
        JSONArray alarms = store.alarms();
        JSONArray out = new JSONArray();
        for (int i = 0; i < alarms.length(); i++) {
            JSONObject a = alarms.optJSONObject(i);
            if (a == null) continue;
            if (a.optInt("id") == id) {
                try { a.put("active", false); } catch (Exception ignored) {}
                Scheduler.scheduleAlarm(this, a); // batalkan jadwal
            } else {
                out.put(a);
            }
        }
        store.saveAlarms(out);
    }

    private void showAlarmDialog(JSONObject existing) {
        boolean isNew = existing == null;
        JSONObject a = isNew ? new JSONObject() : existing;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(8));

        EditText nameIn = input("Nama alarm", a.optString("name", ""), false);
        form.addView(tv("Nama alarm", 14, true, theme.text));
        form.addView(nameIn);

        final int[] hourMin = {a.optInt("hour", 6), a.optInt("minute", 0)};
        Button timeBtn = btn(String.format(Locale.US, "Jam %02d.%02d", hourMin[0], hourMin[1]), null);
        timeBtn.setOnClickListener(v -> new TimePickerDialog(this, (view, h, m) -> {
            hourMin[0] = h; hourMin[1] = m;
            timeBtn.setText(String.format(Locale.US, "Jam %02d.%02d", h, m));
        }, hourMin[0], hourMin[1], true).show());
        form.addView(timeBtn);

        final boolean[] onceFlag = {a.optBoolean("once", false)};
        final long[] onceAt = {a.optLong("once_at", 0)};
        switchRow(form, "Sekali bunyi saja (hari ini/besok/tanggal tertentu)",
                onceFlag[0], on -> onceFlag[0] = on);
        Button dateBtn = btnSecondary(onceAt[0] > 0
                ? "Tanggal: " + new SimpleDateFormat("d MMM yyyy", new Locale("id", "ID"))
                        .format(new Date(onceAt[0]))
                : "Pilih tanggal (untuk sekali bunyi)", null);
        dateBtn.setOnClickListener(v -> {
            Calendar cal = Calendar.getInstance();
            if (onceAt[0] > 0) cal.setTimeInMillis(onceAt[0]);
            new DatePickerDialog(this, (view, y, mo, d) -> {
                Calendar c = Calendar.getInstance();
                c.set(y, mo, d, hourMin[0], hourMin[1], 0);
                c.set(Calendar.MILLISECOND, 0);
                onceAt[0] = c.getTimeInMillis();
                onceFlag[0] = true;
                dateBtn.setText("Tanggal: " + new SimpleDateFormat("d MMM yyyy",
                        new Locale("id", "ID")).format(new Date(onceAt[0])));
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)).show();
        });
        form.addView(dateBtn);
        form.addView(tv("Kalau sekali bunyi, pilihan hari di bawah diabaikan. "
                + "Setelah bunyi, alarm selesai dan masuk riwayat.",
                12, false, theme.muted));

        form.addView(tv("Hari berulang (ketuk untuk memilih)", 14, true, theme.text));
        final boolean[] dayOn = new boolean[7];
        JSONArray days = a.optJSONArray("days");
        String[] dayShort = {"Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"};
        LinearLayout dayRow = new LinearLayout(this);
        dayRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int d = 1; d <= 7; d++) {
            boolean checked = days == null || days.length() == 0;
            if (days != null) {
                for (int i = 0; i < days.length(); i++) if (days.optInt(i) == d) checked = true;
            }
            dayOn[d - 1] = checked;
            final int di = d - 1;
            TextView dc = tv(dayShort[di], 12, true, Color.WHITE);
            dc.setGravity(Gravity.CENTER);
            dc.setPadding(dp(4), dp(9), dp(4), dp(9));
            Runnable paint = () -> {
                dc.setBackground(rounded(dayOn[di] ? theme.primary : theme.soft,
                        14, dayOn[di] ? 0 : theme.stroke));
                dc.setTextColor(dayOn[di] ? theme.onPrimary : theme.muted);
            };
            paint.run();
            dc.setOnClickListener(v -> {
                dayOn[di] = !dayOn[di];
                paint.run();
                pressAnim(dc);
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            dlp.setMargins(dp(2), dp(4), dp(2), dp(8));
            dc.setLayoutParams(dlp);
            dayRow.addView(dc);
        }
        form.addView(dayRow);

        form.addView(tv("Pesan yang dibacakan", 14, true, theme.text));
        EditText msgIn = input("Tulis pesan alarm", a.optString("message", ""), false);
        msgIn.setMinLines(2);
        form.addView(msgIn);

        // Nada dering: berbunyi dulu, lalu pesan dibacakan.
        pendingRingtoneUri = a.optString("ringtone_uri", "");
        pendingRingtoneName = a.optString("ringtone_name", "");
        form.addView(tv("Nada dering", 14, true, theme.text));
        ringtoneLabel = tv(pendingRingtoneUri.isEmpty()
                ? "Bawaan notifikasi" : (pendingRingtoneName.isEmpty()
                        ? "Nada pilihan" : pendingRingtoneName),
                13, false, theme.muted);
        form.addView(ringtoneLabel);
        LinearLayout ringRow = new LinearLayout(this);
        ringRow.setOrientation(LinearLayout.HORIZONTAL);
        Button pickRing = btnSecondary("Pilih nada", v -> {
            Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,
                    RingtoneManager.TYPE_ALARM);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Pilih nada dering alarm");
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true);
            if (!pendingRingtoneUri.isEmpty()) {
                intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                        Uri.parse(pendingRingtoneUri));
            }
            startActivityForResult(intent, 102);
        });
        Button pickFile = btnSecondary("File sendiri", v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("audio/*");
            startActivityForResult(intent, 103);
        });
        LinearLayout.LayoutParams rp1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rp1.setMargins(0, dp(4), dp(6), dp(4));
        pickRing.setLayoutParams(rp1);
        LinearLayout.LayoutParams rp2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rp2.setMargins(dp(6), dp(4), 0, dp(4));
        pickFile.setLayoutParams(rp2);
        ringRow.addView(pickRing);
        ringRow.addView(pickFile);
        form.addView(ringRow);
        form.addView(tv("Urutan: nada dering berbunyi dulu, setelah itu pesan dibacakan.",
                12, false, theme.muted));

        final boolean[] speakFlag = {a.optBoolean("speak", true)};
        switchRow(form, "Bacakan pesan setelah nada dering", speakFlag[0],
                on -> speakFlag[0] = on);

        // Pengulangan notifikasi sampai Sudah dibaca.
        form.addView(tv("Pengulangan", 14, true, theme.text));
        final boolean[] repeatFlag = {a.optBoolean("repeat_on", false)};
        switchRow(form, "Ulangi sampai sudah dibaca", repeatFlag[0],
                on -> repeatFlag[0] = on);
        form.addView(tv("Jeda pengulangan (detik)", 13, false, theme.text));
        EditText repeatSecIn = input("30",
                String.valueOf(a.optInt("repeat_sec", 30)), true);
        form.addView(repeatSecIn);
        form.addView(tv("Batas maksimum pengulangan", 13, false, theme.text));
        EditText repeatMaxIn = input("10",
                String.valueOf(a.optInt("repeat_max", 10)), true);
        form.addView(repeatMaxIn);
        final boolean[] activeFlag = {a.optBoolean("active", true)};
        switchRow(form, "Aktif", activeFlag[0], on -> activeFlag[0] = on);

        ScrollView sv = new ScrollView(this);
        sv.addView(form);
        AlertDialog alarmDialog = new AlertDialog.Builder(this)
                .setTitle(isNew ? "Tambah Alarm" : "Ubah Alarm")
                .setView(sv)
                .setPositiveButton("Simpan", (d, w) -> {
                    try {
                        if (isNew) a.put("id", store.nextId("alarm_counter"));
                        String name = nameIn.getText().toString().trim();
                        a.put("name", name.isEmpty() ? "Alarm" : name);
                        a.put("hour", hourMin[0]);
                        a.put("minute", hourMin[1]);
                        JSONArray ds = new JSONArray();
                        for (int i = 0; i < 7; i++) if (dayOn[i]) ds.put(i + 1);
                        a.put("days", ds);
                        a.put("message", msgIn.getText().toString().trim());
                        a.put("speak", speakFlag[0]);
                        a.put("ringtone_uri", pendingRingtoneUri);
                        a.put("ringtone_name", pendingRingtoneName);
                        a.put("repeat_on", repeatFlag[0]);
                        a.put("repeat_sec", Math.max(5,
                                parseInt(repeatSecIn.getText().toString(), 30)));
                        a.put("repeat_max", Math.max(0,
                                parseInt(repeatMaxIn.getText().toString(), 10)));
                        a.put("active", activeFlag[0]);
                        a.put("once", onceFlag[0]);
                        if (onceFlag[0]) {
                            Calendar c = Calendar.getInstance();
                            if (onceAt[0] > 0) c.setTimeInMillis(onceAt[0]);
                            c.set(Calendar.HOUR_OF_DAY, hourMin[0]);
                            c.set(Calendar.MINUTE, hourMin[1]);
                            c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
                            if (onceAt[0] <= 0 && c.getTimeInMillis() <= System.currentTimeMillis()) {
                                c.add(Calendar.DAY_OF_YEAR, 1);
                            }
                            a.put("once_at", c.getTimeInMillis());
                            a.put("done", false);
                        }
                    } catch (Exception ignored) {}
                    JSONArray alarms = store.alarms();
                    if (isNew) {
                        alarms.put(a);
                    } else {
                        for (int i = 0; i < alarms.length(); i++) {
                            JSONObject o = alarms.optJSONObject(i);
                            if (o != null && o.optInt("id") == a.optInt("id")) {
                                try { alarms.put(i, a); } catch (Exception ignored) {}
                            }
                        }
                    }
                    store.saveAlarms(alarms);
                    Scheduler.scheduleAlarm(this, a);
                    toast("Alarm tersimpan.");
                    showTab(1);
                })
                .setNegativeButton("Batal", null)
                .create();
        alarmDialog.show();
    }

    // ---------- Chat terpadu (tab Pesan) ----------

    private JSONArray chatHistory() {
        JSONArray chat = store.getArray("chat_ai");
        if (chat.length() == 0) {
            // Migrasi log lama berbentuk teks "Saya: ... / AI: ...".
            String log = store.get("ai_log", "");
            if (!log.isEmpty()) {
                for (String line : log.split("\n")) {
                    try {
                        if (line.startsWith("Saya: ")) {
                            chat.put(new JSONObject().put("role", "user")
                                    .put("text", line.substring(6)).put("time", 0));
                        } else if (line.startsWith("AI: ")) {
                            chat.put(new JSONObject().put("role", "ai")
                                    .put("text", line.substring(4)).put("time", 0));
                        }
                    } catch (Exception ignored) {}
                }
                store.putArray("chat_ai", chat);
            }
        }
        return chat;
    }

    private void addChat(String role, String text) {
        JSONArray chat = chatHistory();
        try {
            chat.put(new JSONObject().put("role", role).put("text", text)
                    .put("time", System.currentTimeMillis()));
        } catch (Exception ignored) {}
        while (chat.length() > 300) chat.remove(0);
        store.putArray("chat_ai", chat);
        if ("ai".equals(role) && store.getBool("ai_dibacakan", false)
                && !text.startsWith("berpikir")) {
            speak(text);
        }
    }

    private void buildPesanTab() {
        // Gabungkan riwayat pesan pengingat + percakapan AI, urut waktu.
        JSONArray msgs = store.messages();
        JSONArray chat = chatHistory();
        java.util.List<JSONObject> items = new ArrayList<>();
        for (int i = 0; i < msgs.length(); i++) {
            JSONObject m = msgs.optJSONObject(i);
            if (m == null) continue;
            try {
                items.add(new JSONObject().put("kind", "pengingat")
                        .put("time", m.optLong("time")).put("msg", m).put("idx", i));
            } catch (Exception ignored) {}
        }
        for (int i = 0; i < chat.length(); i++) {
            JSONObject c = chat.optJSONObject(i);
            if (c == null) continue;
            try {
                items.add(new JSONObject().put("kind", "chat")
                        .put("time", c.optLong("time")).put("chat", c));
            } catch (Exception ignored) {}
        }
        items.sort((a, b) -> Long.compare(a.optLong("time"), b.optLong("time")));

        if (items.isEmpty()) {
            emptyState("Belum ada pesan",
                    "Pesan pengingat dan percakapan AI akan tampil bercampur "
                            + "di sini. Ketik perintah di bawah, misalnya: "
                            + "buatkan alarm berangkat jam 22.30 pesannya jangan lupa kartu absen",
                    null, null);
        }
        SimpleDateFormat fmt = new SimpleDateFormat("d MMM, HH.mm", new Locale("id", "ID"));
        for (JSONObject item : items) {
            if ("pengingat".equals(item.optString("kind"))) {
                JSONObject m = item.optJSONObject("msg");
                boolean read = m.optBoolean("read", false);
                LinearLayout c = card();
                LinearLayout chipRow = new LinearLayout(this);
                chipRow.setOrientation(LinearLayout.HORIZONTAL);
                chipRow.setGravity(Gravity.CENTER_VERTICAL);
                chipRow.addView(chip("Pengingat", theme.accent, 0xFF3A2E05));
                TextView kind = chip(m.optBoolean("speak", true) ? "Dibacakan" : "Pesan saja",
                        theme.chipBg, theme.primary);
                LinearLayout.LayoutParams klp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                klp.setMargins(dp(6), 0, 0, 0);
                kind.setLayoutParams(klp);
                chipRow.addView(kind);
                if (!read) {
                    TextView nc = chip("Baru", 0xFFD64545, Color.WHITE);
                    LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
                    nlp.setMargins(dp(6), 0, 0, 0);
                    nc.setLayoutParams(nlp);
                    chipRow.addView(nc);
                }
                TextView time = tv(fmt.format(new Date(m.optLong("time"))),
                        11, false, theme.muted);
                time.setGravity(Gravity.END);
                chipRow.addView(time, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                c.addView(chipRow);
                c.addView(tv(m.optString("title", "Pesan"), 15, !read, theme.text));
                String body = m.optString("body", "");
                if (!body.isEmpty()) c.addView(tv(body, 13, false, theme.muted));
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                Button play = btnSecondary("Putar suara", v -> speak(body));
                row.addView(play, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (!read) {
                    final long msgId = m.optLong("id");
                    Button done = btn("Sudah", v -> {
                        // Lewat markMessageRead agar pilihan bersih
                        // "langsung" ikut berlaku dari tombol ini.
                        store.markMessageRead(msgId);
                        showTab(2);
                    });
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    dlp.setMargins(dp(8), dp(6), 0, dp(6));
                    done.setLayoutParams(dlp);
                    row.addView(done);
                }
                c.addView(row);
                final String remText = m.optString("title", "") + ": " + body;
                c.setOnLongClickListener(v -> {
                    showChatActions(remText, -1);
                    return true;
                });
            } else {
                JSONObject ch = item.optJSONObject("chat");
                boolean user = "user".equals(ch.optString("role"));
                LinearLayout wrap = new LinearLayout(this);
                wrap.setOrientation(LinearLayout.HORIZONTAL);
                wrap.setGravity(user ? Gravity.END : Gravity.START);
                LinearLayout bubble = new LinearLayout(this);
                bubble.setOrientation(LinearLayout.VERTICAL);
                bubble.setBackground(rounded(user ? theme.primary : theme.surface,
                        24, user ? 0 : theme.stroke));
                bubble.setElevation(dp(2));
                bubble.setPadding(dp(13), dp(9), dp(13), dp(9));
                bubble.addView(tv(user ? "Saya" : "Asisten AI", 11, true,
                        user ? theme.accent : theme.primary));
                bubble.addView(tv(ch.optString("text", ""), 14, false,
                        user ? theme.onPrimary : theme.text));
                if (ch.optLong("time") > 0) {
                    TextView time = tv(fmt.format(new Date(ch.optLong("time"))), 10,
                            false, user ? theme.heroMuted : theme.muted);
                    time.setGravity(Gravity.END);
                    bubble.addView(time);
                }
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.setMargins(user ? dp(48) : 0, dp(5), user ? 0 : dp(48), dp(5));
                bubble.setLayoutParams(blp);
                final String chatText = ch.optString("text", "");
                final long chatTime = ch.optLong("time");
                bubble.setOnLongClickListener(v -> {
                    showChatActions(chatText, chatTime);
                    return true;
                });
                wrap.addView(bubble);
                content.addView(wrap);
            }
        }

        // Konfirmasi perintah alarm yang menunggu persetujuan.
        if (pendingAlarmText != null) {
            LinearLayout c = card();
            sectionTitle(c, Ui.IconView.SPARK, "Terapkan perintah ini?");
            c.addView(tv(pendingAlarmText, 13, false, theme.text));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            Button apply = btn("Terapkan", v -> {
                String cmd = pendingAlarmText;
                pendingAlarmText = null;
                String result = tryLocalAlarmCommand(cmd, true);
                addChat("ai", result != null ? result : "Perintah tidak dikenali.");
                showTab(2);
            });
            Button cancel = btnSecondary("Batal", v -> {
                pendingAlarmText = null;
                addChat("ai", "Perintah dibatalkan.");
                showTab(2);
            });
            row.addView(apply, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            clp.setMargins(dp(8), dp(6), 0, dp(6));
            cancel.setLayoutParams(clp);
            row.addView(cancel);
            c.addView(row);
        }

        // Bersihkan manual: pengingat selesai saja atau semuanya.
        // Pengaturan otomatisnya ada di Pengaturan AI.
        content.addView(btnSecondary("Bersihkan pesan", v -> showCleanDialog()));

        // Bar penulisan membulat melayang seperti muse.ai:
        // tombol tambah kiri, mikrofon + kirim kanan di dalam bar.
        LinearLayout composerWrap = new LinearLayout(this);
        composerWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cwl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cwl.setMargins(0, dp(10), 0, dp(2));
        composerWrap.setLayoutParams(cwl);
        micStatus = tv("", 12, true, theme.primary);
        micStatus.setGravity(Gravity.CENTER);
        micStatus.setVisibility(View.GONE);
        composerWrap.addView(micStatus);
        micWave = new Ui.WaveView(this, theme);
        micWave.setVisibility(View.GONE);
        LinearLayout.LayoutParams mwl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34));
        mwl.setMargins(dp(18), dp(2), dp(18), dp(2));
        micWave.setLayoutParams(mwl);
        composerWrap.addView(micWave);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(rounded(theme.surface, 28, theme.stroke));
        bar.setElevation(dp(6));
        bar.setPadding(dp(6), dp(5), dp(6), dp(5));
        FrameLayout plusBtn = new FrameLayout(this);
        plusBtn.setBackground(ripple(rounded(theme.soft, 20, 0), 0x33000000));
        plusBtn.setContentDescription("Aksi cepat");
        Ui.IconView plusIcon = new Ui.IconView(this, Ui.IconView.PLUS, theme.primary);
        FrameLayout.LayoutParams pil = new FrameLayout.LayoutParams(dp(20), dp(20));
        pil.gravity = Gravity.CENTER;
        plusBtn.addView(plusIcon, pil);
        plusBtn.setOnClickListener(v -> {
            pressAnim(plusBtn);
            showQuickActions();
        });
        bar.addView(plusBtn, new LinearLayout.LayoutParams(dp(40), dp(40)));

        aiInput = new EditText(this);
        aiInput.setHint("Tulis pesan...");
        aiInput.setTextSize(fs(14));
        aiInput.setTextColor(theme.text);
        aiInput.setHintTextColor(theme.muted);
        aiInput.setBackgroundColor(Color.TRANSPARENT);
        aiInput.setPadding(dp(8), dp(8), dp(4), dp(8));
        aiInput.setMaxLines(4);
        bar.addView(aiInput, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        micButton = new FrameLayout(this);
        micButton.setBackground(ripple(rounded(theme.soft, 20, 0), 0x33000000));
        micButton.setContentDescription("Mikrofon: ketuk untuk bicara, tekan lama untuk pengaturan suara");
        micIcon = new Ui.IconView(this, Ui.IconView.MIC, theme.primary);
        FrameLayout.LayoutParams mil = new FrameLayout.LayoutParams(dp(21), dp(21));
        mil.gravity = Gravity.CENTER;
        micButton.addView(micIcon, mil);
        micButton.setOnClickListener(v -> {
            pressAnim(micButton);
            if (listening) stopListening(true);
            else startVoiceInput();
        });
        micButton.setOnLongClickListener(v -> {
            showVoiceSettings();
            return true;
        });
        bar.addView(micButton, new LinearLayout.LayoutParams(dp(40), dp(40)));

        FrameLayout sendBtn = new FrameLayout(this);
        GradientDrawable sendBg = new GradientDrawable();
        sendBg.setShape(GradientDrawable.OVAL);
        sendBg.setColors(new int[]{theme.accent, theme.heroStart});
        sendBg.setOrientation(GradientDrawable.Orientation.TL_BR);
        sendBtn.setBackground(ripple(sendBg, 0x44FFFFFF));
        sendBtn.setElevation(dp(3));
        sendBtn.setContentDescription("Kirim");
        Ui.IconView sendIcon = new Ui.IconView(this, Ui.IconView.SEND, Color.WHITE);
        FrameLayout.LayoutParams sil = new FrameLayout.LayoutParams(dp(20), dp(20));
        sil.gravity = Gravity.CENTER;
        sendBtn.addView(sendIcon, sil);
        sendBtn.setOnClickListener(v -> {
            pressAnim(sendBtn);
            stopListening(false);
            sendAi(aiInput.getText().toString().trim());
        });
        LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(dp(42), dp(42));
        sbl.setMargins(dp(4), 0, 0, 0);
        bar.addView(sendBtn, sbl);
        composerWrap.addView(bar);
        TextView hint = tv("Ketuk mikrofon untuk bicara tanpa popup, tekan lama "
                + "untuk pengaturan suara. Gear di atas membuka Pengaturan AI.",
                11, false, theme.muted);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(8), dp(6), dp(8), 0);
        composerWrap.addView(hint);
        content.addView(composerWrap);
        handler.post(() -> {
            if (scrollView != null) scrollView.fullScroll(View.FOCUS_DOWN);
        });
    }

    /** Salin, tempel, edit pesan chat (tekan lama gelembung). */
    private void showChatActions(String text, long chatTime) {
        String[] actions = {"Salin", "Tempel ke kolom ketik", "Edit pesan"};
        new AlertDialog.Builder(this).setTitle("Pesan").setItems(actions, (d, which) -> {
            if (which == 0) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("pesan", text));
                toast("Pesan disalin.");
            } else if (which == 1) {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                String clip = text;
                if (cm != null && cm.hasPrimaryClip()
                        && cm.getPrimaryClip().getItemCount() > 0) {
                    CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                    if (cs != null) clip = cs.toString();
                }
                if (aiInput != null) {
                    aiInput.setText(clip);
                    aiInput.setSelection(aiInput.getText().length());
                    aiInput.requestFocus();
                }
                toast("Ditempel ke kolom ketik.");
            } else {
                if (chatTime < 0) { toast("Pesan pengingat tidak bisa diedit."); return; }
                EditText edit = input("Edit pesan", text, false);
                edit.setMinLines(3);
                new AlertDialog.Builder(this).setTitle("Edit pesan").setView(edit)
                        .setPositiveButton("Simpan", (dd, w) -> {
                            JSONArray chat = chatHistory();
                            for (int i = 0; i < chat.length(); i++) {
                                JSONObject o = chat.optJSONObject(i);
                                if (o != null && o.optLong("time") == chatTime
                                        && o.optString("text").equals(text)) {
                                    try { o.put("text", edit.getText().toString()); }
                                    catch (Exception ignored) {}
                                }
                            }
                            store.putArray("chat_ai", chat);
                            showTab(2);
                        }).setNegativeButton("Batal", null).show();
            }
        }).show();
    }

    /** Tombol Bersihkan manual di tab Pesan: pilih cakupan, lalu konfirmasi. */
    private void showCleanDialog() {
        int selesai = store.countManualClean(false);
        int semua = store.countManualClean(true);
        String[] options = {
                "Pengingat selesai saja (" + selesai + " pesan)",
                "Semuanya, termasuk percakapan AI (" + semua + " pesan)",
        };
        new AlertDialog.Builder(this).setTitle("Bersihkan pesan")
                .setItems(options, (d, which) -> confirmClean(which == 1))
                .setNegativeButton("Batal", null).show();
    }

    private void confirmClean(boolean all) {
        int n = store.countManualClean(all);
        if (n == 0) {
            toast(all ? "Tidak ada pesan untuk dibersihkan."
                    : "Tidak ada pengingat selesai untuk dibersihkan.");
            return;
        }
        String msg = all
                ? "Hapus " + n + " pesan semuanya? Pengingat yang belum "
                        + "dibaca dan seluruh percakapan AI ikut terhapus "
                        + "dan tidak bisa dikembalikan."
                : "Hapus " + n + " pesan pengingat yang sudah selesai "
                        + "dibaca? Percakapan AI tetap disimpan.";
        new AlertDialog.Builder(this).setTitle("Bersihkan pesan")
                .setMessage(msg)
                .setPositiveButton("Bersihkan", (d, w) -> {
                    int removed = store.manualCleanMessages(all);
                    toast(removed + " pesan dibersihkan.");
                    updateBadge();
                    showTab(2);
                })
                .setNegativeButton("Batal", null).show();
    }

    // ---------- Pengaturan Khusus AI (di tab Pesan) ----------

    private void buildAiSettingsTab() {
        content.addView(btnSecondary("Kembali ke Chat", v -> {
            aiSettingsOpen = false;
            showTab(2);
        }));
        // Provider AI + routing
        LinearLayout ai = card();
        sectionTitle(ai, Ui.IconView.SPARK, "Provider AI");
        JSONArray providers = store.providers();
        if (providers.length() == 0) {
            ai.addView(tv("Belum ada provider AI.", 14, false, theme.muted));
        }
        for (int i = 0; i < providers.length(); i++) {
            JSONObject p = providers.optJSONObject(i);
            if (p == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout labelCol = new LinearLayout(this);
            labelCol.setOrientation(LinearLayout.VERTICAL);
            labelCol.addView(tv(p.optString("name", "Provider"), 15, true, theme.text));
            labelCol.addView(tv(p.optString("model", ""), 13, false, theme.muted));
            TextView label = tv("", 1, false, theme.text);
            label.setVisibility(View.GONE);
            row.addView(labelCol, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(chip("anthropic".equals(p.optString("type"))
                    ? "Anthropic" : "OpenAI", theme.chipBg, theme.primary));
            row.addView(label, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            final int pid = p.optInt("id");
            Button del = btn("Hapus", v -> {
                JSONArray arr = store.providers();
                JSONArray out = new JSONArray();
                for (int j = 0; j < arr.length(); j++) {
                    JSONObject o = arr.optJSONObject(j);
                    if (o != null && o.optInt("id") != pid) out.put(o);
                }
                store.saveProviders(out);
                showTab(2);
            });
            del.setLayoutParams(new LinearLayout.LayoutParams(dp(90),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(del);
            ai.addView(row);
        }
        ai.addView(tv("Katalog 10 provider AI gratis \u2014 ketuk provider, "
                + "tinggal isi API key, model gratis sudah terisi:",
                13, true, theme.text));
        for (int ci = 0; ci < Catalog.PROVIDERS.length; ci++) {
            final int cidx = ci;
            String[] cp = Catalog.PROVIDERS[ci];
            ai.addView(btnSecondary((ci + 1) + ". " + cp[0]
                    + ("none".equals(cp[3]) ? " (tanpa key)"
                       : "key+account".equals(cp[3]) ? " (key + Account ID)" : " (API key)"),
                    v -> showProviderDialog(cidx)));
        }
        ai.addView(btn("+ Tambahkan Provider manual", v -> showProviderDialog(-1)));
        ai.addView(tv("Cara pembagian provider", 14, true, theme.text));
        RadioGroup routing = new RadioGroup(this);
        String[][] routes = {
                {"roundrobin", "Round Robin (bergiliran)"},
                {"fallback", "Fallback (cadangan berurutan)"},
                {"prioritas", "Prioritas utama"},
        };
        String curRoute = store.get("ai_routing", "fallback");
        for (String[] r : routes) {
            RadioButton rb = new RadioButton(this);
            rb.setText(r[1]);
            rb.setTextColor(theme.text);
            rb.setTextSize(fs(14));
            rb.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{theme.primary, theme.muted}));
            rb.setChecked(curRoute.equals(r[0]));
            rb.setOnClickListener(v -> store.put("ai_routing", r[0]));
            routing.addView(rb);
        }
        ai.addView(routing);
        // Perilaku AI
        LinearLayout perilaku = card();
        sectionTitle(perilaku, Ui.IconView.SPARK, "Perilaku AI");
        switchRow(perilaku, "Jawaban AI dibacakan suara",
                store.getBool("ai_dibacakan", false),
                on -> store.putBool("ai_dibacakan", on));
        switchRow(perilaku, "Konfirmasi sebelum menerapkan perintah",
                store.getBool("ai_konfirmasi", true),
                on -> store.putBool("ai_konfirmasi", on));
        perilaku.addView(tv("Pengaturan ini hanya untuk AI. Sambungan server "
                + "tetap diatur di menu Pengaturan utama.", 12, false, theme.muted));

        // Pembersihan pesan: pengaturan percakapan AI agar tab Pesan rapi.
        LinearLayout bersih = card();
        sectionTitle(bersih, Ui.IconView.REFRESH, "Pembersihan Pesan");
        bersih.addView(tv("Pesan yang sudah lewat atau sudah berjalan "
                + "dibersihkan otomatis saat aplikasi dibuka, sesuai "
                + "pilihan di bawah. Pengingat yang belum dibaca tidak "
                + "pernah dihapus otomatis. Percakapan AI hanya ikut "
                + "terhapus bila pilihan Semuanya. Tombol Bersihkan "
                + "manual ada di tab Pesan.", 12, false, theme.muted));
        switchRow(bersih, "Bersihkan otomatis",
                store.getBool("bersih_otomatis", true),
                on -> store.putBool("bersih_otomatis", on));
        bersih.addView(tv("Yang dibersihkan", 14, true, theme.text));
        RadioGroup bersihScope = new RadioGroup(this);
        String[][] scopes = {
                {"selesai", "Pengingat selesai saja (percakapan AI tetap)"},
                {"semua", "Semuanya (pengingat + percakapan AI)"},
        };
        String curScope = store.get("bersih_scope", "selesai");
        for (String[] s : scopes) {
            RadioButton rb = new RadioButton(this);
            rb.setText(s[1]);
            rb.setTextColor(theme.text);
            rb.setTextSize(fs(14));
            rb.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{theme.primary, theme.muted}));
            rb.setChecked(curScope.equals(s[0]));
            rb.setOnClickListener(v -> store.put("bersih_scope", s[0]));
            bersihScope.addView(rb);
        }
        bersih.addView(bersihScope);
        bersih.addView(tv("Kapan dibersihkan", 14, true, theme.text));
        RadioGroup bersihKapan = new RadioGroup(this);
        String[][] kapans = {
                {"langsung", "Langsung setelah berjalan dan dibaca"},
                {"1hari", "Setelah 1 hari"},
                {"7hari", "Setelah 7 hari"},
        };
        String curKapan = store.get("bersih_kapan", "1hari");
        for (String[] k : kapans) {
            RadioButton rb = new RadioButton(this);
            rb.setText(k[1]);
            rb.setTextColor(theme.text);
            rb.setTextSize(fs(14));
            rb.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{theme.primary, theme.muted}));
            rb.setChecked(curKapan.equals(k[0]));
            rb.setOnClickListener(v -> store.put("bersih_kapan", k[0]));
            bersihKapan.addView(rb);
        }
        bersih.addView(bersihKapan);
        bersih.addView(btnSecondary("Bersihkan sekarang sesuai pengaturan", v -> {
            boolean all = "semua".equals(store.get("bersih_scope", "selesai"));
            String kapanLabel = "langsung".equals(store.get("bersih_kapan", "1hari"))
                    ? "langsung" : "7hari".equals(store.get("bersih_kapan", "1hari"))
                    ? "setelah 7 hari" : "setelah 1 hari";
            new AlertDialog.Builder(this).setTitle("Bersihkan sekarang?")
                    .setMessage("Membersihkan " + (all
                            ? "semuanya (pengingat selesai + percakapan AI)"
                            : "pengingat selesai saja")
                            + ", " + kapanLabel
                            + ". Pengingat belum dibaca tetap disimpan.")
                    .setPositiveButton("Bersihkan", (d, w) -> {
                        int removed = store.cleanBySettings();
                        toast(removed == 0
                                ? "Tidak ada pesan yang memenuhi syarat dibersihkan."
                                : removed + " pesan dibersihkan.");
                        updateBadge();
                    })
                    .setNegativeButton("Batal", null).show();
        }));

        // Cadangan .md ringan di penyimpanan internal.
        LinearLayout cad = card();
        sectionTitle(cad, Ui.IconView.EDIT, "Cadangan .md");
        cad.addView(tv("Satu file .md sangat ringan di penyimpanan internal HP: "
                + "progres percakapan AI (sinkron walau berganti model), "
                + "jadwal sholat, alarm, dan pengaturan. Diperbarui otomatis "
                + "tiap perubahan, bisa juga disimpan manual. Kata sandi dan "
                + "kunci API tidak ikut disimpan.", 12, false, theme.muted));
        cad.addView(tv("Nama file cadangan", 14, true, theme.text));
        EditText cadName = input("pengingat-sholat.md",
                store.get("cadangan_nama", "pengingat-sholat.md"), false);
        cad.addView(cadName);
        cad.addView(btnSecondary("Simpan cadangan sekarang", v -> {
            store.put("cadangan_nama", cadName.getText().toString().trim());
            io.execute(() -> {
                try {
                    java.io.File f = Backup.write(this, store);
                    runOnUiThread(() -> toast("Cadangan tersimpan: " + f.getName()
                            + " (" + Math.max(1, f.length() / 1024) + " KB) di internal HP."));
                } catch (Exception e) {
                    runOnUiThread(() -> toast("Gagal menyimpan cadangan: " + e.getMessage()));
                }
            });
        }));
        LinearLayout upDown = new LinearLayout(this);
        upDown.setOrientation(LinearLayout.HORIZONTAL);
        Button upload = btn("Upload", v -> {
            store.put("cadangan_nama", cadName.getText().toString().trim());
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("text/markdown");
            intent.putExtra(Intent.EXTRA_TITLE, Backup.fileName(store));
            startActivityForResult(intent, 104);
        });
        Button download = btnSecondary("Download", v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, 105);
        });
        LinearLayout.LayoutParams up1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        up1.setMargins(0, dp(6), dp(6), dp(6));
        upload.setLayoutParams(up1);
        LinearLayout.LayoutParams up2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        up2.setMargins(dp(6), dp(6), 0, dp(6));
        download.setLayoutParams(up2);
        upDown.addView(upload);
        upDown.addView(download);
        cad.addView(upDown);
        cad.addView(tv("Upload = ekspor file .md keluar HP. "
                + "Download = impor file .md untuk memulihkan data.",
                12, false, theme.muted));
        buildAiExtraCards();
    }


    // Kartu update/perpustakaan/skill/versi ditambah di akhir Pengaturan AI.
    private void buildAiExtraCards() {
        LinearLayout upd = card();
        sectionTitle(upd, Ui.IconView.REFRESH, "Perpustakaan Hadits dan Ayat");
        upd.addView(tv("Hadits terkunci di aplikasi: " + Hadith.countLocked()
                + " entri (5 per sholat). Perpustakaan tambahan tercatat "
                + Library.entries(store).length() + " entri, terstruktur ringan, "
                + "tidak dibersihkan, ikut Cadangan .md, bisa dicari offline "
                + "di chat. Update lewat AI provider hanya menerima kandidat "
                + "ber-tautan Sunnah.com, Dorar, Lidwa, Shamela, API Quran "
                + "Kemenag, Quran.com, atau Tanzil; yang tidak lulus ditolak.",
                12, false, theme.muted));
        upd.addView(tv("Interval update otomatis (hari)", 14, true, theme.text));
        EditText intervalIn = input("7",
                String.valueOf(store.getInt("update_interval_hari", 7)), true);
        upd.addView(intervalIn);
        TextView updStatus = tv(store.get("update_status", "Belum pernah update."),
                13, false, theme.text);
        upd.addView(updStatus);
        upd.addView(btn("Simpan interval", v -> {
            store.putInt("update_interval_hari",
                    Math.max(1, parseInt(intervalIn.getText().toString(), 7)));
            toast("Interval update tersimpan.");
        }));
        upd.addView(btnSecondary("Update hadits dan motivasi sekarang", v -> {
            updStatus.setText("Mengupdate lewat AI provider, memverifikasi sumber...");
            io.execute(() -> {
                String r = Library.update(this, store, true);
                runOnUiThread(() -> updStatus.setText(r));
            });
        }));
        upd.addView(tv("Cari perpustakaan offline (kata kunci)", 14, true, theme.text));
        EditText searchIn = input("mis. subuh", "", false);
        upd.addView(searchIn);
        TextView searchOut = tv("", 13, false, theme.text);
        upd.addView(searchOut);
        upd.addView(btnSecondary("Cari offline", v -> {
            String found = Library.searchOffline(store,
                    searchIn.getText().toString().trim().toLowerCase(Locale.ROOT));
            searchOut.setText(found != null ? found
                    : "Tidak ditemukan di perpustakaan offline. Tidak dikarang.");
        }));

        LinearLayout skillCard = card();
        sectionTitle(skillCard, Ui.IconView.SPARK, "20 Skill AI");
        for (int i = 0; i < Skills.LIST.length; i++) {
            skillCard.addView(tv((i + 1) + ". " + Skills.LIST[i][0] + " - "
                    + Skills.LIST[i][1], 12, false, theme.text));
        }

        LinearLayout ver = card();
        sectionTitle(ver, Ui.IconView.REFRESH, "Cek Versi");
        ver.addView(tv("Versi sekarang: 1.9. Cek versi langsung terhubung "
                + "GitHub museoperator-ok/pengingat_sholat, tanpa isi alamat manual.",
                12, false, theme.muted));
        switchRow(ver, "Cek versi otomatis",
                store.getBool("cek_versi_otomatis", true),
                on -> store.putBool("cek_versi_otomatis", on));
        TextView verStatus = tv(store.get("versi_terbaru", "").isEmpty()
                ? "Belum pernah cek versi."
                : "Versi terakhir diketahui: " + store.get("versi_terbaru", ""),
                13, false, theme.text);
        ver.addView(verStatus);
        ver.addView(btn("Cek versi sekarang", v -> {
            verStatus.setText("Mengecek versi di GitHub...");
            io.execute(() -> {
                String r = Library.checkVersion(store);
                runOnUiThread(() -> verStatus.setText(r));
            });
        }));
    }

    // ---------- Jadwal & mode senyap ----------

    private void buildJadwalTab() {
        PrayerTimes.Result r = PrayerTimes.cached(store);
        // Pengaturan Jadwal Sholat: Sumber Jadwal, Kalibrasi, Mode Senyap saja.
        LinearLayout sumber = card();
        sectionTitle(sumber, Ui.IconView.PIN, "Sumber Jadwal");
        sumber.addView(tv("Tanjungpandan, Belitung \u2022 metode Kementerian Agama RI "
                + "(Aladhan, koordinat). Jadwal tersimpan di HP dan tetap "
                + "dipakai walau offline.", 13, false, theme.muted));
        String srcLabel = "online".equals(r.source) ? "Terbaru dari internet"
                : "cache".equals(r.source) ? "Cache hari ini (" + r.dateLabel + ")"
                : "cache lama".equals(r.source) ? "Cache lama (" + r.dateLabel + "), belum diperbarui"
                : "Jam perkiraan, belum pernah online";
        sumber.addView(chip(srcLabel, theme.chipBg, theme.primary));
        sumber.addView(btnSecondary("Perbarui jadwal dari internet",
                v -> refreshPrayerOnline(true)));

        LinearLayout list = card();
        sectionTitle(list, Ui.IconView.CLOCK, "Kalibrasi");
        list.addView(tv("Kalibrasi per sholat dalam detik: "
                + "tombol + memundurkan, tombol - memajukan. 1 = 1 detik. "
                + "Berlaku untuk jadwal, pengingat lokal, dan mode senyap.",
                13, false, theme.muted));
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            Calendar cal = PrayerTimes.prayerCalendar(
                    r.times[i], PrayerTimes.calibration(store, i), false);
            String jam = new SimpleDateFormat("HH.mm", Locale.US).format(cal.getTime());
            TextView label = tv(PrayerTimes.NAMES[i] + "  " + jam, 16, false, theme.text);
            row.addView(label, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            Button minus = btnSecondary("-", null);
            EditText val = input("0", String.valueOf(PrayerTimes.calibration(store, i)), true);
            val.setGravity(Gravity.CENTER);
            val.setLayoutParams(new LinearLayout.LayoutParams(dp(70),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            Button plus = btnSecondary("+", null);
            minus.setLayoutParams(new LinearLayout.LayoutParams(dp(52),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            plus.setLayoutParams(new LinearLayout.LayoutParams(dp(52),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            minus.setOnClickListener(v -> {
                int nv = parseInt(val.getText().toString(), 0) - 1;
                val.setText(String.valueOf(nv));
                store.putInt("kalibrasi_" + idx, nv);
                Scheduler.scheduleSilent(this, store);
                Scheduler.schedulePrayer(this, store);
            });
            plus.setOnClickListener(v -> {
                int nv = parseInt(val.getText().toString(), 0) + 1;
                val.setText(String.valueOf(nv));
                store.putInt("kalibrasi_" + idx, nv);
                Scheduler.scheduleSilent(this, store);
                Scheduler.schedulePrayer(this, store);
            });
            val.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus) {
                    store.putInt("kalibrasi_" + idx, parseInt(val.getText().toString(), 0));
                    Scheduler.scheduleSilent(this, store);
                    Scheduler.schedulePrayer(this, store);
                }
            });
            row.addView(minus);
            row.addView(val);
            row.addView(plus);
            list.addView(row);
        }

        list.addView(tv("Contoh: +30 artinya jadwal dimundurkan 30 detik, "
                + "-30 artinya dimajukan 30 detik, 0 artinya sesuai jadwal sumber.",
                12, false, theme.muted));
        list.addView(btnSecondary("Kembali ke nol semua kalibrasi", v -> {
            for (int i = 0; i < 5; i++) store.putInt("kalibrasi_" + i, 0);
            Scheduler.scheduleSilent(this, store);
            Scheduler.schedulePrayer(this, store);
            toast("Kalibrasi kembali ke nol.");
            showTab(3);
        }));
        LinearLayout silent = card();
        sectionTitle(silent, Ui.IconView.MOON, "Mode Senyap");
        silent.addView(tv("Senyap manual saja sesuai keputusan: atur sendiri "
                + "mulai dan berakhirnya, per sholat di bawah.", 12, false, theme.muted));
        switchRow(silent, "Aktifkan mode senyap saat sholat",
                store.getBool("senyap_aktif", false), on -> {
                    store.putBool("senyap_aktif", on);
                    Scheduler.scheduleSilent(this, store);
                });
        silent.addView(tv("Mulai (menit setelah adzan, 1 = 1 menit)", 14, false, theme.text));
        EditText startIn = input("5", String.valueOf(store.getInt("senyap_mulai", 5)), true);
        silent.addView(startIn);
        silent.addView(tv("Berakhir (menit setelah adzan)", 14, false, theme.text));
        EditText endIn = input("15", String.valueOf(store.getInt("senyap_selesai", 15)), true);
        silent.addView(endIn);
        silent.addView(btn("Simpan waktu mode senyap", v -> {
            store.putInt("senyap_mulai", parseInt(startIn.getText().toString(), 5));
            store.putInt("senyap_selesai", parseInt(endIn.getText().toString(), 15));
            Scheduler.scheduleSilent(this, store);
            toast("Waktu mode senyap tersimpan.");
        }));
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            switchRow(silent, "Senyap saat " + PrayerTimes.NAMES[i],
                    store.getBool("senyap_sholat_" + i, true), on -> {
                        store.putBool("senyap_sholat_" + idx, on);
                        Scheduler.scheduleSilent(this, store);
                    });
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean dnd = nm != null && nm.isNotificationPolicyAccessGranted();
        silent.addView(tv(dnd
                ? "Izin Jangan Ganggu: diberikan."
                : "Izin Jangan Ganggu: BELUM diberikan, mode senyap belum bisa bekerja.",
                14, false, theme.text));
        if (!dnd) {
            silent.addView(btn("Buka pengaturan izin Jangan Ganggu", v ->
                    startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))));
        }

    }

    private int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    // ---------- Pengaturan (satu layar) ----------

    private EditText aiInput;

    private void groupTitle(String text) {
        TextView t = tv(text, 13, true, theme.primary);
        t.setLetterSpacing(0.12f);
        t.setPadding(dp(4), dp(14), 0, dp(2));
        content.addView(t);
    }

    /** Bar klik pengaturan dengan ikon, judul, keterangan, chip. */
    private void settingsBar(int icon, String title, String desc, String chipText,
                             View.OnClickListener click) {
        LinearLayout bar = card();
        bar.setBackground(ripple(rounded(theme.surface, 20, theme.stroke), 0x22000000));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout badge = new FrameLayout(this);
        GradientDrawable bd = new GradientDrawable();
        bd.setShape(GradientDrawable.OVAL);
        bd.setColor(theme.chipBg);
        badge.setBackground(bd);
        Ui.IconView iv = new Ui.IconView(this, icon, theme.primary);
        FrameLayout.LayoutParams il = new FrameLayout.LayoutParams(dp(19), dp(19));
        il.gravity = Gravity.CENTER;
        badge.addView(iv, il);
        row.addView(badge, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, 0, 0);
        col.addView(tv(title, 16, true, theme.text));
        col.addView(tv(desc, 12, false, theme.muted));
        row.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (chipText != null) row.addView(chip(chipText, 0xFFF6E7C8, 0xFF8A6D1F));
        Ui.IconView chev = new Ui.IconView(this, Ui.IconView.CHEVRON, theme.muted);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(20), dp(20));
        cl.setMargins(dp(6), 0, 0, 0);
        row.addView(chev, cl);
        bar.addView(row);
        bar.setOnClickListener(v -> { pressAnim(bar); click.onClick(v); });
    }

    private void buildPengaturanTab() {
        groupTitle("TEMPLATE TEMA");
        // Tema
        LinearLayout temaCard = card();
        sectionTitle(temaCard, Ui.IconView.SPARK, "Template Tema Siap Pakai");
        LinearLayout temaRow = new LinearLayout(this);
        temaRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] temaIds = {1, 2, 3, 4, 5};
        for (int id : temaIds) {
            Theme tt = Theme.of(id);
            boolean sel = store.getInt("tema", 1) == id;
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            // Pratinjau mini: header gradasi + kartu + aksen.
            LinearLayout mini = new LinearLayout(this);
            mini.setOrientation(LinearLayout.VERTICAL);
            mini.setBackground(rounded(tt.bg, 16, sel ? theme.accent : theme.stroke));
            if (sel) mini.setElevation(dp(4));
            LinearLayout miniHead = new LinearLayout(this);
            GradientDrawable mh = new GradientDrawable();
            mh.setColors(new int[]{tt.heroStart, tt.heroEnd});
            mh.setOrientation(GradientDrawable.Orientation.TL_BR);
            mh.setCornerRadii(new float[]{dp(16), dp(16), dp(16), dp(16), 0, 0, 0, 0});
            miniHead.setBackground(mh);
            mini.addView(miniHead, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(34)));
            LinearLayout miniCard = new LinearLayout(this);
            miniCard.setOrientation(LinearLayout.VERTICAL);
            miniCard.setBackground(rounded(tt.surface, 10, tt.stroke));
            LinearLayout.LayoutParams mclp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(30));
            mclp.setMargins(dp(8), dp(8), dp(8), dp(4));
            miniCard.setLayoutParams(mclp);
            mini.addView(miniCard);
            LinearLayout miniBtn = new LinearLayout(this);
            GradientDrawable mb = new GradientDrawable();
            mb.setColors(new int[]{tt.heroStart, tt.heroEnd});
            mb.setCornerRadius(dp(10));
            miniBtn.setBackground(mb);
            LinearLayout.LayoutParams mblp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(16));
            mblp.setMargins(dp(8), dp(2), dp(8), dp(10));
            miniBtn.setLayoutParams(mblp);
            mini.addView(miniBtn);
            col.addView(mini, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView nm = tv(id + " " + tt.name, 12, sel, theme.text);
            nm.setGravity(Gravity.CENTER);
            col.addView(nm);
            col.addView(chip(sel ? "Aktif" : "Pilih",
                    sel ? theme.accent : theme.chipBg,
                    sel ? 0xFF3A2E05 : theme.primary));
            col.setOnClickListener(v -> {
                pressAnim(col);
                store.putInt("tema", id);
                // Template siap pakai: header mengikuti template.
                store.putInt("header_gaya", id == 1 || id == 2 ? 0 : id == 5 ? 2 : 1);
                theme = Theme.of(id);
                buildShell();
                showTab(4);
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            clp.setMargins(dp(4), dp(4), dp(4), dp(4));
            col.setLayoutParams(clp);
            temaRow.addView(col);
        }
        temaCard.addView(temaRow);

        // Ukuran font, tepat di bawah pilihan tema.
        LinearLayout fontCard = card();
        sectionTitle(fontCard, Ui.IconView.EDIT, "Ukuran Font");
        String[] fontLabels = {"Ikut HP", "Kecil", "Sedang", "Besar"};
        int fontIdx = store.getInt("font_ukuran", 0);
        LinearLayout fontRow = new LinearLayout(this);
        fontRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < fontLabels.length; i++) {
            final int fi = i;
            boolean sel = fontIdx == i;
            TextView fc = tv(fontLabels[i], 13, true, sel ? theme.onPrimary : theme.primary);
            fc.setGravity(Gravity.CENTER);
            fc.setPadding(dp(8), dp(9), dp(8), dp(9));
            fc.setBackground(ripple(rounded(sel ? theme.primary : theme.surface, 20,
                    sel ? 0 : theme.stroke), 0x33000000));
            fc.setOnClickListener(v -> {
                store.putInt("font_ukuran", fi);
                fontScale = fontScaleOf(fi);
                buildShell();
                showTab(4);
            });
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            flp.setMargins(dp(3), dp(2), dp(3), dp(8));
            fc.setLayoutParams(flp);
            fontRow.addView(fc);
        }
        fontCard.addView(fontRow);
        SeekBar fontBar = new SeekBar(this);
        fontBar.setMax(3);
        fontBar.setProgress(fontIdx);
        fontBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int prog, boolean fromUser) {}
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {
                store.putInt("font_ukuran", bar.getProgress());
                fontScale = fontScaleOf(bar.getProgress());
                buildShell();
                showTab(4);
            }
        });
        fontCard.addView(fontBar);
        TextView contoh = tv("Contoh tulisan pengingat sholat", 15, false, theme.text);
        contoh.setBackground(rounded(theme.soft, 14, theme.stroke));
        contoh.setPadding(dp(14), dp(11), dp(14), dp(11));
        fontCard.addView(contoh);

        groupTitle("PENGATURAN TAMPILAN");
        LinearLayout tampilan = card();
        sectionTitle(tampilan, Ui.IconView.SPARK, "Tampilan");
        tampilan.addView(tv("Chip Berikutnya (pengaturan khusus di bawah template, "
                + "bisa dikombinasikan dengan tema apa pun)", 14, true, theme.text));
        String[] chipLabels = {"Chip emas", "Chip hijau", "Tanpa chip"};
        RadioGroup chipGroup = new RadioGroup(this);
        for (int i = 0; i < chipLabels.length; i++) {
            final int ci = i;
            RadioButton rb = new RadioButton(this);
            rb.setText(chipLabels[i]); rb.setTextColor(theme.text); rb.setTextSize(fs(14));
            rb.setChecked(store.getInt("chip_berikutnya", 0) == i);
            rb.setOnClickListener(v -> store.putInt("chip_berikutnya", ci));
            chipGroup.addView(rb);
        }
        tampilan.addView(chipGroup);
        tampilan.addView(tv("Gaya header (variasi template)", 14, true, theme.text));
        String[] headerLabels = {"Gradien", "Solid", "Minimalis"};
        RadioGroup headerGroup = new RadioGroup(this);
        for (int i = 0; i < headerLabels.length; i++) {
            final int hi = i;
            RadioButton rb = new RadioButton(this);
            rb.setText(headerLabels[i]); rb.setTextColor(theme.text); rb.setTextSize(fs(14));
            rb.setChecked(store.getInt("header_gaya", 0) == i);
            rb.setOnClickListener(v -> {
                store.putInt("header_gaya", hi);
                buildShell(); showTab(4);
            });
            headerGroup.addView(rb);
        }
        tampilan.addView(headerGroup);
        switchRow(tampilan, "Tampilkan ikon Asisten melayang",
                store.getBool("asisten_tampil", true), on -> {
                    store.putBool("asisten_tampil", on);
                    if (asistenFab != null) asistenFab.setVisibility(
                            on && currentTab != 4 ? View.VISIBLE : View.GONE);
                });
        tampilan.addView(tv("Ukuran ikon Asisten (bar seret)", 14, true, theme.text));
        TextView asistenSizeLabel = tv("Ukuran: " + store.getInt("asisten_ukuran", 56),
                13, false, theme.muted);
        tampilan.addView(asistenSizeLabel);
        SeekBar asistenBar = new SeekBar(this);
        asistenBar.setMax(48);
        asistenBar.setProgress(store.getInt("asisten_ukuran", 56) - 40);
        asistenBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                asistenSizeLabel.setText("Ukuran: " + (p + 40));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {
                store.putInt("asisten_ukuran", s.getProgress() + 40);
                buildShell(); showTab(4);
            }
        });
        tampilan.addView(asistenBar);
        tampilan.addView(tv("Ikon mic bisa digeser ke mana-mana dan "
                + "disembunyikan dengan geser ke tepi samping. "
                + "Tidak tampil di Pengaturan.", 12, false, theme.muted));

        groupTitle("SUARA");
        // Bunyi pesan saja
        LinearLayout bunyi = card();
        sectionTitle(bunyi, Ui.IconView.SOUND, "Bunyi Pesan Saja");
        String mode = store.get("bunyi_pesan", "nada");
        RadioGroup bunyiGroup = new RadioGroup(this);
        String[][] modes = {
                {"nada", "Nada dering Android"},
                {"file", "File suara sendiri"},
                {"teks", "Suara dari teks"},
                {"getar", "Getar saja"},
                {"senyap", "Senyap"},
        };
        for (String[] m : modes) {
            RadioButton rb = new RadioButton(this);
            rb.setText(m[1]);
            rb.setTextColor(theme.text);
            rb.setTextSize(fs(14));
            rb.setButtonTintList(new ColorStateList(
                    new int[][]{{android.R.attr.state_checked}, {}},
                    new int[]{theme.primary, theme.muted}));
            rb.setChecked(mode.equals(m[0]));
            rb.setOnClickListener(v -> store.put("bunyi_pesan", m[0]));
            bunyiGroup.addView(rb);
        }
        bunyi.addView(bunyiGroup);
        bunyi.addView(btn("Pilih nada dari HP", v -> {
            Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE,
                    RingtoneManager.TYPE_NOTIFICATION);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Pilih nada notifikasi");
            startActivityForResult(intent, 100);
        }));
        bunyi.addView(btn("Pilih file suara sendiri", v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("audio/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(intent, 101);
        }));
        bunyi.addView(tv("Kata-kata yang dibacakan untuk suara dari teks", 14, false, theme.text));
        EditText teksIn = input("Ada pesan", store.get("bunyi_teks", "Ada pesan"), false);
        bunyi.addView(teksIn);
        bunyi.addView(btn("Simpan kata-kata", v -> {
            String t = teksIn.getText().toString().trim();
            store.put("bunyi_teks", t.isEmpty() ? "Ada pesan" : t);
            toast("Kata-kata tersimpan.");
        }));
        switchRow(bunyi, "Getar saat alarm", store.getBool("getar", true),
                on -> store.putBool("getar", on));
        bunyi.addView(tv("Kecepatan bicara suara", 14, false, theme.text));
        SeekBar rate = new SeekBar(this);
        rate.setMax(100);
        rate.setProgress(store.getInt("tts_rate", 100) - 50);
        rate.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                store.putInt("tts_rate", p + 50);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {
                speak(store.get("bunyi_teks", "Ada pesan"));
            }
        });
        bunyi.addView(rate);
        bunyi.addView(tv("Suara aktif memakai TTS bawaan Android. "
                + "Model suara Supertonic-3 bisa diunduh di Model Suara di bawah.",
                13, false, theme.muted));

        // Pengingat sholat lokal (dasar cukup lokal, server opsional).
        LinearLayout lokal = card();
        sectionTitle(lokal, Ui.IconView.BELL_RING, "Pengingat Sholat Lokal");
        switchRow(lokal, "Aktifkan pengingat lokal -30/-20/-10/-5 menit",
                store.getBool("pengingat_lokal", true), on -> {
                    store.putBool("pengingat_lokal", on);
                    Scheduler.schedulePrayer(this, store);
                });
        lokal.addView(tv("Berjalan langsung di HP dari jadwal + kalibrasi, "
                + "tetap bunyi walau server mati. Matikan sakelar ini bila "
                + "server juga mengirim pengingat supaya tidak dobel.",
                13, false, theme.muted));
        switchRow(lokal, "Alarm azan pas waktu sholat tiba",
                store.getBool("alarm_azan", true), on -> {
                    store.putBool("alarm_azan", on);
                    Scheduler.schedulePrayer(this, store);
                });
        lokal.addView(tv("Anti dobel: bila server juga mengirim pengingat, "
                + "matikan pengingat lokal di atas agar tidak berbunyi dua kali. "
                + "Dasar aplikasi cukup lokal, server hanya tambahan opsional.",
                12, false, theme.muted));
        switchRow(lokal, "Ulangi alarm -5 menit sampai sudah dibaca",
                store.getBool("ulang_sholat", false),
                on -> store.putBool("ulang_sholat", on));
        lokal.addView(tv("Jeda pengulangan (detik)", 13, false, theme.text));
        EditText ulangSec = input("30",
                String.valueOf(store.getInt("ulang_sholat_detik", 30)), true);
        lokal.addView(ulangSec);
        lokal.addView(tv("Batas maksimum pengulangan", 13, false, theme.text));
        EditText ulangMax = input("10",
                String.valueOf(store.getInt("ulang_sholat_maks", 10)), true);
        lokal.addView(ulangMax);
        lokal.addView(btn("Simpan pengulangan alarm", v -> {
            store.putInt("ulang_sholat_detik",
                    Math.max(5, parseInt(ulangSec.getText().toString(), 30)));
            store.putInt("ulang_sholat_maks",
                    Math.max(0, parseInt(ulangMax.getText().toString(), 10)));
            toast("Pengulangan alarm sholat tersimpan.");
        }));

        settingsBar(Ui.IconView.SOUND, "Model Suara",
                voiceModelFile().exists()
                        ? "Supertonic-3 terunduh \u2022 suara " + store.getInt("suara_pilihan", 5)
                        : "Unduh Supertonic-3 \u00b1128 MB, mesin sudah tertanam",
                voiceModelFile().exists() ? "Siap" : "Baru",
                v -> { voiceOpen = true; showTab(4); });
        settingsBar(Ui.IconView.BELL, "Pemeriksaan Kesehatan",
                "Izin notifikasi, alarm tepat waktu, baterai, Jangan Ganggu",
                null, v -> { healthOpen = true; showTab(4); });
        settingsBar(Ui.IconView.SPARK, "Panduan Awal",
                "Buka lagi panduan tiga layar", null,
                v -> showOnboarding(0));

        groupTitle("SERVER, AI, DAN LAINNYA");
        // Sambungan Server: bar klik seperti bar Pengaturan AI,
        // diklik membuka antarmuka kata sandi terkunci.
        LinearLayout serverBar = card();
        serverBar.setBackground(ripple(rounded(theme.surface, 20, theme.stroke),
                0x22000000));
        LinearLayout sbRow = new LinearLayout(this);
        sbRow.setOrientation(LinearLayout.HORIZONTAL);
        sbRow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout sbBadge = new FrameLayout(this);
        GradientDrawable sbBd = new GradientDrawable();
        sbBd.setShape(GradientDrawable.OVAL);
        sbBd.setColor(theme.chipBg);
        sbBadge.setBackground(sbBd);
        Ui.IconView sbIcon = new Ui.IconView(this, Ui.IconView.SERVER, theme.primary);
        FrameLayout.LayoutParams sbil = new FrameLayout.LayoutParams(dp(19), dp(19));
        sbil.gravity = Gravity.CENTER;
        sbBadge.addView(sbIcon, sbil);
        sbRow.addView(sbBadge, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout sbCol = new LinearLayout(this);
        sbCol.setOrientation(LinearLayout.VERTICAL);
        sbCol.setPadding(dp(12), 0, 0, 0);
        sbCol.addView(tv("Sambungan Server", 16, true, theme.text));
        boolean hasAddr = !store.get("server_alamat", "").isEmpty();
        sbCol.addView(tv(hasAddr
                ? "Opsional \u2022 terkonfigurasi \u2022 terkunci kata sandi"
                : "Opsional, APK cukup lokal \u2022 ketuk untuk menambah server",
                12, false, theme.muted));
        sbRow.addView(sbCol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sbRow.addView(chip(hasAddr ? "Offline" : "Baru", 0xFFF6E7C8, 0xFF8A6D1F));
        Ui.IconView sbChev = new Ui.IconView(this, Ui.IconView.CHEVRON, theme.muted);
        LinearLayout.LayoutParams sbcl = new LinearLayout.LayoutParams(dp(20), dp(20));
        sbcl.setMargins(dp(6), 0, 0, 0);
        sbRow.addView(sbChev, sbcl);
        serverBar.addView(sbRow);
        serverBar.setOnClickListener(v -> {
            pressAnim(serverBar);
            serverSettingsOpen = true;
            serverUnlocked = false;
            showTab(4);
        });

        // Pengaturan AI terpisah di tab Pesan (ikon gear).
        LinearLayout aiPointer = card();
        sectionTitle(aiPointer, Ui.IconView.SPARK, "Pengaturan AI");
        aiPointer.addView(tv("Provider AI, routing, dan perilaku AI diatur "
                + "di layar Pengaturan Khusus AI pada tab Pesan, terpisah "
                + "dari sambungan server di atas.", 13, false, theme.muted));
        aiPointer.setOnClickListener(v -> { aiSettingsOpen = true; showTab(2); });
        aiPointer.addView(btn("Buka Pengaturan AI", v -> {
            aiSettingsOpen = true;
            showTab(2);
        }));

        // Sinkronisasi GPS
        LinearLayout gps = card();
        sectionTitle(gps, Ui.IconView.CLOCK, "Sinkronisasi Waktu GPS");
        long offset = store.getLong("gps_offset_ms", Long.MIN_VALUE);
        gps.addView(tv(offset == Long.MIN_VALUE
                ? "Belum pernah sinkron."
                : "Selisih jam HP vs GPS: " + (offset / 1000) + " detik",
                14, false, theme.text));
        gps.addView(tv("Izin lokasi hanya dipakai membaca waktu satelit, "
                + "posisi tidak dikirim ke mana pun.", 13, false, theme.muted));
        gps.addView(btn("Sinkronkan sekarang", v -> syncGps()));
    }


    // ---------- Panduan awal (3 layar, tanpa login) ----------

    private void showOnboarding(int page) {
        String[][] pages = {
            {"Selamat datang di Pengingat Sholat",
             "Aplikasi langsung terbuka tanpa login. Jadwal sholat "
             + "Tanjungpandan tampil di Dashboard beserta hitung mundur "
             + "sholat berikutnya."},
            {"Pengingat berjalan di HP",
             "Pengingat lokal -30, -20, -10 menit berisi motivasi dan "
             + "hadits terverifikasi, alarm -5 menit dibacakan. Alarm "
             + "tambahan bisa ditambah terus di layar Alarm."},
            {"Atur izin supaya tepat waktu",
             "Izinkan notifikasi dan alarm tepat waktu, lalu bebaskan "
             + "aplikasi dari batasan baterai. Periksa semuanya di "
             + "Pengaturan, Pemeriksaan Kesehatan."},
        };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(18), dp(22), dp(8));
        Ui.EmptyView illo = new Ui.EmptyView(this, theme);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(170), dp(170));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        box.addView(illo, ilp);
        TextView t = tv(pages[page][0], 19, true, theme.text);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        TextView d = tv(pages[page][1], 14, false, theme.muted);
        d.setGravity(Gravity.CENTER);
        box.addView(d);
        TextView dots = tv(page == 0 ? "\u25cf \u25cb \u25cb"
                : page == 1 ? "\u25cb \u25cf \u25cb" : "\u25cb \u25cb \u25cf",
                14, true, theme.accent);
        dots.setGravity(Gravity.CENTER);
        box.addView(dots);
        AlertDialog dlg = new AlertDialog.Builder(this).setView(box).create();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button skip = btnSecondary("Lewati", null);
        Button next = btn(page == 2 ? "Mulai" : "Berikutnya", null);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMargins(0, dp(6), dp(6), dp(6));
        skip.setLayoutParams(lp1);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.setMargins(dp(6), dp(6), 0, dp(6));
        next.setLayoutParams(lp2);
        skip.setOnClickListener(v -> {
            store.putBool("panduan_selesai", true);
            dlg.dismiss();
        });
        next.setOnClickListener(v -> {
            dlg.dismiss();
            if (page < 2) showOnboarding(page + 1);
            else store.putBool("panduan_selesai", true);
        });
        row.addView(skip);
        row.addView(next);
        box.addView(row);
        dlg.setCanceledOnTouchOutside(false);
        dlg.show();
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(
                    rounded(theme.surface, 24, theme.stroke));
        }
    }

    // ---------- Pemeriksaan Kesehatan ----------

    private void healthRow(LinearLayout parent, String title, String desc,
                           boolean ok, String fixText, Runnable fix) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(rounded(theme.soft, 16, 0));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(tv(title, 15, true, theme.text));
        col.addView(tv(desc, 12, false, theme.muted));
        row.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(chip(ok ? "Baik" : "Perlu izin",
                ok ? theme.chipBg : 0xFFFBE3E3,
                ok ? theme.primary : 0xFFB03A2E));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        row.setLayoutParams(lp);
        parent.addView(row);
        if (!ok && fix != null) {
            parent.addView(btn(fixText, v -> fix.run()));
        }
    }

    private void buildHealthTab() {
        content.addView(btnSecondary("\u2190 Kembali ke Pengaturan", v -> {
            healthOpen = false;
            showTab(4);
        }));
        LinearLayout c = card();
        sectionTitle(c, Ui.IconView.BELL, "Kesiapan Alarm");
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean notifOk = nm != null && nm.areNotificationsEnabled()
                && (Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED);
        healthRow(c, "Izin notifikasi",
                "Supaya pengingat tampil di layar", notifOk,
                "Perbaiki izin notifikasi", () -> {
                    if (Build.VERSION.SDK_INT >= 33
                            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{
                                Manifest.permission.POST_NOTIFICATIONS}, 10);
                    } else {
                        Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                        i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                        startActivity(i);
                    }
                });
        healthRow(c, "Alarm tepat waktu",
                "Supaya alarm tidak terlambat berbunyi", Scheduler.canExact(this),
                "Perbaiki izin alarm tepat waktu", () -> {
                    if (Build.VERSION.SDK_INT >= 31) {
                        startActivity(new Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + getPackageName())));
                    }
                });
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean batteryOk = pm != null
                && pm.isIgnoringBatteryOptimizations(getPackageName());
        healthRow(c, "Baterai tanpa batasan",
                "Supaya sistem tidak membunuh alarm di latar", batteryOk,
                "Bebaskan dari batasan baterai", () -> {
                    try {
                        startActivity(new Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) {
                        startActivity(new Intent(
                                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    }
                });
        boolean dndOk = nm != null && nm.isNotificationPolicyAccessGranted();
        healthRow(c, "Izin Jangan Ganggu",
                "Untuk mode senyap otomatis saat sholat", dndOk,
                "Perbaiki izin Jangan Ganggu", () ->
                        startActivity(new Intent(
                                Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)));
        c.addView(tv("Setelah mengubah izin di pengaturan Android, "
                + "kembali ke layar ini untuk melihat status terbaru.",
                12, false, theme.muted));
        c.addView(btnSecondary("Periksa lagi", v -> showTab(4)));
    }

    // ---------- Model Suara Supertonic-3 unduhan ----------

    private java.io.File voiceModelFile() {
        return new java.io.File(new java.io.File(getFilesDir(), "voice"),
                "supertonic-3.tar.bz2");
    }

    private void buildVoiceTab() {
        content.addView(btnSecondary("\u2190 Kembali ke Pengaturan", v -> {
            voiceOpen = false;
            showTab(4);
        }));
        LinearLayout c = card();
        sectionTitle(c, Ui.IconView.SOUND, "Supertonic-3");
        java.io.File f = voiceModelFile();
        voiceStatus = tv((f.exists()
                ? "Model terunduh: " + (f.length() / 1048576) + " MB di penyimpanan internal. "
                : "Model belum diunduh. Ukuran unduhan \u00b1128 MB dari rilis "
                  + "sherpa-onnx di GitHub, sekali unduh lalu tersimpan offline. ")
                + VoiceEngine.statusText(this),
                13, false, theme.muted);
        c.addView(voiceStatus);
        voiceProgress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        voiceProgress.setMax(100);
        voiceProgress.setProgress(0);
        voiceProgress.setVisibility(voiceDownloading ? View.VISIBLE : View.GONE);
        c.addView(voiceProgress);
        c.addView(btn(voiceDownloading ? "Mengunduh... ketuk untuk batal"
                : f.exists() ? "Unduh ulang model" : "Unduh model Supertonic-3", v -> {
            if (voiceDownloading) voiceCancel = true;
            else downloadVoiceModel();
        }));
        if (f.exists() && !VoiceEngine.modelExtracted(this)) {
            c.addView(btn("Ekstrak dan nyalakan mesin suara", v -> extractVoiceModel()));
        }
        if (f.exists() || VoiceEngine.modelExtracted(this)) {
            c.addView(btnSecondary("Hapus model dari HP", v -> {
                VoiceEngine.deleteModel(this);
                toast("Model suara dihapus.");
                showTab(4);
            }));
        }
        c.addView(tv("Pilih suara 1-10, nomornya sama seperti contoh suara "
                + "kemarin. Bawaan suara 5. Ketuk nomor lalu uji suaranya.",
                13, false, theme.text));
        int sel = store.getInt("suara_pilihan", 5);
        for (int base = 1; base <= 10; base += 5) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int n = base; n < base + 5; n++) {
                final int num = n;
                boolean on = sel == num;
                TextView b = tv(String.valueOf(num), 15, true,
                        on ? theme.onPrimary : theme.primary);
                b.setGravity(Gravity.CENTER);
                b.setPadding(dp(8), dp(10), dp(8), dp(10));
                b.setBackground(ripple(rounded(on ? theme.primary : theme.surface, 16,
                        on ? 0 : theme.stroke), 0x33000000));
                b.setOnClickListener(v -> {
                    store.putInt("suara_pilihan", num);
                    showTab(4);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(3), dp(4), dp(3), dp(4));
                b.setLayoutParams(lp);
                row.addView(b);
            }
            c.addView(row);
        }
        c.addView(btn("Uji suara " + sel, v -> speak(
                "Lima menit lagi Maghrib. Segerakan sholat, jangan sampai terlewat.")));
        c.addView(tv("Mesin sherpa-onnx sudah tertanam di APK ini. Bila model "
                + "siap, uji suara, alarm, dan pengingat sholat memakai suara "
                + "Supertonic-3 offline. TTS bawaan Android hanya cadangan "
                + "bila model belum ada atau mesin gagal."
                + (VoiceEngine.lastError().isEmpty() ? ""
                        : " Galat terakhir: " + VoiceEngine.lastError()),
                12, false, theme.muted));
    }

    private void extractVoiceModel() {
        if (voiceProgress != null) voiceProgress.setVisibility(View.VISIBLE);
        io.execute(() -> {
            boolean ok = VoiceEngine.ensureEngine(this, (text, pct) ->
                    handler.post(() -> {
                        if (voiceProgress != null) voiceProgress.setProgress(pct);
                        if (voiceStatus != null) voiceStatus.setText(text);
                    }));
            handler.post(() -> {
                toast(ok ? "Mesin suara siap. Uji suara sekarang berbunyi Supertonic."
                        : "Mesin suara belum siap: " + VoiceEngine.lastError());
                if (voiceOpen) showTab(4);
            });
        });
    }

    private void downloadVoiceModel() {
        voiceDownloading = true;
        voiceCancel = false;
        showTab(4);
        io.execute(() -> {
            java.io.File dir = new java.io.File(getFilesDir(), "voice");
            dir.mkdirs();
            java.io.File part = new java.io.File(dir, "supertonic-3.tar.bz2.part");
            String url = "https://github.com/k2-fsa/sherpa-onnx/releases/download/"
                    + "tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2";
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(30000);
                conn.setInstanceFollowRedirects(true);
                long total = conn.getContentLengthLong();
                long done = 0;
                try (java.io.InputStream in = conn.getInputStream();
                     java.io.FileOutputStream out = new java.io.FileOutputStream(part)) {
                    byte[] buf = new byte[65536];
                    int len;
                    while ((len = in.read(buf)) > 0) {
                        if (voiceCancel) throw new java.io.IOException("dibatalkan");
                        out.write(buf, 0, len);
                        done += len;
                        final long d = done;
                        if (total > 0 && d % (4 * 1048576) < 65536) {
                            handler.post(() -> {
                                if (voiceProgress != null) {
                                    voiceProgress.setProgress((int) (d * 100 / total));
                                }
                                if (voiceStatus != null) {
                                    voiceStatus.setText("Mengunduh model: "
                                            + (d / 1048576) + " dari "
                                            + (total / 1048576) + " MB");
                                }
                            });
                        }
                    }
                }
                java.io.File dest = voiceModelFile();
                if (dest.exists()) dest.delete();
                if (!part.renameTo(dest)) throw new java.io.IOException("gagal menyimpan");
                voiceDownloading = false;
                handler.post(() -> {
                    toast("Model Supertonic-3 selesai diunduh, mengekstrak...");
                    if (voiceOpen) showTab(4);
                    extractVoiceModel();
                });
            } catch (Exception e) {
                part.delete();
                voiceDownloading = false;
                handler.post(() -> {
                    toast("Unduhan model gagal/dibatalkan: " + e.getMessage());
                    if (voiceOpen) showTab(4);
                });
            }
        });
    }

    /** Layar Sambungan Server: terkunci kata sandi seperti 9RouterX. */
    private void buildServerTab() {
        content.addView(btnSecondary("\u2190 Kembali ke Pengaturan", v -> {
            serverSettingsOpen = false;
            serverUnlocked = false;
            showTab(4);
        }));
        String lockEnc = store.get("server_lock_enc", "");
        if (!serverUnlocked) {
            // Kartu akses terkunci gradasi zamrud + emas.
            LinearLayout lock = new LinearLayout(this);
            lock.setOrientation(LinearLayout.VERTICAL);
            lock.setGravity(Gravity.CENTER_HORIZONTAL);
            GradientDrawable lockBg = new GradientDrawable();
            lockBg.setColors(new int[]{theme.heroStart, theme.heroEnd});
            lockBg.setOrientation(GradientDrawable.Orientation.TL_BR);
            lockBg.setCornerRadius(dp(24));
            lock.setBackground(lockBg);
            lock.setElevation(dp(5));
            lock.setPadding(dp(20), dp(22), dp(20), dp(20));
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.setMargins(0, dp(6), 0, dp(6));
            lock.setLayoutParams(llp);
            FrameLayout lockBadge = new FrameLayout(this);
            GradientDrawable lb = new GradientDrawable();
            lb.setShape(GradientDrawable.OVAL);
            lb.setColor(0x33FFFFFF);
            lb.setStroke(dp(1), theme.accent);
            lockBadge.setBackground(lb);
            Ui.IconView lockIcon = new Ui.IconView(this, Ui.IconView.LOCK, theme.accent);
            FrameLayout.LayoutParams lil = new FrameLayout.LayoutParams(dp(30), dp(30));
            lil.gravity = Gravity.CENTER;
            lockBadge.addView(lockIcon, lil);
            lock.addView(lockBadge, new LinearLayout.LayoutParams(dp(62), dp(62)));
            boolean firstTime = lockEnc.isEmpty();
            TextView lt = tv(firstTime ? "Buat Kata Sandi Kunci" : "Akses Terkunci",
                    19, true, theme.heroText);
            lt.setGravity(Gravity.CENTER);
            lock.addView(lt);
            TextView ld = tv(firstTime
                    ? "Buat kata sandi untuk melindungi pengaturan sambungan "
                            + "server. Kata sandi ini hanya untuk kunci layar ini."
                    : "Masukkan kata sandi untuk membuka pengaturan sambungan server.",
                    13, false, theme.heroMuted);
            ld.setGravity(Gravity.CENTER);
            lock.addView(ld);
            EditText lockIn = input(firstTime ? "Kata sandi baru" : "Kata sandi", "", false);
            lockIn.setInputType(InputType.TYPE_CLASS_TEXT
                    | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            lock.addView(lockIn);
            EditText lockIn2 = null;
            if (firstTime) {
                lockIn2 = input("Ulangi kata sandi baru", "", false);
                lockIn2.setInputType(InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                lock.addView(lockIn2);
            }
            final EditText confirmIn = lockIn2;
            Button open = new Button(this);
            open.setText(firstTime ? "Simpan & Buka" : "Buka Kunci");
            open.setAllCaps(false);
            open.setTextSize(fs(15));
            open.setTypeface(Typeface.DEFAULT_BOLD);
            open.setTextColor(0xFF3A2E05);
            open.setBackground(ripple(rounded(theme.accent, 16, 0), 0x44FFFFFF));
            open.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            olp.setMargins(0, dp(8), 0, dp(4));
            open.setLayoutParams(olp);
            open.setOnClickListener(v -> {
                pressAnim(open);
                String pw = lockIn.getText().toString();
                if (firstTime) {
                    if (pw.length() < 4) {
                        toast("Kata sandi minimal 4 karakter.");
                        return;
                    }
                    if (!pw.equals(confirmIn.getText().toString())) {
                        toast("Kata sandi ulangan tidak sama.");
                        return;
                    }
                    store.put("server_lock_enc",
                            Crypto.encrypt(Crypto.hashPassword(pw)));
                    serverUnlocked = true;
                    toast("Kata sandi kunci tersimpan.");
                    showTab(4);
                } else {
                    String storedHash = Crypto.decrypt(lockEnc);
                    if (Crypto.verifyPassword(pw, storedHash)) {
                        serverUnlocked = true;
                        showTab(4);
                    } else {
                        lock.animate().translationX(dp(8)).setDuration(60)
                                .withEndAction(() -> lock.animate().translationX(-dp(8))
                                        .setDuration(60)
                                        .withEndAction(() -> lock.animate()
                                                .translationX(0).setDuration(60)
                                                .start()).start()).start();
                        toast("Kata sandi salah.");
                    }
                }
            });
            lock.addView(open);
            TextView note = tv("Kata sandi disimpan sebagai hash terenkripsi "
                    + "di HP dan tidak pernah ditampilkan.",
                    11, false, theme.heroMuted);
            note.setGravity(Gravity.CENTER);
            lock.addView(note);
            content.addView(lock);
            return;
        }

        // Terbuka: status + kolom sambungan.
        LinearLayout status = card();
        LinearLayout stRow = new LinearLayout(this);
        stRow.setOrientation(LinearLayout.HORIZONTAL);
        stRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout stCol = new LinearLayout(this);
        stCol.setOrientation(LinearLayout.VERTICAL);
        boolean hasAddr = !store.get("server_alamat", "").isEmpty();
        stCol.addView(tv(hasAddr ? "Sambungan terkonfigurasi" : "Belum terhubung",
                15, true, theme.text));
        stCol.addView(tv("Isi detail server untuk sinkronisasi",
                12, false, theme.muted));
        stRow.addView(stCol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        stRow.addView(chip(hasAddr ? "Offline" : "Baru", 0xFFF6E7C8, 0xFF8A6D1F));
        status.addView(stRow);

        LinearLayout server = card();
        sectionTitle(server, Ui.IconView.SERVER, "Detail Sambungan");
        server.addView(tv("Alamat server", 14, false, theme.text));
        EditText addrIn = input("https://contoh.server", store.get("server_alamat", ""), false);
        server.addView(addrIn);
        server.addView(tv("ID perangkat", 14, false, theme.text));
        EditText devIn = input("ID perangkat ini", store.get("server_id", ""), false);
        server.addView(devIn);
        server.addView(tv("Login (nama pengguna)", 14, false, theme.text));
        EditText loginIn = input("Nama pengguna server", store.get("server_login", ""), false);
        loginIn.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        server.addView(loginIn);
        server.addView(tv("Kata sandi (disimpan terenkripsi di HP)", 14, false, theme.text));
        boolean hasPass = !store.get("server_sandi_enc", "").isEmpty();
        EditText passIn = input(hasPass
                ? "Sudah tersimpan, isi untuk mengganti"
                : "Kata sandi server", "", false);
        passIn.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout passRow = new LinearLayout(this);
        passRow.setOrientation(LinearLayout.HORIZONTAL);
        passRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams passLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        passIn.setLayoutParams(passLp);
        passRow.addView(passIn);
        Ui.IconView eye = new Ui.IconView(this, Ui.IconView.EYE, theme.muted);
        eye.setContentDescription("Lihat atau sembunyikan kata sandi");
        LinearLayout.LayoutParams eyeLp = new LinearLayout.LayoutParams(dp(44), dp(44));
        eyeLp.setMargins(dp(6), 0, 0, dp(4));
        eye.setLayoutParams(eyeLp);
        eye.setBackground(ripple(rounded(theme.soft, 14, theme.stroke), 0x22000000));
        final boolean[] passVisible = {false};
        eye.setOnClickListener(v -> {
            passVisible[0] = !passVisible[0];
            eye.setKind(passVisible[0] ? Ui.IconView.EYE_OFF : Ui.IconView.EYE);
            int sel = passIn.getSelectionEnd();
            passIn.setInputType(InputType.TYPE_CLASS_TEXT | (passVisible[0]
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            if (sel >= 0) passIn.setSelection(Math.min(sel, passIn.getText().length()));
        });
        passRow.addView(eye);
        server.addView(passRow);
        server.addView(tv(hasPass
                ? "Kata sandi sudah tersimpan dan tidak ditampilkan kembali."
                : "Kata sandi belum tersimpan.",
                13, false, theme.muted));
        server.addView(tv("Kunci enkripsi (disimpan terenkripsi di HP)", 14, false, theme.text));
        EditText keyIn = input("Tempel kunci enkripsi", "", false);
        keyIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        server.addView(keyIn);
        boolean hasKey = !store.get("server_kunci_enc", "").isEmpty();
        server.addView(tv(hasKey ? "Kunci sudah tersimpan." : "Kunci belum tersimpan.",
                13, false, theme.muted));
        server.addView(btn("Simpan sambungan", v -> {
            store.put("server_alamat", addrIn.getText().toString().trim());
            store.put("server_id", devIn.getText().toString().trim());
            store.put("server_login", loginIn.getText().toString().trim());
            String pw = passIn.getText().toString();
            if (!pw.isEmpty()) store.put("server_sandi_enc", Crypto.encrypt(pw));
            String k = keyIn.getText().toString().trim();
            if (!k.isEmpty()) store.put("server_kunci_enc", Crypto.encrypt(k));
            toast("Sambungan tersimpan.");
            showTab(4);
        }));
        server.addView(btn("Uji sambungan", v -> {
            String pw = passIn.getText().toString();
            if (pw.isEmpty()) pw = Crypto.decrypt(store.get("server_sandi_enc", ""));
            testServer(addrIn.getText().toString().trim(),
                    loginIn.getText().toString().trim(), pw);
        }));
        // Ganti kata sandi kunci + kunci lagi.
        LinearLayout lockMgmt = card();
        sectionTitle(lockMgmt, Ui.IconView.LOCK, "Kata Sandi Kunci");
        EditText newLock = input("Kata sandi kunci baru", "", false);
        newLock.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        lockMgmt.addView(newLock);
        lockMgmt.addView(btnSecondary("Ganti kata sandi kunci", v -> {
            String pw = newLock.getText().toString();
            if (pw.length() < 4) {
                toast("Kata sandi minimal 4 karakter.");
                return;
            }
            store.put("server_lock_enc", Crypto.encrypt(Crypto.hashPassword(pw)));
            toast("Kata sandi kunci diganti.");
            showTab(4);
        }));
        lockMgmt.addView(btn("Kunci lagi", v -> {
            serverUnlocked = false;
            showTab(4);
        }));
    }

    private void testServer(String address, String login, String password) {
        if (address.isEmpty()) {
            toast("Isi alamat server dulu.");
            return;
        }
        boolean useAuth = !login.isEmpty() && !password.isEmpty();
        toast("Menguji sambungan...");
        io.execute(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(address).openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                if (useAuth) {
                    String basic = Base64.encodeToString(
                            (login + ":" + password).getBytes(StandardCharsets.UTF_8),
                            Base64.NO_WRAP);
                    conn.setRequestProperty("Authorization", "Basic " + basic);
                }
                int code = conn.getResponseCode();
                runOnUiThread(() -> toast("Server menjawab HTTP " + code
                        + (useAuth ? " (dengan login)." : ".")));
            } catch (Exception e) {
                runOnUiThread(() -> toast("Sambungan gagal: " + e.getMessage()));
            }
        });
    }

    private void showProviderDialog(int catalogIdx) {
        final String[] preset = catalogIdx >= 0 && catalogIdx < Catalog.PROVIDERS.length
                ? Catalog.PROVIDERS[catalogIdx] : null;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(8));
        if (preset != null) {
            form.addView(tv(preset[0] + " \\u2014 Gratis", 16, true, theme.text));
            form.addView(tv(preset[4], 12, false, theme.muted));
        }
        final String[] type = {"openai"};
        RadioGroup types = new RadioGroup(this);
        RadioButton openai = new RadioButton(this);
        openai.setText("OpenAI Compatible");
        openai.setChecked(true);
        RadioButton anthropic = new RadioButton(this);
        anthropic.setText("Anthropic Compatible");
        types.addView(openai);
        types.addView(anthropic);
        form.addView(types);
        EditText nameIn = input("Nama provider", preset != null ? preset[0] : "", false);
        EditText prefixIn = input("Awalan", preset != null ? preset[1] : "", false);
        EditText urlIn = input("URL dasar, mis. https://api.openai.com/v1",
                preset != null ? preset[2] : "", false);
        EditText accountIn = input("Account ID (Cloudflare)", "", false);
        boolean needAccount = preset != null && "key+account".equals(preset[3]);
        boolean noKey = preset != null && "none".equals(preset[3]);
        EditText keyIn = input(noKey ? "Tidak butuh API key" : "Kunci API", "", false);
        keyIn.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        if (noKey) keyIn.setEnabled(false);
        EditText modelIn = input("Model ID",
                preset != null && preset.length > 5 ? preset[5] : "", false);
        form.addView(tv("Nama", 14, true, theme.text)); form.addView(nameIn);
        form.addView(tv("Awalan", 14, true, theme.text)); form.addView(prefixIn);
        form.addView(tv("URL dasar", 14, true, theme.text)); form.addView(urlIn);
        if (needAccount) {
            form.addView(tv("Account ID", 14, true, theme.text)); form.addView(accountIn);
        }
        form.addView(tv(noKey ? "Kunci API (tidak diperlukan)" : "Kunci API",
                14, true, theme.text)); form.addView(keyIn);
        form.addView(tv("Model ID", 14, true, theme.text)); form.addView(modelIn);

        // Model gratis terlihat di bawah form, bisa dicari, sesuai tipe.
        form.addView(tv("Model gratis (ketuk untuk memilih)", 14, true, theme.text));
        EditText searchIn = input("Cari model gratis...", "", false);
        form.addView(searchIn);
        LinearLayout modelList = new LinearLayout(this);
        modelList.setOrientation(LinearLayout.VERTICAL);
        form.addView(modelList);
        Runnable paintModels = () -> {
            modelList.removeAllViews();
            if ("anthropic".equals(type[0])) {
                modelList.addView(tv("Tidak ada model gratis Anthropic di katalog ini. "
                        + "Semua provider katalog memakai tipe OpenAI Compatible.",
                        12, false, theme.muted));
                return;
            }
            String q = searchIn.getText().toString().trim().toLowerCase(Locale.ROOT);
            int shown = 0;
            if (preset != null) {
                for (int i = 5; i < preset.length; i++) {
                    final String model = preset[i];
                    if (!q.isEmpty() && !model.toLowerCase(Locale.ROOT).contains(q)) continue;
                    modelList.addView(btnSecondary(model + "  \\u2022  Gratis",
                            v -> modelIn.setText(model)));
                    shown++;
                }
            } else {
                for (String[] cp : Catalog.PROVIDERS) {
                    for (int i = 5; i < cp.length; i++) {
                        final String model = cp[i];
                        if (!q.isEmpty() && !model.toLowerCase(Locale.ROOT).contains(q)
                                && !cp[0].toLowerCase(Locale.ROOT).contains(q)) continue;
                        modelList.addView(btnSecondary(cp[0] + ": " + model + "  \\u2022  Gratis",
                                v -> {
                                    modelIn.setText(model);
                                    if (nameIn.getText().toString().trim().isEmpty())
                                        nameIn.setText(cp[0]);
                                    if (urlIn.getText().toString().trim().isEmpty())
                                        urlIn.setText(cp[2]);
                                }));
                        shown++;
                    }
                }
            }
            if (shown == 0) {
                modelList.addView(tv("Tidak ada model gratis yang cocok. "
                        + "Model berbayar sengaja tidak ditampilkan.",
                        12, false, theme.muted));
            }
        };
        openai.setOnClickListener(v -> { type[0] = "openai"; paintModels.run(); });
        anthropic.setOnClickListener(v -> { type[0] = "anthropic"; paintModels.run(); });
        form.addView(btnSecondary("Cari model", v -> paintModels.run()));
        paintModels.run();

        // Panel monitoring tes: form TIDAK tertutup saat dites.
        TextView testStatus = tv("Tes koneksi: belum dites. Form tetap terbuka "
                + "dan isian tidak hilang selama pengetesan.", 13, false, theme.muted);
        testStatus.setBackground(rounded(theme.soft, 14, theme.stroke));
        testStatus.setPadding(dp(12), dp(10), dp(12), dp(10));
        form.addView(testStatus);
        ScrollView sv = new ScrollView(this);
        sv.addView(form);
        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle(preset != null ? preset[0] : "Tambahkan Provider")
                .setView(sv)
                .setPositiveButton("Simpan Provider", null)
                .setNeutralButton("Tes Koneksi", null)
                .setNegativeButton("Batal", null)
                .create();
        java.util.function.Supplier<String> finalUrl = () -> {
            String u = urlIn.getText().toString().trim();
            String acc = accountIn.getText().toString().trim();
            if (!acc.isEmpty()) u = u.replace("{ACCOUNT_ID}", acc);
            return u;
        };
        dlg.setOnShowListener(d -> {
            dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                try {
                    if (needAccount && accountIn.getText().toString().trim().isEmpty()) {
                        testStatus.setText("Account ID belum diisi, wajib untuk Cloudflare.");
                        return;
                    }
                    JSONObject p = new JSONObject();
                    p.put("id", store.nextId("provider_counter"));
                    p.put("type", type[0]);
                    String name = nameIn.getText().toString().trim();
                    p.put("name", name.isEmpty() ? "Provider" : name);
                    p.put("prefix", prefixIn.getText().toString().trim());
                    p.put("baseUrl", finalUrl.get());
                    p.put("apiKeyEnc", Crypto.encrypt(keyIn.getText().toString().trim()));
                    p.put("model", modelIn.getText().toString().trim());
                    JSONArray arr = store.providers();
                    arr.put(p);
                    store.saveProviders(arr);
                    toast("Provider tersimpan.");
                    dlg.dismiss();
                    aiSettingsOpen = true;
                    showTab(2);
                } catch (Exception e) {
                    testStatus.setText("Gagal menyimpan: " + e.getMessage());
                }
            });
            dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                testStatus.setText("Menghubungi provider... memeriksa URL, "
                        + "kunci API, dan model.");
                dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
                try {
                    JSONObject p = new JSONObject();
                    p.put("type", type[0]);
                    p.put("baseUrl", finalUrl.get());
                    p.put("apiKeyEnc", Crypto.encrypt(keyIn.getText().toString().trim()));
                    p.put("model", modelIn.getText().toString().trim());
                    long t0 = System.currentTimeMillis();
                    io.execute(() -> {
                        try {
                            String r = AiClient.test(p);
                            long ms = System.currentTimeMillis() - t0;
                            runOnUiThread(() -> {
                                testStatus.setText("Berhasil (" + ms + " ms). "
                                        + "Provider menjawab: "
                                        + r.substring(0, Math.min(120, r.length()))
                                        + "\nIsian tetap ada, silakan Simpan Provider.");
                                dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> {
                                testStatus.setText("Gagal. Error di: " + e.getMessage()
                                        + "\nPeriksa URL dasar, kunci API, Account ID, dan model ID, "
                                        + "lalu tes lagi. Isian tidak hilang.");
                                dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                            });
                        }
                    });
                } catch (Exception e) {
                    testStatus.setText("Gagal menyiapkan tes: " + e.getMessage());
                    dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                }
            });
        });
        dlg.show();
    }

    private static final java.util.Map<String, Integer> WORD_NUM =
            new java.util.HashMap<>();
    static {
        String[] w = {"nol","satu","dua","tiga","empat","lima","enam","tujuh",
                "delapan","sembilan","sepuluh","sebelas","dua belas"};
        for (int i = 0; i < w.length; i++) WORD_NUM.put(w[i], i);
    }

    private String shortName(String message) {
        String[] stop = {"kamu","harus","jangan","tolong","untuk","yang","dan",
                "lebih","sudah","sekarang","nanti","aku","saya"};
        StringBuilder sb = new StringBuilder();
        int taken = 0;
        for (String word : message.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z ]", " ").split("\\s+")) {
            if (word.isEmpty() || taken >= 3) continue;
            boolean skip = false;
            for (String st : stop) if (st.equals(word)) skip = true;
            if (skip) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(word);
            taken++;
        }
        if (sb.length() == 0) return "Alarm";
        String n = sb.toString();
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    private JSONObject findAlarm(String lower) {
        JSONArray alarms = store.alarms();
        JSONObject best = null;
        for (int i = 0; i < alarms.length(); i++) {
            JSONObject a = alarms.optJSONObject(i);
            if (a == null) continue;
            String name = a.optString("name", "").toLowerCase(Locale.ROOT);
            if (!name.isEmpty() && lower.contains(name)) return a;
            String jam = String.format(Locale.US, "%02d.%02d",
                    a.optInt("hour"), a.optInt("minute"));
            if (lower.contains(jam) || lower.contains(
                    a.optInt("hour") + "." + String.format(Locale.US, "%02d", a.optInt("minute")))) {
                best = a;
            }
        }
        return best;
    }

    private void saveAlarmObject(JSONObject a, boolean isNew) {
        JSONArray alarms = store.alarms();
        if (isNew) alarms.put(a);
        else {
            for (int i = 0; i < alarms.length(); i++) {
                JSONObject o = alarms.optJSONObject(i);
                if (o != null && o.optInt("id") == a.optInt("id")) {
                    try { alarms.put(i, a); } catch (Exception ignored) {}
                }
            }
        }
        store.saveAlarms(alarms);
        Scheduler.scheduleAlarm(this, a);
    }

    /**
     * Perintah alarm terstruktur tanpa menunggu AI.
     * Sekali bunyi: hari ini/besok/lusa/tanggal/waktu relatif.
     * Berulang: setiap hari/daftar hari/hari kerja/akhir pekan/kecuali.
     * Kata "pesan" penanda: teks sesudahnya yang dibacakan.
     * Awalan "TANYA:" berarti perlu jawaban pengguna, tidak diterapkan.
     */
    private String tryLocalAlarmCommand(String text, boolean apply) {
        String lower = text.toLowerCase(Locale.ROOT).trim();
        if (!lower.contains("alarm")) return null;

        // Tanya alarm terdekat / daftar alarm.
        if (lower.contains("terdekat") || lower.contains("alarm apa")
                || lower.contains("daftar alarm") || lower.contains("alarm saja")) {
            JSONArray alarms = store.alarms();
            StringBuilder sb = new StringBuilder();
            long bestAt = Long.MAX_VALUE; JSONObject best = null;
            for (int i = 0; i < alarms.length(); i++) {
                JSONObject a = alarms.optJSONObject(i);
                if (a == null || a.optBoolean("done", false)) continue;
                long at = a.optBoolean("active", true)
                        ? Scheduler.nextOccurrence(a) : -1;
                sb.append("\n- ").append(a.optString("name", "Alarm")).append(" ")
                        .append(String.format(Locale.US, "%02d.%02d",
                                a.optInt("hour"), a.optInt("minute")))
                        .append(" (").append(alarmScheduleLabel(a)).append(")");
                if (at > 0 && at < bestAt) { bestAt = at; best = a; }
            }
            if (best == null) return "Belum ada alarm aktif." + sb;
            return "Alarm terdekat: " + best.optString("name", "Alarm") + " "
                    + new SimpleDateFormat("EEE d MMM HH.mm", new Locale("id", "ID"))
                            .format(new Date(bestAt))
                    + " (" + alarmScheduleLabel(best) + "). Semua alarm:" + sb;
        }

        // Hapus / matikan / ubah alarm yang sudah ada.
        boolean isDelete = lower.contains("hapus alarm") || lower.contains("batalkan alarm");
        boolean isOff = lower.contains("matikan alarm") || lower.contains("nonaktifkan alarm");
        boolean isEdit = lower.contains("ubah alarm") || lower.contains("ganti alarm");
        if (isDelete || isOff || isEdit) {
            JSONObject target = findAlarm(lower);
            if (target == null) return "TANYA:Alarm yang mana? Sebut nama atau jamnya, "
                    + "misalnya \"hapus alarm Kerja\" atau \"matikan alarm 05.20\".";
            String name = target.optString("name", "Alarm");
            if (!apply) {
                return (isDelete ? "Alarm akan dihapus: "
                        : isOff ? "Alarm akan dimatikan: " : "Alarm akan diubah: ")
                        + name + " " + String.format(Locale.US, "%02d.%02d",
                                target.optInt("hour"), target.optInt("minute"))
                        + " (" + alarmScheduleLabel(target) + ").";
            }
            try {
                if (isDelete) {
                    deleteAlarm(target.optInt("id"));
                    return "Alarm dihapus: " + name + ".";
                }
                if (isOff) {
                    target.put("active", false);
                    saveAlarmObject(target, false);
                    return "Alarm dimatikan: " + name + ".";
                }
                int[] hm = parseClock(lower);
                if (hm == null) return "TANYA:Jam barunya berapa? "
                        + "Misalnya \"ubah alarm " + name + " jadi jam 11\".";
                target.put("hour", hm[0]); target.put("minute", hm[1]);
                if (target.optBoolean("once", false)) {
                    Calendar c = Calendar.getInstance();
                    c.setTimeInMillis(target.optLong("once_at",
                            System.currentTimeMillis()));
                    c.set(Calendar.HOUR_OF_DAY, hm[0]);
                    c.set(Calendar.MINUTE, hm[1]);
                    c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
                    target.put("once_at", c.getTimeInMillis());
                    target.put("done", false);
                }
                target.put("active", true);
                saveAlarmObject(target, false);
                return "Alarm diubah: " + name + " jadi jam "
                        + String.format(Locale.US, "%02d.%02d", hm[0], hm[1]) + ".";
            } catch (Exception e) { return null; }
        }

        if (!(lower.contains("buat") || lower.contains("tambah")
                || lower.contains("pasang") || lower.contains("setel"))) {
            return null;
        }

        // Pesan: teks sesudah kata penanda "pesan"/"pesannya".
        String message = null;
        Matcher pm = Pattern.compile("pesan(?:nya)?\\s+(.+)$",
                Pattern.CASE_INSENSITIVE).matcher(text);
        if (pm.find()) message = pm.group(1).trim();
        if (message == null || message.isEmpty()) {
            return "TANYA:Pesannya apa yang dibacakan? Tambahkan kata pesan, "
                    + "misalnya \"buatkan alarm besok jam sepuluh dengan pesan "
                    + "kamu harus kerja dan bangun lebih pagi\".";
        }

        // Waktu relatif: 30 menit lagi / 2 jam lagi.
        long onceAt = 0;
        boolean once = false;
        Matcher rm = Pattern.compile("(\\d+)\\s*(menit|jam)\\s+lagi").matcher(lower);
        int[] hm = parseClock(lower);
        if (rm.find()) {
            long add = Long.parseLong(rm.group(1))
                    * ("jam".equals(rm.group(2)) ? 3600000L : 60000L);
            onceAt = System.currentTimeMillis() + add;
            once = true;
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(onceAt);
            hm = new int[]{c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)};
        }
        if (hm == null) {
            return "TANYA:Jam berapa alarmnya? Misalnya jam sepuluh, jam 10, "
                    + "jam 15.30, atau 30 menit lagi.";
        }
        int hour = hm[0], minute = hm[1];

        // Hari berulang.
        java.util.TreeSet<Integer> days = new java.util.TreeSet<>();
        boolean repeating = false;
        String[] dayWords = {"senin","selasa","rabu","kamis","jumat","sabtu","minggu"};
        if (lower.contains("hari kerja") || lower.contains("senin sampai jumat")
                || lower.contains("senin-jumat")
                || (lower.contains("seminggu") && lower.contains("kecuali"))
                || (lower.contains("satu minggu") && lower.contains("kecuali"))) {
            for (int d = 1; d <= 5; d++) days.add(d);
            repeating = true;
        } else if (lower.contains("akhir pekan") || lower.contains("sabtu minggu")
                || lower.contains("sabtu dan minggu")) {
            days.add(6); days.add(7); repeating = true;
        } else if (lower.contains("setiap hari") || lower.contains("tiap hari")
                || lower.contains("harian")) {
            for (int d = 1; d <= 7; d++) days.add(d);
            repeating = true;
            for (int d = 1; d <= 7; d++) {
                if (lower.contains("kecuali " + dayWords[d - 1])) days.remove(d);
            }
        } else {
            for (int d = 1; d <= 7; d++) {
                if (lower.contains(dayWords[d - 1])) days.add(d);
            }
            if (!days.isEmpty() && (lower.contains("setiap") || lower.contains("tiap")
                    || days.size() > 1 || lower.contains("sampai"))) {
                repeating = true;
                // Rentang Senin sampai Kamis.
                Matcher range = Pattern.compile(
                        "(senin|selasa|rabu|kamis|jumat|sabtu|minggu)\\s+sampai\\s+"
                        + "(senin|selasa|rabu|kamis|jumat|sabtu|minggu)").matcher(lower);
                if (range.find()) {
                    int from = 0, to = 0;
                    for (int d = 1; d <= 7; d++) {
                        if (dayWords[d - 1].equals(range.group(1))) from = d;
                        if (dayWords[d - 1].equals(range.group(2))) to = d;
                    }
                    days.clear();
                    for (int d = from; d <= to; d++) days.add(d);
                }
            }
        }

        // Sekali bunyi: hari ini/besok/lusa/tanggal.
        if (!repeating && onceAt == 0) {
            once = true;
            Calendar c = Calendar.getInstance();
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            Matcher dm = Pattern.compile("tanggal\\s+(\\d{1,2})"
                    + "(?:\\s+(januari|februari|maret|april|mei|juni|juli|agustus|"
                    + "september|oktober|november|desember))?").matcher(lower);
            Matcher dm2 = Pattern.compile("\\b(\\d{1,2})/(\\d{1,2})\\b").matcher(lower);
            if (dm.find()) {
                c.set(Calendar.DAY_OF_MONTH, Integer.parseInt(dm.group(1)));
                if (dm.group(2) != null) {
                    String[] months = {"januari","februari","maret","april","mei","juni",
                            "juli","agustus","september","oktober","november","desember"};
                    for (int i = 0; i < 12; i++) {
                        if (months[i].equals(dm.group(2))) c.set(Calendar.MONTH, i);
                    }
                }
                if (c.getTimeInMillis() <= System.currentTimeMillis()) {
                    c.add(Calendar.YEAR, 1);
                }
            } else if (dm2.find()) {
                c.set(Calendar.DAY_OF_MONTH, Integer.parseInt(dm2.group(1)));
                c.set(Calendar.MONTH, Integer.parseInt(dm2.group(2)) - 1);
                if (c.getTimeInMillis() <= System.currentTimeMillis()) {
                    c.add(Calendar.YEAR, 1);
                }
            } else if (lower.contains("lusa")) {
                c.add(Calendar.DAY_OF_YEAR, 2);
            } else if (lower.contains("besok")) {
                c.add(Calendar.DAY_OF_YEAR, 1);
            } else if (lower.contains("hari ini")) {
                if (c.getTimeInMillis() <= System.currentTimeMillis()) {
                    return "TANYA:Jam " + String.format(Locale.US, "%02d.%02d", hour, minute)
                            + " hari ini sudah lewat. Maksudnya besok? Ketik ulang "
                            + "dengan kata besok, misalnya \"buatkan alarm besok jam "
                            + hour + " dengan pesan " + message + "\".";
                }
            } else if (!days.isEmpty()) {
                // Nama hari tunggal tanpa "setiap": sekali pada hari itu berikutnya.
                int target = days.first();
                while (true) {
                    int dow = c.get(Calendar.DAY_OF_WEEK);
                    int iso = dow == Calendar.SUNDAY ? 7 : dow - 1;
                    if (iso == target
                            && c.getTimeInMillis() > System.currentTimeMillis()) break;
                    c.add(Calendar.DAY_OF_YEAR, 1);
                }
            } else if (c.getTimeInMillis() <= System.currentTimeMillis()) {
                return "TANYA:Jam " + String.format(Locale.US, "%02d.%02d", hour, minute)
                        + " hari ini sudah lewat. Maksudnya besok? Ketik ulang "
                        + "dengan kata besok, atau sebut setiap hari kalau berulang.";
            }
            onceAt = c.getTimeInMillis();
        }

        // Nama: disebut sendiri atau ringkasan pendek pesan.
        String name = null;
        Matcher nm = Pattern.compile("bernama\\s+([a-zA-Z ]+?)(?:\\s+besok|\\s+hari|"
                + "\\s+tanggal|\\s+jam|\\s+dengan|$)", Pattern.CASE_INSENSITIVE).matcher(text);
        if (nm.find() && !nm.group(1).trim().isEmpty()) name = nm.group(1).trim();
        if (name == null) name = shortName(message);

        // Peringatan dobel.
        String dupWarn = "";
        JSONArray existing = store.alarms();
        for (int i = 0; i < existing.length(); i++) {
            JSONObject o = existing.optJSONObject(i);
            if (o == null || o.optBoolean("done", false)) continue;
            if (o.optInt("hour") == hour && o.optInt("minute") == minute
                    && o.optBoolean("once", false) == once) {
                dupWarn = " PERINGATAN: sudah ada alarm jam sama ("
                        + o.optString("name", "Alarm") + "). Terapkan tetap membuat baru.";
                break;
            }
        }

        String whenLabel;
        if (once) {
            whenLabel = "sekali bunyi "
                    + new SimpleDateFormat("EEE d MMM yyyy HH.mm", new Locale("id", "ID"))
                            .format(new Date(onceAt));
        } else {
            JSONArray dj = new JSONArray();
            for (int d : days) dj.put(d);
            whenLabel = "berulang " + daysLabel(dj) + " jam "
                    + String.format(Locale.US, "%02d.%02d", hour, minute);
        }

        if (!apply) {
            return "Alarm akan dibuat: " + name + ", " + whenLabel
                    + ". Pesan dibacakan: " + message + "." + dupWarn;
        }
        try {
            JSONObject a = new JSONObject();
            a.put("id", store.nextId("alarm_counter"));
            a.put("name", name);
            a.put("hour", hour);
            a.put("minute", minute);
            JSONArray dj = new JSONArray();
            if (!once) for (int d : days) dj.put(d);
            a.put("days", dj);
            a.put("once", once);
            if (once) { a.put("once_at", onceAt); a.put("done", false); }
            a.put("message", message);
            a.put("speak", true);
            a.put("active", true);
            a.put("repeat_on", lower.contains("ulangi sampai"));
            saveAlarmObject(a, true);
            return "Alarm dibuat: " + name + ", " + whenLabel
                    + ". Pesan dibacakan: " + message + ".";
        } catch (Exception e) {
            return null;
        }
    }

    /** Baca jam angka/kata: jam 10, jam 15.30, jam sepuluh, jam setengah empat sore. */
    private int[] parseClock(String lower) {
        Matcher m = Pattern.compile("jam\\s*(\\d{1,2})(?:[.:](\\d{2}))?").matcher(lower);
        if (m.find()) {
            int h = Integer.parseInt(m.group(1));
            int min = m.group(2) != null ? Integer.parseInt(m.group(2)) : 0;
            return adjustAmPm(h, min, lower);
        }
        m = Pattern.compile("jam\\s+setengah\\s+(dua belas|[a-z]+)").matcher(lower);
        if (m.find() && WORD_NUM.containsKey(m.group(1))) {
            return adjustAmPm(WORD_NUM.get(m.group(1)) - 1, 30, lower);
        }
        m = Pattern.compile("jam\\s+(dua belas|[a-z]+)(?:\\s+lewat\\s+(\\d{1,2}))?")
                .matcher(lower);
        if (m.find() && WORD_NUM.containsKey(m.group(1))) {
            int min = m.group(2) != null ? Integer.parseInt(m.group(2)) : 0;
            return adjustAmPm(WORD_NUM.get(m.group(1)), min, lower);
        }
        m = Pattern.compile("\\b(\\d{1,2})[.:](\\d{2})\\b").matcher(lower);
        if (m.find()) {
            int h = Integer.parseInt(m.group(1));
            int min = Integer.parseInt(m.group(2));
            if (h <= 23 && min <= 59) return new int[]{h, min};
        }
        return null;
    }

    private int[] adjustAmPm(int h, int min, String lower) {
        if (h < 0) h += 12;
        if ((lower.contains("sore") || lower.contains("malam")) && h < 12) h += 12;
        if (lower.contains("siang") && h < 12) h += 12;
        if (h > 23 || min > 59) return null;
        return new int[]{h, min};
    }

    private void sendAi(String text) {
        if (text.isEmpty()) return;
        if (aiInput != null) aiInput.setText("");
        addChat("user", text);
        String preview = tryLocalAlarmCommand(text, false);
        if (preview != null && preview.startsWith("TANYA:")) {
            addChat("ai", preview.substring(6));
            showTab(2);
            return;
        }
        if (preview != null && (text.toLowerCase(Locale.ROOT).contains("terdekat")
                || text.toLowerCase(Locale.ROOT).contains("alarm apa")
                || text.toLowerCase(Locale.ROOT).contains("daftar alarm"))) {
            addChat("ai", preview);
            showTab(2);
            return;
        }
        if (preview != null) {
            if (store.getBool("ai_konfirmasi", true)) {
                pendingAlarmText = text;
                addChat("ai", preview + " Tekan Terapkan untuk membuat alarm ini.");
            } else {
                String result = tryLocalAlarmCommand(text, true);
                addChat("ai", result != null ? result : preview);
            }
            showTab(2);
            return;
        }
        String lowerAi = text.toLowerCase(Locale.ROOT);
        if (lowerAi.contains("hadits") || lowerAi.contains("hadis")
                || lowerAi.contains("ayat") || lowerAi.contains("perpustakaan")) {
            String q = lowerAi.contains("subuh") ? "subuh"
                    : lowerAi.contains("dzuhur") ? "dzuhur"
                    : lowerAi.contains("ashar") ? "ashar"
                    : lowerAi.contains("maghrib") ? "maghrib"
                    : lowerAi.contains("isya") ? "isya" : "sholat";
            String found = Library.searchOffline(store, q);
            if (found != null) {
                addChat("ai", "Dari perpustakaan offline (terverifikasi, "
                        + "tanpa mengarang):\n" + found);
                showTab(2);
                return;
            }
        }
        if (store.providers().length() == 0) {
            addChat("ai", "Belum ada provider AI. Tambahkan lewat ikon gear "
                    + "Pengaturan AI di atas, atau beri perintah alarm seperti contoh.");
            showTab(2);
            return;
        }
        addChat("ai", "berpikir...");
        showTab(2);
        io.execute(() -> {
            try {
                String reply = AiClient.chat(store, text, Backup.context(store));
                runOnUiThread(() -> {
                    addChat("ai", reply);
                    if (currentTab == 2 && !aiSettingsOpen) showTab(2);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    addChat("ai", "Gagal: " + e.getMessage());
                    if (currentTab == 2 && !aiSettingsOpen) showTab(2);
                });
            }
        });
    }

    private void showQuickActions() {
        String[] templates = {
                "Buatkan alarm besok jam ... dengan pesan ...",
                "Buatkan alarm hari ini jam ... dengan pesan ...",
                "Buatkan alarm setiap hari jam ... dengan pesan ...",
                "Buatkan alarm hari kerja jam ... dengan pesan ...",
                "Buatkan alarm tanggal ... jam ... dengan pesan ...",
                "Alarm terdekat jam berapa?",
                "Hapus alarm ...",
                "Matikan alarm ..."};
        new AlertDialog.Builder(this)
                .setTitle("Template pesan cepat")
                .setItems(templates, (d, which) -> {
                    if (aiInput != null) {
                        aiInput.setText(templates[which]);
                        aiInput.setSelection(aiInput.getText().length());
                        aiInput.requestFocus();
                    }
                    toast("Template terisi, ganti titik-titiknya lalu kirim.");
                })
                .show();
    }

    /** Panel pengaturan suara yang sama untuk mikrofon (tekan lama). */
    private void showVoiceSettings() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(8), dp(18), dp(8));
        form.addView(tv("Bahasa suara", 14, true, theme.text));
        RadioGroup langs = new RadioGroup(this);
        String[][] langOpts = {{"id-ID", "Bahasa Indonesia"}, {"en-US", "English"}};
        String cur = store.get("suara_bahasa", "id-ID");
        for (String[] o : langOpts) {
            RadioButton rb = new RadioButton(this);
            rb.setText(o[1]);
            rb.setTextColor(theme.text);
            rb.setTextSize(fs(14));
            rb.setChecked(cur.equals(o[0]));
            rb.setOnClickListener(v -> store.put("suara_bahasa", o[0]));
            langs.addView(rb);
        }
        form.addView(langs);
        switchRow(form, "Jawaban AI dibacakan suara",
                store.getBool("ai_dibacakan", false),
                on -> store.putBool("ai_dibacakan", on));
        form.addView(tv("Ketuk mikrofon untuk mulai bicara di dalam aplikasi "
                + "tanpa popup Google. Izin mikrofon hanya diminta saat "
                + "tombol ditekan.", 12, false, theme.muted));
        new AlertDialog.Builder(this)
                .setTitle("Pengaturan Suara")
                .setView(form)
                .setPositiveButton("Uji Mikrofon", (d, w) -> startVoiceInput())
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void setListeningUi(boolean on, String status) {
        listening = on;
        if (micWave != null) micWave.setVisibility(on ? View.VISIBLE : View.GONE);
        if (micStatus != null) {
            micStatus.setText(status == null ? "" : status);
            micStatus.setVisibility(on ? View.VISIBLE : View.GONE);
        }
        if (micIcon != null) micIcon.setColor(on ? 0xFFD64545 : theme.primary);
        if (micButton != null) {
            micButton.setBackground(ripple(
                    rounded(on ? 0xFFFBE3E3 : theme.soft, 20, 0), 0x33000000));
            if (on) {
                micButton.animate().scaleX(1.12f).scaleY(1.12f).setDuration(180)
                        .withEndAction(() -> {
                            if (listening) micButton.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(180).start();
                        }).start();
            }
        }
    }

    private void stopListening(boolean keepText) {
        if (speechRecognizer != null && listening) {
            try { speechRecognizer.stopListening(); } catch (Exception ignored) {}
        }
        if (listening) setListeningUi(false, null);
    }

    /** Pengenalan suara di dalam APK, tanpa layar popup Google. */
    private void startVoiceInput() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 12);
            toast("Izinkan mikrofon, lalu ketuk mikrofon lagi.");
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Pengenalan suara tidak tersedia di HP ini.");
            return;
        }
        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
            speechRecognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {
                    setListeningUi(true, "Mendengarkan... bicara sekarang");
                }
                @Override public void onBeginningOfSpeech() {
                    setListeningUi(true, "Mendengarkan...");
                }
                @Override public void onRmsChanged(float rmsdB) {
                    if (micWave != null) {
                        micWave.setLevel(Math.max(0.08f,
                                Math.min(1f, (rmsdB + 2f) / 12f)));
                    }
                }
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {
                    setListeningUi(true, "Memproses suara...");
                }
                @Override public void onError(int error) {
                    setListeningUi(false, null);
                    if (error == SpeechRecognizer.ERROR_NO_MATCH
                            || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        toast("Suara tidak terdengar jelas, coba lagi.");
                    } else if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        toast("Izin mikrofon belum diberikan.");
                    } else if (error != SpeechRecognizer.ERROR_CLIENT) {
                        toast("Pengenalan suara gagal (" + error + "), coba lagi.");
                    }
                }
                @Override public void onResults(Bundle results) {
                    setListeningUi(false, null);
                    java.util.ArrayList<String> list = results.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION);
                    if (list != null && !list.isEmpty() && aiInput != null) {
                        aiInput.setText(list.get(0));
                        aiInput.setSelection(aiInput.getText().length());
                        aiInput.requestFocus();
                    }
                }
                @Override public void onPartialResults(Bundle partial) {
                    java.util.ArrayList<String> list = partial.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION);
                    if (list != null && !list.isEmpty() && aiInput != null) {
                        aiInput.setText(list.get(0));
                        aiInput.setSelection(aiInput.getText().length());
                    }
                }
                @Override public void onEvent(int eventType, Bundle params) {}
            });
        }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,
                store.get("suara_bahasa", "id-ID"));
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        try {
            setListeningUi(true, "Menyiapkan mikrofon...");
            speechRecognizer.startListening(intent);
        } catch (Exception e) {
            setListeningUi(false, null);
            toast("Mikrofon gagal dimulai: " + e.getMessage());
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 12) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startVoiceInput();
            } else {
                toast("Izin mikrofon ditolak, perintah suara tidak bisa dipakai.");
            }
        }
    }

    private void syncGps() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 11);
            toast("Izinkan lokasi, lalu tekan Sinkronkan lagi.");
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) {
            toast("Layanan lokasi tidak tersedia.");
            return;
        }
        toast("Mencari sinyal GPS...");
        LocationListener listener = new LocationListener() {
            @Override public void onLocationChanged(Location loc) {
                long gpsNow = loc.getTime()
                        + (SystemClock.elapsedRealtimeNanos() - loc.getElapsedRealtimeNanos()) / 1000000L;
                long offset = System.currentTimeMillis() - gpsNow;
                store.putLong("gps_offset_ms", offset);
                store.putLong("gps_sync_at", System.currentTimeMillis());
                lm.removeUpdates(this);
                runOnUiThread(() -> {
                    toast("Sinkron. Selisih jam HP vs GPS: " + (offset / 1000) + " detik.");
                    if (currentTab == 4) showTab(4);
                });
            }
            @Override public void onStatusChanged(String p, int s, Bundle e) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {
                toast("GPS mati, nyalakan lokasi HP dulu.");
            }
        };
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, listener);
            handler.postDelayed(() -> lm.removeUpdates(listener), 60000);
        } catch (SecurityException e) {
            toast("Izin lokasi belum diberikan.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        if (requestCode == 100) {
            Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            if (uri != null) {
                store.put("bunyi_nada_uri", uri.toString());
                store.put("bunyi_pesan", "nada");
                toast("Nada notifikasi tersimpan.");
            }
        } else if (requestCode == 102) {
            Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
            pendingRingtoneUri = uri != null ? uri.toString() : "";
            pendingRingtoneName = "";
            if (uri != null) {
                try {
                    android.media.Ringtone rt = RingtoneManager.getRingtone(this, uri);
                    if (rt != null) pendingRingtoneName = rt.getTitle(this);
                } catch (Exception ignored) {}
            }
            if (ringtoneLabel != null) {
                ringtoneLabel.setText(pendingRingtoneUri.isEmpty()
                        ? "Bawaan notifikasi" : pendingRingtoneName);
            }
        } else if (requestCode == 103) {
            Uri uri = data.getData();
            if (uri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}
                pendingRingtoneUri = uri.toString();
                pendingRingtoneName = "File sendiri";
                if (ringtoneLabel != null) ringtoneLabel.setText(pendingRingtoneName);
            }
        } else if (requestCode == 104) {
            Uri uri = data.getData();
            if (uri != null) {
                io.execute(() -> {
                    try {
                        String text = Backup.content(store);
                        try (java.io.OutputStream os =
                                     getContentResolver().openOutputStream(uri)) {
                            os.write(text.getBytes(StandardCharsets.UTF_8));
                        }
                        Backup.write(this, store);
                        runOnUiThread(() -> toast("Cadangan .md ter-upload (ekspor)."));
                    } catch (Exception e) {
                        runOnUiThread(() -> toast("Upload gagal: " + e.getMessage()));
                    }
                });
            }
        } else if (requestCode == 105) {
            Uri uri = data.getData();
            if (uri != null) {
                io.execute(() -> {
                    try {
                        StringBuilder sb = new StringBuilder();
                        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                                getContentResolver().openInputStream(uri),
                                StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = br.readLine()) != null) sb.append(line).append("\n");
                        }
                        String result = Backup.restore(this, store, sb.toString());
                        runOnUiThread(() -> {
                            toast(result);
                            theme = Theme.of(store.getInt("tema", 1));
                            fontScale = fontScaleOf(store.getInt("font_ukuran", 0));
                            buildShell();
                            aiSettingsOpen = true;
                            showTab(2);
                        });
                    } catch (Exception e) {
                        runOnUiThread(() -> toast("Download/pulihkan gagal: " + e.getMessage()));
                    }
                });
            }
        } else if (requestCode == 101) {
            Uri uri = data.getData();
            if (uri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}
                store.put("bunyi_file_uri", uri.toString());
                store.put("bunyi_pesan", "file");
                toast("File suara tersimpan.");
            }
        }
    }
}
