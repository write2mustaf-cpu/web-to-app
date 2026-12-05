package com.webtoapp.clone;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class CloneAdActions {

    private static final int MAX_EXECUTED_STEPS = 200;
    private static final int MAX_NESTING = 8;

    interface Host {
        void closeAd();

        void continueToApp();

        void showLinks(boolean visible);

        boolean validateActivation(String code);

        void onChainResult(String result);
    }

    static final class Session {
        final Activity activity;
        final CloneAd ad;
        final ClonePrefs prefs;
        final CloneConfig.Labels labels;
        final Host host;
        final Map<String, String> variables = new HashMap<>();
        final Handler handler = new Handler(Looper.getMainLooper());
        int executed;

        Session(Activity activity, CloneAd ad, ClonePrefs prefs, CloneConfig.Labels labels, Host host) {
            this.activity = activity;
            this.ad = ad;
            this.prefs = prefs;
            this.labels = labels;
            this.host = host;
            for (CloneAd.Variable variable : ad.variables) {
                variables.put(variable.name, variable.defaultValue);
            }
        }
    }

    private CloneAdActions() {
    }

    static void run(Session context, List<CloneAdStep> steps) {
        runFrom(context, steps, 0, 0);
    }

    private static void runFrom(final Session context, final List<CloneAdStep> steps,
                                final int startIndex, final int depth) {
        if (depth > MAX_NESTING) {
            CloneLog.record(context.activity, "chain", "nesting limit reached");
            return;
        }
        int index = startIndex;
        while (index < steps.size()) {
            if (context.executed++ > MAX_EXECUTED_STEPS) {
                CloneLog.record(context.activity, "chain", "step limit reached");
                return;
            }
            CloneAdStep step = steps.get(index);
            if (CloneAdStep.TYPE_IF_VARIABLE.equals(step.type)) {
                int elseIndex = findBoundary(steps, index, CloneAdStep.TYPE_ELSE);
                int endIndex = findBoundary(steps, index, CloneAdStep.TYPE_END_IF);
                boolean matched = step.evaluate(context.variables);
                if (matched) {
                    int bodyEnd = elseIndex > 0 ? elseIndex : endIndex;
                    runRange(context, steps, index + 1, bodyEnd, depth + 1);
                    index = endIndex > 0 ? endIndex + 1 : steps.size();
                } else if (elseIndex > 0) {
                    runRange(context, steps, elseIndex + 1,
                            endIndex > 0 ? endIndex : steps.size(), depth + 1);
                    index = endIndex > 0 ? endIndex + 1 : steps.size();
                } else {
                    index = endIndex > 0 ? endIndex + 1 : steps.size();
                }
                continue;
            }
            if (CloneAdStep.TYPE_ELSE.equals(step.type) || CloneAdStep.TYPE_END_IF.equals(step.type)) {
                index++;
                continue;
            }
            final int nextIndex = index + 1;
            if (step.delayMs > 0L) {
                context.handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (execute(context, steps.get(nextIndex - 1))) {
                            runFrom(context, steps, nextIndex, depth);
                        }
                    }
                }, step.delayMs);
                return;
            }
            if (!execute(context, step)) {
                return;
            }
            index++;
        }
    }

    private static void runRange(Session context, List<CloneAdStep> steps, int from, int to, int depth) {
        if (to <= from) return;
        List<CloneAdStep> slice = new ArrayList<>(steps.subList(from, Math.min(to, steps.size())));
        runFrom(context, slice, 0, depth);
    }

    private static int findBoundary(List<CloneAdStep> steps, int ifIndex, String type) {
        int nesting = 0;
        for (int i = ifIndex + 1; i < steps.size(); i++) {
            String current = steps.get(i).type;
            if (CloneAdStep.TYPE_IF_VARIABLE.equals(current)) {
                nesting++;
            } else if (CloneAdStep.TYPE_END_IF.equals(current)) {
                if (nesting == 0) return CloneAdStep.TYPE_END_IF.equals(type) ? i : -1;
                nesting--;
            } else if (CloneAdStep.TYPE_ELSE.equals(current) && nesting == 0
                    && CloneAdStep.TYPE_ELSE.equals(type)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean execute(Session context, CloneAdStep step) {
        try {
            if (step.hasCondition() && !step.evaluate(context.variables)) {
                return true;
            }
            String type = step.type;
            if (CloneAdStep.TYPE_OPEN_LINK.equals(type)) {
                return openLink(context, step, 0);
            }
            if (CloneAdStep.TYPE_OPEN_URL.equals(type)) {
                return openUrlWithRetry(context, step, 0);
            }
            if (CloneAdStep.TYPE_OPEN_APP.equals(type)) {
                String target = firstNonEmpty(step.target, step.value);
                boolean opened = CloneLinkRouter.openApp(context.activity, target, step.value);
                if (!opened && step.retries > 0) {
                    return openAppWithRetry(context, step, 1);
                }
                return opened;
            }
            if (CloneAdStep.TYPE_OPEN_STORE.equals(type)) {
                return openStore(context, step);
            }
            if (CloneAdStep.TYPE_DIAL.equals(type)) {
                return dial(context, step);
            }
            if (CloneAdStep.TYPE_SEND_SMS.equals(type)) {
                return sendSms(context, step);
            }
            if (CloneAdStep.TYPE_SEND_EMAIL.equals(type)) {
                return sendEmail(context, step);
            }
            if (CloneAdStep.TYPE_SHOW_TOAST.equals(type)) {
                toast(context.activity, resolve(context, firstNonEmpty(step.value, step.target)));
                return true;
            }
            if (CloneAdStep.TYPE_COPY_TEXT.equals(type)) {
                copyToClipboard(context.activity, resolve(context, step.value));
                return true;
            }
            if (CloneAdStep.TYPE_SHARE.equals(type)) {
                shareText(context.activity, resolve(context, step.value));
                return true;
            }
            if (CloneAdStep.TYPE_CLOSE.equals(type)) {
                context.host.closeAd();
                return false;
            }
            if (CloneAdStep.TYPE_CONTINUE.equals(type)) {
                context.host.continueToApp();
                return false;
            }
            if (CloneAdStep.TYPE_NEXT_STAGE.equals(type)) {
                context.host.continueToApp();
                return false;
            }
            if (CloneAdStep.TYPE_SET_VARIABLE.equals(type)) {
                context.variables.put(step.target, resolve(context, step.value));
                return true;
            }
            if (CloneAdStep.TYPE_SHOW_LINKS.equals(type)) {
                context.host.showLinks(true);
                return true;
            }
            if (CloneAdStep.TYPE_HIDE_LINKS.equals(type)) {
                context.host.showLinks(false);
                return true;
            }
            if (CloneAdStep.TYPE_VALIDATE_ACTIVATION.equals(type)) {
                String code = resolve(context, firstNonEmpty(step.value, step.target));
                boolean accepted = context.host.validateActivation(code);
                context.variables.put("activation_valid", accepted ? "1" : "0");
                return true;
            }
            if (CloneAdStep.TYPE_WAIT.equals(type)) {
                return true;
            }
            if (CloneAdStep.TYPE_RETURN_RESULT.equals(type)) {
                context.host.onChainResult(resolve(context, step.value));
                return false;
            }
            if (CloneAdStep.TYPE_STOP.equals(type)) {
                return false;
            }
            return true;
        } catch (Throwable error) {
            CloneLog.record(context.activity, "action:" + step.type, error);
            return true;
        }
    }

    private static boolean openLink(Session context, CloneAdStep step, int attempt) {
        CloneAdLink target = null;
        for (CloneAdLink link : context.ad.links) {
            if (link.id.equals(step.target) || link.url.equals(step.value)) {
                target = link;
                break;
            }
        }
        if (target == null) {
            String url = firstNonEmpty(step.value, step.target);
            if (url.isEmpty()) return true;
            return openUrlWithRetry(context, step, attempt);
        }
        boolean opened = CloneLinkRouter.open(context.activity, target, context.labels);
        if (!opened && attempt < step.retries) {
            return openLink(context, step, attempt + 1);
        }
        if (!opened) {
            toast(context.activity, context.labels.linkFailed);
        }
        return true;
    }

    private static boolean openUrlWithRetry(Session context, CloneAdStep step, int attempt) {
        String url = resolve(context, firstNonEmpty(step.value, step.target));
        boolean opened = CloneLinkRouter.openUrl(context.activity, url, CloneAdLink.OPEN_CUSTOM_TAB, "",
                context.labels);
        if (!opened && attempt < step.retries) {
            return openUrlWithRetry(context, step, attempt + 1);
        }
        if (!opened) {
            toast(context.activity, context.labels.linkFailed);
        }
        return true;
    }

    private static boolean openAppWithRetry(Session context, CloneAdStep step, int attempt) {
        String target = firstNonEmpty(step.target, step.value);
        boolean opened = CloneLinkRouter.openApp(context.activity, target, step.value);
        if (!opened && attempt < step.retries) {
            return openAppWithRetry(context, step, attempt + 1);
        }
        return opened;
    }

    private static String resolve(Session context, String value) {
        if (value == null || value.isEmpty()) return "";
        String resolved = value;
        for (Map.Entry<String, String> entry : context.variables.entrySet()) {
            resolved = resolved.replace("${" + entry.getKey() + "}", entry.getValue());
        }
        return resolved;
    }

    private static String firstNonEmpty(String left, String right) {
        if (left != null && !left.isEmpty()) return left;
        return right == null ? "" : right;
    }

    static void copyToClipboard(Context context, String text) {
        try {
            ClipboardManager manager =
                    (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager == null) return;
            manager.setPrimaryClip(ClipData.newPlainText("clone_ad", text == null ? "" : text));
        } catch (Throwable error) {
            CloneLog.record(context, "clipboard", error);
        }
    }

    private static void shareText(Context context, String text) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("text/plain");
            intent.putExtra(Intent.EXTRA_TEXT, text == null ? "" : text);
            context.startActivity(Intent.createChooser(intent, null)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable error) {
            CloneLog.record(context, "share", error);
        }
    }

    private static void toast(Context context, String message) {
        if (message == null || message.isEmpty()) return;
        try {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    private static boolean openStore(Session context, CloneAdStep step) {
        String target = resolve(context, firstNonEmpty(step.target, step.value)).trim();
        if (target.isEmpty()) return true;
        String packageId = target.startsWith("http")
                ? android.net.Uri.parse(target).getQueryParameter("id")
                : target;
        if (packageId == null || packageId.isEmpty()) packageId = target;
        try {
            Intent market = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=" + packageId));
            market.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.activity.startActivity(market);
            return true;
        } catch (Throwable missingStore) {
            CloneLog.record(context.activity, "store:market", missingStore);
        }
        try {
            Intent web = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(
                    "https://play.google.com/store/apps/details?id=" + packageId));
            web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.activity.startActivity(web);
            return true;
        } catch (Throwable error) {
            CloneLog.record(context.activity, "store:web", error);
            toast(context.activity, context.labels.linkFailed);
            return true;
        }
    }

    private static boolean dial(Session context, CloneAdStep step) {
        String number = resolve(context, firstNonEmpty(step.target, step.value)).trim();
        if (number.isEmpty()) return true;
        try {
            Intent intent = new Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + number));
            context.activity.startActivity(intent);
            return true;
        } catch (Throwable error) {
            CloneLog.record(context.activity, "dial", error);
            toast(context.activity, context.labels.linkFailed);
            return true;
        }
    }

    private static boolean sendSms(Session context, CloneAdStep step) {
        String number = resolve(context, firstNonEmpty(step.target, step.value)).trim();
        if (number.isEmpty()) return true;
        try {
            Intent intent = new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:" + number));
            String body = resolve(context, step.value);
            if (!body.isEmpty() && !body.equals(number)) {
                intent.putExtra("sms_body", body);
            }
            context.activity.startActivity(intent);
            return true;
        } catch (Throwable error) {
            CloneLog.record(context.activity, "sms", error);
            toast(context.activity, context.labels.linkFailed);
            return true;
        }
    }

    private static boolean sendEmail(Session context, CloneAdStep step) {
        String address = resolve(context, firstNonEmpty(step.target, step.value)).trim();
        if (address.isEmpty()) return true;
        try {
            Intent intent = new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:" + address));
            String body = resolve(context, step.value);
            if (!body.isEmpty() && !body.equals(address)) {
                intent.putExtra(Intent.EXTRA_TEXT, body);
            }
            context.activity.startActivity(intent);
            return true;
        } catch (Throwable error) {
            CloneLog.record(context.activity, "email", error);
            toast(context.activity, context.labels.linkFailed);
            return true;
        }
    }
}
