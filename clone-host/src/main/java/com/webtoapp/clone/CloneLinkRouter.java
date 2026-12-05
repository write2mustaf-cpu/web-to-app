package com.webtoapp.clone;

import android.app.Activity;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;

import java.util.List;

final class CloneLinkRouter {

    private static final String CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION";
    private static final String CUSTOM_TABS_TOOLBAR = "android.support.customtabs.extra.TOOLBAR_COLOR";

    private CloneLinkRouter() {
    }

    static boolean open(Activity activity, CloneAdLink link, CloneConfig.Labels labels) {
        String url = link.isCopyOnly() ? link.url : link.url;
        if (link.isCopyOnly()) {
            CloneAdActions.copyToClipboard(activity, url);
            return true;
        }
        boolean opened = openUrl(activity, url, link.openMode, link.appPackage, labels);
        if (!opened && !link.fallbackUrl.isEmpty()) {
            opened = openUrl(activity, link.fallbackUrl, CloneAdLink.OPEN_BROWSER, "", labels);
        }
        return opened;
    }

    static boolean openUrl(Activity activity, String url, String openMode, String appPackage,
                           CloneConfig.Labels labels) {
        if (url == null || url.trim().isEmpty()) return false;
        String resolved = url.trim();
        if (CloneAdLink.schemeOf(resolved).isEmpty()) resolved = "https://" + resolved;
        try {
            if (CloneAdLink.OPEN_IN_APP.equals(openMode)) {
                if (openInApp(activity, resolved, labels)) return true;
                return openExternal(activity, resolved, false);
            }
            if (CloneAdLink.OPEN_APP.equals(openMode) && !appPackage.isEmpty()) {
                if (openApp(activity, appPackage, resolved)) return true;
                return openExternal(activity, resolved, false);
            }
            if (CloneAdLink.OPEN_BROWSER.equals(openMode)) {
                return openExternal(activity, resolved, false);
            }
            if (openExternal(activity, resolved, true)) return true;
            return openExternal(activity, resolved, false);
        } catch (Throwable error) {
            CloneLog.record(activity, "link", error);
            return false;
        }
    }

    static boolean openApp(Activity activity, String packageName, String fallbackUrl) {
        try {
            Intent intent = activity.getPackageManager().getLaunchIntentForPackage(packageName);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(intent);
                return true;
            }
        } catch (Throwable error) {
            CloneLog.record(activity, "openApp", error);
        }
        return fallbackUrl != null && !fallbackUrl.isEmpty()
                && openExternal(activity, fallbackUrl, false);
    }

    static boolean openExternal(Activity activity, String url, boolean customTab) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (customTab) {
                Bundle extras = new Bundle();
                extras.putBinder(CUSTOM_TABS_SESSION, null);
                intent.putExtras(extras);
                intent.putExtra(CUSTOM_TABS_TOOLBAR, Color.TRANSPARENT);
            }
            activity.startActivity(intent);
            return true;
        } catch (ActivityNotFoundException missing) {
            CloneLog.record(activity, "openExternal", missing);
            return false;
        } catch (Throwable error) {
            CloneLog.record(activity, "openExternal", error);
            return false;
        }
    }

    private static boolean openInApp(final Activity activity, final String url,
                                     CloneConfig.Labels labels) {
        try {
            final Dialog dialog = new Dialog(activity);
            LinearLayout root = new LinearLayout(activity);
            root.setOrientation(LinearLayout.VERTICAL);

            final ProgressBar progress = new ProgressBar(activity, null,
                    android.R.attr.progressBarStyleHorizontal);
            progress.setMax(100);

            final WebView webView = new WebView(activity);
            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            webView.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onProgressChanged(WebView view, int newProgress) {
                    progress.setProgress(newProgress);
                    progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                }
            });
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, String target) {
                    if (target == null) return false;
                    String scheme = CloneAdLink.schemeOf(target);
                    if ("http".equals(scheme) || "https".equals(scheme)) return false;
                    dismissQuietly(dialog);
                    return openExternal(activity, target, false);
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    return request == null || shouldOverrideUrlLoading(view, request.getUrl().toString());
                }

                @Override
                public void onReceivedError(WebView view, WebResourceRequest request,
                                            WebResourceError error) {
                    if (request != null && request.isForMainFrame()) {
                        dismissQuietly(dialog);
                        openExternal(activity, url, false);
                    }
                }
            });

            Button close = new Button(activity);
            close.setText(labels.close);
            close.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    dismissQuietly(dialog);
                }
            });

            FrameLayout container = new FrameLayout(activity);
            container.addView(webView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout.LayoutParams containerParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            root.addView(progress, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            root.addView(container, containerParams);
            close.setGravity(Gravity.CENTER);
            root.addView(close, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            dialog.setContentView(root);
            dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                @Override
                public void onDismiss(android.content.DialogInterface d) {
                    try {
                        webView.stopLoading();
                        webView.destroy();
                    } catch (Throwable ignored) {
                    }
                }
            });
            webView.loadUrl(url);
            dialog.show();
            return true;
        } catch (Throwable error) {
            CloneLog.record(activity, "openInApp", error);
            return false;
        }
    }

    private static void dismissQuietly(Dialog dialog) {
        try {
            if (dialog.isShowing()) dialog.dismiss();
        } catch (Throwable ignored) {
        }
    }

    static boolean openFirstUsable(Activity activity, List<CloneAdLink> links,
                                   CloneConfig.Labels labels) {
        if (links == null) return false;
        for (CloneAdLink link : links) {
            if (!link.isUsable()) continue;
            if (open(activity, link, labels)) return true;
        }
        return false;
    }
}
