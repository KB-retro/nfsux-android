package org.nfsu.android;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.IOException;

/**
 * In-game quick menu (Back, the back gesture, or Select + Start on a controller):
 * action tiles (continue, touch editor, launcher, exit) and «◀ value ▶» rows: the
 * picture rows of Options -> Camera plus FSR sharpness, applied at once, the FPS
 * counter, performance switches and touch controls. Language and picture format
 * are saved for the next start; closing the menu after changing them offers a restart.
 */
final class QuickMenuDialog {
    /** A value row: n values, the current one, and what a change does. */
    private interface Row {
        String[] values();
        int get();
        void set(int value);
    }

    /** Language and picture format this game process started with (-1: not read yet). */
    private static int startLanguage = -1, startAspect = -1;

    private final GameActivity activity;
    private final Dialog dialog;
    private LinearLayout rows;
    private ScrollView scroll;
    /** What the controller moves through: the tiles, then one selector per row. Android's own focus is
     *  not used at all (it drew its whitish highlight and started in the middle of the list). */
    private final java.util.List<java.util.List<View>> grid = new java.util.ArrayList<>();
    private int selRow = -1, selCol;
    private View marked;
    private boolean restartSettingChanged, withController, backDown;

    private QuickMenuDialog(GameActivity activity) {
        this.activity = activity;
        dialog = new Dialog(activity, R.style.MenuRapido) {
            @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) {
                return controllerKey(e) || super.dispatchKeyEvent(e);
            }
            @Override public boolean dispatchGenericMotionEvent(android.view.MotionEvent e) {
                return controllerMotion(e) || super.dispatchGenericMotionEvent(e);
            }
            @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
                if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) mark(-1, 0);
                return super.dispatchTouchEvent(e);
            }
        };
    }

    /** withController: opened from a controller (or one is connected), so the selection shows at once. */
    static Dialog show(GameActivity activity, boolean withController) {
        QuickMenuDialog menu = new QuickMenuDialog(activity);
        menu.withController = withController;
        menu.build();
        return menu.dialog;
    }

    private int dp(float value) { return Estilo.dp(activity, value); }
    private String t(String es, String en) { return Estilo.t(activity, es, en); }

    private void build() {
        FrameLayout shade = new FrameLayout(activity);          // tapping around the panel: back to the game
        shade.setBackgroundColor(Color.argb(170, 0, 0, 0));
        shade.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { close(); }
        });

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { Color.argb(250, 22, 32, 54), Color.argb(250, 8, 12, 24) });
        g.setCornerRadius(dp(20));
        g.setStroke(dp(2), Color.argb(170, 64, 200, 255));
        panel.setBackground(g);
        panel.setPadding(dp(18), dp(12), dp(18), dp(14));
        panel.setClickable(true);                                  // taps on the panel do not close it

        // Header: title and close.
        LinearLayout head = new LinearLayout(activity);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Estilo.texto(activity, t("🏁  Pausa", "🏁  Pause"), 21, Estilo.ACENTO, true);
        title.setShadowLayer(dp(4), 0, dp(1), Color.BLACK);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView status = Estilo.texto(activity, statusLine(), 13, Estilo.TENUE, true);
        status.setPadding(0, 0, dp(12), 0);
        head.addView(status);
        TextView x = Estilo.texto(activity, "✕", 16, Estilo.TEXTO, true);
        x.setGravity(Gravity.CENTER);
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(Estilo.CONTROL);
        x.setBackground(round);
        x.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { close(); }
        });
        head.addView(x, new LinearLayout.LayoutParams(dp(34), dp(34)));
        panel.addView(head);

        // Action tiles.
        LinearLayout tiles = new LinearLayout(activity);
        tiles.setPadding(0, dp(8), 0, 0);
        final java.util.List<View> tileRow = new java.util.ArrayList<>();
        grid.add(tileRow);
        Button resume = tile(tiles, "▶", t("Continuar", "Continue"), new View.OnClickListener() {
            @Override public void onClick(View v) { close(); }
        });
        resume.setTextColor(Estilo.ACENTO);
        tile(tiles, "🎮", t("Controles táctiles", "Touch controls"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                dialog.dismiss();
                activity.openTouchEditor();
            }
        });
        tile(tiles, "🏠", t("Lanzador", "Launcher"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirm(t("Volver al lanzador", "Back to the launcher"),
                        t("Se cierra la partida; lo que no esté guardado se pierde.",
                          "The game closes; anything not saved is lost."),
                        new Runnable() { @Override public void run() { activity.openLauncher(); } });
            }
        });
        tile(tiles, "🎲", t("Trucos", "Cheats"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                Trucos.mostrar(activity, new Runnable() { @Override public void run() { close(); } });
            }
        });
        tile(tiles, "✕", t("Salir", "Exit"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirm(activity.getString(R.string.quick_exit), activity.getString(R.string.quick_exit_confirm),
                        new Runnable() { @Override public void run() { dialog.dismiss(); activity.exitGame(); } });
            }
        });
        panel.addView(tiles);
        for (int i = 0; i < tiles.getChildCount(); i++) tileRow.add(tiles.getChildAt(i));

        View line = new View(activity);
        line.setBackgroundColor(Color.argb(70, 64, 200, 255));
        LinearLayout.LayoutParams lpl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        lpl.topMargin = dp(12); lpl.bottomMargin = dp(4);
        panel.addView(line, lpl);

        // Settings: one «name  ◀ value ▶» per row, scrolled on short screens.
        rows = new LinearLayout(activity);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(rows);
        panel.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addRows();

        noAndroidFocus(panel);
        TextView help = Estilo.texto(activity, t("Ⓐ elegir · ◀ ▶ cambiar · L1 R1 botones de arriba · Ⓑ volver al juego",
                "Ⓐ select · ◀ ▶ change · L1 R1 top buttons · Ⓑ back to the game"), 12, Estilo.TENUE, false);
        help.setPadding(dp(4), dp(8), 0, 0);
        panel.addView(help);

        android.util.DisplayMetrics m = activity.getResources().getDisplayMetrics();
        FrameLayout.LayoutParams lpp = new FrameLayout.LayoutParams(Math.min(dp(620), m.widthPixels - dp(24)),
                Math.min(dp(560), m.heightPixels - dp(16)), Gravity.CENTER);
        shade.addView(panel, lpp);

        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override public void onCancel(DialogInterface cancelled) { offerRestart(); }
        });
        dialog.setContentView(shade);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            window.getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        noAndroidFocus(shade);
        dialog.show();
        if (window != null) {
            // Android can focus nothing in this window (its whitish highlight came back after touches);
            // the menu's own selection handles the controller in dispatchKeyEvent.
            View decor = window.getDecorView();
            decor.setDefaultFocusHighlightEnabled(false);
            if (decor instanceof ViewGroup)
                ((ViewGroup) decor).setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            View focused = decor.findFocus();
            if (focused != null) focused.clearFocus();
            android.view.WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(android.view.WindowInsets.Type.systemBars());
            }
        }
        panel.setAlpha(0f);
        panel.setScaleX(0.96f); panel.setScaleY(0.96f);
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160).start();
        if (withController) mark(0, 0);                       // the selection starts on «Continue»
    }

    /** «🔋 85 % · 21:34»: battery (⚡ while charging) and the time, for long sessions. */
    private String statusLine() {
        String time = android.text.format.DateFormat.getTimeFormat(activity).format(new java.util.Date());
        android.content.Intent b = activity.registerReceiver(null,
                new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return time;
        int level = b.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1);
        int scale = b.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
        int plugged = b.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0);
        String heat = "";
        android.os.PowerManager pm = (android.os.PowerManager) activity.getSystemService(android.content.Context.POWER_SERVICE);
        if (pm != null && pm.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_MODERATE)
            heat = "🌡 " + (pm.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_SEVERE
                    ? t("Muy caliente", "Very hot") : t("Caliente", "Hot")) + " · ";
        if (level < 0 || scale <= 0) return heat + time;
        return heat + (plugged != 0 ? "⚡ " : "🔋 ") + Math.round(level * 100f / scale) + " % · " + time;
    }

    /** Nothing in the menu takes Android's focus (no whitish highlight, no focus jumps). */
    private static void noAndroidFocus(View v) {
        v.setFocusable(false);
        v.setDefaultFocusHighlightEnabled(false);
        if (v instanceof ViewGroup)
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) noAndroidFocus(((ViewGroup) v).getChildAt(i));
    }

    // ---------------------------------------------------------------- controller
    /** Selects grid[row][col] (row -1: nothing) and keeps it on screen. */
    private void mark(int row, int col) {
        View v = null;
        if (row >= 0 && row < grid.size() && !grid.get(row).isEmpty()) {
            col = Math.max(0, Math.min(col, grid.get(row).size() - 1));
            v = grid.get(row).get(col);
        } else {
            row = -1;
        }
        if (marked != null && marked != v) Estilo.resaltar(marked, false);
        selRow = row; selCol = col; marked = v;
        if (v == null) return;
        Estilo.resaltar(v, true);
        if (row == 0) { scroll.smoothScrollTo(0, 0); return; }
        final View target = v;
        scroll.post(new Runnable() {
            @Override public void run() {
                android.graphics.Rect r = new android.graphics.Rect();
                target.getDrawingRect(r);
                rows.offsetDescendantRectToMyCoords(target, r);
                int y = scroll.getScrollY(), h = scroll.getHeight();
                if (r.top - dp(8) < y) scroll.smoothScrollTo(0, Math.max(0, r.top - dp(8)));
                else if (r.bottom + dp(8) > y + h) scroll.smoothScrollTo(0, r.bottom + dp(8) - h);
            }
        });
    }

    private void move(int d) {
        if (selRow < 0) { mark(0, 0); return; }                 // first push: only show the selection
        if (d == View.FOCUS_UP || d == View.FOCUS_DOWN) {
            int row = selRow + (d == View.FOCUS_DOWN ? 1 : -1);
            if (row >= 0 && row < grid.size()) mark(row, row == 0 ? selCol : 0);
        } else if (Estilo.esSelector(marked)) {
            Estilo.pasar(marked, d == View.FOCUS_RIGHT ? 1 : -1);
        } else {
            mark(selRow, selCol + (d == View.FOCUS_RIGHT ? 1 : -1));
        }
    }

    private boolean controllerKey(android.view.KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == android.view.KeyEvent.ACTION_DOWN;
        int d = 0;
        switch (k) {
            case android.view.KeyEvent.KEYCODE_DPAD_UP: d = View.FOCUS_UP; break;
            case android.view.KeyEvent.KEYCODE_DPAD_DOWN: d = View.FOCUS_DOWN; break;
            case android.view.KeyEvent.KEYCODE_DPAD_LEFT: d = View.FOCUS_LEFT; break;
            case android.view.KeyEvent.KEYCODE_DPAD_RIGHT: d = View.FOCUS_RIGHT; break;
            default: break;
        }
        if (d != 0) { if (down) move(d); return true; }
        if (k == android.view.KeyEvent.KEYCODE_BUTTON_A || k == android.view.KeyEvent.KEYCODE_DPAD_CENTER
                || k == android.view.KeyEvent.KEYCODE_ENTER || k == android.view.KeyEvent.KEYCODE_BUTTON_START) {
            if (!down || e.getRepeatCount() != 0) return true;
            if (marked == null) mark(0, 0);
            else if (Estilo.esSelector(marked)) Estilo.pasar(marked, 1);
            else marked.performClick();
            return true;
        }
        // L1 / R1: along the buttons at the top, from anywhere in the menu.
        if (k == android.view.KeyEvent.KEYCODE_BUTTON_L1 || k == android.view.KeyEvent.KEYCODE_BUTTON_R1) {
            if (down) {
                int step = k == android.view.KeyEvent.KEYCODE_BUTTON_R1 ? 1 : -1;
                if (selRow != 0) mark(0, selRow < 0 ? 0 : selCol);
                else mark(0, Math.max(0, Math.min(grid.get(0).size() - 1, selCol + step)));
            }
            return true;
        }
        // Back / B close on release, so the release does not reach the game and open the menu again.
        if (k == android.view.KeyEvent.KEYCODE_BUTTON_B || k == android.view.KeyEvent.KEYCODE_BACK) {
            if (down) backDown = true;
            else if (backDown && !e.isCanceled()) dialog.cancel();
            return true;
        }
        return false;
    }

    /** Stick or hat: one step at once, then a steady repeat while held. */
    private int stickDir;
    private final Runnable stickRepeat = new Runnable() {
        @Override public void run() {
            if (stickDir == 0 || !dialog.isShowing()) return;
            move(stickDir);
            scroll.postDelayed(this, 140);
        }
    };

    private boolean controllerMotion(android.view.MotionEvent ev) {
        if (!ev.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK)) return false;
        float x = ev.getAxisValue(android.view.MotionEvent.AXIS_HAT_X), y = ev.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y);
        if (Math.abs(x) < 0.5f && Math.abs(y) < 0.5f) {
            x = ev.getAxisValue(android.view.MotionEvent.AXIS_X);
            y = ev.getAxisValue(android.view.MotionEvent.AXIS_Y);
        }
        float ax = Math.abs(x), ay = Math.abs(y);
        int d = 0;
        if (Math.max(ax, ay) > 0.55f) d = ax > ay ? (x > 0 ? View.FOCUS_RIGHT : View.FOCUS_LEFT)
                : (y > 0 ? View.FOCUS_DOWN : View.FOCUS_UP);
        else if (Math.max(ax, ay) > 0.35f && stickDir != 0) d = stickDir;
        if (d != stickDir) {
            scroll.removeCallbacks(stickRepeat);
            stickDir = d;
            if (d != 0) { move(d); scroll.postDelayed(stickRepeat, 380); }
        }
        return true;
    }

    private Button tile(LinearLayout parent, String icon, String name, View.OnClickListener l) {
        Button b = Estilo.ficha(activity, icon, name);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setBackground(Estilo.fondo(activity, Estilo.CONTROL, 14));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(62), 1f);
        lp.leftMargin = dp(4); lp.rightMargin = dp(4);
        parent.addView(b, lp);
        return b;
    }

    private void addRows() {
        for (int i = 0; i < GameActivity.nativeOptionCount(); i++) addGameRow(i);
        addRow(activity.getString(R.string.settings_show_fps), new Row() {
            @Override public String[] values() { return offOn(); }
            @Override public int get() { return LauncherSettings.showFps(activity) ? 1 : 0; }
            @Override public void set(int value) {
                LauncherSettings.setShowFps(activity, value == 1);
                activity.setFpsOverlayVisible(value == 1);
            }
        }, null);
        final LauncherSettings audio = new LauncherSettings(activity);
        try {
            audio.load();
        } catch (IOException exception) {
            Log.w("NFSU", "Cannot read launcher settings", exception);
        }
        addRow(t("Volumen general", "Master volume"), new Row() {
            @Override public String[] values() { return Estilo.porcentajes(); }
            @Override public int get() {
                return Math.round(Math.max(0, Math.min(100,
                        audio.envValue("RECOMP_AUDIO_VOLUME", LauncherSettings.DEFAULT_VOLUME))) / 10f);
            }
            @Override public void set(int value) {
                GameActivity.nativeSetVolume(value * 10);
                audio.env.put("RECOMP_AUDIO_VOLUME", Integer.toString(value * 10));
                saveEnv(audio);
            }
        }, null);
        addRow(t("Pausar la carrera al abrir este menú", "Pause the race when this menu opens"), new Row() {
            @Override public String[] values() { return offOn(); }
            @Override public int get() { return LauncherSettings.pauseRace(activity) ? 1 : 0; }
            @Override public void set(int value) { LauncherSettings.setPauseRace(activity, value == 1); }
        }, null);
        addRow(t("Botón de menú en pantalla", "On-screen menu button"), new Row() {
            @Override public String[] values() { return QuickMenuDialog.menuButtonNames(activity); }
            @Override public int get() { return LauncherSettings.menuButton(activity); }
            @Override public void set(int value) {
                LauncherSettings.setMenuButton(activity, value);
                activity.updateMenuButton();
            }
        }, null);
        addRow(t("Vibración al tocar", "Vibration on touch"), new Row() {
            @Override public String[] values() { return Estilo.nivelesVibracion(activity); }
            @Override public int get() { return LauncherSettings.touchVibration(activity); }
            @Override public void set(int value) {
                LauncherSettings.setTouchVibration(activity, value);
                activity.applyVibration();
                Estilo.vibrar(activity, value, 18);
            }
        }, null);
        addRow(t("Vibración del juego", "Game vibration"), new Row() {
            @Override public String[] values() { return Estilo.nivelesVibracion(activity); }
            @Override public int get() { return LauncherSettings.gameVibration(activity); }
            @Override public void set(int value) {
                LauncherSettings.setGameVibration(activity, value);
                activity.applyVibration();
                Estilo.vibrar(activity, value, 60);
            }
        }, null);
        final LauncherSettings settings = new LauncherSettings(activity);
        try {
            settings.load();
        } catch (IOException exception) {
            Log.w("NFSU", "Cannot read launcher settings", exception);
        }
        addRow(activity.getString(R.string.settings_fast_cores), new Row() {
            @Override public String[] values() { return offOn(); }
            @Override public int get() { return settings.envValue("RECOMP_FAST_CORES", 0) == 1 ? 1 : 0; }
            @Override public void set(int next) {
                GameActivity.nativeSetFastCores(next == 1);
                settings.env.put("RECOMP_FAST_CORES", next == 1 ? "1" : "0");
                saveEnv(settings);
            }
        }, null);
        if (Rendimiento.sostenidoDisponible(activity)) {
            addRow(t("Rendimiento sostenido", "Sustained performance"), new Row() {
                @Override public String[] values() { return offOn(); }
                @Override public int get() { return Rendimiento.sostenido(activity) ? 1 : 0; }
                @Override public void set(int value) {
                    Rendimiento.setSostenido(activity, value == 1);
                    Rendimiento.aplicarSostenido(activity);
                }
            }, null);
        }
        if (startLanguage < 0) {
            startLanguage = language(settings);
            startAspect = aspect(settings);
        }
        addRow(activity.getString(R.string.settings_language), new Row() {
            @Override public String[] values() { return activity.getResources().getStringArray(R.array.settings_languages); }
            @Override public int get() { return language(settings); }
            @Override public void set(int value) {
                settings.env.put("RECOMP_LANGUAGE", String.valueOf(LauncherSettings.LANGUAGES[value]));
                saveRestartSetting(settings);
            }
        }, null);
        // Automatic leaves RECOMP_WIDESCREEN unset; GameActivity then picks it from the screen.
        addRow(activity.getString(R.string.settings_aspect), new Row() {
            @Override public String[] values() { return activity.getResources().getStringArray(R.array.settings_aspects); }
            @Override public int get() { return aspect(settings); }
            @Override public void set(int value) {
                if (value == 0) settings.env.remove("RECOMP_WIDESCREEN");
                else settings.env.put("RECOMP_WIDESCREEN", value == 1 ? "1" : "0");
                saveRestartSetting(settings);
            }
        }, null);
        // The gear after the label opens the touch layout editor too.
        TextView gear = Estilo.texto(activity, "⚙", 18, Estilo.ACENTO, false);
        gear.setGravity(Gravity.CENTER);
        gear.setContentDescription(activity.getString(R.string.quick_touch_editor));
        gear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                dialog.dismiss();
                activity.openTouchEditor();
            }
        });
        addRow(activity.getString(R.string.settings_touch_with_controller), new Row() {
            @Override public String[] values() {
                return activity.getResources().getStringArray(R.array.settings_touch_with_controller_modes);
            }
            @Override public int get() { return GameActivity.nativeTouchWithController() ? 1 : 0; }
            @Override public void set(int value) { GameActivity.nativeSetTouchWithController(value == 1); }
        }, gear);
    }

    static String[] menuButtonNames(android.content.Context c) {
        return new String[] { Estilo.t(c, "Automático (sin mando)", "Automatic (no controller)"),
                Estilo.t(c, "Siempre", "Always"), Estilo.t(c, "Nunca", "Never") };
    }

    private static int language(LauncherSettings settings) {
        return LauncherSettings.indexOf(LauncherSettings.LANGUAGES, settings.envValue("RECOMP_LANGUAGE", 5), 0);
    }

    private static int aspect(LauncherSettings settings) {
        if (!settings.env.containsKey("RECOMP_WIDESCREEN")) return 0;
        return settings.envValue("RECOMP_WIDESCREEN", 1) == 0 ? 2 : 1;
    }

    private static void saveEnv(LauncherSettings settings) {
        try {
            settings.saveEnv();
        } catch (IOException exception) {
            Log.w("NFSU", "Cannot save launcher settings", exception);
        }
    }

    private void saveRestartSetting(LauncherSettings settings) {
        saveEnv(settings);
        restartSettingChanged = language(settings) != startLanguage || aspect(settings) != startAspect;
    }

    private void close() {
        dialog.dismiss();
        offerRestart();
    }

    /** After a language or picture format change: restart now, or keep playing. */
    private void offerRestart() {
        if (!restartSettingChanged || activity.isFinishing()) return;
        restartSettingChanged = false;
        new AlertDialog.Builder(activity)
                .setTitle(R.string.quick_restart_title)
                .setMessage(R.string.quick_restart_message)
                .setPositiveButton(R.string.quick_restart_now, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface confirmation, int which) { activity.restartGame(); }
                })
                .setNegativeButton(R.string.quick_restart_later, null)
                .show();
    }

    private void confirm(String title, String message, final Runnable yes) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(title, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) { yes.run(); }
                })
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private String[] offOn() {
        return activity.getResources().getStringArray(R.array.settings_off_on);
    }

    /** A native row, with its English label and values translated when known. */
    private void addGameRow(final int index) {
        String label = GameActivity.nativeOptionLabel(index);
        final String[] nativeValues = GameActivity.nativeOptionValues(index);
        if (label == null || nativeValues == null || nativeValues.length == 0) return;
        int labelRes = 0, valuesRes = 0;
        switch (label) {
            case "Car Reflections": labelRes = R.string.settings_reflections; valuesRes = R.array.settings_off_on; break;
            case "Resolution Scale": labelRes = R.string.settings_scale; valuesRes = R.array.settings_scales; break;
            case "Anti-Aliasing": labelRes = R.string.settings_antialiasing; valuesRes = R.array.settings_antialiasing_modes; break;
            case "Anisotropic": labelRes = R.string.settings_aniso; valuesRes = R.array.settings_aniso_levels; break;
            case "Square Pixels": labelRes = R.string.settings_square; valuesRes = R.array.settings_off_on; break;
            case "Frame Rate": labelRes = R.string.settings_frame_rate; valuesRes = R.array.settings_frame_rates; break;
            case "Blur/Bloom": labelRes = R.string.settings_blur; valuesRes = R.array.settings_off_on; break;
            case "FSR Sharpness": labelRes = R.string.settings_fsr_sharpness; valuesRes = R.array.settings_fsr_sharpness_levels; break;
            default: break;
        }
        String[] translated = valuesRes != 0 ? activity.getResources().getStringArray(valuesRes) : null;
        final String[] values = translated != null && translated.length == nativeValues.length ? translated : nativeValues;
        addRow(labelRes != 0 ? activity.getString(labelRes) : label, new Row() {
            @Override public String[] values() { return values; }
            @Override public int get() { return GameActivity.nativeOptionGet(index); }
            @Override public void set(int value) { GameActivity.nativeOptionSet(index, value); }
        }, null);
    }

    /** extra: shown right after the label (the touch row's gear). */
    private void addRow(String label, final Row row, View extra) {
        LinearLayout line = new LinearLayout(activity);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(4), dp(3), 0, dp(3));
        TextView name = Estilo.texto(activity, label, 14, Estilo.TEXTO, false);
        name.setMaxLines(2);
        if (extra == null) {
            line.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        } else {
            line.addView(name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            line.addView(extra, new LinearLayout.LayoutParams(dp(40), dp(38)));
            line.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
        }
        String[] values = row.values();
        int current = Math.max(0, Math.min(values.length - 1, row.get()));
        LinearLayout selector = Estilo.selector(activity, values, current, 38, new Estilo.Cambio() {
            @Override public void al(int i) { row.set(i); }
        });
        line.addView(selector, new LinearLayout.LayoutParams(dp(220), ViewGroup.LayoutParams.WRAP_CONTENT));
        java.util.List<View> cell = new java.util.ArrayList<>();
        cell.add(selector);
        grid.add(cell);
        rows.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }
}
