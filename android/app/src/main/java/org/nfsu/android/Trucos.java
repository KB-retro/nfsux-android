package org.nfsu.android;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.widget.Toast;

/**
 * The cheat codes of the Xbox version, typed for the player: the game reads them
 * as button presses on its main menu (circuit, drag, drift and sprint tracks,
 * drift physics, level 1 and 2 parts). Buttons: K = Black, W = White, LT / RT = L / R.
 */
final class Trucos {
    private Trucos() {}

    private static final String[][] CODIGOS = {
        // Spanish name, English name, sequence
        { "🏁 Todos los circuitos", "🏁 All circuit tracks", "D,RT,RT,RT,K,K,K,X" },
        { "🚦 Todas las pistas de drag", "🚦 All drag tracks", "R,X,L,RT,X,LT,W,K" },
        { "🌀 Todas las pistas de drift", "🌀 All drift tracks", "R,R,R,R,L,K,RT,W" },
        { "💨 Todas las pistas de sprint", "💨 All sprint tracks", "U,K,K,K,RT,D,D,D" },
        { "🛞 Física de drift en todos los coches", "🛞 Drift physics on every car", "RT,U,U,U,D,D,D,LT" },
        { "🔧 Piezas de rendimiento nivel 1", "🔧 Level 1 performance parts", "K,K,RT,RT,L,R,L,R" },
        { "🔩 Piezas de rendimiento nivel 2", "🔩 Level 2 performance parts", "RT,RT,RT,RT,K,K,L,R" },
    };

    /** Every track code, one after another. */
    private static String todasLasPistas() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            if (b.length() > 0) b.append(",_,");
            b.append(CODIGOS[i][2]);
        }
        return b.toString();
    }

    static void mostrar(final GameActivity a, final Runnable cerrarMenu) {
        final String[] nombres = new String[CODIGOS.length + 1];
        nombres[0] = Estilo.t(a, "⭐ Desbloquear todas las pistas", "⭐ Unlock every track");
        for (int i = 0; i < CODIGOS.length; i++) nombres[i + 1] = Estilo.t(a, CODIGOS[i][0], CODIGOS[i][1]);
        new AlertDialog.Builder(a)
                .setTitle(Estilo.t(a, "🎲 Trucos (úsalos en el menú principal)", "🎲 Cheats (use them on the main menu)"))
                .setItems(nombres, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        String code = which == 0 ? todasLasPistas() : CODIGOS[which - 1][2];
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
