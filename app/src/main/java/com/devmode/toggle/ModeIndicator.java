package com.devmode.toggle;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

public final class ModeIndicator extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String on = getResources().getString(R.string.mode_on);
    private final String off = getResources().getString(R.string.mode_off);
    private float progress;

    public ModeIndicator(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextAlign(Paint.Align.CENTER);
    }

    void setProgress(float value) {
        progress = value;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float radius = getHeight() / 2f;
        float travel = getWidth() - getHeight();
        paint.setColor(ColorUtils.mix(0xFF64748B, Color.WHITE, progress));
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, paint);
        paint.setColor(ColorUtils.mix(Color.WHITE, 0xFF075985, progress));
        canvas.drawCircle(radius + progress * travel, radius, radius * .78f, paint);

        paint.setTextSize(radius * .7f);
        float baseline = radius - (paint.ascent() + paint.descent()) / 2;
        paint.setAlpha(Math.round(255 * Math.abs(1 - 2 * progress)));
        if (progress < .5f) {
            canvas.drawText(off, getWidth() - travel / 2, baseline, paint);
        } else {
            canvas.drawText(on, travel / 2, baseline, paint);
        }
    }
}
