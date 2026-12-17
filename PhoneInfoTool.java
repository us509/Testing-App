package com.us.testingapp;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

public class PhoneInfoTool {

    private final MainActivity activity;
    private TextView tvPhoneInfo;
    private String lastSummary = "";

    public PhoneInfoTool(MainActivity activity) {
        this.activity = activity;
    }

    public View buildView() {
        ScrollView sv = new ScrollView(activity);
        sv.setFillViewport(true);
        LinearLayout box = activity.makeTabContainer();

        LinearLayout card = activity.makeCard();
        card.addView(activity.makeCardTitle("Device & Battery Status"));

        tvPhoneInfo = new TextView(activity);
        tvPhoneInfo.setText("Loading device information...");
        tvPhoneInfo.setTextColor(Color.parseColor("#E2E8F0"));
        tvPhoneInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvPhoneInfo.setLineSpacing(activity.dp(3), 1.0f);
        card.addView(tvPhoneInfo);
        box.addView(card);

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = activity.dp(10);

        Button bRefresh = activity.makeActionButton("Refresh", "#059669");
        bRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refresh();
                activity.toast("Phone info refreshed");
            }
        });

        Button bCopy = activity.makeActionButton("Copy Info", "#0284C7");
        bCopy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                activity.copyText(lastSummary, "Phone info copied");
            }
        });

        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        blp1.rightMargin = activity.dp(6);
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        blp2.leftMargin = activity.dp(6);

        btnRow.addView(bRefresh, blp1);
        btnRow.addView(bCopy, blp2);
        box.addView(btnRow, rlp);

        sv.addView(box);
        refresh();
        return sv;
    }

    public void refresh() {
        StringBuilder sb = new StringBuilder();
        try {
            Intent bat = activity.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level = -1, scale = 100, status = -1, plugged = 0, health = -1, temp = 0, volt = 0;
            String tech = "Unknown";
            if (bat != null) {
                level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                status = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                plugged = bat.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
                health = bat.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
                temp = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
                volt = bat.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
                String t = bat.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY);
                if (t != null && !t.isEmpty()) tech = t;
            }
            int pct = (level >= 0 && scale > 0) ? (level * 100) / scale : 0;
            String stStr = "Discharging";
            if (status == BatteryManager.BATTERY_STATUS_CHARGING) {
                stStr = "Charging";
                if (plugged == BatteryManager.BATTERY_PLUGGED_AC) stStr += " (AC)";
                else if (plugged == BatteryManager.BATTERY_PLUGGED_USB) stStr += " (USB)";
                else if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) stStr += " (Wireless)";
            } else if (status == BatteryManager.BATTERY_STATUS_FULL) {
                stStr = "Full (100%)";
            }

            String hStr = "Good";
            if (health == BatteryManager.BATTERY_HEALTH_OVERHEAT) hStr = "Overheat";
            else if (health == BatteryManager.BATTERY_HEALTH_DEAD) hStr = "Dead";
            else if (health == BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE) hStr = "Over Voltage";
            else if (health == BatteryManager.BATTERY_HEALTH_COLD) hStr = "Cold";
            else if (health != BatteryManager.BATTERY_HEALTH_GOOD) hStr = "Normal";

            sb.append("BATTERY\n");
            sb.append("  Level: ").append(pct).append("%\n");
            sb.append("  Status: ").append(stStr).append("\n");
            sb.append("  Health: ").append(hStr).append(" (").append(tech).append(")\n");
            sb.append("  Temp: ").append(String.format(Locale.US, "%.1f °C", temp / 10.0f))
              .append("  |  Voltage: ").append(volt).append(" mV\n\n");

            String brand = Build.MANUFACTURER != null ? Build.MANUFACTURER : "";
            String model = Build.MODEL != null ? Build.MODEL : "";
            String abi = (Build.VERSION.SDK_INT >= 21 && Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0)
                    ? Build.SUPPORTED_ABIS[0] : Build.CPU_ABI;

            sb.append("DEVICE\n");
            sb.append("  Phone: ").append(brand).append(" ").append(model).append("\n");
            sb.append("  Android: ").append(Build.VERSION.RELEASE)
              .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
            sb.append("  Processor ABI: ").append(abi).append("\n");
            sb.append("  Hardware: ").append(Build.HARDWARE).append("\n\n");

            ActivityManager am = (ActivityManager) activity.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                long usedRam = Math.max(0L, mi.totalMem - mi.availMem);
                sb.append("RAM\n");
                sb.append("  Total: ").append(activity.formatSize(mi.totalMem)).append("\n");
                sb.append("  Used: ").append(activity.formatSize(usedRam))
                  .append("  |  Free: ").append(activity.formatSize(mi.availMem)).append("\n\n");
            }

            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            long totalSt = sf.getTotalBytes();
            long freeSt = sf.getAvailableBytes();
            long usedSt = Math.max(0L, totalSt - freeSt);
            sb.append("STORAGE\n");
            sb.append("  Total: ").append(activity.formatSize(totalSt)).append("\n");
            sb.append("  Used: ").append(activity.formatSize(usedSt))
              .append("  |  Free: ").append(activity.formatSize(freeSt));
        } catch (final Exception e) {
            sb.append("Error reading phone info: ").append(e.getMessage());
        }
        lastSummary = sb.toString();
        if (tvPhoneInfo != null) {
            tvPhoneInfo.setText(lastSummary);
        }
    }
}
