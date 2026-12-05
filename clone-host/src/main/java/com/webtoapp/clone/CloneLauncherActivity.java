package com.webtoapp.clone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CloneLauncherActivity extends Activity {

    private static final long WATCHDOG_MS = 25000L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private CloneConfig config;
    private ClonePrefs prefs;
    private boolean launched;
    private CloneConfig.Labels labels = CloneConfig.Labels.DEFAULTS;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Exception ignored) {
        }

        try {
            prefs = new ClonePrefs(this);
            config = CloneConfig.load(this);
        } catch (Throwable error) {
            CloneLog.record(this, "config-load", error);
            config = null;
        }

        if (config != null) {
            labels = config.labels;
        }

        if (savedInstanceState != null) {
            launchTarget();
            return;
        }
        if (config == null || !config.hasLaunchScreen()) {
            launchTarget();
            return;
        }

        try {
            prefs.bumpLaunchCount();
            prefs.setLastVersionCode(currentVersionCode());
        } catch (Throwable error) {
            CloneLog.record(this, "launch-counter", error);
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                CloneLog.record(CloneLauncherActivity.this, "watchdog",
                        "Launch screen exceeded " + WATCHDOG_MS + "ms, handing off");
                launchTarget();
            }
        }, WATCHDOG_MS);

        startFlow();
    }

    private void startFlow() {
        try {
            startActivation();
        } catch (Throwable error) {
            CloneLog.record(this, "activation", error);
            startAnnouncement();
        }
    }

    private void startActivation() {
        final CloneConfig.Activation activation = config.activation;
        if (!activation.enabled || (activation.codes.isEmpty() && !activation.remoteEnabled)) {
            startAnnouncement();
            return;
        }
        if (activation.requireEveryTime) {
            prefs.clearActivation();
        }
        if (activation.remoteEnabled) {
            if (prefs.isActivated()) {
                CloneRemoteVerifier.verify(this, activation, prefs, "", true,
                        new CloneRemoteVerifier.Callback() {
                            @Override
                            public void onResult(boolean activated) {
                                if (activated) {
                                    startAnnouncement();
                                } else {
                                    showActivationDialog();
                                }
                            }
                        });
            } else {
                showActivationDialog();
            }
            return;
        }
        if (prefs.isActivated()) {
            startAnnouncement();
        } else {
            showActivationDialog();
        }
    }

    private void showActivationDialog() {
        final CloneConfig.Activation activation = config.activation;
        String title = activation.dialogTitle.isEmpty()
                ? labels.activationTitle : activation.dialogTitle;
        String subtitle = activation.dialogSubtitle.isEmpty()
                ? labels.activationSubtitle : activation.dialogSubtitle;
        String inputLabel = activation.dialogInputLabel.isEmpty()
                ? labels.activationInputLabel : activation.dialogInputLabel;
        String buttonText = activation.dialogButtonText.isEmpty()
                ? labels.activationButton : activation.dialogButtonText;

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        container.setPadding(pad, dp(8), pad, dp(8));

        TextView subtitleView = new TextView(this);
        subtitleView.setText(subtitle);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        container.addView(subtitleView, matchWrap());

        final EditText input = new EditText(this);
        input.setHint(inputLabel);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams inputParams = matchWrap();
        inputParams.topMargin = dp(10);
        container.addView(input, inputParams);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(container)
                .setCancelable(false)
                .setPositiveButton(buttonText, null)
                .setNegativeButton(labels.cancel, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        finishAndRemoveTask();
                    }
                })
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                final String code = input.getText().toString().trim();
                if (TextUtils.isEmpty(code)) {
                    input.setError(labels.activationSubtitle);
                    return;
                }
                if (activation.remoteEnabled) {
                    CloneRemoteVerifier.verify(CloneLauncherActivity.this, activation, prefs, code,
                            false, new CloneRemoteVerifier.Callback() {
                                @Override
                                public void onResult(boolean activated) {
                                    if (activated) {
                                        prefs.saveActivation();
                                        dialog.dismiss();
                                        startAnnouncement();
                                    } else {
                                        input.setError(labels.activationInvalid);
                                    }
                                }
                            });
                    return;
                }
                if (CloneAdRenderer.matches(activation.codes, code)) {
                    prefs.saveActivation();
                    dialog.dismiss();
                    startAnnouncement();
                } else {
                    input.setError(labels.activationInvalid);
                }
            }
        });
    }

    private void startAnnouncement() {
        try {
            final CloneConfig.Announcement announcement = config.announcement;
            if (!announcement.enabled || announcement.title.isEmpty()) {
                startAds();
                return;
            }
            if (announcement.showOnce && prefs.announcementShown()) {
                startAds();
                return;
            }

            LinearLayout container = new LinearLayout(this);
            container.setOrientation(LinearLayout.VERTICAL);
            int pad = dp(20);
            container.setPadding(pad, dp(8), pad, dp(8));

            TextView contentView = new TextView(this);
            if (announcement.contentIsHtml) {
                contentView.setText(Html.fromHtml(announcement.content));
            } else {
                contentView.setText(announcement.content);
            }
            contentView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            container.addView(contentView, matchWrap());

            AlertDialog.Builder builder = new AlertDialog.Builder(this)
                    .setTitle(announcement.title)
                    .setView(container)
                    .setCancelable(false);

            final DialogInterface.OnClickListener advance = new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    if (announcement.showOnce) prefs.markAnnouncementShown();
                    startAds();
                }
            };

            if (!announcement.linkText.isEmpty() && !announcement.linkUrl.isEmpty()) {
                builder.setPositiveButton(announcement.linkText, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        try {
                            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(announcement.linkUrl));
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                        } catch (Exception e) {
                            CloneLog.record(CloneLauncherActivity.this, "announcement-link", e);
                        }
                        advance.onClick(dialog, which);
                    }
                });
                builder.setNegativeButton(labels.close, advance);
            } else {
                builder.setPositiveButton("OK", advance);
            }
            builder.create().show();
        } catch (Throwable error) {
            CloneLog.record(this, "announcement", error);
            startAds();
        }
    }

    private void startAds() {
        try {
            final List<CloneAd> due = CloneAdEngine.due(this, config, prefs);
            showNextAd(due, 0);
        } catch (Throwable error) {
            CloneLog.record(this, "ads", error);
            startSplash();
        }
    }

    private void showNextAd(final List<CloneAd> due, final int index) {
        if (index >= due.size()) {
            startSplash();
            return;
        }
        final CloneAd ad = due.get(index);
        Runnable present = new Runnable() {
            @Override
            public void run() {
                try {
                    CloneAdRenderer.show(CloneLauncherActivity.this, ad, prefs, labels,
                            new CloneAdRenderer.Callback() {
                                @Override
                                public void onClosed(boolean activationSatisfied) {
                                    try {
                                        prefs.markAdShown(ad.id, currentVersionCode());
                                    } catch (Exception e) {
                                        CloneLog.record(CloneLauncherActivity.this, "ad-state", e);
                                    }
                                    showNextAd(due, index + 1);
                                }
                            });
                } catch (Throwable error) {
                    CloneLog.record(CloneLauncherActivity.this, "ad-render", error);
                    showNextAd(due, index + 1);
                }
            }
        };
        if (ad.schedule.delayMs > 0) {
            handler.postDelayed(present, ad.schedule.delayMs);
        } else {
            present.run();
        }
    }

    private void startSplash() {
        try {
            final CloneConfig.Splash splash = config.splash;
            if (!splash.enabled || splash.asset == null) {
                launchTarget();
                return;
            }
            File media = CloneMedia.resolve(this, splash.asset);
            if (media == null) {
                CloneLog.record(this, "splash", "Splash media unavailable: " + splash.asset);
                launchTarget();
                return;
            }
            if ("LANDSCAPE".equals(splash.orientation)) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            } else {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            }
            showSplashView(splash, media);
        } catch (Throwable error) {
            CloneLog.record(this, "splash", error);
            launchTarget();
        }
    }

    private void showSplashView(final CloneConfig.Splash splash, File media) {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        final boolean isVideo = "VIDEO".equals(splash.type);
        if (isVideo) {
            VideoView video = new VideoView(this);
            video.setVideoPath(media.getAbsolutePath());
            video.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer player) {
                    try {
                        if (!splash.enableAudio) player.setVolume(0f, 0f);
                        if (splash.videoStartMs > 0) player.seekTo((int) splash.videoStartMs);
                        player.start();
                    } catch (Exception e) {
                        CloneLog.record(CloneLauncherActivity.this, "splash-video", e);
                        launchTarget();
                    }
                }
            });
            video.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer player) {
                    launchTarget();
                }
            });
            video.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer player, int what, int extra) {
                    CloneLog.record(CloneLauncherActivity.this, "splash-video-error",
                            "what=" + what + " extra=" + extra);
                    launchTarget();
                    return true;
                }
            });
            root.addView(video, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            long endMs = splash.videoEndMs;
            if (endMs > splash.videoStartMs) {
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        launchTarget();
                    }
                }, endMs - splash.videoStartMs);
            }
        } else {
            ImageView image = new ImageView(this);
            image.setScaleType(splash.fillScreen
                    ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
            if (CloneMedia.isGif(splash.asset)) {
                CloneGifView gif = new CloneGifView(this, media,
                        getResources().getDisplayMetrics().widthPixels);
                if (gif.isReady()) {
                    root.addView(gif, new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                } else {
                    image.setImageURI(Uri.fromFile(media));
                    root.addView(image, new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                }
            } else {
                image.setImageURI(Uri.fromFile(media));
                root.addView(image, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            }
        }

        final TextView countdown = new TextView(this);
        countdown.setTextColor(Color.WHITE);
        countdown.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        countdown.setPadding(dp(12), dp(6), dp(12), dp(6));
        countdown.setBackgroundColor(0x99000000);
        countdown.setVisibility(View.GONE);
        FrameLayout.LayoutParams countdownParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        countdownParams.setMargins(0, dp(16), dp(16), 0);
        root.addView(countdown, countdownParams);

        if (splash.clickToSkip) {
            root.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    launchTarget();
                }
            });
        }

        setContentView(root);

        if (!isVideo && splash.durationSec > 0) {
            final int[] remaining = new int[]{splash.durationSec};
            if (splash.showCountdown) {
                countdown.setVisibility(View.VISIBLE);
                countdown.setText(remaining[0] + "s");
            }
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    remaining[0]--;
                    if (remaining[0] > 0) {
                        if (splash.showCountdown) countdown.setText(remaining[0] + "s");
                        handler.postDelayed(this, 1000L);
                    } else {
                        launchTarget();
                    }
                }
            }, 1000L);
        } else if (!isVideo) {
            launchTarget();
        }
    }

    private void launchTarget() {
        if (launched) return;
        launched = true;
        handler.removeCallbacksAndMessages(null);

        String activityName = config == null ? null : config.originalLauncherActivity;
        if (tryStartActivity(activityName)) {
            finishAndRemoveTask();
            return;
        }
        String discovered = discoverLaunchableActivity();
        if (discovered != null && tryStartActivity(discovered)) {
            finishAndRemoveTask();
            return;
        }
        CloneLog.record(this, "launch-target", "No launchable activity found for " + getPackageName());
        showFailureScreen();
    }

    private boolean tryStartActivity(String activityName) {
        if (activityName == null || activityName.isEmpty()) return false;
        try {
            Intent intent = new Intent();
            if (activityName.startsWith(".")) {
                intent.setClassName(this, getPackageName() + activityName);
            } else {
                intent.setClassName(getPackageName(), activityName);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            return true;
        } catch (Exception e) {
            CloneLog.record(this, "launch-target(" + activityName + ")", e);
            return false;
        }
    }

    private String discoverLaunchableActivity() {
        try {
            PackageInfo info;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                info = getPackageManager().getPackageInfo(getPackageName(),
                        android.content.pm.PackageManager.PackageInfoFlags.of(
                                android.content.pm.PackageManager.GET_ACTIVITIES));
            } else {
                info = getPackageManager().getPackageInfo(getPackageName(),
                        android.content.pm.PackageManager.GET_ACTIVITIES);
            }
            if (info == null || info.activities == null) return null;
            List<String> candidates = new ArrayList<>();
            for (ActivityInfo activity : info.activities) {
                if (activity.name == null) continue;
                if (activity.name.equals(getClass().getName())) continue;
                candidates.add(activity.name);
            }
            if (candidates.isEmpty()) return null;
            for (String candidate : candidates) {
                if (candidate.toLowerCase(Locale.US).contains("launcher")) return candidate;
            }
            return candidates.get(0);
        } catch (Exception e) {
            CloneLog.record(this, "discover-activity", e);
            return null;
        }
    }

    private void showFailureScreen() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER);
        container.setBackgroundColor(0xFF12141A);
        int pad = dp(24);
        container.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText(labels.launchFailedTitle);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        container.addView(title, matchWrap());

        TextView message = new TextView(this);
        message.setText(labels.launchFailedMessage);
        message.setTextColor(0xFFB9BFCB);
        message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        message.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams messageParams = matchWrap();
        messageParams.topMargin = dp(10);
        container.addView(message, messageParams);

        Button retry = new Button(this);
        retry.setText(labels.retry);
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launched = false;
                launchTarget();
            }
        });
        LinearLayout.LayoutParams retryParams = matchWrap();
        retryParams.topMargin = dp(18);
        container.addView(retry, retryParams);

        Button copy = new Button(this);
        copy.setText(labels.copyLog);
        copy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                copyLogToClipboard();
            }
        });
        container.addView(copy, matchWrap());

        setContentView(container);
    }

    private void copyLogToClipboard() {
        try {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) return;
            String log = CloneLog.readAll(this);
            clipboard.setPrimaryClip(ClipData.newPlainText("clone log",
                    log.isEmpty() ? labels.logEmpty : log));
            Toast.makeText(this, labels.logCopied, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            CloneLog.record(this, "copy-log", e);
        }
    }

    private long currentVersionCode() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return info.getLongVersionCode();
            }
            return info.versionCode;
        } catch (Exception e) {
            return config == null ? 0L : config.appVersionCode;
        }
    }

    @Override
    public void onBackPressed() {
        launchTarget();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }
}
