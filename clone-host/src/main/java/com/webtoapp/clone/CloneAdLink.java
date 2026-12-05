package com.webtoapp.clone;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class CloneAdLink {

    static final int MAX_LINKS = 20;

    static final String KIND_AUTO = "AUTO";
    static final String KIND_WEB = "WEB";
    static final String KIND_APP = "APP";
    static final String KIND_STORE = "STORE";
    static final String KIND_EMAIL = "EMAIL";
    static final String KIND_PHONE = "PHONE";
    static final String KIND_SMS = "SMS";
    static final String KIND_TELEGRAM = "TELEGRAM";
    static final String KIND_WHATSAPP = "WHATSAPP";
    static final String KIND_SHARE = "SHARE";
    static final String KIND_COPY = "COPY";

    static final String OPEN_IN_APP = "IN_APP";
    static final String OPEN_BROWSER = "BROWSER";
    static final String OPEN_CUSTOM_TAB = "CUSTOM_TAB";
    static final String OPEN_APP = "APP";

    final String id;
    final String title;
    final String url;
    final String description;
    final String icon;
    final boolean hasColor;
    final int color;
    final String shape;
    final int order;
    final boolean enabled;
    final String kind;
    final String openMode;
    final String appPackage;
    final String fallbackUrl;
    final List<String> languages;
    final long minAppVersionCode;
    final int minSdk;
    final long startAtMs;
    final long endAtMs;

    CloneAdLink(String id, String title, String url, String description, String icon,
                boolean hasColor, int color, String shape, int order, boolean enabled,
                String kind, String openMode, String appPackage, String fallbackUrl,
                List<String> languages, long minAppVersionCode, int minSdk,
                long startAtMs, long endAtMs) {
        this.id = id;
        this.title = title;
        this.url = url;
        this.description = description;
        this.icon = icon;
        this.hasColor = hasColor;
        this.color = color;
        this.shape = shape;
        this.order = order;
        this.enabled = enabled;
        this.kind = kind;
        this.openMode = openMode;
        this.appPackage = appPackage;
        this.fallbackUrl = fallbackUrl;
        this.languages = languages;
        this.minAppVersionCode = minAppVersionCode;
        this.minSdk = minSdk;
        this.startAtMs = startAtMs;
        this.endAtMs = endAtMs;
    }

    static List<CloneAdLink> parseList(JSONArray array) {
        List<CloneAdLink> result = new ArrayList<>();
        if (array == null) return result;
        for (int i = 0; i < array.length() && result.size() < MAX_LINKS; i++) {
            JSONObject item = array.optJSONObject(i);
            if (item == null) continue;
            String url = CloneAd.optString(item, "url", "");
            if (url.isEmpty()) continue;
            result.add(new CloneAdLink(
                    CloneAd.optString(item, "id", "link" + i),
                    CloneAd.optString(item, "title", ""),
                    url,
                    CloneAd.optString(item, "description", ""),
                    CloneAd.optString(item, "icon", ""),
                    !item.isNull("color"),
                    item.optInt("color", 0),
                    CloneAd.optString(item, "shape", "BUTTON"),
                    item.optInt("order", i),
                    item.optBoolean("enabled", true),
                    CloneAd.optString(item, "kind", KIND_AUTO),
                    CloneAd.optString(item, "openMode", OPEN_CUSTOM_TAB),
                    CloneAd.optString(item, "appPackage", ""),
                    CloneAd.optString(item, "fallbackUrl", ""),
                    CloneAd.toStringList(item.optJSONArray("languages")),
                    item.optLong("minAppVersionCode", 0L),
                    item.optInt("minSdk", 0),
                    item.optLong("startAtMs", 0L),
                    item.optLong("endAtMs", 0L)
            ));
        }
        return result;
    }

    String resolvedKind() {
        if (!KIND_AUTO.equals(kind)) return kind;
        return detectKind(url);
    }

    boolean isCopyOnly() {
        return KIND_COPY.equals(resolvedKind());
    }

    boolean isSecure() {
        String scheme = schemeOf(url);
        String kind = resolvedKind();
        if (KIND_WEB.equals(kind) || KIND_STORE.equals(kind)
                || KIND_TELEGRAM.equals(kind) || KIND_WHATSAPP.equals(kind)) {
            return "https".equals(scheme);
        }
        return !scheme.isEmpty();
    }

    boolean isUsable() {
        return !url.isEmpty() && !schemeOf(url).isEmpty();
    }

    boolean visibleFor(String language, long appVersionCode, int sdkInt, long nowMs) {
        if (!enabled || !isUsable()) return false;
        if (!languages.isEmpty()) {
            boolean matched = false;
            for (String candidate : languages) {
                if (candidate.equalsIgnoreCase(language)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) return false;
        }
        if (minAppVersionCode > 0 && appVersionCode < minAppVersionCode) return false;
        if (minSdk > 0 && sdkInt < minSdk) return false;
        if (startAtMs > 0 && nowMs < startAtMs) return false;
        if (endAtMs > 0 && nowMs > endAtMs) return false;
        return true;
    }

    static String schemeOf(String url) {
        if (url == null) return "";
        String trimmed = url.trim();
        int index = trimmed.indexOf("://");
        if (index <= 0) index = trimmed.indexOf(':');
        if (index <= 0) return "";
        String scheme = trimmed.substring(0, index).toLowerCase(Locale.ROOT);
        for (int i = 0; i < scheme.length(); i++) {
            char c = scheme.charAt(i);
            boolean allowed = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '+' || c == '-' || c == '.';
            if (!allowed) return "";
        }
        return scheme;
    }

    static String hostOf(String url) {
        if (url == null) return "";
        String trimmed = url.trim();
        int schemeIndex = trimmed.indexOf("://");
        String rest = schemeIndex >= 0 ? trimmed.substring(schemeIndex + 3) : trimmed;
        int slash = rest.indexOf('/');
        String host = slash >= 0 ? rest.substring(0, slash) : rest;
        int at = host.indexOf('@');
        if (at >= 0) host = host.substring(at + 1);
        int colon = host.indexOf(':');
        if (colon >= 0) host = host.substring(0, colon);
        return host.toLowerCase(Locale.ROOT);
    }

    static String detectKind(String url) {
        if (url == null) return KIND_WEB;
        String scheme = schemeOf(url);
        if ("mailto".equals(scheme)) return KIND_EMAIL;
        if ("tel".equals(scheme)) return KIND_PHONE;
        if ("sms".equals(scheme) || "smsto".equals(scheme)) return KIND_SMS;
        if ("tg".equals(scheme)) return KIND_TELEGRAM;
        if ("whatsapp".equals(scheme)) return KIND_WHATSAPP;
        if ("market".equals(scheme)) return KIND_STORE;
        if ("share".equals(scheme)) return KIND_SHARE;
        if ("copy".equals(scheme)) return KIND_COPY;
        String host = hostOf(url);
        if ("t.me".equals(host) || "telegram.me".equals(host) || host.endsWith(".telegram.org")) {
            return KIND_TELEGRAM;
        }
        if ("wa.me".equals(host) || host.endsWith("whatsapp.com")) return KIND_WHATSAPP;
        if ("play.google.com".equals(host) || host.endsWith(".play.google.com")) return KIND_STORE;
        if ("apps.apple.com".equals(host) || "itunes.apple.com".equals(host)) return KIND_STORE;
        return KIND_WEB;
    }
}
