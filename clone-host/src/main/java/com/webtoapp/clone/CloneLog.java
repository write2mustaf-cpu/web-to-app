package com.webtoapp.clone;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class CloneLog {

    private static final String FILE_NAME = "clone_launch_log.txt";
    private static final long MAX_BYTES = 256 * 1024L;

    private CloneLog() {
    }

    static void record(Context context, String stage, Throwable error) {
        String message = stage + ": " + describe(error);
        Log.e(CloneConfig.TAG, message);
        append(context, message);
    }

    static void record(Context context, String stage, String message) {
        Log.w(CloneConfig.TAG, stage + ": " + message);
        append(context, stage + ": " + message);
    }

    static String describe(Throwable error) {
        if (error == null) return "unknown error";
        StringWriter writer = new StringWriter();
        error.printStackTrace(new PrintWriter(writer));
        return error.getClass().getSimpleName() + ": " + error.getMessage() + "\n" + writer;
    }

    private static void append(Context context, String message) {
        File file = logFile(context);
        if (file == null) return;
        try {
            if (file.length() > MAX_BYTES) {
                file.delete();
            }
            String stamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            FileOutputStream out = new FileOutputStream(file, true);
            try {
                out.write((stamp + "  " + message + "\n").getBytes("UTF-8"));
            } finally {
                out.close();
            }
        } catch (Exception ignored) {
        }
    }

    static String readAll(Context context) {
        File file = logFile(context);
        if (file == null || !file.isFile()) return "";
        try {
            FileInputStream input = new FileInputStream(file);
            try {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int read;
                while ((read = input.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
                return new String(out.toByteArray(), "UTF-8");
            } finally {
                input.close();
            }
        } catch (Exception e) {
            return "";
        }
    }

    static void clear(Context context) {
        File file = logFile(context);
        if (file != null) file.delete();
    }

    private static File logFile(Context context) {
        File dir = context.getExternalFilesDir(null);
        if (dir == null) dir = context.getFilesDir();
        if (dir == null) return null;
        return new File(dir, FILE_NAME);
    }
}
