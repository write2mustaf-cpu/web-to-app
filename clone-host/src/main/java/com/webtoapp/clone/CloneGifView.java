package com.webtoapp.clone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.os.SystemClock;
import android.view.View;

import java.io.File;

final class CloneGifView extends View {

    private final Movie movie;
    private final long startTime;
    private final float scale;

    CloneGifView(Context context, File file, int targetWidthPx) {
        super(context);
        movie = Movie.decodeFile(file.getAbsolutePath());
        startTime = SystemClock.uptimeMillis();
        int width = movie == null ? 0 : movie.width();
        scale = width > 0 && targetWidthPx > 0 ? (float) targetWidthPx / (float) width : 1f;
    }

    boolean isReady() {
        return movie != null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (movie == null) return;
        long now = SystemClock.uptimeMillis() - startTime;
        int duration = movie.duration();
        int position = duration > 0 ? (int) (now % duration) : 0;
        movie.setTime(position);
        canvas.save();
        canvas.scale(scale, scale);
        movie.draw(canvas, 0f, 0f);
        canvas.restore();
        invalidate();
    }
}
