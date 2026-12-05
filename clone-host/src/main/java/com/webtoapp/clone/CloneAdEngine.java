package com.webtoapp.clone;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class CloneAdEngine {

    private CloneAdEngine() {
    }

    static List<CloneAd> due(Context context, CloneConfig config, ClonePrefs prefs) {
        List<CloneAd> result = new ArrayList<>();
        if (!config.adsEnabled) return result;
        int launchCount = prefs.launchCount();
        long now = System.currentTimeMillis();
        long versionCode = currentVersionCode(context, config);
        String language = Locale.getDefault().getLanguage();
        for (CloneAd ad : config.ads) {
            if (!ad.enabled) continue;
            if (prefs.adNeverShow(ad.id)) continue;
            if (!matchesTargeting(ad, versionCode, language)) continue;
            if (!withinWindow(ad, now)) continue;
            if (!triggerDue(ad, prefs, versionCode, launchCount)) continue;
            result.add(ad);
        }
        Collections.sort(result, new Comparator<CloneAd>() {
            @Override
            public int compare(CloneAd left, CloneAd right) {
                return right.priority - left.priority;
            }
        });
        return result;
    }

    private static long currentVersionCode(Context context, CloneConfig config) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            long code;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                code = info.getLongVersionCode();
            } else {
                code = info.versionCode;
            }
            return code > 0 ? code : config.appVersionCode;
        } catch (Exception e) {
            return config.appVersionCode;
        }
    }

    private static boolean matchesTargeting(CloneAd ad, long versionCode, String language) {
        CloneAd.Targeting targeting = ad.targeting;
        if (targeting.minAppVersionCode > 0 && versionCode < targeting.minAppVersionCode) return false;
        if (targeting.maxAppVersionCode > 0 && versionCode > targeting.maxAppVersionCode) return false;
        if (targeting.minAndroidSdk > 0 && Build.VERSION.SDK_INT < targeting.minAndroidSdk) return false;
        if (targeting.maxAndroidSdk > 0 && Build.VERSION.SDK_INT > targeting.maxAndroidSdk) return false;
        if (!targeting.languages.isEmpty()) {
            boolean matched = false;
            for (String candidate : targeting.languages) {
                if (candidate.equalsIgnoreCase(language)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) return false;
        }
        return true;
    }

    private static boolean withinWindow(CloneAd ad, long now) {
        CloneAd.Schedule schedule = ad.schedule;
        if (schedule.startAtMs > 0 && now < schedule.startAtMs) return false;
        if (schedule.endAtMs > 0 && now > schedule.endAtMs) return false;
        if (CloneAd.TRIGGER_SCHEDULED.equals(schedule.trigger)) {
            return schedule.startAtMs > 0 || schedule.endAtMs > 0;
        }
        return true;
    }

    private static boolean triggerDue(CloneAd ad, ClonePrefs prefs, long versionCode, int launchCount) {
        CloneAd.Schedule schedule = ad.schedule;
        String trigger = schedule.trigger;
        if (CloneAd.TRIGGER_FIRST_LAUNCH.equals(trigger)) {
            return launchCount <= 1;
        }
        if (CloneAd.TRIGGER_ONCE.equals(trigger)) {
            return prefs.adShowCount(ad.id) == 0;
        }
        if (CloneAd.TRIGGER_EVERY_N_LAUNCHES.equals(trigger)) {
            return launchCount > 0 && launchCount % schedule.everyNLaunches == 0;
        }
        if (CloneAd.TRIGGER_ON_UPDATE.equals(trigger)) {
            long shownVersion = prefs.adShownVersion(ad.id);
            return shownVersion >= 0 && shownVersion != versionCode;
        }
        return true;
    }
}
