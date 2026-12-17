package com.us.testingapp;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "us_testing_app_prefs";

    private SharedPreferences prefs;
    private Handler mainHandler;

    private FrameLayout contentContainer;
    private TextView tvHeaderSub;
    private Button[] navButtons = new Button[5];

    private PhoneInfoTool phoneTool;
    private FmRadioTool radioTool;
    private MicRecorderTool micTool;
    private WeatherTool weatherTool;
    private SpeedTestTool speedTool;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        mainHandler = new Handler(Looper.getMainLooper());

        phoneTool = new PhoneInfoTool(this);
        radioTool = new FmRadioTool(this);
        micTool = new MicRecorderTool(this);
        weatherTool = new WeatherTool(this);
        speedTool = new SpeedTestTool(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0F172A"));
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        applySafeInsets(root);

        // Top Header Bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Color.parseColor("#1E293B"));
        header.setPadding(dp(16), dp(12), dp(16), dp(10));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(getDynamicAppTitle());
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        header.addView(tvTitle);

        tvHeaderSub = new TextView(this);
        tvHeaderSub.setText("v" + getAppVersionName() + "  |  Phone & Battery Info");
        tvHeaderSub.setTextColor(Color.parseColor("#94A3B8"));
        tvHeaderSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        header.addView(tvHeaderSub);

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Main Content Container
        contentContainer = new FrameLayout(this);
        root.addView(contentContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        // Divider
        View div = new View(this);
        div.setBackgroundColor(Color.parseColor("#334155"));
        root.addView(div, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // Fixed Bottom Navigation Bar (5 concise tabs)
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(Color.parseColor("#0B1120"));
        bottomBar.setPadding(dp(4), dp(8), dp(4), dp(8));

        String[] tabLabels = new String[]{"Phone", "Radio", "Mic", "Weather", "Speed"};
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(tabLabels[i]);
            b.setAllCaps(false);
            b.setSingleLine(true);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setTextColor(Color.WHITE);
            b.setPadding(dp(2), dp(8), dp(2), dp(8));
            b.setMinHeight(dp(42));
            b.setMinimumHeight(dp(42));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchTab(idx);
                }
            });
            navButtons[i] = b;
            bottomBar.addView(b);
        }

        root.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        switchTab(0);
    }

    @Override
    public void onBackPressed() {
        stopAllModules();
        cleanAppCache();
        finish();
    }

    @Override
    protected void onDestroy() {
        stopAllModules();
        cleanAppCache();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (micTool != null) {
            micTool.onPermissionResult(requestCode, grantResults);
        }
    }

    private void switchTab(int index) {
        String[] titles = new String[]{
                "Phone & Battery Info (Java)",
                "Live FM Radio (Java)",
                "Voice Recorder (Java)",
                "Live Weather (Kotlin)",
                "Internet Speed & Ping (Kotlin)"
        };
        if (tvHeaderSub != null) {
            tvHeaderSub.setText("v" + getAppVersionName() + "  |  " + titles[index]);
        }
        for (int i = 0; i < navButtons.length; i++) {
            setRoundedBg(navButtons[i], i == index ? "#0284C7" : "#1E293B", 8);
            navButtons[i].setTextColor(i == index ? Color.WHITE : Color.parseColor("#CBD5E1"));
        }

        contentContainer.removeAllViews();
        if (index == 0) {
            contentContainer.addView(phoneTool.buildView());
        } else if (index == 1) {
            contentContainer.addView(radioTool.buildView());
        } else if (index == 2) {
            contentContainer.addView(micTool.buildView());
        } else if (index == 3) {
            contentContainer.addView(weatherTool.buildView());
        } else {
            contentContainer.addView(speedTool.buildView());
        }
    }

    public void stopAudioForRadio() {
        if (micTool != null) {
            micTool.stopRecording(false);
            micTool.stopPlayback();
        }
    }

    public void stopAudioForMic() {
        if (radioTool != null) {
            radioTool.stopRadio(true);
        }
    }

    private void stopAllModules() {
        if (radioTool != null) radioTool.stopRadio(false);
        if (micTool != null) {
            micTool.stopRecording(false);
            micTool.stopPlayback();
        }
        if (speedTool != null) speedTool.cancelTest();
    }

    // ==================== SHARED PUBLIC HELPERS FOR JAVA & KOTLIN TOOLS ====================

    public SharedPreferences getPrefs() {
        return prefs;
    }

    public Handler getMainHandler() {
        return mainHandler;
    }

    public String httpGetText(String urlStr, int timeoutMs) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(timeoutMs);
        conn.setReadTimeout(timeoutMs);
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)");
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            conn.disconnect();
            throw new Exception("HTTP " + code);
        }
        BufferedReader br = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = br.readLine()) != null) {
            sb.append(line).append("\n");
        }
        br.close();
        conn.disconnect();
        return sb.toString().trim();
    }

    public LinearLayout makeTabContainer() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(14), dp(14), dp(16));
        return box;
    }

    public LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        setRoundedBg(card, "#1E293B", 12);
        return card;
    }

    public TextView makeCardTitle(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(Color.parseColor("#38BDF8"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(0, 0, 0, dp(8));
        return tv;
    }

    public Button makeActionButton(String label, String bgHex) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        setRoundedBg(b, bgHex, 10);
        return b;
    }

    public EditText makeInput(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setHintTextColor(Color.parseColor("#94A3B8"));
        et.setTextColor(Color.WHITE);
        et.setSingleLine(true);
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        setRoundedBg(et, "#0F172A", 8);
        return et;
    }

    public void setRoundedBg(View v, String hex, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(hex));
        gd.setCornerRadius(dp(radiusDp));
        v.setBackground(gd);
    }

    public void copyText(String txt, String okMsg) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("info", txt));
                toast(okMsg);
            }
        } catch (final Exception ignored) {}
    }

    public String formatDuration(long sec) {
        return String.format(Locale.US, "%02d:%02d", sec / 60L, sec % 60L);
    }

    public String formatSize(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024.0) return String.format(Locale.US, "%.2f MB", mb);
        return String.format(Locale.US, "%.2f GB", mb / 1024.0);
    }

    public int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    public void toast(final String msg) {
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applySafeInsets(View target) {
        if (Build.VERSION.SDK_INT >= 20) {
            target.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    v.setPadding(
                            insets.getSystemWindowInsetLeft(),
                            insets.getSystemWindowInsetTop(),
                            insets.getSystemWindowInsetRight(),
                            insets.getSystemWindowInsetBottom()
                    );
                    return insets;
                }
            });
        }
    }

    private void cleanAppCache() {
        try {
            File c = getCacheDir();
            if (c != null && c.isDirectory()) {
                File[] items = c.listFiles();
                if (items != null) {
                    for (File f : items) deleteRec(f);
                }
            }
        } catch (final Exception ignored) {}
    }

    private void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] list = f.listFiles();
            if (list != null) {
                for (File c : list) deleteRec(c);
            }
        }
        f.delete();
    }

    private String getDynamicAppTitle() {
        try {
            CharSequence lbl = getApplicationInfo().loadLabel(getPackageManager());
            if (lbl != null && lbl.length() > 0) return lbl.toString();
        } catch (final Exception ignored) {}
        return "Testing App";
    }

    private String getAppVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null && pi.versionName != null && !pi.versionName.trim().isEmpty()) {
                return pi.versionName.trim();
            }
        } catch (final Exception ignored) {}
        return "1.0";
    }
}
