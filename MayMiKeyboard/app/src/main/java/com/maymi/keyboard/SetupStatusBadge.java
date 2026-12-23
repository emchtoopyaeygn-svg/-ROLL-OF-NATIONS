package com.maymi.keyboard;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;

/** Small, live status indicator for system setup and permission buttons. */
final class SetupStatusBadge {
    private SetupStatusBadge() {}

    static void apply(Button button, boolean active, int density) {
        if (button == null) return;
        Drawable background = button.getBackground();
        if (background instanceof GradientDrawable) {
            GradientDrawable shape = (GradientDrawable) background.mutate();
            shape.setStroke(Math.max(1, density), active ? 0x3322C55E : 0x535B7D);
            button.setBackground(shape);
        }
        TextBadge badge = new TextBadge(active ? "✓" : "›",
                active ? Color.rgb(34, 197, 94) : Color.rgb(148, 163, 184));
        int width = Math.round(20 * density);
        int height = Math.round(24 * density);
        badge.setBounds(0, 0, width, height);
        button.setCompoundDrawablePadding(Math.round(7 * density));
        button.setCompoundDrawables(null, null, badge, null);
        button.setContentDescription(button.getText() + (active ? ", enabled" : ", not enabled"));
    }

    private static final class TextBadge extends Drawable {
        private final String value;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        TextBadge(String value, int color) {
            this.value = value;
            paint.setColor(color);
            paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
            paint.setTextSize(21f);
            paint.setTextAlign(Paint.Align.CENTER);
        }

        @Override public void draw(Canvas canvas) {
            android.graphics.Rect bounds = getBounds();
            Paint.FontMetrics fm = paint.getFontMetrics();
            float y = bounds.centerY() - (fm.ascent + fm.descent) / 2f;
            canvas.drawText(value, bounds.centerX(), y, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}