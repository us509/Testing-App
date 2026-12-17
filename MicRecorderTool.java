package com.us.testingapp;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;

public class MicRecorderTool {

    private static final int REQ_RECORD_AUDIO = 2001;

    private final MainActivity activity;
    private MediaRecorder voiceRecorder;
    private MediaPlayer voicePlayer;
    private boolean isRecording = false;
    private boolean isPlayingVoice = false;
    private long recordStartMs = 0L;
    private File currentRecFile;
    private String playingRecPath = "";

    private TextView tvStatus;
    private Button btnRecToggle;
    private LinearLayout recListBox;

    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isRecording) return;
            long sec = Math.max(0L, (System.currentTimeMillis() - recordStartMs) / 1000L);
            if (tvStatus != null) {
                tvStatus.setText("Recording... " + activity.formatDuration(sec));
                tvStatus.setTextColor(Color.parseColor("#F87171"));
            }
            activity.getMainHandler().postDelayed(this, 500L);
        }
    };

    public MicRecorderTool(MainActivity activity) {
        this.activity = activity;
    }

    public View buildView() {
        ScrollView sv = new ScrollView(activity);
        sv.setFillViewport(true);
        LinearLayout box = activity.makeTabContainer();

        LinearLayout card = activity.makeCard();
        card.addView(activity.makeCardTitle("Mic Voice Recorder"));

        tvStatus = new TextView(activity);
        tvStatus.setText(isRecording ? "Recording..." : "Ready — Tap Record and speak");
        tvStatus.setTextColor(Color.parseColor(isRecording ? "#F87171" : "#CBD5E1"));
        tvStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(tvStatus);

        btnRecToggle = activity.makeActionButton(
                isRecording ? "Stop Recording" : "Start Recording",
                isRecording ? "#DC2626" : "#059669");
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = activity.dp(10);
        btnRecToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (isRecording) {
                    stopRecording(true);
                } else {
                    startRecording();
                }
            }
        });
        card.addView(btnRecToggle, rlp);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = activity.dp(8);

        Button bStopPlay = activity.makeActionButton("Stop Playback", "#475569");
        bStopPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopPlayback();
                if (tvStatus != null && !isRecording) {
                    tvStatus.setText("Playback stopped");
                    tvStatus.setTextColor(Color.parseColor("#CBD5E1"));
                }
                refreshList();
            }
        });

        Button bClearAll = activity.makeActionButton("Delete All", "#B91C1C");
        bClearAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopPlayback();
                File[] fls = getRecordingsDir().listFiles();
                int count = 0;
                if (fls != null) {
                    for (File f : fls) {
                        if (f.isFile() && f.delete()) count++;
                    }
                }
                refreshList();
                activity.toast("Deleted " + count + " recording(s)");
            }
        });

        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        p1.rightMargin = activity.dp(6);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
        p2.leftMargin = activity.dp(6);
        row.addView(bStopPlay, p1);
        row.addView(bClearAll, p2);
        card.addView(row, rowLp);
        box.addView(card);

        LinearLayout listCard = activity.makeCard();
        LinearLayout.LayoutParams lclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lclp.topMargin = activity.dp(10);
        listCard.addView(activity.makeCardTitle("Saved Recordings (Tap to Listen)"));

        recListBox = new LinearLayout(activity);
        recListBox.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(recListBox);
        box.addView(listCard, lclp);

        sv.addView(box);
        refreshList();
        return sv;
    }

    public void onPermissionResult(int requestCode, int[] grantResults) {
        if (requestCode == REQ_RECORD_AUDIO) {
            if (grantResults != null && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                activity.toast("Microphone permission granted. Tap Record again.");
            } else {
                activity.toast("Microphone permission is required to record voice");
            }
        }
    }

    private File getRecordingsDir() {
        File dir = new File(activity.getFilesDir(), "voice_recordings");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void startRecording() {
        if (Build.VERSION.SDK_INT >= 23
                && activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_RECORD_AUDIO);
            return;
        }
        activity.stopAudioForMic();
        stopPlayback();

        try {
            String stamp = new SimpleDateFormat("ddMMM_HHmmss", Locale.US).format(new Date());
            currentRecFile = new File(getRecordingsDir(), "Voice_" + stamp + ".m4a");

            voiceRecorder = new MediaRecorder();
            voiceRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            voiceRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            voiceRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            voiceRecorder.setAudioEncodingBitRate(128000);
            voiceRecorder.setAudioSamplingRate(44100);
            voiceRecorder.setOutputFile(currentRecFile.getAbsolutePath());
            voiceRecorder.prepare();
            voiceRecorder.start();

            isRecording = true;
            recordStartMs = System.currentTimeMillis();
            if (btnRecToggle != null) {
                btnRecToggle.setText("Stop Recording");
                activity.setRoundedBg(btnRecToggle, "#DC2626", 10);
            }
            activity.getMainHandler().removeCallbacks(timerRunnable);
            activity.getMainHandler().post(timerRunnable);
            activity.toast("Recording started — speak now");
        } catch (final Exception e) {
            isRecording = false;
            releaseRecorderOnly();
            activity.toast("Mic error: " + e.getMessage());
        }
    }

    public void stopRecording(boolean refreshUi) {
        if (!isRecording) return;
        isRecording = false;
        activity.getMainHandler().removeCallbacks(timerRunnable);
        try {
            if (voiceRecorder != null) {
                voiceRecorder.stop();
            }
        } catch (final Exception ignored) {
            if (currentRecFile != null && currentRecFile.exists() && currentRecFile.length() < 512) {
                currentRecFile.delete();
            }
        }
        releaseRecorderOnly();
        if (refreshUi) {
            if (btnRecToggle != null) {
                btnRecToggle.setText("Start Recording");
                activity.setRoundedBg(btnRecToggle, "#059669", 10);
            }
            if (tvStatus != null) {
                tvStatus.setText("Recording saved! Tap below to listen.");
                tvStatus.setTextColor(Color.parseColor("#4ADE80"));
            }
            refreshList();
            activity.toast("Recording saved");
        }
    }

    private void releaseRecorderOnly() {
        if (voiceRecorder != null) {
            try { voiceRecorder.reset(); } catch (final Exception ignored) {}
            try { voiceRecorder.release(); } catch (final Exception ignored) {}
            voiceRecorder = null;
        }
    }

    private void refreshList() {
        if (recListBox == null) return;
        recListBox.removeAllViews();
        File[] files = getRecordingsDir().listFiles();
        if (files == null || files.length == 0) {
            TextView empty = new TextView(activity);
            empty.setText("No recordings yet. Tap Start Recording above.");
            empty.setTextColor(Color.parseColor("#94A3B8"));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            recListBox.addView(empty);
            return;
        }
        Arrays.sort(files, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
        for (final File f : files) {
            if (!f.isFile()) continue;
            LinearLayout itemRow = new LinearLayout(activity);
            itemRow.setOrientation(LinearLayout.HORIZONTAL);
            itemRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = activity.dp(6);

            boolean playingThis = isPlayingVoice && f.getAbsolutePath().equals(playingRecPath);
            Button bPlay = activity.makeActionButton(
                    (playingThis ? "Stop: " : "Play: ") + f.getName() + " (" + activity.formatSize(f.length()) + ")",
                    playingThis ? "#D97706" : "#0284C7");
            bPlay.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (isPlayingVoice && f.getAbsolutePath().equals(playingRecPath)) {
                        stopPlayback();
                        refreshList();
                    } else {
                        playFile(f);
                    }
                }
            });

            Button bDel = activity.makeActionButton("Del", "#DC2626");
            bDel.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (isPlayingVoice && f.getAbsolutePath().equals(playingRecPath)) {
                        stopPlayback();
                    }
                    f.delete();
                    refreshList();
                    activity.toast("Recording deleted");
                }
            });

            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            plp.rightMargin = activity.dp(6);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(activity.dp(64), ViewGroup.LayoutParams.WRAP_CONTENT);
            itemRow.addView(bPlay, plp);
            itemRow.addView(bDel, dlp);
            recListBox.addView(itemRow, ilp);
        }
    }

    private void playFile(final File file) {
        activity.stopAudioForMic();
        stopRecording(true);
        stopPlayback();
        try {
            voicePlayer = new MediaPlayer();
            voicePlayer.setDataSource(file.getAbsolutePath());
            voicePlayer.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    stopPlayback();
                    if (tvStatus != null) {
                        tvStatus.setText("Finished playing " + file.getName());
                        tvStatus.setTextColor(Color.parseColor("#CBD5E1"));
                    }
                    refreshList();
                }
            });
            voicePlayer.prepare();
            voicePlayer.start();
            isPlayingVoice = true;
            playingRecPath = file.getAbsolutePath();
            if (tvStatus != null) {
                tvStatus.setText("Playing: " + file.getName());
                tvStatus.setTextColor(Color.parseColor("#38BDF8"));
            }
            refreshList();
        } catch (final Exception e) {
            stopPlayback();
            activity.toast("Playback error: " + e.getMessage());
        }
    }

    public void stopPlayback() {
        isPlayingVoice = false;
        playingRecPath = "";
        if (voicePlayer != null) {
            try { if (voicePlayer.isPlaying()) voicePlayer.stop(); } catch (final Exception ignored) {}
            try { voicePlayer.release(); } catch (final Exception ignored) {}
            voicePlayer = null;
        }
    }
}
