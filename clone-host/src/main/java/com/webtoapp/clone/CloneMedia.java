package com.webtoapp.clone;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

final class CloneMedia {

    private CloneMedia() {
    }

    static File resolve(Context context, String assetName) {
        if (assetName == null || assetName.isEmpty()) return null;
        String fileName = assetName.substring(assetName.lastIndexOf('/') + 1);
        File dir = new File(context.getCacheDir(), "clone_media");
        if (!dir.isDirectory() && !dir.mkdirs()) return null;
        File target = new File(dir, fileName);
        if (target.isFile() && target.length() > 0L) return target;
        InputStream input = null;
        FileOutputStream output = null;
        try {
            input = context.getAssets().open(assetName);
            File temp = new File(dir, fileName + ".part");
            output = new FileOutputStream(temp);
            byte[] buffer = new byte[16384];
            int read;
            while ((read = input.read(buffer)) > 0) {
                output.write(buffer, 0, read);
            }
            output.close();
            output = null;
            if (!temp.renameTo(target)) {
                temp.delete();
                return null;
            }
            return target;
        } catch (Exception e) {
            CloneLog.record(context, "media-extract(" + assetName + ")", e);
            target.delete();
            return null;
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception ignored) {
                }
            }
            if (output != null) {
                try {
                    output.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    static boolean isVideo(String assetName) {
        if (assetName == null) return false;
        String lower = assetName.toLowerCase(java.util.Locale.US);
        return lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mkv")
                || lower.endsWith(".3gp") || lower.endsWith(".mov") || lower.endsWith(".avi");
    }

    static boolean isGif(String assetName) {
        return assetName != null && assetName.toLowerCase(java.util.Locale.US).endsWith(".gif");
    }
}
