package com.webtoapp.clone;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.UUID;

final class ClonePrefs {

    private static final String PREFS_NAME = "clone_launcher";
    private static final String KEY_LAUNCH_COUNT = "launch_count";
    private static final String KEY_LAST_VERSION = "last_version_code";
    private static final String KEY_DEVICE_ID = "device_id";

    private final SharedPreferences prefs;
    private final long appId;

    ClonePrefs(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        appId = Math.abs((long) context.getPackageName().hashCode());
    }

    int launchCount() {
        return prefs.getInt(KEY_LAUNCH_COUNT, 0);
    }

    int bumpLaunchCount() {
        int next = launchCount() + 1;
        prefs.edit().putInt(KEY_LAUNCH_COUNT, next).apply();
        return next;
    }

    long lastVersionCode() {
        return prefs.getLong(KEY_LAST_VERSION, 0L);
    }

    void setLastVersionCode(long versionCode) {
        prefs.edit().putLong(KEY_LAST_VERSION, versionCode).apply();
    }

    boolean isActivated() {
        return prefs.getBoolean("activated_" + appId, false);
    }

    void saveActivation() {
        prefs.edit()
                .putBoolean("activated_" + appId, true)
                .putLong("activated_time_" + appId, System.currentTimeMillis())
                .apply();
    }

    void clearActivation() {
        prefs.edit()
                .remove("activated_" + appId)
                .remove("activated_time_" + appId)
                .apply();
    }

    int adShowCount(String adId) {
        return prefs.getInt("ad_count_" + adId, 0);
    }

    void markAdShown(String adId, long versionCode) {
        prefs.edit()
                .putInt("ad_count_" + adId, adShowCount(adId) + 1)
                .putLong("ad_version_" + adId, versionCode)
                .putLong("ad_time_" + adId, System.currentTimeMillis())
                .apply();
    }

    long adShownVersion(String adId) {
        return prefs.getLong("ad_version_" + adId, -1L);
    }

    boolean adNeverShow(String adId) {
        return prefs.getBoolean("ad_never_" + adId, false);
    }

    void markAdNeverShow(String adId) {
        prefs.edit().putBoolean("ad_never_" + adId, true).apply();
    }

    boolean announcementShown() {
        return prefs.getBoolean("announcement_shown", false);
    }

    void markAnnouncementShown() {
        prefs.edit().putBoolean("announcement_shown", true).apply();
    }

    void resetAdState() {
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith("ad_count_") || key.startsWith("ad_version_")
                    || key.startsWith("ad_time_") || key.startsWith("ad_never_")
                    || key.equals("announcement_shown")) {
                editor.remove(key);
            }
        }
        editor.apply();
    }

    String deviceId() {
        String id = prefs.getString(KEY_DEVICE_ID, null);
        if (id == null) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString(KEY_DEVICE_ID, id).apply();
        }
        return id;
    }
}
