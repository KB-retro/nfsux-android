package org.nfsu.android;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import java.util.Random;

/** Rain falling over the launcher artwork, with a few neon-tinted drops
 *  (decoration only: it takes no touches or focus). */
final class Lluvia extends View {
    private static final int N = 90;
    private final float[] x = new float[N], y = new float[N], v = new float[N], largo = new float[N];
    private final int[] color = new int[N];
    private final Random rnd = new Random();
    private final Paint gota = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long ultimo;
    private boolean iniciado, activo = true;

    Lluvia(Context c) {
        super(c);
        setClickable(false);
        setFocusable(false);
        gota.setStrokeCap(Paint.Cap.ROUND);
    }

    private void nueva(int i, boolean cualquierAltura) {
        float d = getResources().getDisplayMetrics().density;
        int w = Math.max(1, getWidth()), h = Math.max(1, getHeight());
        x[i] = rnd.nextFloat() * (w + h * 0.25f);
        y[i] = cualquierAltura ? rnd.nextFloat() * h : -rnd.nextFloat() * 60 * d;
        v[i] = (520 + rnd.nextFloat() * 420) * d;
        largo[i] = (10 + rnd.nextFloat() * 18) * d;
        int r = rnd.nextInt(10);
        int a = 40 + rnd.nextInt(70);
        color[i] = r == 0 ? Color.argb(a + 40, 64, 200, 255) : r == 1 ? Color.argb(a + 40, 176, 96, 255)
                : Color.argb(a, 200, 220, 240);
    }

    void setActivo(boolean a) {
        activo = a;
        if (a) { ultimo = 0; postInvalidateOnAnimation(); }
    }

    @Override protected void onDraw(Canvas c) {
        if (getWidth() == 0) return;
        float d = getResources().getDisplayMetrics().density;
        if (!iniciado) { for (int i = 0; i < N; i++) nueva(i, true); iniciado = true; }
        long now = System.nanoTime();
        float dt = ultimo == 0 ? 0f : Math.min(0.05f, (now - ultimo) / 1e9f);
        ultimo = now;
        gota.setStrokeWidth(1.2f * d);
        for (int i = 0; i < N; i++) {
            y[i] += v[i] * dt;
            x[i] -= v[i] * 0.22f * dt;               // slanted by the wind
            if (y[i] - largo[i] > getHeight()) nueva(i, false);
            gota.setColor(color[i]);
            c.drawLine(x[i], y[i], x[i] + largo[i] * 0.22f, y[i] - largo[i], gota);
        }
        if (activo) postInvalidateOnAnimation();
    }
}
