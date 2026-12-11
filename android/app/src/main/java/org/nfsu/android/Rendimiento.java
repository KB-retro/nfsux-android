package org.nfsu.android;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;
import java.util.Locale;

/** Performance and quality presets, the device name, and the Android-side
 *  performance switches (sustained performance mode). */
final class Rendimiento {
    private Rendimiento() {}

    /** Light, Balanced, High, Maximum: scale %, anti-aliasing (0 off, 1 FXAA, 2 FSR),
     *  anisotropic level, car reflections, frame rate. */
    private static final int[][] PERFILES = {
        { 100, 1, 4, 0, 30 },
        { 150, 1, 8, 1, 60 },
        { 200, 1, 16, 1, 60 },
        { 250, 1, 16, 1, 60 },
    };

    static String[] nombres(Context c) {
        return new String[] { Estilo.t(c, "Ligero", "Light"), Estilo.t(c, "Equilibrado", "Balanced"),
                Estilo.t(c, "Alto", "High"), Estilo.t(c, "Máximo", "Maximum") };
    }

    static String[] descripciones(Context c) {
        return new String[] {
            Estilo.t(c, "resolución 1x, 30 FPS, sin reflejos: para móviles modestos o ahorrar batería",
                     "1x resolution, 30 FPS, no reflections: modest phones or saving battery"),
            Estilo.t(c, "resolución 1,5x, 60 FPS, reflejos: el recomendado",
                     "1.5x resolution, 60 FPS, reflections: the recommended one"),
            Estilo.t(c, "resolución 2x y filtro 16x: gama alta",
                     "2x resolution and 16x filtering: high-end phones"),
            Estilo.t(c, "resolución 2,5x: solo los móviles más potentes",
                     "2.5x resolution: only the most powerful phones"),
        };
    }

    /** Writes a preset into the options file (the game reads it at start). */
    static void aplicarPerfil(LauncherSettings s, int perfil) {
        int[] p = PERFILES[perfil];
        s.options.put("scale", Integer.toString(p[0]));
        s.options.put("fxaa", Integer.toString(p[1]));
        s.options.put("aniso", Integer.toString(p[2]));
        s.options.put("reflections", Integer.toString(p[3]));
        s.options.put("fps", Integer.toString(p[4]));
    }

    /** The preset matching the current options, or -1 (customised). */
    static int perfilActual(LauncherSettings s) {
        for (int k = 0; k < PERFILES.length; k++) {
            int[] p = PERFILES[k];
            if (s.option("scale", 150) == p[0] && s.option("fxaa", 1) == p[1] && s.option("aniso", 16) == p[2]
                    && s.option("reflections", 1) == p[3] && s.option("fps", 60) == p[4]) return k;
        }
        return -1;
    }

    /** Recommended values for this device: Balanced (Light with little memory),
     *  the Android performance hint on, fast cores and sustained mode off. */
    static void aplicarRecomendados(Context c, LauncherSettings s) {
        aplicarPerfil(s, memoriaGb(c) < 4 ? 0 : 1);
        s.options.put("fsr_sharpness", "1");
        s.options.put("blur", "1");
        s.options.put("square", "1");
        s.env.put("RECOMP_FAST_CORES", "0");
        s.env.remove("RECOMP_PERF_HINT");
        setSostenido(c, false);
    }

    static boolean sostenido(Context c) {
        return c.getSharedPreferences("game", Context.MODE_PRIVATE).getBoolean("sustained", false);
    }

    static void setSostenido(Context c, boolean on) {
        c.getSharedPreferences("game", Context.MODE_PRIVATE).edit().putBoolean("sustained", on).commit();
    }

    static boolean sostenidoDisponible(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isSustainedPerformanceModeSupported();
    }

    /** Sustained performance mode on the game window: steadier clocks, less heat, fewer peaks. */
    static void aplicarSostenido(Activity a) {
        if (sostenidoDisponible(a)) a.getWindow().setSustainedPerformanceMode(sostenido(a));
    }

    static int memoriaGb(Context c) {
        android.app.ActivityManager am = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 8;
        android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return (int) Math.round(mi.totalMem / 1e9);
    }

    static String nombreSoc() {
        String soc = Build.VERSION.SDK_INT >= 31 ? Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL : Build.HARDWARE;
        return soc.trim().isEmpty() || soc.contains("unknown") ? Build.HARDWARE : soc.trim();
    }

    static String dispositivo(Context c) {
        return String.format(Locale.ROOT, "%s %s · %s · %d GB RAM · Android %s", Build.MANUFACTURER, Build.MODEL,
                nombreSoc(), memoriaGb(c), Build.VERSION.RELEASE);
    }
}
