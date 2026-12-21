package com.devmode.toggle;

import android.graphics.Color;

final class ColorUtils {
    private ColorUtils() {}

    static int mix(int off, int on, float t) {
        return Color.argb(
                Math.round(Color.alpha(off) * (1 - t) + Color.alpha(on) * t),
                Math.round(Color.red(off) * (1 - t) + Color.red(on) * t),
                Math.round(Color.green(off) * (1 - t) + Color.green(on) * t),
                Math.round(Color.blue(off) * (1 - t) + Color.blue(on) * t));
    }
}
