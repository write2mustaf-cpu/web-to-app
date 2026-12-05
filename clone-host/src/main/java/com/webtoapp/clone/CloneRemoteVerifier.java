package com.webtoapp.clone;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

final class CloneRemoteVerifier {

    interface Callback {
        void onResult(boolean activated);
    }

    private CloneRemoteVerifier() {
    }

    static void verify(final Context context, final CloneConfig.Activation activation,
                       final ClonePrefs prefs, final String code, final boolean checkOnly,
                       final Callback callback) {
        final Handler handler = new Handler(Looper.getMainLooper());
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                final boolean result = perform(context, activation, prefs, code, checkOnly);
                handler.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onResult(result);
                    }
                });
            }
        }, "clone-remote-activation");
        worker.setDaemon(true);
        worker.start();
    }

    private static boolean perform(Context context, CloneConfig.Activation activation,
                                   ClonePrefs prefs, String code, boolean checkOnly) {
        HttpURLConnection connection = null;
        try {
            String url = activation.remoteVerifyUrl;
            if (url == null || !url.toLowerCase(java.util.Locale.US).startsWith("https://")) {
                return offlineAllowed(activation, prefs);
            }
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setConnectTimeout(checkOnly ? 5000 : 10000);
            connection.setReadTimeout(checkOnly ? 5000 : 10000);
            connection.setRequestProperty("Content-Type", "application/json");

            JSONObject body = new JSONObject();
            body.put("code", code == null ? "" : CloneAdRenderer.normalize(code));
            body.put("deviceId", prefs.deviceId());
            body.put("packageName", context.getPackageName());
            if (checkOnly) body.put("checkOnly", true);

            OutputStream output = connection.getOutputStream();
            try {
                output.write(body.toString().getBytes("UTF-8"));
            } finally {
                output.close();
            }

            if (connection.getResponseCode() == HttpURLConnection.HTTP_OK) {
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(connection.getInputStream(), "UTF-8"));
                StringBuilder builder = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    builder.append(line);
                }
                reader.close();
                return new JSONObject(builder.toString()).optBoolean("success", false);
            }
            return offlineAllowed(activation, prefs);
        } catch (Exception e) {
            CloneLog.record(context, "remote-activation", e);
            return offlineAllowed(activation, prefs);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    static boolean offlineAllowed(CloneConfig.Activation activation, ClonePrefs prefs) {
        String policy = activation.remoteOfflinePolicy;
        if ("ALLOW".equals(policy)) return true;
        if ("ALLOW_CACHED".equals(policy)) return prefs.isActivated();
        return false;
    }
}
