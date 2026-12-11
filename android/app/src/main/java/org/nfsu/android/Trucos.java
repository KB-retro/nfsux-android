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


    static void mostrar(final GameActivity a, final Runnable cerrarMenu) {
        // Shown: every track, every upgrade and car, and the four single upgrades
        // (the single tracks and cars stay inside the two «every» entries).
        final String[] nombres = {
            Estilo.t(a, "⭐ Desbloquear todas las pistas", "⭐ Unlock every track"),
            Estilo.t(a, "⭐ Todas las mejoras y coches (≈ 40 s)", "⭐ Every upgrade and car (≈ 40 s)"),
            Estilo.t(a, CODIGOS[4][0], CODIGOS[4][1]),
            Estilo.t(a, CODIGOS[5][0], CODIGOS[5][1]),
            Estilo.t(a, CODIGOS[6][0], CODIGOS[6][1]),
            Estilo.t(a, CODIGOS[7][0], CODIGOS[7][1]),
        };
        new AlertDialog.Builder(a)
                .setTitle(Estilo.t(a, "🎲 Trucos (úsalos en el menú principal)", "🎲 Cheats (use them on the main menu)"))
                .setItems(nombres, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        String code = which == 0 ? varios(0, 4) : which == 1 ? varios(5, CODIGOS.length) : CODIGOS[which + 2][2];
                        cerrarMenu.run();
                        int n = 0;
                        try {
                            n = GameActivity.nativeCheat(code, 900);
                        } catch (UnsatisfiedLinkError e) {
                            android.util.Log.w("NFSU", "cheats: " + e);
                        }
                        if (n < 0) {
                            Toast.makeText(a, Estilo.t(a, "Los trucos solo se pueden meter en el menú principal, no en carrera.",
                                    "Cheats can only be entered on the main menu, not in a race."), Toast.LENGTH_LONG).show();
                            return;
                        }
                        Toast.makeText(a, n > 0
                                ? Estilo.t(a, "Introduciendo el truco… unos " + Math.max(1, Math.round(n * 0.21f)) + " s sin controles (Ⓑ lo cancela).",
                                        "Entering the cheat… controls paused for about " + Math.max(1, Math.round(n * 0.21f))
                                        + " s (Ⓑ cancels).")
                                : Estilo.t(a, "No se pudo introducir el truco.", "Could not enter the cheat."),
                                Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(Estilo.t(a, "Cancelar", "Cancel"), null)
                .show();
    }
}
