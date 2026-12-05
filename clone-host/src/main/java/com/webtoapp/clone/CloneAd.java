package com.webtoapp.clone;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

final class CloneAd {

    static final int MAX_BUTTONS = 3;

    static final String FORMAT_FULLSCREEN = "FULLSCREEN";
    static final String FORMAT_DIALOG = "DIALOG";
    static final String FORMAT_BOTTOM_SHEET = "BOTTOM_SHEET";
    static final String FORMAT_BANNER = "BANNER";
    static final String FORMAT_TOAST = "TOAST";
    static final String FORMAT_CAROUSEL = "CAROUSEL";

    static final String TRIGGER_FIRST_LAUNCH = "FIRST_LAUNCH";
    static final String TRIGGER_EVERY_LAUNCH = "EVERY_LAUNCH";
    static final String TRIGGER_EVERY_N_LAUNCHES = "EVERY_N_LAUNCHES";
    static final String TRIGGER_ONCE = "ONCE";
    static final String TRIGGER_ON_UPDATE = "ON_UPDATE";
    static final String TRIGGER_SCHEDULED = "SCHEDULED";

    static final String ACTION_OPEN_URL = "OPEN_URL";
    static final String ACTION_OPEN_APP = "OPEN_APP";
    static final String ACTION_COPY_TEXT = "COPY_TEXT";
    static final String ACTION_SHARE = "SHARE";
    static final String ACTION_CLOSE = "CLOSE";
    static final String ACTION_CONTINUE = "CONTINUE";

    static final String THEME_SYSTEM = "SYSTEM";
    static final String THEME_LIGHT = "LIGHT";
    static final String THEME_DARK = "DARK";

    static final String BACKGROUND_COLOR = "COLOR";
    static final String BACKGROUND_GRADIENT = "GRADIENT";
    static final String BACKGROUND_IMAGE = "IMAGE";

    static final String ANIM_NONE = "NONE";
    static final String ANIM_FADE = "FADE";
    static final String ANIM_SLIDE_UP = "SLIDE_UP";
    static final String ANIM_SCALE = "SCALE";

    final String id;
    final String name;
    final boolean enabled;
    final int priority;
    final String format;
    final String title;
    final String body;
    final boolean bodyIsHtml;
    final String mediaAsset;
    final boolean mediaIsVideo;
    final Background background;
    final List<Button> buttons;
    final ActivationInput activationInput;
    final List<Slide> slides;
    final Schedule schedule;
    final Targeting targeting;
    final Appearance appearance;
    final List<CloneAdLink> links;
    final String linkLayout;
    final String style;
    final List<Variable> variables;

    private CloneAd(JSONObject json) {
        id = optString(json, "id", "ad");
        name = optString(json, "name", "");
        enabled = json.optBoolean("enabled", true);
        priority = json.optInt("priority", 0);
        format = optString(json, "format", FORMAT_DIALOG);
        title = optString(json, "title", "");
        body = optString(json, "body", "");
        bodyIsHtml = json.optBoolean("bodyIsHtml", false);
        mediaAsset = optNullableString(json, "mediaAsset");
        mediaIsVideo = json.optBoolean("mediaIsVideo", false);
        background = Background.parse(json.optJSONObject("background"));
        buttons = Button.parseList(json.optJSONArray("buttons"));
        activationInput = ActivationInput.parse(json.optJSONObject("activationInput"));
        slides = Slide.parseList(json.optJSONArray("slides"));
        schedule = Schedule.parse(json.optJSONObject("schedule"));
        targeting = Targeting.parse(json.optJSONObject("targeting"));
        appearance = Appearance.parse(json.optJSONObject("appearance"));
        links = CloneAdLink.parseList(json.optJSONArray("links"));
        linkLayout = optString(json, "linkLayout", "LIST");
        style = optString(json, "style", "MATERIAL");
        variables = Variable.parseList(json.optJSONArray("variables"));
    }

    static List<CloneAd> parseList(JSONObject adsRoot) {
        List<CloneAd> result = new ArrayList<>();
        if (adsRoot == null) return result;
        JSONArray items = adsRoot.optJSONArray("items");
        if (items == null) return result;
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            CloneAd ad = new CloneAd(item);
            if (ad.hasContent()) result.add(ad);
        }
        return result;
    }

    boolean hasContent() {
        return !title.isEmpty() || !body.isEmpty() || !slides.isEmpty()
                || mediaAsset != null || activationInput.enabled || !buttons.isEmpty()
                || !links.isEmpty();
    }

    boolean isIosStyle() {
        return "IOS".equals(style);
    }

    boolean isMinimalStyle() {
        return "MINIMAL".equals(style);
    }

    boolean isAndroidStyle() {
        return "ANDROID".equals(style);
    }

    boolean isCarousel() {
        return FORMAT_CAROUSEL.equals(format) && slides.size() > 0;
    }

    static String optString(JSONObject json, String key, String fallback) {
        if (json == null || json.isNull(key)) return fallback;
        String value = json.optString(key, fallback);
        return value == null ? fallback : value;
    }

    static String optNullableString(JSONObject json, String key) {
        if (json == null || json.isNull(key)) return null;
        String value = json.optString(key, "");
        return value.isEmpty() ? null : value;
    }

    static final class Background {
        final String type;
        final int color;
        final int gradientStart;
        final int gradientEnd;
        final String imageAsset;

        Background(String type, int color, int gradientStart, int gradientEnd, String imageAsset) {
            this.type = type;
            this.color = color;
            this.gradientStart = gradientStart;
            this.gradientEnd = gradientEnd;
            this.imageAsset = imageAsset;
        }

        static Background parse(JSONObject json) {
            if (json == null) return new Background(BACKGROUND_COLOR, 0xFF1F2430, 0xFF2B5CFF, 0xFF8E2BFF, null);
            return new Background(
                    optString(json, "type", BACKGROUND_COLOR),
                    json.optInt("color", 0xFF1F2430),
                    json.optInt("gradientStart", 0xFF2B5CFF),
                    json.optInt("gradientEnd", 0xFF8E2BFF),
                    optNullableString(json, "imageAsset")
            );
        }
    }

    static final String EVENT_CLICK = "CLICK";
    static final String EVENT_LONG_CLICK = "LONG_CLICK";
    static final String EVENT_DOUBLE_CLICK = "DOUBLE_CLICK";
    static final String EVENT_ON_SHOW = "ON_SHOW";
    static final String EVENT_ON_CLOSE = "ON_CLOSE";
    static final String EVENT_TIMER = "TIMER";

    static final class Button {
        final String label;
        final String action;
        final String value;
        final String style;
        final String icon;
        final List<CloneAdStep> steps;
        final String event;
        final long eventDelayMs;

        Button(String label, String action, String value, String style, String icon,
               List<CloneAdStep> steps, String event, long eventDelayMs) {
            this.label = label;
            this.action = action;
            this.value = value;
            this.style = style;
            this.icon = icon;
            this.steps = steps;
            this.event = event == null || event.isEmpty() ? EVENT_CLICK : event;
            this.eventDelayMs = Math.max(0L, Math.min(eventDelayMs, 120_000L));
        }

        static List<Button> parseList(JSONArray array) {
            List<Button> result = new ArrayList<>();
            if (array == null) return result;
            for (int i = 0; i < array.length() && result.size() < MAX_BUTTONS; i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                String label = optString(item, "label", "");
                if (label.isEmpty()) continue;
                result.add(new Button(
                        label,
                        optString(item, "action", ACTION_CLOSE),
                        optString(item, "value", ""),
                        optString(item, "style", "PRIMARY"),
                        optString(item, "icon", ""),
                        CloneAdStep.parseList(item.optJSONArray("steps")),
                        optString(item, "event", EVENT_CLICK),
                        item.optLong("eventDelayMs", 0L)
                ));
            }
            return result;
        }
    }

    static final class Variable {
        final String name;
        final String type;
        final String defaultValue;

        Variable(String name, String type, String defaultValue) {
            this.name = name;
            this.type = type;
            this.defaultValue = defaultValue;
        }

        static List<Variable> parseList(JSONArray array) {
            List<Variable> result = new ArrayList<>();
            if (array == null) return result;
            for (int i = 0; i < array.length() && result.size() < 12; i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                String name = optString(item, "name", "");
                if (name.isEmpty()) continue;
                result.add(new Variable(
                        name,
                        optString(item, "type", "STRING"),
                        optString(item, "defaultValue", "")
                ));
            }
            return result;
        }
    }

    static final class ActivationInput {
        final boolean enabled;
        final String placeholder;
        final String buttonLabel;
        final List<String> codes;
        final String successMessage;
        final String failureMessage;

        ActivationInput(boolean enabled, String placeholder, String buttonLabel,
                        List<String> codes, String successMessage, String failureMessage) {
            this.enabled = enabled;
            this.placeholder = placeholder;
            this.buttonLabel = buttonLabel;
            this.codes = codes;
            this.successMessage = successMessage;
            this.failureMessage = failureMessage;
        }

        static ActivationInput parse(JSONObject json) {
            if (json == null) return new ActivationInput(false, "", "", new ArrayList<String>(), "", "");
            return new ActivationInput(
                    json.optBoolean("enabled", false),
                    optString(json, "placeholder", ""),
                    optString(json, "buttonLabel", ""),
                    toStringList(json.optJSONArray("codes")),
                    optString(json, "successMessage", ""),
                    optString(json, "failureMessage", "")
            );
        }
    }

    static final class Slide {
        final String id;
        final String title;
        final String body;
        final String imageAsset;
        final String videoAsset;
        final int backgroundColor;

        Slide(String id, String title, String body, String imageAsset, String videoAsset, int backgroundColor) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.imageAsset = imageAsset;
            this.videoAsset = videoAsset;
            this.backgroundColor = backgroundColor;
        }

        static List<Slide> parseList(JSONArray array) {
            List<Slide> result = new ArrayList<>();
            if (array == null) return result;
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.optJSONObject(i);
                if (item == null) continue;
                Slide slide = new Slide(
                        optString(item, "id", "slide" + i),
                        optString(item, "title", ""),
                        optString(item, "body", ""),
                        optNullableString(item, "imageAsset"),
                        optNullableString(item, "videoAsset"),
                        item.optInt("backgroundColor", 0xFF101522)
                );
                if (!slide.title.isEmpty() || !slide.body.isEmpty()
                        || slide.imageAsset != null || slide.videoAsset != null) {
                    result.add(slide);
                }
            }
            return result;
        }
    }

    static final class Schedule {
        final String trigger;
        final int everyNLaunches;
        final long delayMs;
        final long displayDurationMs;
        final int countdownSeconds;
        final long closeDelayMs;
        final boolean allowNeverShowAgain;
        final long startAtMs;
        final long endAtMs;

        Schedule(String trigger, int everyNLaunches, long delayMs, long displayDurationMs,
                 int countdownSeconds, long closeDelayMs, boolean allowNeverShowAgain,
                 long startAtMs, long endAtMs) {
            this.trigger = trigger;
            this.everyNLaunches = everyNLaunches;
            this.delayMs = delayMs;
            this.displayDurationMs = displayDurationMs;
            this.countdownSeconds = countdownSeconds;
            this.closeDelayMs = closeDelayMs;
            this.allowNeverShowAgain = allowNeverShowAgain;
            this.startAtMs = startAtMs;
            this.endAtMs = endAtMs;
        }

        static Schedule parse(JSONObject json) {
            if (json == null) {
                return new Schedule(TRIGGER_EVERY_LAUNCH, 3, 0L, 0L, 0, 0L, true, 0L, 0L);
            }
            return new Schedule(
                    optString(json, "trigger", TRIGGER_EVERY_LAUNCH),
                    Math.max(1, json.optInt("everyNLaunches", 3)),
                    json.optLong("delayMs", 0L),
                    json.optLong("displayDurationMs", 0L),
                    json.optInt("countdownSeconds", 0),
                    json.optLong("closeDelayMs", 0L),
                    json.optBoolean("allowNeverShowAgain", true),
                    json.optLong("startAtMs", 0L),
                    json.optLong("endAtMs", 0L)
            );
        }
    }

    static final class Targeting {
        final long minAppVersionCode;
        final long maxAppVersionCode;
        final int minAndroidSdk;
        final int maxAndroidSdk;
        final List<String> languages;

        Targeting(long minAppVersionCode, long maxAppVersionCode, int minAndroidSdk,
                  int maxAndroidSdk, List<String> languages) {
            this.minAppVersionCode = minAppVersionCode;
            this.maxAppVersionCode = maxAppVersionCode;
            this.minAndroidSdk = minAndroidSdk;
            this.maxAndroidSdk = maxAndroidSdk;
            this.languages = languages;
        }

        static Targeting parse(JSONObject json) {
            if (json == null) return new Targeting(0L, 0L, 0, 0, new ArrayList<String>());
            return new Targeting(
                    json.optLong("minAppVersionCode", 0L),
                    json.optLong("maxAppVersionCode", 0L),
                    json.optInt("minAndroidSdk", 0),
                    json.optInt("maxAndroidSdk", 0),
                    toStringList(json.optJSONArray("languages"))
            );
        }
    }

    static final class Appearance {
        final String theme;
        final String enterAnimation;
        final String exitAnimation;
        final int cornerRadiusDp;
        final int elevationDp;
        final float dimAlpha;
        final boolean hasAccentColor;
        final int accentColor;
        final boolean showCloseButton;

        Appearance(String theme, String enterAnimation, String exitAnimation, int cornerRadiusDp,
                   int elevationDp, float dimAlpha, boolean hasAccentColor, int accentColor,
                   boolean showCloseButton) {
            this.theme = theme;
            this.enterAnimation = enterAnimation;
            this.exitAnimation = exitAnimation;
            this.cornerRadiusDp = cornerRadiusDp;
            this.elevationDp = elevationDp;
            this.dimAlpha = dimAlpha;
            this.hasAccentColor = hasAccentColor;
            this.accentColor = accentColor;
            this.showCloseButton = showCloseButton;
        }

        static Appearance parse(JSONObject json) {
            if (json == null) {
                return new Appearance(THEME_SYSTEM, ANIM_FADE, ANIM_FADE, 20, 12, 0.6f,
                        false, 0, true);
            }
            boolean hasAccent = !json.isNull("accentColor");
            return new Appearance(
                    optString(json, "theme", THEME_SYSTEM),
                    optString(json, "enterAnimation", ANIM_FADE),
                    optString(json, "exitAnimation", ANIM_FADE),
                    json.optInt("cornerRadiusDp", 20),
                    json.optInt("elevationDp", 12),
                    (float) json.optDouble("dimAlpha", 0.6d),
                    hasAccent,
                    json.optInt("accentColor", 0),
                    json.optBoolean("showCloseButton", true)
            );
        }
    }

    static List<String> toStringList(JSONArray array) {
        List<String> result = new ArrayList<>();
        if (array == null) return result;
        for (int i = 0; i < array.length(); i++) {
            String value = array.optString(i, "");
            if (value != null && !value.isEmpty()) result.add(value);
        }
        return result;
    }
}
