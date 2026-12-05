package com.webtoapp.clone;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

final class CloneConfig {

    static final String TAG = "CloneLauncher";
    static final String ASSET_NAME = "clone_config.json";
    static final String LEGACY_SPLASH_IMAGE = "splash_media.png";
    static final String LEGACY_SPLASH_VIDEO = "splash_media.mp4";

    final int schemaVersion;
    final String targetPackage;
    final String originalLauncherActivity;
    final long appVersionCode;
    final Splash splash;
    final Activation activation;
    final Announcement announcement;
    final List<CloneAd> ads;
    final boolean adsEnabled;
    final Labels labels;

    private CloneConfig(JSONObject root) {
        schemaVersion = root.optInt("schemaVersion", 1);
        targetPackage = CloneAd.optString(root, "targetPackage", "");
        originalLauncherActivity = CloneAd.optNullableString(root, "originalLauncherActivity");
        appVersionCode = root.optLong("appVersionCode", 0L);

        labels = Labels.parse(root.optJSONObject("labels"));

        if (schemaVersion >= 2) {
            splash = Splash.parse(root.optJSONObject("splash"));
            activation = Activation.parse(root.optJSONObject("activation"));
            announcement = Announcement.parse(root.optJSONObject("announcement"));
            JSONObject adsRoot = root.optJSONObject("ads");
            adsEnabled = adsRoot != null && adsRoot.optBoolean("enabled", false);
            ads = CloneAd.parseList(adsRoot);
        } else {
            splash = Splash.parseLegacy(root);
            activation = Activation.parseLegacy(root);
            announcement = Announcement.parseLegacy(root);
            adsEnabled = false;
            ads = new ArrayList<>();
        }
    }

    static CloneConfig load(Context context) {
        String json = readAsset(context, ASSET_NAME);
        if (json == null) return null;
        try {
            return new CloneConfig(new JSONObject(json));
        } catch (Exception e) {
            CloneLog.record(context, "config-parse", e);
            return null;
        }
    }

    static String readAsset(Context context, String name) {
        AssetManager assets = context.getAssets();
        InputStream input = null;
        try {
            input = assets.open(name);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), "UTF-8");
        } catch (Exception e) {
            Log.d(TAG, "Asset not available: " + name);
            return null;
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    boolean hasLaunchScreen() {
        return splash.enabled
                || activation.enabled
                || announcement.enabled
                || (adsEnabled && !ads.isEmpty());
    }

    static final class Splash {
        final boolean enabled;
        final String asset;
        final String type;
        final int durationSec;
        final boolean clickToSkip;
        final String orientation;
        final boolean fillScreen;
        final boolean enableAudio;
        final long videoStartMs;
        final long videoEndMs;
        final boolean showCountdown;

        Splash(boolean enabled, String asset, String type, int durationSec, boolean clickToSkip,
               String orientation, boolean fillScreen, boolean enableAudio, long videoStartMs,
               long videoEndMs, boolean showCountdown) {
            this.enabled = enabled;
            this.asset = asset;
            this.type = type;
            this.durationSec = durationSec;
            this.clickToSkip = clickToSkip;
            this.orientation = orientation;
            this.fillScreen = fillScreen;
            this.enableAudio = enableAudio;
            this.videoStartMs = videoStartMs;
            this.videoEndMs = videoEndMs;
            this.showCountdown = showCountdown;
        }

        static Splash parse(JSONObject json) {
            if (json == null) return new Splash(false, null, "IMAGE", 3, true, "PORTRAIT", true, false, 0L, 5000L, true);
            String asset = CloneAd.optNullableString(json, "asset");
            return new Splash(
                    json.optBoolean("enabled", false) && asset != null,
                    asset,
                    CloneAd.optString(json, "type", "IMAGE"),
                    Math.max(0, json.optInt("durationSec", 3)),
                    json.optBoolean("clickToSkip", true),
                    CloneAd.optString(json, "orientation", "PORTRAIT"),
                    json.optBoolean("fillScreen", true),
                    json.optBoolean("enableAudio", false),
                    json.optLong("videoStartMs", 0L),
                    json.optLong("videoEndMs", 5000L),
                    json.optBoolean("showCountdown", true)
            );
        }

        static Splash parseLegacy(JSONObject json) {
            boolean enabled = json.optBoolean("splashEnabled", false);
            String type = CloneAd.optString(json, "splashType", "IMAGE");
            return new Splash(
                    enabled,
                    enabled ? ("VIDEO".equals(type) ? LEGACY_SPLASH_VIDEO : LEGACY_SPLASH_IMAGE) : null,
                    type,
                    Math.max(0, json.optInt("splashDuration", 3)),
                    json.optBoolean("splashClickToSkip", true),
                    CloneAd.optString(json, "splashOrientation", "PORTRAIT"),
                    json.optBoolean("splashFillScreen", true),
                    json.optBoolean("splashEnableAudio", false),
                    json.optLong("splashVideoStartMs", 0L),
                    json.optLong("splashVideoEndMs", 5000L),
                    true
            );
        }
    }

    static final class Activation {
        final boolean enabled;
        final List<String> codes;
        final boolean requireEveryTime;
        final String dialogTitle;
        final String dialogSubtitle;
        final String dialogInputLabel;
        final String dialogButtonText;
        final boolean remoteEnabled;
        final String remoteVerifyUrl;
        final String remoteOfflinePolicy;

        Activation(boolean enabled, List<String> codes, boolean requireEveryTime, String dialogTitle,
                   String dialogSubtitle, String dialogInputLabel, String dialogButtonText,
                   boolean remoteEnabled, String remoteVerifyUrl, String remoteOfflinePolicy) {
            this.enabled = enabled;
            this.codes = codes;
            this.requireEveryTime = requireEveryTime;
            this.dialogTitle = dialogTitle;
            this.dialogSubtitle = dialogSubtitle;
            this.dialogInputLabel = dialogInputLabel;
            this.dialogButtonText = dialogButtonText;
            this.remoteEnabled = remoteEnabled;
            this.remoteVerifyUrl = remoteVerifyUrl;
            this.remoteOfflinePolicy = remoteOfflinePolicy;
        }

        static Activation parse(JSONObject json) {
            if (json == null) return empty();
            JSONObject dialog = json.optJSONObject("dialog");
            JSONObject remote = json.optJSONObject("remote");
            return new Activation(
                    json.optBoolean("enabled", false),
                    CloneAd.toStringList(json.optJSONArray("codes")),
                    json.optBoolean("requireEveryTime", false),
                    CloneAd.optString(dialog, "title", ""),
                    CloneAd.optString(dialog, "subtitle", ""),
                    CloneAd.optString(dialog, "inputLabel", ""),
                    CloneAd.optString(dialog, "buttonText", ""),
                    remote != null && remote.optBoolean("enabled", false),
                    CloneAd.optString(remote, "verifyUrl", ""),
                    CloneAd.optString(remote, "offlinePolicy", "ALLOW_CACHED")
            );
        }

        static Activation parseLegacy(JSONObject json) {
            JSONObject dialog = json.optJSONObject("activationDialog");
            return new Activation(
                    json.optBoolean("activationEnabled", false),
                    CloneAd.toStringList(json.optJSONArray("activationCodes")),
                    json.optBoolean("activationRequireEveryTime", false),
                    CloneAd.optString(dialog, "title", ""),
                    CloneAd.optString(dialog, "subtitle", ""),
                    CloneAd.optString(dialog, "inputLabel", ""),
                    CloneAd.optString(dialog, "buttonText", ""),
                    json.optBoolean("remoteActivationEnabled", false),
                    CloneAd.optString(json, "remoteVerifyUrl", ""),
                    CloneAd.optString(json, "remoteOfflinePolicy", "ALLOW_CACHED")
            );
        }

        static Activation empty() {
            return new Activation(false, new ArrayList<String>(), false, "", "", "", "",
                    false, "", "ALLOW_CACHED");
        }
    }

    static final class Announcement {
        final boolean enabled;
        final String title;
        final String content;
        final boolean contentIsHtml;
        final String linkUrl;
        final String linkText;
        final boolean showOnce;

        Announcement(boolean enabled, String title, String content, boolean contentIsHtml,
                     String linkUrl, String linkText, boolean showOnce) {
            this.enabled = enabled;
            this.title = title;
            this.content = content;
            this.contentIsHtml = contentIsHtml;
            this.linkUrl = linkUrl;
            this.linkText = linkText;
            this.showOnce = showOnce;
        }

        static Announcement parse(JSONObject json) {
            if (json == null) return new Announcement(false, "", "", false, "", "", true);
            String title = CloneAd.optString(json, "title", "");
            return new Announcement(
                    json.optBoolean("enabled", false) && !title.isEmpty(),
                    title,
                    CloneAd.optString(json, "content", ""),
                    json.optBoolean("contentIsHtml", false),
                    CloneAd.optString(json, "linkUrl", ""),
                    CloneAd.optString(json, "linkText", ""),
                    json.optBoolean("showOnce", true)
            );
        }

        static Announcement parseLegacy(JSONObject json) {
            String title = CloneAd.optString(json, "announcementTitle", "");
            return new Announcement(
                    json.optBoolean("announcementEnabled", false) && !title.isEmpty(),
                    title,
                    CloneAd.optString(json, "announcementContent", ""),
                    json.optBoolean("announcementContentIsHtml", false),
                    CloneAd.optString(json, "announcementLinkUrl", ""),
                    CloneAd.optString(json, "announcementLinkText", ""),
                    true
            );
        }
    }
    static final class Labels {
        final String neverShowAgain;
        final String closeCountdown;
        final String activationTitle;
        final String activationSubtitle;
        final String activationInputLabel;
        final String activationButton;
        final String activationInvalid;
        final String activationSuccess;
        final String launchFailedTitle;
        final String launchFailedMessage;
        final String copyLog;
        final String logCopied;
        final String logEmpty;
        final String retry;
        final String close;
        final String cancel;
        final String linkFailed;
        final String linkUnsafe;
        final String linksTitle;

        Labels(String neverShowAgain, String closeCountdown, String activationTitle,
               String activationSubtitle, String activationInputLabel, String activationButton,
               String activationInvalid, String activationSuccess, String launchFailedTitle,
               String launchFailedMessage, String copyLog, String logCopied, String logEmpty,
               String retry, String close, String cancel, String linkFailed,
               String linkUnsafe, String linksTitle) {
            this.neverShowAgain = neverShowAgain;
            this.closeCountdown = closeCountdown;
            this.activationTitle = activationTitle;
            this.activationSubtitle = activationSubtitle;
            this.activationInputLabel = activationInputLabel;
            this.activationButton = activationButton;
            this.activationInvalid = activationInvalid;
            this.activationSuccess = activationSuccess;
            this.launchFailedTitle = launchFailedTitle;
            this.launchFailedMessage = launchFailedMessage;
            this.copyLog = copyLog;
            this.logCopied = logCopied;
            this.logEmpty = logEmpty;
            this.retry = retry;
            this.close = close;
            this.cancel = cancel;
            this.linkFailed = linkFailed;
            this.linkUnsafe = linkUnsafe;
            this.linksTitle = linksTitle;
        }

        static final Labels DEFAULTS = new Labels(
                "Don't show again", "Close (%d)", "Activation required",
                "Enter the activation code to continue", "Activation code", "Activate",
                "Invalid activation code", "Activated", "This copy could not start the original app",
                "The launcher could not find the app's entry point. Retry, or copy the log and report it.",
                "Copy log", "Log copied", "No entries yet", "Retry", "Close", "Cancel",
                "Could not open the link", "This link is not secure (no HTTPS)",
                "Links");

        static Labels parse(JSONObject json) {
            if (json == null) return DEFAULTS;
            return new Labels(
                    value(json, "neverShowAgain", DEFAULTS.neverShowAgain),
                    value(json, "closeCountdown", DEFAULTS.closeCountdown),
                    value(json, "activationTitle", DEFAULTS.activationTitle),
                    value(json, "activationSubtitle", DEFAULTS.activationSubtitle),
                    value(json, "activationInputLabel", DEFAULTS.activationInputLabel),
                    value(json, "activationButton", DEFAULTS.activationButton),
                    value(json, "activationInvalid", DEFAULTS.activationInvalid),
                    value(json, "activationSuccess", DEFAULTS.activationSuccess),
                    value(json, "launchFailedTitle", DEFAULTS.launchFailedTitle),
                    value(json, "launchFailedMessage", DEFAULTS.launchFailedMessage),
                    value(json, "copyLog", DEFAULTS.copyLog),
                    value(json, "logCopied", DEFAULTS.logCopied),
                    value(json, "logEmpty", DEFAULTS.logEmpty),
                    value(json, "retry", DEFAULTS.retry),
                    value(json, "close", DEFAULTS.close),
                    value(json, "cancel", DEFAULTS.cancel),
                    value(json, "linkFailed", DEFAULTS.linkFailed),
                    value(json, "linkUnsafe", DEFAULTS.linkUnsafe),
                    value(json, "linksTitle", DEFAULTS.linksTitle)
            );
        }

        private static String value(JSONObject json, String key, String fallback) {
            String resolved = CloneAd.optString(json, key, "");
            return resolved.isEmpty() ? fallback : resolved;
        }
    }
}
