package org.nfsu.android;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Start screen: the artwork for the screen's shape, Play, and a full-screen
 * options panel with sections (game, picture, performance, saves, credits).
 * Every option is saved as soon as it changes and applies at the next start.
 * Fully usable with a controller.
 */
public final class LauncherActivity extends Activity {
    /** Set by the quick menu's restart: start the game again as soon as the folder checks out. */
    static final String EXTRA_RESTART = "restart";
    private static final int PICK_GAME = 1, EXPORT_SAVES = 2, IMPORT_SAVES = 3, SAVE_LOG = 4;
    private static final long RESTART_DELAY_MS = 500, AUTO_START_DELAY_MS = 1500;

    private final ExecutorService folderChecker = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable autoStart = new Runnable() {
        @Override public void run() { startGame(); }
    };

    private LauncherSettings settings;
    private TextView status;
    private Button play, folderButton;
    private boolean folderReady, restartRequested;
    private AnimatorSet artAnimation;
    private ObjectAnimator playAnimation;
    private Lluvia rain;

    private final List<View> mainRow = new ArrayList<>();
    private LinearLayout panel, tabs, options;
    private ScrollView optionsScroll;
    private View shade, closeButton;
    private int tab;

    private String t(String es, String en) { return Estilo.t(this, es, en); }
    private int dp(float v) { return Estilo.dp(this, v); }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Opened again from the home screen while the game runs in this task: show the game.
        if (!isTaskRoot() && Intent.ACTION_MAIN.equals(getIntent().getAction())
                && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER)) {
            finish();
            return;
        }
        CrashLog.install(this);
        restartRequested = savedInstanceState == null && getIntent().getBooleanExtra(EXTRA_RESTART, false);
        settings = new LauncherSettings(this);
        try {
            settings.load();
        } catch (IOException exception) {
            Log.w("NFSU", "Cannot read settings", exception);
        }
        build();
        String tree = LauncherSettings.prefs(this).getString("tree", null);
        if (tree != null) checkFolder(Uri.parse(tree), false);
        else showNoFolder(t("Elige la carpeta del juego de Xbox extraído (con default.xbe, CARS y TRACKS) para empezar.",
                "Choose the extracted Xbox game folder (with default.xbe, CARS and TRACKS) to start."));
        CrashLog.showPrevious(this);
    }

    // ------------------------------------------------------------------ main screen
    private void build() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Estilo.FONDO);

        // Background: the artwork drawn for this screen shape, slowly zooming and panning.
        ImageView art = new ImageView(this);
        art.setImageResource(widescreen() ? R.drawable.launcher_fondo : R.drawable.launcher_fondo_43);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(art, match());
        art.setScaleX(1.04f); art.setScaleY(1.04f);
        artAnimation = new AnimatorSet();
        ObjectAnimator zx = ObjectAnimator.ofFloat(art, View.SCALE_X, 1.04f, 1.12f);
        ObjectAnimator zy = ObjectAnimator.ofFloat(art, View.SCALE_Y, 1.04f, 1.12f);
        ObjectAnimator px = ObjectAnimator.ofFloat(art, View.TRANSLATION_X, -dp(12), dp(12));
        ObjectAnimator py = ObjectAnimator.ofFloat(art, View.TRANSLATION_Y, dp(4), -dp(6));
        for (ObjectAnimator o : new ObjectAnimator[] { zx, zy, px, py }) {
            o.setRepeatMode(ValueAnimator.REVERSE);
            o.setRepeatCount(ValueAnimator.INFINITE);
            o.setInterpolator(new AccelerateDecelerateInterpolator());
        }
        zx.setDuration(26000); zy.setDuration(26000); px.setDuration(19000); py.setDuration(23000);
        artAnimation.playTogether(zx, zy, px, py);

        rain = new Lluvia(this);
        root.addView(rain, match());
        View gradient = new View(this);                         // dark at the bottom, for the text
        gradient.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[] {
                Color.argb(240, 4, 8, 16), Color.argb(130, 4, 8, 16), Color.argb(0, 0, 0, 0), Color.argb(0, 0, 0, 0) }));
        root.addView(gradient, match());

        ImageView patrulla = new ImageView(this);              // Patrulla Retro, top right
        patrulla.setImageResource(R.drawable.launcher_patrulla);
        patrulla.setAdjustViewBounds(true);
        patrulla.setAlpha(0.9f);
        FrameLayout.LayoutParams lpp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34),
                Gravity.TOP | Gravity.END);
        lpp.topMargin = dp(14); lpp.rightMargin = dp(18);
        root.addView(patrulla, lpp);

        // Bottom: status, Play and the shortcuts.
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(28), dp(12), dp(28), dp(18));
        status = Estilo.texto(this, "", 14, Estilo.TEXTO, true);
        status.setShadowLayer(dp(3), 0, dp(1), Color.BLACK);
        status.setPadding(0, 0, 0, dp(6));
        bottom.addView(status);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, 0);
        play = Estilo.boton(this, t("▶  JUGAR", "▶  PLAY"), true);
        play.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        play.setLetterSpacing(0.08f);
        play.setElevation(dp(8));
        play.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (folderReady) startGame(); else pickFolder(); }
        });
        row.addView(play, new LinearLayout.LayoutParams(dp(220), dp(70)));
        playAnimation = ObjectAnimator.ofPropertyValuesHolder(play,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.05f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.05f));
        playAnimation.setDuration(1100);
        playAnimation.setRepeatMode(ValueAnimator.REVERSE);
        playAnimation.setRepeatCount(ValueAnimator.INFINITE);
        playAnimation.setInterpolator(new AccelerateDecelerateInterpolator());
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        Button optionsButton = Estilo.ficha(this, "⚙", t("Opciones", "Options"));
        Button saves = Estilo.ficha(this, "💾", t("Partidas", "Saves"));
        folderButton = Estilo.ficha(this, "📂", t("Carpeta", "Folder"));
        Button help = Estilo.ficha(this, "❔", t("Ayuda", "Help"));
        Button exit = Estilo.ficha(this, "✕", t("Salir", "Exit"));
        mainRow.clear();
        mainRow.add(play);
        for (Button b : new Button[] { optionsButton, saves, folderButton, help, exit }) {
            mainRow.add(b);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(70), dp(70));
            lp.leftMargin = dp(8);
            row.addView(b, lp);
        }
        bottom.addView(row);
        root.addView(bottom, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        optionsButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openPanel(0); }
        });
        saves.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openPanel(SAVES_TAB); }
        });
        folderButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickFolder(); }
        });
        help.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHelp(); }
        });
        exit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exitApp(LauncherActivity.this); }
        });

        buildPanel(root);

        bottom.setAlpha(0f); bottom.setTranslationY(dp(30));
        bottom.animate().alpha(1f).translationY(0f).setDuration(700).setStartDelay(250)
                .setInterpolator(new DecelerateInterpolator()).start();
        setContentView(root);
    }

    private static FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    /** 16:9 artwork from 1.55:1 up (phones, tablets 16:10 included), the 4:3 one below. */
    private boolean widescreen() {
        android.graphics.Rect b = getWindowManager().getMaximumWindowMetrics().getBounds();
        float r = (float) Math.max(b.width(), b.height()) / Math.max(1, Math.min(b.width(), b.height()));
        return r >= 1.55f;
    }

    private void showHelp() {
        new AlertDialog.Builder(this)
                .setTitle(t("Ayuda", "Help"))
                .setMessage(t("Necesitas tu propia copia de Need for Speed: Underground de Xbox (versión norteamericana, NTSC-U), "
                        + "extraída en una carpeta con default.xbe, CARS y TRACKS. Pulsa «Carpeta» y elígela.\n\n"
                        + "Durante la partida: el botón redondo ☰ de la pantalla, el botón Atrás, el gesto de volver o Select + Start abren el menú rápido "
                        + "(opciones gráficas, controles táctiles, reiniciar o salir).\n\n"
                        + "Las opciones de esta pantalla se guardan al momento y se aplican al iniciar el juego.",
                        "You need your own copy of the Xbox Need for Speed: Underground (North American, NTSC-U), "
                        + "extracted to a folder with default.xbe, CARS and TRACKS. Press «Folder» and choose it.\n\n"
                        + "While playing: the round ☰ button on screen, Back, the back gesture or Select + Start open the quick menu "
                        + "(picture options, touch controls, restart or exit).\n\n"
                        + "The options here are saved at once and apply when the game starts."))
                .setPositiveButton("OK", null)
                .show();
    }

    // ------------------------------------------------------------------ options panel
    private static final int SAVES_TAB = 3, CREDITS_TAB = 4;

    private String[] tabNames() {
        return new String[] { t("🏁 Juego", "🏁 Game"), t("🖼 Imagen", "🖼 Picture"), t("⚡ Rendimiento", "⚡ Performance"),
                t("💾 Partidas", "💾 Saves"), t("❤ Créditos", "❤ Credits") };
    }

    private void buildPanel(FrameLayout root) {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.HORIZONTAL);
        panel.setBackgroundColor(Color.argb(246, 8, 12, 22));
        panel.setClickable(true);
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setPadding(dp(16), dp(16), dp(10), dp(12));
        side.setBackgroundColor(Color.rgb(12, 18, 32));
        TextView heading = Estilo.texto(this, t("Opciones", "Options"), 24, Estilo.ACENTO, true);
        heading.setPadding(dp(4), 0, 0, dp(10));
        side.addView(heading);
        tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.VERTICAL);
        ScrollView tabScroll = new ScrollView(this);
        tabScroll.setVerticalScrollBarEnabled(false);
        tabScroll.addView(tabs);
        side.addView(tabScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        Button close = Estilo.boton(this, t("✕  Cerrar", "✕  Close"), false);
        closeButton = close;
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closePanel(); }
        });
        side.addView(close, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        panel.addView(side, new LinearLayout.LayoutParams(dp(210), ViewGroup.LayoutParams.MATCH_PARENT));
        options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        options.setPadding(dp(18), dp(16), dp(22), dp(24));
        optionsScroll = new ScrollView(this);
        optionsScroll.addView(options);
        panel.addView(optionsScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        shade = new View(this);                                  // touching outside the panel closes it
        shade.setBackgroundColor(Color.argb(110, 0, 0, 0));
        shade.setVisibility(View.GONE);
        shade.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closePanel(); }
        });
        root.addView(shade, match());
        panel.setVisibility(View.GONE);
        root.addView(panel, match());
    }

    private boolean panelOpen() { return panel != null && panel.getVisibility() == View.VISIBLE; }

    private void openPanel(int section) {
        cancelAutoStart();
        tab = section;
        buildOptions();
        if (panelOpen()) { focus(tabs.getChildAt(tab)); return; }
        int width = getResources().getDisplayMetrics().widthPixels;
        shade.setAlpha(0f); shade.setVisibility(View.VISIBLE); shade.animate().alpha(1f).setDuration(200).start();
        panel.setTranslationX(width); panel.setVisibility(View.VISIBLE);
        panel.animate().translationX(0f).setDuration(260).setInterpolator(new DecelerateInterpolator()).start();
        focus(tabs.getChildAt(tab));
    }

    private void closePanel() {
        int width = getResources().getDisplayMetrics().widthPixels;
        shade.animate().alpha(0f).setDuration(180).withEndAction(new Runnable() {
            @Override public void run() { shade.setVisibility(View.GONE); }
        }).start();
        panel.animate().translationX(width).setDuration(220).withEndAction(new Runnable() {
            @Override public void run() { panel.setVisibility(View.GONE); }
        }).start();
        focus(play);
    }

    private LinearLayout section(String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Estilo.fondo(this, Estilo.TARJETA, 16));
        card.setPadding(dp(16), dp(12), dp(16), dp(14));
        TextView t = Estilo.texto(this, title, 17, Estilo.ACENTO, true);
        t.setPadding(0, 0, 0, dp(4));
        card.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        options.addView(card, lp);
        return card;
    }

    private void note(LinearLayout card, String s) {
        TextView t = Estilo.texto(this, s, 12, Estilo.TENUE, false);
        t.setPadding(0, dp(2), 0, dp(4));
        card.addView(t);
    }

    private void choice(LinearLayout card, String label, String[] values, int selected, Estilo.Cambio change) {
        TextView l = Estilo.texto(this, label, 14, Estilo.TEXTO, false);
        l.setPadding(0, dp(8), 0, 0);
        card.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(4);
        card.addView(Estilo.selector(this, values, selected, 40, change), lp);
    }

    /** A game option of nfsu1x_options.txt, shown with the given values. */
    private void optionChoice(LinearLayout card, String label, int valuesRes, final String key, final int[] stored,
                              int fallback) {
        choice(card, label, getResources().getStringArray(valuesRes),
                LauncherSettings.indexOf(stored, settings.option(key, fallback), 0), new Estilo.Cambio() {
            @Override public void al(int i) {
                settings.options.put(key, Integer.toString(stored[i]));
                save();
            }
        });
    }

    private void check(LinearLayout card, String label, boolean checked, final Estilo.Cambio change) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(Estilo.TEXTO);
        cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        cb.setButtonTintList(android.content.res.ColorStateList.valueOf(Estilo.ACENTO));
        cb.setPadding(dp(4), dp(8), 0, dp(4));
        cb.setChecked(checked);
        Estilo.foco(cb, 10);
        cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean on) { change.al(on ? 1 : 0); }
        });
        card.addView(cb);
    }

    private Button action(LinearLayout card, String label, View.OnClickListener l) {
        Button b = Estilo.boton(this, label, false);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.addView(b, lp);
        return b;
    }

    private void save() {
        try {
            settings.save();
        } catch (IOException exception) {
            Log.w("NFSU", "Cannot save settings", exception);
            Toast.makeText(this, t("No se pudieron guardar las opciones", "Could not save the options"),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void buildOptions() {
        Estilo.editando = null;
        String[] names = tabNames();
        tabs.removeAllViews();
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            TextView t = Estilo.texto(this, names[i], 15, i == tab ? Estilo.OSCURO : Estilo.TEXTO, true);
            t.setPadding(dp(14), dp(9), dp(10), dp(9));
            t.setBackground(Estilo.fondo(this, i == tab ? Estilo.ACENTO : Color.argb(90, 40, 60, 90), 12));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { goTab(k, true); }
            });
            Estilo.foco(t, 12);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(6);
            tabs.addView(t, lp);
        }
        options.removeAllViews();
        switch (tab) {
            case 0: buildGameTab(); break;
            case 1: buildPictureTab(); break;
            case 2: buildPerformanceTab(); break;
            case SAVES_TAB: buildSavesTab(); break;
            default: buildCredits(); break;
        }
        if (tab != CREDITS_TAB) {
            Button reset = Estilo.boton(this, t("↺  Restablecer esta sección", "↺  Reset this section"), false);
            reset.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { resetSection(); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            if (tab != SAVES_TAB) options.addView(reset, lp);
            TextView notice = Estilo.texto(this, t("Las opciones se guardan al momento y se aplican al iniciar el juego. "
                    + "Durante la partida, el menú rápido cambia las gráficas al instante.\n"
                    + "Con mando: Ⓐ sobre un ajuste para cambiarlo con ◀ ▶, Ⓐ o Ⓑ para terminar; L1 / R1 cambian de sección.",
                    "Options are saved at once and apply when the game starts. "
                    + "While playing, the quick menu changes the picture options instantly.\n"
                    + "Controller: Ⓐ on a setting to change it with ◀ ▶, Ⓐ or Ⓑ to finish; L1 / R1 switch sections."),
                    11, Estilo.TENUE, false);
            notice.setPadding(dp(4), dp(8), dp(4), 0);
            options.addView(notice);
        }
        options.setAlpha(0f);
        options.animate().alpha(1f).setDuration(180).start();
    }

    private void goTab(int k, boolean focusTab) {
        k = Math.max(0, Math.min(tabNames().length - 1, k));
        if (k != tab) {
            tab = k;
            buildOptions();
            optionsScroll.scrollTo(0, 0);
        }
        if (focusTab) focus(tabs.getChildAt(tab));
    }

    private void buildGameTab() {
        LinearLayout lang = section(t("Idioma", "Language"));
        choice(lang, t("Idioma del juego", "Game language"), getResources().getStringArray(R.array.settings_languages),
                LauncherSettings.indexOf(LauncherSettings.LANGUAGES, settings.envValue("RECOMP_LANGUAGE", 5), 0),
                new Estilo.Cambio() {
            @Override public void al(int i) {
                settings.env.put("RECOMP_LANGUAGE", Integer.toString(LauncherSettings.LANGUAGES[i]));
                save();
            }
        });
        LinearLayout screen = section(t("Pantalla", "Screen"));
        String wide = settings.env.get("RECOMP_WIDESCREEN");
        choice(screen, t("Formato de imagen", "Picture format"), getResources().getStringArray(R.array.settings_aspects),
                wide == null ? 0 : wide.startsWith("0") ? 2 : 1, new Estilo.Cambio() {
            @Override public void al(int i) {
                // Automatic leaves RECOMP_WIDESCREEN unset; GameActivity then picks it from the screen.
                settings.env.remove("RECOMP_HORPLUS");
                if (i == 0) settings.env.remove("RECOMP_WIDESCREEN");
                else settings.env.put("RECOMP_WIDESCREEN", i == 1 ? "1" : "0");
                save();
            }
        });
        String fit = settings.env.get("RECOMP_ADAPTIVE_WIDESCREEN");
        choice(screen, t("Ajuste del panorámico", "Widescreen fit"), new String[] {
                t("Toda la pantalla (se adapta al móvil)", "Whole screen (fits the phone)"),
                t("16:9 con franjas a los lados", "16:9 with bars at the sides") },
                fit != null && fit.startsWith("0") ? 1 : 0, new Estilo.Cambio() {
            @Override public void al(int i) {
                if (i == 0) settings.env.remove("RECOMP_ADAPTIVE_WIDESCREEN");
                else settings.env.put("RECOMP_ADAPTIVE_WIDESCREEN", "0");
                save();
            }
        });
        note(screen, t("Panorámico ocupa toda la pantalla del móvil, sea 16:9 o más alargada. Automático elige "
                + "clásico 4:3 en pantallas casi cuadradas.", "Widescreen fills the whole phone screen, 16:9 or longer. "
                + "Automatic picks classic 4:3 on near-square screens."));
        check(screen, t("Mostrar contador de FPS", "Show the FPS counter"), LauncherSettings.showFps(this),
                new Estilo.Cambio() {
            @Override public void al(int on) { LauncherSettings.setShowFps(LauncherActivity.this, on == 1); }
        });
        LinearLayout sound = section(t("Sonido", "Sound"));
        choice(sound, t("Volumen general", "Master volume"), Estilo.porcentajes(),
                Math.round(Math.max(0, Math.min(100, settings.envValue("RECOMP_AUDIO_VOLUME",
                        LauncherSettings.DEFAULT_VOLUME))) / 10f),
                new Estilo.Cambio() {
            @Override public void al(int i) {
                settings.env.put("RECOMP_AUDIO_VOLUME", Integer.toString(i * 10));
                save();
            }
        });
        LinearLayout controls = section(t("Controles", "Controls"));
        choice(controls, t("Botón de menú en pantalla", "On-screen menu button"), QuickMenuDialog.menuButtonNames(this),
                LauncherSettings.menuButton(this), new Estilo.Cambio() {
            @Override public void al(int i) { LauncherSettings.setMenuButton(LauncherActivity.this, i); }
        });
        note(controls, t("Un botón redondo ☰ para abrir el menú rápido sin mando. Arrástralo para moverlo.",
                "A round ☰ button to open the quick menu without a controller. Drag it to move it."));
        choice(controls, t("Vibración al tocar los controles", "Vibration on the touch controls"),
                Estilo.nivelesVibracion(this), LauncherSettings.touchVibration(this), new Estilo.Cambio() {
            @Override public void al(int i) {
                LauncherSettings.setTouchVibration(LauncherActivity.this, i);
                Estilo.vibrar(LauncherActivity.this, i, 18);
            }
        });
        choice(controls, t("Vibración del juego (golpes, motor)", "Game vibration (crashes, engine)"),
                Estilo.nivelesVibracion(this), LauncherSettings.gameVibration(this), new Estilo.Cambio() {
            @Override public void al(int i) {
                LauncherSettings.setGameVibration(LauncherActivity.this, i);
                Estilo.vibrar(LauncherActivity.this, i, 60);
            }
        });
        check(controls, t("Pausar la carrera al abrir el menú rápido", "Pause the race when the quick menu opens"),
                LauncherSettings.pauseRace(this), new Estilo.Cambio() {
            @Override public void al(int on) { LauncherSettings.setPauseRace(LauncherActivity.this, on == 1); }
        });
        note(controls, t("La vibración del juego se nota en el teléfono cuando juegas sin mando (con mando vibra el mando).",
                "Game vibration is felt on the phone when you play without a controller (a controller rumbles itself)."));
        LinearLayout start = section(t("Inicio", "Start"));
        check(start, t("Iniciar el juego automáticamente", "Start the game automatically"),
                LauncherSettings.autoStart(this), new Estilo.Cambio() {
            @Override public void al(int on) { LauncherSettings.setAutoStart(LauncherActivity.this, on == 1); }
        });
        note(start, t("Cualquier botón o un toque durante la cuenta atrás lo cancela.",
                "Any button or a touch during the countdown cancels it."));
        action(start, t("📂  Cambiar la carpeta del juego", "📂  Change the game folder"), new View.OnClickListener() {
            @Override public void onClick(View v) { pickFolder(); }
        });
        LinearLayout help = section(t("Si algo falla", "If something goes wrong"));
        action(help, t("🧾  Guardar registro técnico", "🧾  Save the technical log"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TITLE, "underground-registro.txt");
                pick(i, SAVE_LOG);
            }
        });
        note(help, t("Guarda en un archivo el registro de la última partida (modelo, GPU, errores). Envíalo si el juego "
                + "se ve mal o se cierra.", "Saves the last game's log (model, GPU, errors) to a file. Send it if the "
                + "game looks wrong or closes."));
    }

    private void buildPictureTab() {
        LinearLayout profile = section(t("Calidad gráfica", "Graphics quality"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final String[] names = Rendimiento.nombres(this);
        final String[] descriptions = Rendimiento.descripciones(this);
        int current = Rendimiento.perfilActual(settings);
        for (int k = 0; k < names.length; k++) {
            final int p = k;
            Button b = Estilo.boton(this, names[k], false);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            if (k == current) b.setTextColor(Estilo.ACENTO);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Rendimiento.aplicarPerfil(settings, p);
                    save();
                    buildOptions();
                    focus(firstOption());
                    Toast.makeText(LauncherActivity.this, names[p] + ": " + descriptions[p], Toast.LENGTH_LONG).show();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            if (k > 0) lp.leftMargin = dp(6);
            row.addView(b, lp);
        }
        LinearLayout.LayoutParams lpr = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lpr.topMargin = dp(6);
        profile.addView(row, lpr);
        for (int k = 0; k < names.length; k++) note(profile, names[k] + ": " + descriptions[k]);
        note(profile, current < 0 ? t("Ahora: personalizado.", "Now: custom.")
                : t("Ahora: ", "Now: ") + names[current] + ".");

        LinearLayout res = section(t("Resolución y fotogramas", "Resolution and frame rate"));
        optionChoice(res, t("Escala de resolución", "Resolution scale"), R.array.settings_scales, "scale",
                LauncherSettings.SCALES, 150);
        note(res, t("Más escala = imagen más nítida, pero más trabajo para la GPU y más calor.",
                "Higher scale = sharper picture, but more GPU work and heat."));
        optionChoice(res, t("Fotogramas por segundo", "Frames per second"), R.array.settings_frame_rates, "fps",
                new int[] { 30, 60 }, 60);

        LinearLayout aa = section(t("Suavizado y nitidez", "Smoothing and sharpness"));
        optionChoice(aa, t("Antialiasing", "Anti-aliasing"), R.array.settings_antialiasing_modes, "fxaa",
                new int[] { 0, 1, 2 }, 1);
        optionChoice(aa, t("Nitidez de FSR", "FSR sharpness"), R.array.settings_fsr_sharpness_levels, "fsr_sharpness",
                new int[] { 0, 1, 2 }, 1);
        note(aa, t("FSR 1.0 reescala con más detalle cuando la imagen es más pequeña que la pantalla; si no, se usa FXAA.",
                "FSR 1.0 upscales with more detail when the picture is smaller than the screen; otherwise FXAA is used."));
        optionChoice(aa, t("Filtro anisotrópico", "Anisotropic filtering"), R.array.settings_aniso_levels, "aniso",
                LauncherSettings.ANISO, 16);

        LinearLayout fx = section(t("Efectos", "Effects"));
        optionChoice(fx, t("Reflejos en los coches", "Car reflections"), R.array.settings_off_on, "reflections",
                new int[] { 0, 1 }, 1);
        optionChoice(fx, t("Desenfoque y resplandor", "Blur and bloom"), R.array.settings_off_on, "blur",
                new int[] { 0, 1 }, 1);
        optionChoice(fx, t("Píxeles cuadrados", "Square pixels"), R.array.settings_off_on, "square",
                new int[] { 0, 1 }, 1);
        note(fx, t("Quitar los reflejos es lo que más FPS da en móviles modestos.",
                "Turning reflections off gives the most FPS on modest phones."));
    }

    private void buildPerformanceTab() {
        LinearLayout cpu = section(t("Procesador", "Processor"));
        check(cpu, t("Usar solo los núcleos rápidos", "Use only the fast cores"),
                settings.envValue("RECOMP_FAST_CORES", 0) == 1, new Estilo.Cambio() {
            @Override public void al(int on) {
                settings.env.put("RECOMP_FAST_CORES", on == 1 ? "1" : "0");
                save();
            }
        });
        note(cpu, t("Experimental. Ayuda si el sistema mueve el juego a los núcleos lentos (perfiles de ahorro).",
                "Experimental. Helps when the system moves the game to the slow cores (power-saving profiles)."));
        check(cpu, t("Ayuda de rendimiento de Android (ADPF)", "Android performance hints (ADPF)"),
                settings.envValue("RECOMP_PERF_HINT", 1) != 0, new Estilo.Cambio() {
            @Override public void al(int on) {
                if (on == 1) settings.env.remove("RECOMP_PERF_HINT");
                else settings.env.put("RECOMP_PERF_HINT", "0");
                save();
            }
        });
        note(cpu, t("Le dice a Android cuánto tarda cada fotograma para que suba la frecuencia a tiempo. "
                + "Desactívalo solo si notas tirones o calor de más.", "Tells Android how long each frame takes so it "
                + "raises the clocks in time. Turn it off only if you notice stutter or extra heat."));
        LinearLayout heat = section(t("Temperatura", "Temperature"));
        boolean available = Rendimiento.sostenidoDisponible(this);
        check(heat, t("Modo de rendimiento sostenido", "Sustained performance mode"), Rendimiento.sostenido(this),
                new Estilo.Cambio() {
            @Override public void al(int on) { Rendimiento.setSostenido(LauncherActivity.this, on == 1); }
        });
        note(heat, available
                ? t("Frecuencias más estables y menos calor en partidas largas, a cambio de algo menos de potencia máxima.",
                    "Steadier clocks and less heat in long sessions, for a little less peak power.")
                : t("Este dispositivo no lo admite.", "This device does not support it."));
        LinearLayout device = section(t("Dispositivo", "Device"));
        note(device, Rendimiento.dispositivo(this));
        action(device, t("Restaurar valores recomendados", "Restore the recommended values"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(LauncherActivity.this)
                        .setTitle(t("Valores recomendados", "Recommended values"))
                        .setMessage(t("¿Poner la calidad gráfica y el rendimiento recomendados para este dispositivo?",
                                "Set the recommended graphics and performance for this device?"))
                        .setPositiveButton(t("Restaurar", "Restore"), new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                Rendimiento.aplicarRecomendados(LauncherActivity.this, settings);
                                save();
                                buildOptions();
                                focus(firstOption());
                            }
                        })
                        .setNegativeButton(t("Cancelar", "Cancel"), null)
                        .show();
            }
        });
    }

    private void buildSavesTab() {
        LinearLayout saves = section(t("Copias de seguridad", "Backups"));
        note(saves, t("Guarda tus perfiles, el progreso de la carrera y las opciones del juego en un archivo ZIP "
                + "(por ejemplo en Descargas o en tu nube), o restaura una copia.",
                "Saves your profiles, career progress and game options to a ZIP file (for example in Downloads or "
                + "your cloud), or restores a backup."));
        action(saves, t("💾  Exportar partidas (.zip)", "💾  Export saves (.zip)"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/zip");
                i.putExtra(Intent.EXTRA_TITLE, "underground-partidas-" + new java.text.SimpleDateFormat(
                        "yyyyMMdd-HHmm", java.util.Locale.ROOT).format(new java.util.Date()) + ".zip");
                pick(i, EXPORT_SAVES);
            }
        });
        action(saves, t("📥  Importar partidas", "📥  Import saves"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                pick(i, IMPORT_SAVES);
            }
        });
        note(saves, t("Cierra el juego antes de importar. Las partidas también aparecen en la app «Archivos» de Android.",
                "Close the game before importing. The saves also show up in Android's «Files» app."));
    }

    private void buildCredits() {
        LinearLayout game = section(t("Juego", "Game"));
        credit(game, "Need for Speed: Underground");
        note(game, "© 2003 Electronic Arts · EA Black Box");
        LinearLayout recomp = section(t("Recompilación para Switch", "Switch recompilation"));
        credit(recomp, "antoxa2584x");
        note(recomp, "github.com/antoxa2584x/nfsu1-sw");
        LinearLayout android = section(t("Port original de Android", "Original Android port"));
        credit(android, "cherepavel");
        note(android, "github.com/cherepavel/nfsu1-android");
        LinearLayout port = section(t("Esta versión", "This version"));
        credit(port, "Underground · KB-retro · Patrulla Retro");
        note(port, "github.com/KB-retro/nfsux-android · " + t("compilación ", "build ") + BuildConfig.BUILD_COMMIT);
        LinearLayout tools = section(t("Herramientas y bibliotecas", "Tools and libraries"));
        note(tools, "xboxrecomp · SDL 2 · glslang (Khronos) · zlog · AMD FidelityFX FSR 1.0");
        LinearLayout notice = section(t("Aviso", "Notice"));
        note(notice, t("Proyecto de aficionados, sin relación con Electronic Arts. Necesitas tu propia copia del juego. "
                + "Código bajo licencia GPL-3.0-or-later.", "Fan project, not affiliated with Electronic Arts. You need "
                + "your own copy of the game. Code under GPL-3.0-or-later."));
    }

    private void credit(LinearLayout card, String s) {
        TextView t = Estilo.texto(this, s, 16, Estilo.TEXTO, true);
        t.setPadding(0, dp(4), 0, dp(2));
        card.addView(t);
    }

    private void resetSection() {
        if (tab == 0) {
            settings.env.remove("RECOMP_LANGUAGE");
            settings.env.remove("RECOMP_WIDESCREEN");
            settings.env.remove("RECOMP_ADAPTIVE_WIDESCREEN");
            settings.env.remove("RECOMP_AUDIO_VOLUME");
            LauncherSettings.setShowFps(this, false);
            LauncherSettings.setAutoStart(this, false);
            LauncherSettings.setMenuButton(this, 0);
            LauncherSettings.setTouchVibration(this, 0);
            LauncherSettings.setGameVibration(this, 2);
            LauncherSettings.setPauseRace(this, true);
        } else if (tab == 1) {
            Rendimiento.aplicarPerfil(settings, 1);
            settings.options.put("fsr_sharpness", "1");
            settings.options.put("blur", "1");
            settings.options.put("square", "1");
        } else if (tab == 2) {
            settings.env.put("RECOMP_FAST_CORES", "0");
            settings.env.remove("RECOMP_PERF_HINT");
            Rendimiento.setSostenido(this, false);
        }
        save();
        buildOptions();
        focus(firstOption());
        Toast.makeText(this, t("Sección restablecida", "Section reset"), Toast.LENGTH_SHORT).show();
    }

    // ------------------------------------------------------------------ game folder
    private void pickFolder() {
        cancelAutoStart();
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        pick(intent, PICK_GAME);
    }

    private void pick(Intent intent, int request) {
        try {
            startActivityForResult(intent, request);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, R.string.touch_preset_picker_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void showNoFolder(String message) {
        folderReady = false;
        status.setText(message);
        play.setText(t("📂  ELEGIR CARPETA", "📂  CHOOSE FOLDER"));
        play.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        play.setEnabled(true);
        play.setAlpha(1f);
    }

    private void checkFolder(final Uri tree, final boolean persistSelection) {
        play.setEnabled(false);
        play.setAlpha(0.45f);
        folderButton.setEnabled(false);
        status.setText(R.string.launcher_checking);
        folderChecker.execute(new Runnable() {
            @Override
            public void run() {
                String error = null;
                SafAccess.OtherReleaseException otherRelease = null;
                try {
                    if (persistSelection)
                        getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    SafAccess.configure(getContentResolver(), tree);
                    SafAccess.validate();
                    if (persistSelection && !LauncherSettings.prefs(LauncherActivity.this).edit()
                            .putString("tree", tree.toString()).commit())
                        throw new IOException("Could not persist the selected folder");
                } catch (SafAccess.OtherReleaseException exception) {
                    Log.w("NFSU", "Game folder holds another release", exception);
                    otherRelease = exception;
                    error = exception.getMessage();
                } catch (IOException | RuntimeException exception) {
                    Log.w("NFSU", "Game folder validation failed", exception);
                    error = String.valueOf(exception.getMessage());
                }
                final String result = error;
                final SafAccess.OtherReleaseException release = otherRelease;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        folderButton.setEnabled(true);
                        if (release != null) {
                            showNoFolder(getString(R.string.launcher_other_release, regionName(release.region)));
                        } else if (result != null) {
                            showNoFolder(getString(R.string.launcher_unavailable));
                        } else {
                            // Never start on its own right after choosing a folder; Play does.
                            showReady(!persistSelection);
                        }
                    }
                });
            }
        });
    }

    /** The saved folder is valid: Play is ready, or the game starts after a short delay. */
    private void showReady(boolean allowAutoStart) {
        folderReady = true;
        play.setText(t("▶  JUGAR", "▶  PLAY"));
        play.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        play.setEnabled(true);
        play.setAlpha(1f);
        if (!panelOpen()) focus(play);
        if (restartRequested) {
            restartRequested = false;
            status.setText(R.string.launcher_restarting);
            ui.postDelayed(autoStart, RESTART_DELAY_MS);
        } else if (allowAutoStart && LauncherSettings.autoStart(this)) {
            status.setText(R.string.launcher_auto_starting);
            ui.postDelayed(autoStart, AUTO_START_DELAY_MS);
        } else {
            status.setText(t("✔ Juego encontrado. ¡Listo para correr!", "✔ Game found. Ready to race!"));
        }
    }

    private void startGame() {
        ui.removeCallbacks(autoStart);
        if (isFinishing() || isDestroyed() || !folderReady) return;
        Intent game = new Intent(this, GameActivity.class);
        game.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(game);
        finish();
    }

    private String regionName(int region) {
        if ((region & 4) != 0) return getString(R.string.launcher_region_pal);
        if ((region & 2) != 0) return getString(R.string.launcher_region_japan);
        return getString(R.string.launcher_region_other);
    }

    /** Closes the whole app: the game runs in its own process («:game»), the launcher in the main one. */
    static void exitApp(Activity a) {
        a.finishAffinity();
        android.app.ActivityManager am = (android.app.ActivityManager) a.getSystemService(ACTIVITY_SERVICE);
        if (am != null) {
            List<android.app.ActivityManager.RunningAppProcessInfo> list = am.getRunningAppProcesses();
            if (list != null) for (android.app.ActivityManager.RunningAppProcessInfo p : list)
                if (p.processName.endsWith(":game") && p.pid != android.os.Process.myPid())
                    android.os.Process.killProcess(p.pid);
        }
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (request == PICK_GAME) {
            checkFolder(uri, true);
        } else if (request == SAVE_LOG) {
            CrashLog.saveLog(this, uri);
        } else if (request == EXPORT_SAVES) {
            runBackup(t("Exportando partidas…", "Exporting saves…"), new BackupTask() {
                @Override public int run() throws IOException { return SaveBackup.export(LauncherActivity.this, uri); }
            }, true);
        } else if (request == IMPORT_SAVES) {
            new AlertDialog.Builder(this).setTitle(t("Importar partidas", "Import saves"))
                    .setMessage(R.string.settings_import_confirm)
                    .setPositiveButton(t("Importar", "Import"), new android.content.DialogInterface.OnClickListener() {
                        @Override public void onClick(android.content.DialogInterface d, int w) {
                            runBackup(t("Importando partidas…", "Importing saves…"), new BackupTask() {
                                @Override public int run() throws IOException {
                                    return SaveBackup.restore(LauncherActivity.this, uri);
                                }
                            }, false);
                        }
                    })
                    .setNegativeButton(t("Cancelar", "Cancel"), null).show();
        }
    }

    private interface BackupTask { int run() throws IOException; }

    /** An export or import off the UI thread behind a progress dialog. */
    private void runBackup(String progress, final BackupTask task, final boolean export) {
        final AlertDialog waiting = new AlertDialog.Builder(this).setMessage(progress).setCancelable(false).show();
        new Thread(new Runnable() {
            @Override public void run() {
                int files = -1;
                try {
                    files = task.run();
                } catch (IOException | RuntimeException exception) {
                    Log.w("NFSU", "Save backup failed", exception);
                }
                final int count = files;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed()) return;
                        waiting.dismiss();
                        String m;
                        if (count < 0) m = getString(export ? R.string.settings_saves_export_failed
                                : R.string.settings_saves_import_failed);
                        else m = getString(export ? R.string.settings_saves_exported : R.string.settings_saves_imported, count);
                        status.setText(m);
                        Toast.makeText(LauncherActivity.this, m, Toast.LENGTH_LONG).show();
                        if (!export && count >= 0) {                 // the options file came with the backup
                            try { settings.load(); } catch (IOException ignored) { }
                            if (panelOpen()) buildOptions();
                        }
                    }
                });
            }
        }, "save-backup").start();
    }

    // ------------------------------------------------------------------ controller navigation
    // Main screen: left/right along Play and the tiles. Panel: up/down through the sections,
    // right into the options, left (or B) back to the sections; left/right on a «◀ ▶» selector
    // change its value. L1/R1: previous/next section. The stick repeats while held.

    private static void focusables(View v, List<View> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v.isFocusable() && v.isEnabled()) { out.add(v); return; }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) focusables(g.getChildAt(i), out);
        }
    }

    private static boolean inside(View v, View parent) {
        for (View x = v; x != null; x = x.getParent() instanceof View ? (View) x.getParent() : null)
            if (x == parent) return true;
        return false;
    }

    private View firstOption() {
        List<View> c = new ArrayList<>();
        focusables(options, c);
        return c.isEmpty() ? tabs.getChildAt(tab) : c.get(0);
    }

    /** Last input came from a controller: focus moves leave touch mode so the halo shows. */
    private boolean controller = Estilo.hayMando();

    private void focus(final View v) {
        if (v == null) return;
        if (controller) Estilo.enfocar(v); else v.requestFocus();
        if (inside(v, options)) {
            optionsScroll.post(new Runnable() {
                @Override public void run() {
                    android.graphics.Rect r = new android.graphics.Rect();
                    v.getDrawingRect(r);
                    options.offsetDescendantRectToMyCoords(v, r);
                    int top = r.top - dp(80), bottom = r.bottom + dp(40);
                    int y = optionsScroll.getScrollY(), h = optionsScroll.getHeight();
                    if (top < y) optionsScroll.smoothScrollTo(0, Math.max(0, top));
                    else if (bottom > y + h) optionsScroll.smoothScrollTo(0, Math.max(0, bottom - h));
                }
            });
        }
    }

    /** The focusable siblings side by side with v (a horizontal row), or just v. */
    private static List<View> rowOf(View v) {
        List<View> r = new ArrayList<>();
        if (v.getParent() instanceof LinearLayout
                && ((LinearLayout) v.getParent()).getOrientation() == LinearLayout.HORIZONTAL && !Estilo.esSelector(v)) {
            LinearLayout p = (LinearLayout) v.getParent();
            for (int i = 0; i < p.getChildCount(); i++) {
                View x = p.getChildAt(i);
                if (x.getVisibility() == View.VISIBLE && x.isFocusable() && x.isEnabled()) r.add(x);
            }
        }
        if (!r.contains(v)) { r.clear(); r.add(v); }
        return r;
    }

    private void navigate(int d) {
        View f = getCurrentFocus();
        if (!panelOpen()) {
            List<View> row = new ArrayList<>();
            for (View v : mainRow) if (v.isEnabled()) row.add(v);
            if (row.isEmpty()) return;
            int i = row.indexOf(f);
            if (i < 0) { focus(row.get(0)); return; }
            if (d == View.FOCUS_LEFT) i--; else if (d == View.FOCUS_RIGHT) i++; else return;
            if (i >= 0 && i < row.size()) focus(row.get(i));
            return;
        }
        List<View> side = new ArrayList<>();
        for (int i = 0; i < tabs.getChildCount(); i++) side.add(tabs.getChildAt(i));
        side.add(closeButton);
        if (f == null || (!side.contains(f) && !inside(f, options))) { focus(tabs.getChildAt(tab)); return; }
        if (side.contains(f)) {
            int i = side.indexOf(f);
            if (d == View.FOCUS_UP || d == View.FOCUS_DOWN) {
                i += d == View.FOCUS_DOWN ? 1 : -1;
                if (i < 0 || i >= side.size()) return;
                if (i < tabs.getChildCount()) goTab(i, true); else focus(side.get(i));
            } else if (d == View.FOCUS_RIGHT) {
                focus(firstOption());
            }
            return;
        }
        // A selector changes with left/right only after A (as in Mewgatitos): otherwise left goes back to the sections.
        if (Estilo.editando == f) {
            if (d == View.FOCUS_LEFT || d == View.FOCUS_RIGHT) { Estilo.pasar(f, d == View.FOCUS_RIGHT ? 1 : -1); return; }
            Estilo.terminarEdicion();
        }
        List<View> row = rowOf(f);
        int col = row.indexOf(f);
        if (d == View.FOCUS_LEFT || d == View.FOCUS_RIGHT) {
            int j = col + (d == View.FOCUS_RIGHT ? 1 : -1);
            if (j >= 0 && j < row.size()) focus(row.get(j));
            else if (d == View.FOCUS_LEFT) focus(tabs.getChildAt(tab));
            return;
        }
        List<View> c = new ArrayList<>();
        focusables(options, c);
        int i = d == View.FOCUS_DOWN ? c.indexOf(row.get(row.size() - 1)) + 1 : c.indexOf(row.get(0)) - 1;
        if (i < 0 || i >= c.size()) return;
        List<View> next = rowOf(c.get(i));
        focus(next.get(Math.min(Math.max(col, 0), next.size() - 1)));
    }

    private static int direction(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP: return View.FOCUS_UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return View.FOCUS_DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: return View.FOCUS_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return View.FOCUS_RIGHT;
            default: return 0;
        }
    }

    /** A touch, key or controller push during the auto-start countdown only cancels it. */
    private boolean cancelAutoStart() {
        if (!ui.hasCallbacks(autoStart)) return false;
        ui.removeCallbacks(autoStart);
        if (status != null) status.setText(t("Inicio automático cancelado.", "Automatic start cancelled."));
        return true;
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            controller = false;
            if (cancelAutoStart()) return true;
        }
        return super.dispatchTouchEvent(e);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (down && cancelAutoStart()) return true;
        if (down && (e.isFromSource(InputDevice.SOURCE_GAMEPAD) || e.isFromSource(InputDevice.SOURCE_JOYSTICK)
                || e.isFromSource(InputDevice.SOURCE_DPAD))) controller = true;
        int d = direction(k);
        if (d != 0) { if (down) navigate(d); return true; }
        if (k == KeyEvent.KEYCODE_BUTTON_L1 || k == KeyEvent.KEYCODE_BUTTON_R1) {
            if (down && e.getRepeatCount() == 0 && panelOpen())
                goTab(tab + (k == KeyEvent.KEYCODE_BUTTON_R1 ? 1 : -1), true);
            return true;
        }
        if (k == KeyEvent.KEYCODE_BUTTON_A || k == KeyEvent.KEYCODE_BUTTON_START) {
            // Nothing selected yet (the screen was touched last): the first press only selects.
            if (getCurrentFocus() == null || getCurrentFocus().isInTouchMode()) {
                if (down && e.getRepeatCount() == 0) {
                    controller = true;
                    View f = getCurrentFocus();
                    focus(f != null ? f : panelOpen() ? tabs.getChildAt(tab) : play);
                }
                return true;
            }
            View focused = getCurrentFocus();
            if (Estilo.esSelector(focused)) {                     // A: start / stop changing this setting
                if (down && e.getRepeatCount() == 0) Estilo.alternarEdicion(focused);
                return true;
            }
            e = new KeyEvent(e.getDownTime(), e.getEventTime(), e.getAction(), KeyEvent.KEYCODE_DPAD_CENTER,
                    e.getRepeatCount(), e.getMetaState(), e.getDeviceId(), e.getScanCode(), e.getFlags(),
                    InputDevice.SOURCE_DPAD);
        } else if (k == KeyEvent.KEYCODE_BUTTON_B || k == KeyEvent.KEYCODE_BACK) {
            if (!down || e.getRepeatCount() != 0) return true;
            if (Estilo.editando != null) { Estilo.terminarEdicion(); return true; }
            View f = getCurrentFocus();
            if (panelOpen() && f != null && inside(f, options)) focus(tabs.getChildAt(tab));
            else if (panelOpen()) closePanel();
            else if (k == KeyEvent.KEYCODE_BACK) finish();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** Stick / hat: one step at once, then a steady repeat while held. */
    private int stickDir;
    private final Runnable stickRepeat = new Runnable() {
        @Override public void run() {
            if (stickDir == 0) return;
            navigate(stickDir);
            ui.postDelayed(this, 140);
        }
    };

    @Override public boolean dispatchGenericMotionEvent(MotionEvent ev) {
        if (!ev.isFromSource(InputDevice.SOURCE_JOYSTICK)) return super.dispatchGenericMotionEvent(ev);
        controller = true;
        float x = ev.getAxisValue(MotionEvent.AXIS_HAT_X), y = ev.getAxisValue(MotionEvent.AXIS_HAT_Y);
        if (Math.abs(x) < 0.5f && Math.abs(y) < 0.5f) {
            x = ev.getAxisValue(MotionEvent.AXIS_X);
            y = ev.getAxisValue(MotionEvent.AXIS_Y);
        }
        float ax = Math.abs(x), ay = Math.abs(y);
        int d = 0;
        if (Math.max(ax, ay) > 0.55f) d = ax > ay ? (x > 0 ? View.FOCUS_RIGHT : View.FOCUS_LEFT)
                : (y > 0 ? View.FOCUS_DOWN : View.FOCUS_UP);
        else if (Math.max(ax, ay) > 0.35f && stickDir != 0) d = stickDir;      // no flicker at the edge
        if (d != 0 && cancelAutoStart()) { stickDir = d; return true; }
        if (d != stickDir) {
            ui.removeCallbacks(stickRepeat);
            stickDir = d;
            if (d != 0) { navigate(d); ui.postDelayed(stickRepeat, 380); }
        }
        return true;
    }

    // ------------------------------------------------------------------ lifecycle
    private void immersive() {
        android.view.WindowInsetsController c = getWindow().getInsetsController();
        getWindow().setDecorFitsSystemWindows(false);
        if (c != null) {
            c.hide(android.view.WindowInsets.Type.systemBars());
            c.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    @Override protected void onResume() {
        super.onResume();
        if (artAnimation == null) return;
        if (artAnimation.isStarted()) artAnimation.resume(); else artAnimation.start();
        if (playAnimation.isStarted()) playAnimation.resume(); else playAnimation.start();
        rain.setActivo(true);
        immersive();
    }

    @Override protected void onPause() {
        // Leaving the launcher (a file picker, another app) cancels a pending auto-start.
        cancelAutoStart();
        if (artAnimation != null) {
            artAnimation.pause();
            playAnimation.pause();
            rain.setActivo(false);
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        folderChecker.shutdownNow();
        super.onDestroy();
    }
}
