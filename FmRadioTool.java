package com.us.testingapp;

import android.graphics.Color;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class FmRadioTool {

    private static final String[][] STATIONS = new String[][]{
            {"Quran Radio 24/7", "https://stream.radiojar.com/8s5u5tpdtwzuv"},
            {"BBC World Service", "https://stream.live.vc.bbcmedia.co.uk/bbc_world_service"},
            {"Radio Pakistan FM 101", "https://whmsonic.radio.gov.pk:8026/stream"},
            {"Radio Pakistan News", "https://whmsonic.radio.gov.pk:7002/stream"},
            {"Groove Salad Chill", "https://ice1.somafm.com/groovesalad-128-mp3"},
            {"Swiss Classic FM", "https://stream.srg-ssr.ch/m/rsc_de/mp3_128"}
    };

    private final MainActivity activity;
    private MediaPlayer radioPlayer;
    private TextView tvStatus;
    private EditText etCustomUrl;
    private boolean isPlaying = false;
    private String currentName = "";

    public FmRadioTool(MainActivity activity) {
        this.activity = activity;
    }

    public View buildView() {
        ScrollView sv = new ScrollView(activity);
        sv.setFillViewport(true);
        LinearLayout box = activity.makeTabContainer();

        LinearLayout statusCard = activity.makeCard();
        statusCard.addView(activity.makeCardTitle("Now Playing"));

        tvStatus = new TextView(activity);
        tvStatus.setText(isPlaying ? ("Playing: " + currentName) : "Stopped — Tap any station below");
        tvStatus.setTextColor(Color.parseColor(isPlaying ? "#4ADE80" : "#CBD5E1"));
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        statusCard.addView(tvStatus);

        Button bStop = activity.makeActionButton("Stop Radio", "#DC2626");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = activity.dp(10);
        bStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopRadio(true);
            }
        });
        statusCard.addView(bStop, slp);
        box.addView(statusCard);

        LinearLayout listCard = activity.makeCard();
        LinearLayout.LayoutParams lclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lclp.topMargin = activity.dp(10);
        listCard.addView(activity.makeCardTitle("Live Stations"));

        for (int i = 0; i < STATIONS.length; i++) {
            final String stName = STATIONS[i][0];
            final String stUrl = STATIONS[i][1];
            Button sb = activity.makeActionButton(stName, "#1D4ED8");
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.topMargin = activity.dp(6);
            sb.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    playStation(stName, stUrl);
                }
            });
            listCard.addView(sb, blp);
        }
        box.addView(listCard, lclp);

        LinearLayout customCard = activity.makeCard();
        LinearLayout.LayoutParams cclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cclp.topMargin = activity.dp(10);
        customCard.addView(activity.makeCardTitle("Custom Stream URL"));

        etCustomUrl = activity.makeInput("https://example.com/stream.mp3");
        etCustomUrl.setText(activity.getPrefs().getString("last_custom_radio", ""));
        customCard.addView(etCustomUrl);

        Button bPlayCustom = activity.makeActionButton("Play Stream URL", "#0F766E");
        LinearLayout.LayoutParams pclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pclp.topMargin = activity.dp(8);
        bPlayCustom.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String u = etCustomUrl.getText().toString().trim();
                if (!u.startsWith("http://") && !u.startsWith("https://")) {
                    activity.toast("Enter a valid http:// or https:// stream URL");
                    return;
                }
                activity.getPrefs().edit().putString("last_custom_radio", u).apply();
                playStation("Custom Stream", u);
            }
        });
        customCard.addView(bPlayCustom, pclp);
        box.addView(customCard, cclp);

        sv.addView(box);
        return sv;
    }

    private void playStation(final String name, final String streamUrl) {
        activity.stopAudioForRadio();
        stopRadio(false);

        currentName = name;
        if (tvStatus != null) {
            tvStatus.setText("Connecting to " + name + "...");
            tvStatus.setTextColor(Color.parseColor("#FACC15"));
        }

        try {
            radioPlayer = new MediaPlayer();
            if (Build.VERSION.SDK_INT >= 21) {
                radioPlayer.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build());
            } else {
                radioPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
            }
            radioPlayer.setDataSource(streamUrl);
            radioPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    isPlaying = true;
                    mp.start();
                    if (tvStatus != null) {
                        tvStatus.setText("Playing: " + name);
                        tvStatus.setTextColor(Color.parseColor("#4ADE80"));
                    }
                    activity.toast("Playing " + name);
                }
            });
            radioPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    isPlaying = false;
                    if (tvStatus != null) {
                        tvStatus.setText("Stream unavailable (" + name + "). Try another station.");
                        tvStatus.setTextColor(Color.parseColor("#F87171"));
                    }
                    stopRadio(false);
                    return true;
                }
            });
            radioPlayer.prepareAsync();
        } catch (final Exception e) {
            isPlaying = false;
            if (tvStatus != null) {
                tvStatus.setText("Radio error: " + e.getMessage());
                tvStatus.setTextColor(Color.parseColor("#F87171"));
            }
        }
    }

    public void stopRadio(boolean updateUi) {
        isPlaying = false;
        currentName = "";
        if (radioPlayer != null) {
            try { if (radioPlayer.isPlaying()) radioPlayer.stop(); } catch (final Exception ignored) {}
            try { radioPlayer.release(); } catch (final Exception ignored) {}
            radioPlayer = null;
        }
        if (updateUi && tvStatus != null) {
            tvStatus.setText("Stopped — Tap any station below");
            tvStatus.setTextColor(Color.parseColor("#CBD5E1"));
        }
    }
}
