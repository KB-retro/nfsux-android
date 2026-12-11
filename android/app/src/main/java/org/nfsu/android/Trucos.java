package org.nfsu.android;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.widget.Toast;

/**
 * The cheat codes of the Xbox version, typed for the player: the game reads them
 * as button presses on its main menu (circuit, drag, drift and sprint tracks,
 * drift physics, upgrades and cars). Buttons: K = Black, W = White, LT / RT = L / R.
 */
final class Trucos {
    private Trucos() {}

    private static final String[][] CODIGOS = {
        // Spanish name, English name, sequence. Codes from the Xbox version's cheat lists
        // (K = Black, W = White, LT / RT = L / R); drift tracks: both versions found online.
        { "🏁 Todos los circuitos", "🏁 All circuit tracks", "D,RT,RT,RT,K,K,K,X" },
        { "🚦 Todas las pistas de drag", "🚦 All drag tracks", "R,X,L,RT,X,LT,W,K" },
        { "🌀 Todas las pistas de drift", "🌀 All drift tracks", "L,L,L,L,R,K,RT,W,_,R,R,R,R,L,K,RT,W" },
        { "💨 Todas las pistas de sprint", "💨 All sprint tracks", "U,K,K,K,RT,D,D,D" },
        { "🛞 Física de drift en todos los coches", "🛞 Drift physics on every car", "RT,U,U,U,D,D,D,LT" },
        { "🔧 Piezas de rendimiento nivel 1", "🔧 Level 1 performance parts", "K,K,RT,RT,L,R,L,R" },
        { "🔩 Piezas de rendimiento nivel 2", "🔩 Level 2 performance parts", "RT,RT,RT,RT,K,K,L,R" },
        { "🎨 Piezas visuales nivel 2", "🎨 Level 2 visual parts", "D,L,U,D,RT,K,K,X" },
        { "🚗 Acura Integra", "🚗 Acura Integra", "K,K,RT,K,W,LT,D,U" },
        { "🚗 Acura RSX", "🚗 Acura RSX", "RT,K,D,L,U,R,L,R" },
        { "🚗 Ford Focus", "🚗 Ford Focus", "L,R,U,RT,K,RT,K,U" },
        { "🚗 Honda S2000", "🚗 Honda S2000", "U,U,D,D,U,L,X,K" },
        { "🚗 Hyundai Tiburon", "🚗 Hyundai Tiburon", "L,R,L,R,U,D,U,D" },
        { "🚗 Mitsubishi Lancer", "🚗 Mitsubishi Lancer", "L,L,L,RT,RT,K,K,W" },
        { "🚗 Nissan 240SX", "🚗 Nissan 240SX", "U,D,L,R,X,RT,W,RT" },
        { "🚗 Nissan 350Z", "🚗 Nissan 350Z", "R,R,D,U,X,LT,RT,W" },
        { "🚗 Nissan Sentra", "🚗 Nissan Sentra", "R,R,R,W,W,K,K,U" },
        { "🚗 Nissan Skyline", "🚗 Nissan Skyline", "D,D,LT,W,LT,W,LT,D" },
        { "🚗 Nissan Nismo", "🚗 Nissan Nismo", "U,D,U,L,D,D,U,R" },
        { "🚗 Subaru Impreza", "🚗 Subaru Impreza", "U,D,D,U,W,U,W,D" },
        { "🚗 Toyota Supra", "🚗 Toyota Supra", "RT,RT,K,RT,K,RT,W,LT" },
        { "🎤 Coche de Lost Prophets", "🎤 Lost Prophets car", "U,U,U,R,D,D,U,R" },
        { "🎤 Coche de Mystikal", "🎤 Mystikal car", "U,R,U,U,D,R,U,R" },
        { "🎤 Coche de Petey Pablo", "🎤 Petey Pablo car", "U,U,U,D,U,U,R" },
        { "🎤 Coche de Rob Zombie", "🎤 Rob Zombie car", "U,L,U,U,D,L,U,R" },
    };

    /** The codes from..to-1 one after another, with a short pause between them. */
    private static String varios(int from, int to) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i < to; i++) {
            if (b.length() > 0) b.append(",_,");
            b.append(CODIGOS[i][2]);
        }
        return b.toString();
    }


    private static final int ESPERA_MS = 900;   // before the first button
    private static final float PASO_S = 0.21f;  // one button or pause (CHEAT_STEP_MS)

    /** Seconds the injection takes: the first wait plus one step per button or pause. */
    private static int segundos(String code) {
        return Math.max(1, Math.round(ESPERA_MS / 1000f + code.split(",").length * PASO_S));
    }

    /** 0 main menu, -1 race or loading, -2 another menu; 0 if the library is older. */
    private static int lugar() {
        try {
            return GameActivity.nativeCheatPlace();
        } catch (UnsatisfiedLinkError e) {
            return 0;
        }
    }

    private static void avisoMenuPrincipal(GameActivity a, int lugar) {
        String donde = lugar == -1
                ? Estilo.t(a, "Ahora estás en carrera o cargando.", "You are racing or loading now.")
                : Estilo.t(a, "Ahora estás en otra pantalla del menú.", "You are on another menu screen now.");
        new AlertDialog.Builder(a)
                .setTitle(Estilo.t(a, "🎲 Trucos solo en el menú principal", "🎲 Cheats only on the main menu"))
                .setMessage(donde + "\n\n" + Estilo.t(a,
                        "Para usar los trucos, vuelve al menú principal del juego (la pantalla con «Ir al Underground», "
                                + "«Carrera rápida», «Opciones»…) y actívalos desde allí con el menú rápido.",
                        "To use cheats, go back to the game's main menu (the screen with Go Underground, "
                                + "Quick Race, Options…) and turn them on from there with the quick menu."))
                .setPositiveButton(Estilo.t(a, "Entendido", "OK"), null)
                .show();
    }

    static void mostrar(final GameActivity a, final Runnable cerrarMenu) {
        int donde = lugar();
        if (donde < 0) {
            avisoMenuPrincipal(a, donde);
            return;
        }
        // Shown: every track, every upgrade and car, and the four single upgrades
        // (the single tracks and cars stay inside the two «every» entries).
        final String[] codigos = {
            varios(0, 4), varios(5, CODIGOS.length),
            CODIGOS[4][2], CODIGOS[5][2], CODIGOS[6][2], CODIGOS[7][2],
        };
        final String[] nombres = {
            Estilo.t(a, "⭐ Desbloquear todas las pistas", "⭐ Unlock every track"),
            Estilo.t(a, "⭐ Todas las mejoras y coches", "⭐ Every upgrade and car"),
            Estilo.t(a, CODIGOS[4][0], CODIGOS[4][1]),
            Estilo.t(a, CODIGOS[5][0], CODIGOS[5][1]),
            Estilo.t(a, CODIGOS[6][0], CODIGOS[6][1]),
            Estilo.t(a, CODIGOS[7][0], CODIGOS[7][1]),
        };
        for (int i = 0; i < nombres.length; i++)
            nombres[i] += "  ·  ⏱ " + segundos(codigos[i]) + " s";
        new AlertDialog.Builder(a)
                .setTitle(Estilo.t(a, "🎲 Trucos (no toques el mando mientras se meten)",
                        "🎲 Cheats (hands off the controller while they run)"))
                .setItems(nombres, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        confirmar(a, cerrarMenu, nombres[which], codigos[which]);
                    }
                })
                .setNegativeButton(Estilo.t(a, "Cancelar", "Cancel"), null)
                .show();
    }

    private static void confirmar(final GameActivity a, final Runnable cerrarMenu, String nombre, final String code) {
        final int s = segundos(code);
        new AlertDialog.Builder(a)
                .setTitle(nombre)
                .setMessage(Estilo.t(a,
                        "⚠ Durante unos " + s + " s el truco pulsa los botones por ti.\n\n"
                                + "No toques el mando ni la pantalla hasta que acabe: cualquier pulsación puede "
                                + "estropear el código o moverte de menú y el truco no se activará.\n\n"
                                + "Ⓑ lo cancela. Te avisaremos al terminar.",
                        "⚠ For about " + s + " s the cheat presses the buttons for you.\n\n"
                                + "Do not touch the controller or the screen until it ends: any press can "
                                + "break the code or change the menu and the cheat will not turn on.\n\n"
                                + "Ⓑ cancels it. You will be told when it is done."))
                .setPositiveButton(Estilo.t(a, "Empezar", "Start"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        introducir(a, cerrarMenu, code, s);
                    }
                })
                .setNegativeButton(Estilo.t(a, "Cancelar", "Cancel"), null)
                .show();
    }

    private static void introducir(final GameActivity a, Runnable cerrarMenu, String code, int s) {
        int donde = lugar();
        if (donde < 0) {
            avisoMenuPrincipal(a, donde);
            return;
        }
        cerrarMenu.run();
        int n = 0;
        try {
            n = GameActivity.nativeCheat(code, ESPERA_MS);
        } catch (UnsatisfiedLinkError e) {
            android.util.Log.w("NFSU", "cheats: " + e);
        }
        if (n < 0) {
            avisoMenuPrincipal(a, n);
            return;
        }
        if (n == 0) {
            Toast.makeText(a, Estilo.t(a, "No se pudo introducir el truco.", "Could not enter the cheat."),
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(a, Estilo.t(a, "🎲 Metiendo el truco… no toques el mando durante " + s + " s.",
                "🎲 Entering the cheat… hands off the controller for " + s + " s."), Toast.LENGTH_LONG).show();
        // Ask the injector how it went: finished, or cancelled with B.
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        final long limite = android.os.SystemClock.uptimeMillis() + s * 1000L + 5000;
        h.postDelayed(new Runnable() {
            @Override public void run() {
                if (a.isFinishing()) return;
                int estado;
                try {
                    estado = GameActivity.nativeCheatState();
                } catch (UnsatisfiedLinkError e) {
                    estado = 2;
                }
                if (estado == 1 && android.os.SystemClock.uptimeMillis() < limite) {
                    h.postDelayed(this, 300);
                    return;
                }
                Toast.makeText(a, estado == 3
                        ? Estilo.t(a, "✖ Truco cancelado.", "✖ Cheat cancelled.")
                        : Estilo.t(a, "✅ Truco terminado, ya puedes usar el mando.",
                                "✅ Cheat done, the controller is yours again."), Toast.LENGTH_SHORT).show();
            }
        }, 1000);
    }
}
