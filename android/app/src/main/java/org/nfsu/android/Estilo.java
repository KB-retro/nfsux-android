package org.nfsu.android;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Look shared by the launcher and the quick menu: night-street neon colours,
 *  a glowing focus halo for the controller and «◀ value ▶» selectors. */
final class Estilo {
    private Estilo() {}

    static final int FONDO = Color.rgb(8, 12, 22), TARJETA = Color.rgb(18, 26, 42),
            CONTROL = Color.rgb(30, 42, 66), ACENTO = Color.rgb(64, 200, 255),
            NEON = Color.rgb(176, 96, 255), TEXTO = Color.rgb(232, 238, 248),
            TENUE = Color.rgb(150, 164, 186), OSCURO = Color.rgb(6, 16, 28);

    /** A value selector: values, current index, and what to do on a change. */
    interface Cambio { void al(int indice); }

    /** Launcher and quick-menu texts: Spanish on a Spanish device, English otherwise. */
    static String t(Context c, String es, String en) {
        return "es".equals(c.getResources().getConfiguration().getLocales().get(0).getLanguage()) ? es : en;
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable fondo(Context c, int color, float radio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radio));
        return g;
    }

    static TextView texto(Context c, CharSequence s, float sp, int color, boolean negrita) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (negrita) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** principal: the cyan-to-purple JUGAR style; otherwise a dark rounded button. */
    static Button boton(Context c, CharSequence s, boolean principal) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, principal ? 20 : 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(principal ? OSCURO : TEXTO);
        if (principal) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { ACENTO, NEON });
            g.setCornerRadius(dp(c, 14));
            b.setBackground(g);
        } else {
            b.setBackground(fondo(c, CONTROL, 14));
        }
        b.setStateListAnimator(null);
        b.setPadding(dp(c, 16), dp(c, principal ? 12 : 8), dp(c, 16), dp(c, principal ? 12 : 8));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        foco(b, 14);
        return b;
    }

    /** A tile: a big emoji over its name. */
    static Button ficha(Context c, String icono, String nombre) {
        Button b = new Button(c);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(icono);
        sb.setSpan(new android.text.style.RelativeSizeSpan(1.4f), 0, icono.length(), 0);
        sb.append("\n").append(nombre);
        b.setText(sb);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(TEXTO);
        b.setGravity(Gravity.CENTER);
        b.setMaxLines(2);
        b.setLineSpacing(dp(c, 1), 1f);
        b.setBackground(fondo(c, Color.argb(200, 16, 24, 40), 16));
        b.setStateListAnimator(null);
        b.setPadding(dp(c, 2), dp(c, 4), dp(c, 2), dp(c, 4));
        b.setMinHeight(0); b.setMinimumHeight(0); b.setMinWidth(0); b.setMinimumWidth(0);
        foco(b, 16);
        return b;
    }

    /** Original backgrounds of the buttons that are showing the selection in theirs. */
    private static final java.util.WeakHashMap<View, android.graphics.drawable.Drawable> ORIGINAL =
            new java.util.WeakHashMap<>();
    /** Selection frame and editing frame of each view prepared by foco(). */
    private static final java.util.WeakHashMap<View, android.graphics.drawable.Drawable> MARCO =
            new java.util.WeakHashMap<>(), MARCO_EDICION = new java.util.WeakHashMap<>();

    /** Selector being changed with the controller (A enters, left/right change, A or B leave), or null. */
    static View editando;

    /** Controller selection: a soft outer glow and a bright border. Buttons get it in their
     *  background (on some devices a Button's foreground is not drawn), other views as foreground. */
    static void foco(View v, float radio) {
        Context c = v.getContext();
        v.setFocusable(true);
        v.setDefaultFocusHighlightEnabled(false);              // no Android whitish square, only our halo
        GradientDrawable halo = new GradientDrawable();
        halo.setCornerRadius(dp(c, radio + 2));
        halo.setStroke(dp(c, 5), Color.argb(90, 64, 200, 255));
        GradientDrawable borde = new GradientDrawable();
        borde.setCornerRadius(dp(c, radio));
        borde.setStroke(dp(c, 2.5f), ACENTO);
        LayerDrawable marco = new LayerDrawable(new android.graphics.drawable.Drawable[] { halo, borde });
        int in = dp(c, 3);
        marco.setLayerInset(1, in, in, in, in);
        MARCO.put(v, marco);
        GradientDrawable ed = new GradientDrawable();          // editing: solid white border, tinted fill
        ed.setCornerRadius(dp(c, radio));
        ed.setStroke(dp(c, 3), Color.WHITE);
        ed.setColor(Color.argb(60, 64, 200, 255));
        MARCO_EDICION.put(v, ed);
        final View.OnFocusChangeListener previo = v.getOnFocusChangeListener();
        v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View x, boolean f) {
                if (previo != null) previo.onFocusChange(x, f);
                if (!f && editando == x) editando = null;
                resaltar(x, f);
            }
        });
    }

    /** Shows or hides the selection on v (also used without Android focus, by the quick menu). */
    static void resaltar(View x, boolean f) {
        android.graphics.drawable.Drawable marco = editando == x ? MARCO_EDICION.get(x) : MARCO.get(x);
        if (marco == null) return;
        if (!(x instanceof Button)) { x.setForeground(f ? marco : null); return; }
        if (f) {
            if (!ORIGINAL.containsKey(x)) ORIGINAL.put(x, x.getBackground());
            android.graphics.drawable.Drawable base = ORIGINAL.get(x);
            x.setBackground(base == null ? marco
                    : new LayerDrawable(new android.graphics.drawable.Drawable[] { base, marco }));
            // Only small tiles grow: a wide button scaled up spills past its card and gets cut at the sides.
            if (x.getWidth() > 0 && x.getWidth() < dp(x.getContext(), 130))
                x.animate().scaleX(1.04f).scaleY(1.04f).setDuration(90).start();
        } else if (ORIGINAL.containsKey(x)) {
            x.setBackground(ORIGINAL.remove(x));
            x.animate().scaleX(1f).scaleY(1f).setDuration(90).start();
        }
    }

    /** A on a selector: start or stop changing it. */
    static void alternarEdicion(View v) {
        if (!esSelector(v)) return;
        View antes = editando;
        editando = antes == v ? null : v;
        if (antes != null && antes != v) resaltar(antes, antes.isFocused());
        resaltar(v, true);
    }

    static void terminarEdicion() {
        View v = editando;
        editando = null;
        if (v != null) resaltar(v, v.isFocused());
    }

    /** Give v the focus for a controller: requestFocusFromTouch also leaves Android's touch mode,
     *  in which a plain requestFocus() is ignored (nothing can hold the focus there). */
    static boolean enfocar(View v) {
        return v != null && (v.isInTouchMode() ? v.requestFocusFromTouch() : v.requestFocus());
    }

    /** A real controller (with A/B buttons) is connected; handhelds' built-in pads count too. */
    static boolean hayMando() {
        for (int id : android.view.InputDevice.getDeviceIds()) {
            android.view.InputDevice d = android.view.InputDevice.getDevice(id);
            if (d == null || d.isVirtual()) continue;
            int s = d.getSources();
            if ((s & android.view.InputDevice.SOURCE_GAMEPAD) != android.view.InputDevice.SOURCE_GAMEPAD
                    && (s & android.view.InputDevice.SOURCE_JOYSTICK) != android.view.InputDevice.SOURCE_JOYSTICK) continue;
            boolean[] k = d.hasKeys(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B);
            if (k[0] || k[1]) return true;
        }
        return false;
    }

    /** A short buzz: level 0 off, 1 soft, 2 medium, 3 strong. */
    static void vibrar(Context c, int nivel, int ms) {
        if (nivel <= 0) return;
        try {
            android.os.Vibrator v = (android.os.Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            int amp = nivel == 1 ? 70 : nivel == 2 ? 150 : 255;
            v.vibrate(android.os.VibrationEffect.createOneShot(Math.max(8, ms + (nivel - 1) * 6),
                    v.hasAmplitudeControl() ? amp : android.os.VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (RuntimeException ignored) { }
    }

    /** Names of the vibration levels. */
    static String[] nivelesVibracion(Context c) {
        return new String[] { t(c, "Desactivada", "Off"), t(c, "Suave", "Soft"), t(c, "Media", "Medium"),
                t(c, "Fuerte", "Strong") };
    }

    /** «◀ value ▶»: the arrows (touch or left/right on a controller) step it, a tap or A
     *  on the value steps forward. Starts at sel and calls al on every change. */
    static LinearLayout selector(Context c, final String[] valores, int sel, float alto, final Cambio al) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setBackground(fondo(c, CONTROL, 10));
        l.setPadding(dp(c, 2), dp(c, 2), dp(c, 2), dp(c, 2));
        TextView izq = flecha(c, "◀"), der = flecha(c, "▶");
        final TextView val = texto(c, "", 14, TEXTO, true);
        val.setGravity(Gravity.CENTER);
        val.setSingleLine(true);
        val.setEllipsize(android.text.TextUtils.TruncateAt.END);
        final int[] i = { Math.max(0, Math.min(sel, valores.length - 1)) };
        val.setText(valores[i[0]]);
        final Cambio paso = new Cambio() {
            @Override public void al(int d) {
                i[0] = ((i[0] + d) % valores.length + valores.length) % valores.length;
                val.setText(valores[i[0]]);
                val.setAlpha(0.4f);
                val.animate().alpha(1f).setDuration(120).start();
                al.al(i[0]);
            }
        };
        izq.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { paso.al(-1); } });
        der.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { paso.al(1); } });
        val.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { paso.al(1); } });
        int h = dp(c, alto), fw = dp(c, Math.max(30, alto * 0.9f));
        l.addView(izq, new LinearLayout.LayoutParams(fw, h));
        l.addView(val, new LinearLayout.LayoutParams(0, h, 1f));
        l.addView(der, new LinearLayout.LayoutParams(fw, h));
        l.setClickable(true);
        l.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { paso.al(1); } });
        l.setTag(paso);
        foco(l, 10);
        return l;
    }

    static boolean esSelector(View v) { return v != null && v.getTag() instanceof Cambio; }

    /** Step a selector (launcher's own controller navigation); false if v is not one. */
    static boolean pasar(View v, int d) {
        if (!esSelector(v)) return false;
        ((Cambio) v.getTag()).al(d);
        return true;
    }

    private static TextView flecha(Context c, String s) {
        TextView t = texto(c, s, 15, ACENTO, false);
        t.setGravity(Gravity.CENTER);
        t.setFocusable(false);
        return t;
    }

    /** "0 %" … "100 %" in steps of 10 */
    static String[] porcentajes() {
        String[] r = new String[11];
        for (int k = 0; k <= 10; k++) r[k] = (k * 10) + " %";
        return r;
    }
}
