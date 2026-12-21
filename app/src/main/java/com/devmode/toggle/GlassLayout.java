package com.devmode.toggle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

public final class GlassLayout extends FrameLayout {
    private final Path mask = new Path();
    private final Rect bounds = new Rect();
    private ImageView blur;

    public GlassLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    void setPhoto(Bitmap image) {
        ImageView photo = findViewById(R.id.photo);
        photo.setImageBitmap(image);
        if (Build.VERSION.SDK_INT < 31) return;
        if (image != null && blur == null) {
            // Share the bitmap and crop. Clip the filtered result, leaving text and edges sharp.
            blur = new ImageView(getContext());
            blur.setScaleType(photo.getScaleType());
            float radius = 4 * getResources().getDisplayMetrics().density;
            blur.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
            addView(blur, indexOfChild(photo) + 1, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            getViewTreeObserver().addOnGlobalLayoutListener(this::invalidate);
            findViewById(R.id.content_scroll).setOnScrollChangeListener(
                    (view, x, y, oldX, oldY) -> invalidate());
        }
        if (blur != null) {
            blur.setImageBitmap(image);
            blur.setVisibility(image == null ? GONE : VISIBLE);
        }
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long time) {
        if (child != blur) return super.drawChild(canvas, child, time);
        mask.rewind();
        addPanel(R.id.mode_toggle, R.dimen.panel_radius);
        addPanel(R.id.open_settings, R.dimen.button_radius);
        addPanel(R.id.grant_notice, R.dimen.panel_radius);
        int save = canvas.save();
        View scroll = findViewById(R.id.content_scroll);
        canvas.clipRect(0, scroll.getPaddingTop(), getWidth(), getHeight() - scroll.getPaddingBottom());
        canvas.clipPath(mask);
        boolean more = super.drawChild(canvas, child, time);
        canvas.restoreToCount(save);
        return more;
    }

    private void addPanel(int id, int radiusId) {
        View panel = findViewById(id);
        if (!panel.isShown()) return;
        panel.getDrawingRect(bounds);
        offsetDescendantRectToMyCoords(panel, bounds);
        float r = getResources().getDimension(radiusId);
        mask.addRoundRect(bounds.left, bounds.top, bounds.right, bounds.bottom, r, r, Path.Direction.CW);
    }
}
