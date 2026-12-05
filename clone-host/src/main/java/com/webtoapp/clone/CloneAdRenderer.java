package com.webtoapp.clone;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import android.widget.ViewFlipper;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class CloneAdRenderer {

    interface Callback {
        void onClosed(boolean activationSatisfied);
    }

    private CloneAdRenderer() {
    }

    static void show(final Activity activity, final CloneAd ad, final ClonePrefs prefs,
                     final CloneConfig.Labels labels, final Callback callback) {
        if (CloneAd.FORMAT_TOAST.equals(ad.format)) {
            showToast(activity, ad, callback);
            return;
        }

        final Handler handler = new Handler(Looper.getMainLooper());
        final boolean dark = useDarkPalette(activity, ad.appearance.theme);
        final int surface = dark ? 0xFF14161C : 0xFFFFFFFF;
        final int onSurface = dark ? 0xFFF2F4F8 : 0xFF15171C;
        final int onSurfaceMuted = dark ? 0xFFB9BFCB : 0xFF5C6270;
        final int accent = ad.appearance.hasAccentColor ? ad.appearance.accentColor : 0xFF3B6BFF;

        FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(Color.argb(
                (int) (ad.appearance.dimAlpha * 255f), 0, 0, 0));

        final LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(buildCardBackground(activity, ad, surface));
        int radiusPx = dp(activity, ad.appearance.cornerRadiusDp);
        card.setClipToOutline(false);
        if (ad.appearance.elevationDp > 0) {
            card.setElevation(dp(activity, ad.appearance.elevationDp));
        }

        final boolean fullscreen = CloneAd.FORMAT_FULLSCREEN.equals(ad.format);
        int cardPadding = dp(activity, fullscreen ? 20 : 18);
        card.setPadding(cardPadding, cardPadding, cardPadding, cardPadding);

        addMedia(activity, card, ad.mediaAsset, fullscreen ? 260 : 180, fullscreen);

        if (ad.isCarousel()) {
            addCarousel(activity, card, ad, onSurface, onSurfaceMuted);
        } else {
            addText(activity, card, ad.title, ad.body, ad.bodyIsHtml, onSurface, onSurfaceMuted);
        }

        final boolean[] activationSatisfied = new boolean[]{false};
        if (ad.activationInput.enabled) {
            addActivationInput(activity, card, ad, prefs, labels, accent, onSurface, onSurfaceMuted,
                    new Runnable() {
                        @Override
                        public void run() {
                            activationSatisfied[0] = true;
                        }
                    });
        }

        final LinearLayout linksContainer = new LinearLayout(activity);
        linksContainer.setOrientation(LinearLayout.VERTICAL);
        if (!ad.links.isEmpty()) {
            addLinks(activity, linksContainer, ad, labels, accent, onSurface, onSurfaceMuted);
            LinearLayout.LayoutParams linksParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            linksParams.topMargin = dp(activity, 14);
            card.addView(linksContainer, linksParams);
        }

        final CheckBox neverShow = new CheckBox(activity);
        if (ad.schedule.allowNeverShowAgain) {
            neverShow.setText(labels.neverShowAgain);
            neverShow.setTextColor(onSurfaceMuted);
            neverShow.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            card.addView(neverShow, matchWrap());
        }

        final LinearLayout buttonRow = new LinearLayout(activity);
        buttonRow.setOrientation(ad.buttons.size() > 2 ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(activity, 14);
        card.addView(buttonRow, rowParams);

        long lockMs = Math.max(ad.schedule.countdownSeconds * 1000L, ad.schedule.closeDelayMs);
        final boolean[] closed = new boolean[]{false};

        final Runnable close = new Runnable() {
            @Override
            public void run() {
                if (closed[0]) return;
                closed[0] = true;
                handler.removeCallbacksAndMessages(null);
                runEventChains(activity, ad, prefs, labels, null, CloneAd.EVENT_ON_CLOSE);
                if (ad.schedule.allowNeverShowAgain && neverShow.isChecked()) {
                    prefs.markAdNeverShow(ad.id);
                }
                animateOut(activity, root, ad.appearance.exitAnimation, new Runnable() {
                    @Override
                    public void run() {
                        try {
                            activity.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                            callback.onClosed(activationSatisfied[0]);
                        } catch (Exception e) {
                            CloneLog.record(activity, "ad-close", e);
                            callback.onClosed(activationSatisfied[0]);
                        }
                    }
                });
            }
        };

        final CloneAdActions.Host chainHost = new CloneAdActions.Host() {
            @Override
            public void closeAd() {
                close.run();
            }

            @Override
            public void continueToApp() {
                close.run();
            }

            @Override
            public void showLinks(boolean visible) {
                linksContainer.setVisibility(visible ? View.VISIBLE : View.GONE);
            }

            @Override
            public boolean validateActivation(String code) {
                return ad.activationInput.enabled && matches(ad.activationInput.codes, code);
            }

            @Override
            public void onChainResult(String result) {
                if (result != null && !result.isEmpty()) {
                    Toast.makeText(activity, result, Toast.LENGTH_SHORT).show();
                }
            }
        };

        if (ad.buttons.isEmpty()) {
            Button closeButton = new Button(activity);
            closeButton.setAllCaps(false);
            closeButton.setTextColor(Color.WHITE);
            closeButton.setBackground(rounded(accent, dp(activity, 14)));
            closeButton.setText(labels.close);
            if (lockMs > 0) {
                closeButton.setEnabled(false);
                startCountdown(activity, handler, closeButton, lockMs, accent, labels, close);
            } else {
                closeButton.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        close.run();
                    }
                });
            }
            buttonRow.addView(closeButton, weighted(activity, 0));
        } else {
            for (final CloneAd.Button button : ad.buttons) {
                if (CloneAd.EVENT_ON_SHOW.equals(button.event)
                        || CloneAd.EVENT_ON_CLOSE.equals(button.event)
                        || CloneAd.EVENT_TIMER.equals(button.event)) {
                    continue;
                }
                Button view = new Button(activity);
                view.setAllCaps(false);
                view.setText(button.icon.isEmpty() ? button.label : button.icon + "  " + button.label);
                applyButtonStyle(activity, view, button.style, accent, onSurface, onSurfaceMuted);
                final Runnable activate = new Runnable() {
                    @Override
                    public void run() {
                        if (!button.steps.isEmpty()) {
                            CloneAdActions.Session chain = new CloneAdActions.Session(
                                    activity, ad, prefs, labels, chainHost);
                            CloneAdActions.run(chain, button.steps);
                            return;
                        }
                        boolean handled = runAction(activity, button.action, button.value);
                        if (handled) close.run();
                    }
                };
                if (CloneAd.EVENT_LONG_CLICK.equals(button.event)) {
                    view.setOnLongClickListener(new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            activate.run();
                            return true;
                        }
                    });
                } else if (CloneAd.EVENT_DOUBLE_CLICK.equals(button.event)) {
                    final GestureDetector detector = new GestureDetector(activity,
                            new GestureDetector.SimpleOnGestureListener() {
                                @Override
                                public boolean onDoubleTap(MotionEvent e) {
                                    activate.run();
                                    return true;
                                }

                                @Override
                                public boolean onDown(MotionEvent e) {
                                    return true;
                                }
                            });
                    view.setOnTouchListener(new View.OnTouchListener() {
                        @Override
                        public boolean onTouch(View v, MotionEvent event) {
                            return detector.onTouchEvent(event);
                        }
                    });
                } else {
                    view.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            activate.run();
                        }
                    });
                }
                buttonRow.addView(view, weighted(activity, buttonRow.getChildCount()));
            }
        }

        card.post(new Runnable() {
            @Override
            public void run() {
                runEventChains(activity, ad, prefs, labels, chainHost, CloneAd.EVENT_ON_SHOW);
            }
        });
        for (final CloneAd.Button timer : ad.buttons) {
            if (!CloneAd.EVENT_TIMER.equals(timer.event) || timer.steps.isEmpty()) continue;
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    runEventChains(activity, ad, prefs, labels, chainHost, CloneAd.EVENT_TIMER,
                            timer.eventDelayMs);
                }
            }, timer.eventDelayMs);
        }

        if (ad.appearance.showCloseButton && !ad.buttons.isEmpty()) {
            TextView dismiss = new TextView(activity);
            dismiss.setText(labels.close);
            dismiss.setTextColor(onSurfaceMuted);
            dismiss.setGravity(Gravity.CENTER);
            dismiss.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            dismiss.setPadding(0, dp(activity, 10), 0, 0);
            dismiss.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    close.run();
                }
            });
            card.addView(dismiss, matchWrap());
        }

        FrameLayout.LayoutParams cardParams;
        if (fullscreen) {
            cardParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        } else if (CloneAd.FORMAT_BANNER.equals(ad.format)) {
            cardParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.gravity = Gravity.BOTTOM;
            cardParams.setMargins(dp(activity, 14), 0, dp(activity, 14), dp(activity, 20));
        } else if (CloneAd.FORMAT_BOTTOM_SHEET.equals(ad.format)) {
            cardParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.gravity = Gravity.BOTTOM;
            card.setBackground(buildSheetBackground(activity, ad, surface, radiusPx));
        } else {
            cardParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardParams.gravity = Gravity.CENTER;
            cardParams.setMargins(dp(activity, 22), dp(activity, 32), dp(activity, 22), dp(activity, 32));
        }
        root.addView(card, cardParams);

        if (!fullscreen && !CloneAd.FORMAT_BANNER.equals(ad.format)) {
            root.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (lockMs <= 0) close.run();
                }
            });
            card.setClickable(true);
        }

        activity.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        activity.setContentView(root);
        animateIn(activity, card, ad.appearance.enterAnimation);

        long autoCloseAfter = ad.schedule.displayDurationMs;
        if (autoCloseAfter > 0) {
            long delay = Math.max(autoCloseAfter, lockMs + 800L);
            handler.postDelayed(close, delay);
        }
    }

    private static void showToast(final Activity activity, CloneAd ad, final Callback callback) {
        String text = ad.title.isEmpty() ? ad.body : ad.title + "\n" + ad.body;
        if (text.trim().isEmpty()) {
            callback.onClosed(false);
            return;
        }
        Toast.makeText(activity, text, Toast.LENGTH_LONG).show();
        long duration = ad.schedule.displayDurationMs > 0 ? ad.schedule.displayDurationMs : 2000L;
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                callback.onClosed(false);
            }
        }, duration);
    }

    private static boolean runAction(final Activity activity, String action, String value) {
        try {
            if (CloneAd.ACTION_CLOSE.equals(action) || CloneAd.ACTION_CONTINUE.equals(action)) {
                return true;
            }
            if (CloneAd.ACTION_OPEN_URL.equals(action)) {
                if (value == null || value.trim().isEmpty()) return true;
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(value.trim()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(intent);
                return true;
            }
            if (CloneAd.ACTION_OPEN_APP.equals(action)) {
                Intent intent;
                if (value == null || value.trim().isEmpty()
                        || value.trim().equals(activity.getPackageName())) {
                    intent = activity.getPackageManager()
                            .getLaunchIntentForPackage(activity.getPackageName());
                } else {
                    intent = activity.getPackageManager().getLaunchIntentForPackage(value.trim());
                }
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    activity.startActivity(intent);
                    activity.finishAndRemoveTask();
                }
                return true;
            }
            if (CloneAd.ACTION_COPY_TEXT.equals(action)) {
                ClipboardManager clipboard =
                        (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("clone", value == null ? "" : value));
                }
                return true;
            }
            if (CloneAd.ACTION_SHARE.equals(action)) {
                Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType("text/plain");
                intent.putExtra(Intent.EXTRA_TEXT, value == null ? "" : value);
                Intent chooser = Intent.createChooser(intent, null);
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(chooser);
                return true;
            }
            return true;
        } catch (Exception e) {
            CloneLog.record(activity, "ad-action(" + action + ")", e);
            return true;
        }
    }

    private static void startCountdown(final Activity activity, final Handler handler,
                                       final Button button, final long lockMs,
                                       final int accent, final CloneConfig.Labels labels,
                                       final Runnable close) {
        final long endAt = System.currentTimeMillis() + lockMs;
        handler.post(new Runnable() {
            @Override
            public void run() {
                long remaining = endAt - System.currentTimeMillis();
                if (remaining <= 0) {
                    button.setEnabled(true);
                    button.setText(labels.close);
                    button.setBackground(rounded(accent, dp(activity, 14)));
                    button.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            close.run();
                        }
                    });
                    return;
                }
                int seconds = (int) Math.ceil(remaining / 1000.0);
                button.setText(String.format(Locale.getDefault(), labels.closeCountdown, seconds));
                handler.postDelayed(this, 250L);
            }
        });
    }

    private static void addMedia(Activity activity, LinearLayout card, String asset,
                                 int heightDp, boolean fullscreen) {
        if (asset == null || asset.isEmpty()) return;
        File file = CloneMedia.resolve(activity, asset);
        if (file == null) return;
        int height = dp(activity, heightDp);
        if (CloneMedia.isVideo(asset)) {
            VideoView video = new VideoView(activity);
            video.setVideoPath(file.getAbsolutePath());
            video.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(android.media.MediaPlayer mp) {
                    mp.setLooping(true);
                    mp.setVolume(0f, 0f);
                }
            });
            video.start();
            card.addView(video, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, height));
            return;
        }
        if (CloneMedia.isGif(asset)) {
            CloneGifView gif = new CloneGifView(activity, file, activity.getResources()
                    .getDisplayMetrics().widthPixels);
            if (gif.isReady()) {
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, height);
                card.addView(gif, params);
                return;
            }
        }
        ImageView image = new ImageView(activity);
        image.setAdjustViewBounds(true);
        image.setScaleType(fullscreen ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
        Drawable drawable = Drawable.createFromPath(file.getAbsolutePath());
        if (drawable != null) {
            image.setImageDrawable(drawable);
        }
        card.addView(image, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, height));
    }

    private static void addText(Activity activity, LinearLayout card, String title, String body,
                                boolean html, int onSurface, int onSurfaceMuted) {
        if (title != null && !title.isEmpty()) {
            TextView titleView = new TextView(activity);
            titleView.setText(title);
            titleView.setTextColor(onSurface);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            titleView.setTypeface(titleView.getTypeface(), android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams params = matchWrap();
            params.topMargin = dp(activity, 10);
            card.addView(titleView, params);
        }
        if (body != null && !body.isEmpty()) {
            TextView bodyView = new TextView(activity);
            if (html) {
                bodyView.setText(Html.fromHtml(body));
                bodyView.setMovementMethod(LinkMovementMethod.getInstance());
            } else {
                bodyView.setText(body);
            }
            bodyView.setTextColor(onSurfaceMuted);
            bodyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            bodyView.setLineSpacing(dp(activity, 3), 1f);
            LinearLayout.LayoutParams params = matchWrap();
            params.topMargin = dp(activity, 8);
            card.addView(bodyView, params);
        }
    }

    private static void addCarousel(Activity activity, LinearLayout card, CloneAd ad,
                                    int onSurface, int onSurfaceMuted) {
        if (!ad.title.isEmpty()) {
            TextView titleView = new TextView(activity);
            titleView.setText(ad.title);
            titleView.setTextColor(onSurface);
            titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            titleView.setTypeface(titleView.getTypeface(), android.graphics.Typeface.BOLD);
            card.addView(titleView, matchWrap());
        }

        final ViewFlipper flipper = new ViewFlipper(activity);
        for (CloneAd.Slide slide : ad.slides) {
            LinearLayout page = new LinearLayout(activity);
            page.setOrientation(LinearLayout.VERTICAL);
            page.setBackgroundColor(slide.backgroundColor);
            page.setPadding(dp(activity, 12), dp(activity, 12), dp(activity, 12), dp(activity, 12));
            addMedia(activity, page, slide.imageAsset, 180, false);
            if (!slide.title.isEmpty()) {
                TextView title = new TextView(activity);
                title.setText(slide.title);
                title.setTextColor(Color.WHITE);
                title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
                LinearLayout.LayoutParams params = matchWrap();
                params.topMargin = dp(activity, 10);
                page.addView(title, params);
            }
            if (!slide.body.isEmpty()) {
                TextView body = new TextView(activity);
                body.setText(slide.body);
                body.setTextColor(0xFFD6DBE6);
                body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                LinearLayout.LayoutParams params = matchWrap();
                params.topMargin = dp(activity, 6);
                page.addView(body, params);
            }
            flipper.addView(page, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        LinearLayout.LayoutParams flipperParams = matchWrap();
        flipperParams.topMargin = dp(activity, 10);
        card.addView(flipper, flipperParams);

        final TextView indicator = new TextView(activity);
        indicator.setTextColor(onSurfaceMuted);
        indicator.setGravity(Gravity.CENTER);
        indicator.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        updateIndicator(indicator, 1, ad.slides.size());

        LinearLayout nav = new LinearLayout(activity);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        Button prev = new Button(activity);
        prev.setAllCaps(false);
        prev.setText("<");
        Button next = new Button(activity);
        next.setAllCaps(false);
        next.setText(">");
        nav.addView(prev);
        nav.addView(indicator, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nav.addView(next);
        LinearLayout.LayoutParams navParams = matchWrap();
        navParams.topMargin = dp(activity, 8);
        card.addView(nav, navParams);

        prev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                flipper.setInAnimation(activity, android.R.anim.slide_in_left);
                flipper.setOutAnimation(activity, android.R.anim.slide_out_right);
                flipper.showPrevious();
                updateIndicator(indicator, flipper.getDisplayedChild() + 1, flipper.getChildCount());
            }
        });
        next.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                flipper.setInAnimation(activity, android.R.anim.slide_in_left);
                flipper.setOutAnimation(activity, android.R.anim.slide_out_right);
                flipper.showNext();
                updateIndicator(indicator, flipper.getDisplayedChild() + 1, flipper.getChildCount());
            }
        });
    }

    private static void updateIndicator(TextView indicator, int position, int total) {
        indicator.setText(position + " / " + total);
    }

    private static void addActivationInput(Activity activity, LinearLayout card, CloneAd ad,
                                           final ClonePrefs prefs, final CloneConfig.Labels labels,
                                           int accent, int onSurface, int onSurfaceMuted,
                                           final Runnable onSuccess) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = matchWrap();
        rowParams.topMargin = dp(activity, 12);
        card.addView(row, rowParams);

        final EditText input = new EditText(activity);
        input.setSingleLine(true);
        input.setHint(ad.activationInput.placeholder.isEmpty()
                ? labels.activationInputLabel : ad.activationInput.placeholder);
        input.setTextColor(onSurface);
        input.setHintTextColor(onSurfaceMuted);
        row.addView(input, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final Button submit = new Button(activity);
        submit.setAllCaps(false);
        submit.setText(ad.activationInput.buttonLabel.isEmpty()
                ? labels.activationButton : ad.activationInput.buttonLabel);
        submit.setTextColor(Color.WHITE);
        submit.setBackground(rounded(accent, dp(activity, 12)));
        row.addView(submit);

        final TextView status = new TextView(activity);
        status.setTextColor(onSurfaceMuted);
        status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams statusParams = matchWrap();
        statusParams.topMargin = dp(activity, 4);
        card.addView(status, statusParams);

        submit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String code = input.getText().toString().trim();
                if (code.isEmpty()) {
                    status.setText(ad.activationInput.failureMessage.isEmpty()
                            ? labels.activationSubtitle : ad.activationInput.failureMessage);
                    return;
                }
                if (matches(ad.activationInput.codes, code)) {
                    prefs.saveActivation();
                    status.setText(ad.activationInput.successMessage.isEmpty()
                            ? labels.activationSuccess : ad.activationInput.successMessage);
                    onSuccess.run();
                    input.setEnabled(false);
                    submit.setEnabled(false);
                } else {
                    status.setText(ad.activationInput.failureMessage.isEmpty()
                            ? labels.activationInvalid : ad.activationInput.failureMessage);
                }
            }
        });
    }

    static boolean matches(List<String> codes, String input) {
        String normalized = normalize(input);
        for (String candidate : codes) {
            String normalizedCandidate = normalize(candidate);
            if (constantTimeEquals(normalized, normalizedCandidate)) return true;
        }
        return false;
    }

    static String normalize(String code) {
        if (code == null) return "";
        return code.replace("-", "").replace(" ", "").trim().toUpperCase(Locale.US);
    }

    static boolean constantTimeEquals(String left, String right) {
        if (left.length() != right.length()) return false;
        int result = 0;
        for (int i = 0; i < left.length(); i++) {
            result |= left.charAt(i) ^ right.charAt(i);
        }
        return result == 0;
    }

    private static void addLinks(final Activity activity, LinearLayout container, final CloneAd ad,
                                 final CloneConfig.Labels labels, final int accent,
                                 final int onSurface, final int onSurfaceMuted) {
        container.removeAllViews();
        long versionCode = appVersionCode(activity);
        String language = java.util.Locale.getDefault().getLanguage();
        long now = System.currentTimeMillis();
        List<CloneAdLink> visible = new ArrayList<>();
        for (CloneAdLink link : ad.links) {
            if (link.visibleFor(language, versionCode, Build.VERSION.SDK_INT, now)) visible.add(link);
        }
        if (visible.isEmpty()) return;
        int columns = "GRID".equals(ad.linkLayout) ? 2 : ("CHIPS".equals(ad.linkLayout) ? 3 : 1);
        LinearLayout row = null;
        for (int i = 0; i < visible.size(); i++) {
            if (i % columns == 0) {
                row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) rowParams.topMargin = dp(activity, 8);
                container.addView(row, rowParams);
            }
            View view = buildLinkView(activity, visible.get(i), labels, accent, onSurface, onSurfaceMuted);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (columns > 1 && i % columns != 0) params.leftMargin = dp(activity, 8);
            row.addView(view, params);
        }
    }

    private static View buildLinkView(final Activity activity, final CloneAdLink link,
                                      final CloneConfig.Labels labels, int accent,
                                      int onSurface, int onSurfaceMuted) {
        int tint = link.hasColor ? link.color : accent;
        boolean card = "CARD".equals(link.shape);
        String label = (link.icon.isEmpty() ? "" : link.icon + "  ") + link.title;
        String warning = link.isSecure() ? "" : "  \u26A0";

        final View.OnClickListener click = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!link.isSecure()) {
                    Toast.makeText(activity, labels.linkUnsafe, Toast.LENGTH_SHORT).show();
                }
                boolean opened = CloneLinkRouter.open(activity, link, labels);
                if (!opened) {
                    Toast.makeText(activity, labels.linkFailed, Toast.LENGTH_SHORT).show();
                }
            }
        };

        if (card) {
            LinearLayout box = new LinearLayout(activity);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
            box.setBackground(rounded(strokeTint(tint, 0.22f), dp(activity, 14), tint, 1));
            TextView title = new TextView(activity);
            title.setText(label + warning);
            title.setTextColor(onSurface);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            box.addView(title, matchWrap());
            if (!link.description.isEmpty()) {
                TextView description = new TextView(activity);
                description.setText(link.description);
                description.setTextColor(onSurfaceMuted);
                description.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                LinearLayout.LayoutParams descriptionParams = matchWrap();
                descriptionParams.topMargin = dp(activity, 4);
                box.addView(description, descriptionParams);
            }
            box.setOnClickListener(click);
            return box;
        }

        TextView view = new TextView(activity);
        view.setText(label + warning);
        view.setGravity(Gravity.CENTER);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, "CHIP".equals(link.shape) ? 12 : 14);
        view.setPadding(dp(activity, 12), dp(activity, 10), dp(activity, 12), dp(activity, 10));
        if ("TEXT".equals(link.shape)) {
            view.setTextColor(tint);
            view.setBackground(null);
            view.setGravity(Gravity.START);
        } else if ("CHIP".equals(link.shape)) {
            view.setTextColor(tint);
            view.setBackground(rounded(strokeTint(tint, 0.16f), dp(activity, 18)));
        } else {
            view.setTextColor(Color.WHITE);
            view.setBackground(rounded(tint, dp(activity, 14)));
        }
        view.setOnClickListener(click);
        return view;
    }

    private static int strokeTint(int tint, float alpha) {
        int a = (int) (alpha * 255f);
        return Color.argb(a, Color.red(tint), Color.green(tint), Color.blue(tint));
    }

    private static long appVersionCode(Activity activity) {
        try {
            return activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0).versionCode;
        } catch (Throwable error) {
            return 0L;
        }
    }

    private static void applyButtonStyle(Activity activity, Button view, String style, int accent,
                                         int onSurface, int onSurfaceMuted) {
        int radius = dp(activity, 14);
        if ("OUTLINE".equals(style)) {
            view.setTextColor(accent);
            view.setBackground(rounded(strokeTint(accent, 0f), radius, accent, 1));
            return;
        }
        if ("TEXT".equals(style)) {
            view.setTextColor(accent);
            view.setBackground(null);
            return;
        }
        if ("CANCEL".equals(style)) {
            view.setTextColor(onSurfaceMuted);
            view.setBackground(null);
            return;
        }
        if ("SECONDARY".equals(style)) {
            view.setTextColor(onSurface);
            view.setBackground(rounded(0xFF2A2F3A, radius));
            return;
        }
        if ("CONFIRM".equals(style)) {
            view.setTextColor(Color.WHITE);
            view.setBackground(rounded(0xFF1FA463, radius));
            return;
        }
        view.setTextColor(Color.WHITE);
        view.setBackground(rounded(accent, radius));
    }

    private static Drawable buildCardBackground(Activity activity, CloneAd ad, int surface) {
        CloneAd.Background background = ad.background;
        if (CloneAd.BACKGROUND_GRADIENT.equals(background.type)) {
            GradientDrawable gradient = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{background.gradientStart, background.gradientEnd});
            gradient.setCornerRadius(dp(activity, ad.appearance.cornerRadiusDp));
            return gradient;
        }
        if (CloneAd.BACKGROUND_IMAGE.equals(background.type) && background.imageAsset != null) {
            File file = CloneMedia.resolve(activity, background.imageAsset);
            if (file != null) {
                Drawable drawable = Drawable.createFromPath(file.getAbsolutePath());
                if (drawable != null) {
                    if (drawable instanceof BitmapDrawable) {
                        ((BitmapDrawable) drawable).setGravity(Gravity.FILL);
                    }
                    return drawable;
                }
            }
        }
        if (CloneAd.BACKGROUND_COLOR.equals(background.type)) {
            GradientDrawable solid = new GradientDrawable();
            solid.setColor(background.color);
            solid.setCornerRadius(dp(activity, ad.appearance.cornerRadiusDp));
            return solid;
        }
        GradientDrawable fallback = new GradientDrawable();
        fallback.setColor(surface);
        fallback.setCornerRadius(dp(activity, ad.appearance.cornerRadiusDp));
        return fallback;
    }

    private static Drawable buildSheetBackground(Activity activity, CloneAd ad, int surface, int radiusPx) {
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(surface);
        sheet.setCornerRadii(new float[]{radiusPx, radiusPx, radiusPx, radiusPx, 0, 0, 0, 0});
        return sheet;
    }

    private static GradientDrawable rounded(int color, int radiusPx, int strokeColor, int strokeWidthPx) {
        GradientDrawable drawable = rounded(color, radiusPx);
        drawable.setStroke(strokeWidthPx, strokeColor);
        return drawable;
    }

    private static GradientDrawable rounded(int color, int radiusPx) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radiusPx);
        return drawable;
    }

    private static boolean useDarkPalette(Activity activity, String theme) {
        if (CloneAd.THEME_DARK.equals(theme)) return true;
        if (CloneAd.THEME_LIGHT.equals(theme)) return false;
        int mode = activity.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    private static void animateIn(Activity activity, View view, String animation) {
        view.setAlpha(0f);
        if (CloneAd.ANIM_SLIDE_UP.equals(animation)) {
            view.setTranslationY(dp(activity, 48));
        } else if (CloneAd.ANIM_SCALE.equals(animation)) {
            view.setScaleX(0.9f);
            view.setScaleY(0.9f);
        }
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(220L).start();
    }

    private static void animateOut(Activity activity, View view, String animation, Runnable end) {
        if (CloneAd.ANIM_NONE.equals(animation)) {
            end.run();
            return;
        }
        if (CloneAd.ANIM_SLIDE_UP.equals(animation)) {
            view.animate().translationY(dp(activity, 48));
        } else if (CloneAd.ANIM_SCALE.equals(animation)) {
            view.animate().scaleX(0.9f).scaleY(0.9f);
        }
        view.animate().alpha(0f).setDuration(160L).withEndAction(end).start();
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams weighted(Activity activity, int index) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (index > 0) {
            params.leftMargin = dp(activity, 8);
        }
        return params;
    }

    static int dp(Context context, int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics());
    }

    private static final CloneAdActions.Host NO_OP_HOST = new CloneAdActions.Host() {
        @Override
        public void closeAd() {
        }

        @Override
        public void continueToApp() {
        }

        @Override
        public void showLinks(boolean visible) {
        }

        @Override
        public boolean validateActivation(String code) {
            return false;
        }

        @Override
        public void onChainResult(String result) {
        }
    };

    private static void runEventChains(Activity activity, CloneAd ad, ClonePrefs prefs,
                                       CloneConfig.Labels labels, CloneAdActions.Host host,
                                       String event) {
        runEventChains(activity, ad, prefs, labels, host, event, -1L);
    }

    private static void runEventChains(Activity activity, CloneAd ad, ClonePrefs prefs,
                                       CloneConfig.Labels labels, CloneAdActions.Host host,
                                       String event, long delayFilter) {
        for (CloneAd.Button button : ad.buttons) {
            if (!event.equals(button.event) || button.steps.isEmpty()) continue;
            if (delayFilter >= 0 && button.eventDelayMs != delayFilter) continue;
            try {
                CloneAdActions.run(new CloneAdActions.Session(activity, ad, prefs, labels,
                        host != null ? host : NO_OP_HOST), button.steps);
            } catch (Throwable error) {
                CloneLog.record(activity, "ad-event:" + event, error);
            }
        }
    }
}
