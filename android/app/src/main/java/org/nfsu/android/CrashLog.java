package org.nfsu.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

/** An unexpected close of the Java side (launcher or game) is written to
 *  java_crash.txt and shown the next time the launcher opens; the technical log
 *  (the game's nfsu1.log files and native crash.log) can be saved to a file. */
final class CrashLog {
    private CrashLog() {}

    static File directory(Context c) {
        File external = c.getExternalFilesDir(null);
        return external != null ? external : c.getFilesDir();
    }

    private static File file(Context c) { return new File(directory(c), "java_crash.txt"); }

    static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName + " (" + BuildConfig.BUILD_COMMIT + ")";
        } catch (Exception e) {
            return BuildConfig.BUILD_COMMIT;
        }
    }

    /** Once per process. */
    static void install(Context c) {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        if (previous instanceof Handler) return;
        Thread.setDefaultUncaughtExceptionHandler(new Handler(file(c), version(c), previous));
    }

    private static final class Handler implements Thread.UncaughtExceptionHandler {
        private final File out;
        private final String version;
        private final Thread.UncaughtExceptionHandler previous;

        Handler(File out, String version, Thread.UncaughtExceptionHandler previous) {
            this.out = out; this.version = version; this.previous = previous;
        }

        @Override public void uncaughtException(Thread t, Throwable e) {
            try (PrintWriter w = new PrintWriter(new FileWriter(out))) {
                w.println("Underground " + version + " · Android " + Build.VERSION.RELEASE + " · " + Build.MODEL);
                w.println("Thread: " + t.getName());
                e.printStackTrace(w);
            } catch (Exception ignored) { }
            if (previous != null) previous.uncaughtException(t, e);
        }
    }

    static void showPrevious(final Activity a) {
        final File f = file(a);
        if (!f.isFile()) return;
        String text;
        try {
            text = new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return;
        }
        if (text.length() > 3000) text = text.substring(0, 3000) + "…";
        final TextView view = Estilo.texto(a, text, 11, Estilo.TEXTO, false);
        view.setTextIsSelectable(true);
        int p = Estilo.dp(a, 16);
        view.setPadding(p, p / 2, p, p / 2);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(view);
        new AlertDialog.Builder(a)
                .setTitle(Estilo.t(a, "La última vez la app se cerró por un error", "Last time the app closed with an error"))
                .setView(scroll)
                .setPositiveButton(Estilo.t(a, "Copiar", "Copy"), (d, w) -> {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("crash", view.getText()));
                    f.delete();
                })
                .setNegativeButton(Estilo.t(a, "Cerrar", "Close"), (d, w) -> f.delete())
                .show();
    }

    /** Device header, then the end of each log (at most max bytes, the start kept for context). */
    static void saveLog(final Activity a, final Uri uri) {
        new Thread(() -> {
            String message;
            try (OutputStream o = a.getContentResolver().openOutputStream(uri)) {
                if (o == null) throw new IOException("no output stream");
                String head = "Underground " + version(a) + "\n" + Rendimiento.dispositivo(a) + "\n";
                o.write(head.getBytes(StandardCharsets.UTF_8));
                File d = directory(a);
                dump(o, new File(d, "nfsu1.log"), 1500000);
                dump(o, new File(d, "nfsu1.previous.log"), 600000);
                dump(o, new File(d, "logs/crash.log"), 100000);
                dump(o, new File(d, "java_crash.txt"), 20000);
                dump(o, new File(d, LauncherSettings.ENV_FILE), 20000);
                dump(o, new File(d, LauncherSettings.OPTIONS_FILE), 20000);
                message = Estilo.t(a, "✔ Registro guardado.", "✔ Log saved.");
            } catch (Exception e) {
                message = Estilo.t(a, "✖ No se pudo guardar el registro: ", "✖ Could not save the log: ") + e.getMessage();
            }
            final String m = message;
            a.runOnUiThread(() -> Toast.makeText(a, m, Toast.LENGTH_LONG).show());
        }, "save-log").start();
    }

    private static void dump(OutputStream o, File f, long max) throws IOException {
        if (!f.isFile()) return;
        o.write(("\n===== " + f.getName() + " (" + f.length() + " bytes) =====\n").getBytes(StandardCharsets.UTF_8));
        try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
            long n = r.length();
            if (n > max) {
                byte[] head = new byte[(int) Math.min(60000, max / 4)];
                r.readFully(head);
                o.write(head);
                o.write("\n[…]\n".getBytes(StandardCharsets.UTF_8));
                r.seek(n - (max - head.length));
            }
            byte[] b = new byte[65536];
            int k;
            while ((k = r.read(b)) > 0) o.write(b, 0, k);
        }
    }
}
