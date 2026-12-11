package org.nfsu.android;

import java.io.File;
import android.net.Uri;
import android.content.Context;
import android.os.Bundle;
import android.view.Surface;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.SurfaceHolder;
import org.libsdl.app.SDLSurface;
import org.libsdl.app.SDLActivity;

/** SDL hosts the game, controller input and audio on Android. */
public final class GameActivity extends SDLActivity {
    private android.app.Dialog portCredits;
    private GameRumble gameRumble;

    // Invoked from the native stack; serialize commands with Activity lifecycle.
    public void setGameRumble(final int left, final int right) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (!isFinishing() && !isDestroyed() && gameRumble != null)
                    gameRumble.setSpeeds(left, right);
            }
        });
    }


    // Called through JNI on the guest thread; all window work belongs to UI.
    public void showPortCredits() {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (isFinishing() || isDestroyed()
                        || (portCredits != null && portCredits.isShowing())) return;
                raceControls.cancelInput();
                portCredits = PortCreditsDialog.show(GameActivity.this);
                portCredits.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                    @Override public void onDismiss(android.content.DialogInterface dialog) {
                        portCredits = null;
                        restoreFullscreen();
                    }
                });
            }
        });
    }

    @Override protected void onDestroy() {
        if (portCredits != null) {
            portCredits.dismiss();
            portCredits = null;
        }
        if (quickMenu != null) {
            quickMenu.dismiss();
            quickMenu = null;
        }
        if (gameRumble != null) gameRumble.setActive(false);
        if (controllerListener != null) {
            android.hardware.input.InputManager input =
                    (android.hardware.input.InputManager) getSystemService(INPUT_SERVICE);
            if (input != null) input.unregisterInputDeviceListener(controllerListener);
            controllerListener = null;
        }
        super.onDestroy();
    }

    private RaceControlsView raceControls;
    private android.widget.TextView fpsOverlay;
    private int fpsLastFrames = -1;
    private long fpsLastTime;
    private final Runnable fpsUpdate = new Runnable() {
        @Override public void run() {
            int frames;
            try {
                frames = nativePresentedFrames();
            } catch (UnsatisfiedLinkError error) {
                return; // Native library not loaded: no overlay.
            }
            long now = android.os.SystemClock.elapsedRealtime();
            if (fpsLastFrames >= 0 && now > fpsLastTime)
                fpsOverlay.setText(Math.round((frames - fpsLastFrames) * 1000f / (now - fpsLastTime)) + " FPS");
            fpsLastFrames = frames;
            fpsLastTime = now;
            fpsOverlay.postDelayed(this, 1000);
        }
    };
    private TouchLayoutStore touchLayoutStore;
    private android.view.View editorToolbar;
    private TouchPresetController touchPresets;

    private File gameDirectory() {
        File directory = getExternalFilesDir(null);
        return directory != null ? directory : getFilesDir();
    }

    /** Touch control layout editor; also opened from the quick menu. */
    void openTouchEditor() {
        if (editorToolbar != null) return;
        raceControls.beginEditing();
        android.widget.LinearLayout toolbar = new android.widget.LinearLayout(this);
        toolbar.setOrientation(android.widget.LinearLayout.VERTICAL);
        toolbar.setPadding(12, 4, 12, 4);
        toolbar.setBackgroundColor(0xEE102F40);
        android.widget.TextView title = new android.widget.TextView(this);
        title.setText(R.string.touch_editor_instructions);
        title.setPadding(8, 8, 8, 8);
        title.setOnTouchListener(new View.OnTouchListener() {
            private float offsetX, offsetY;
            @Override public boolean onTouch(View view, android.view.MotionEvent event) {
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                    offsetX = event.getRawX() - toolbar.getX();
                    offsetY = event.getRawY() - toolbar.getY();
                } else if (event.getActionMasked() == android.view.MotionEvent.ACTION_MOVE) {
                    toolbar.setX(Math.max(0, Math.min(mLayout.getWidth() - toolbar.getWidth(),
                            event.getRawX() - offsetX)));
                    toolbar.setY(Math.max(0, Math.min(mLayout.getHeight() - toolbar.getHeight(),
                            event.getRawY() - offsetY)));
                }
                return true;
            }
        });
        title.setTextColor(android.graphics.Color.WHITE);
        toolbar.addView(title);
        android.widget.LinearLayout actions = new android.widget.LinearLayout(this);
        toolbar.addView(actions);
        addEditorButton(actions, R.string.touch_editor_save, new View.OnClickListener() {
            @Override public void onClick(View view) {
                try {
                    touchLayoutStore.save(raceControls.getLayout());
                    closeTouchEditor(true);
                } catch (java.io.IOException exception) {
                    android.util.Log.e("TouchLayout", "Cannot save layout", exception);
                    android.widget.Toast.makeText(GameActivity.this,
                            R.string.touch_editor_save_failed, android.widget.Toast.LENGTH_LONG).show();
                }
            }
        });
        addEditorButton(actions, R.string.touch_editor_reset, new View.OnClickListener() {
            @Override public void onClick(View view) { raceControls.resetLayout(); }
        });
        addEditorButton(actions, R.string.touch_editor_cancel, new View.OnClickListener() {
            @Override public void onClick(View view) { closeTouchEditor(false); }
        });
        android.content.SharedPreferences editorPreferences =
                getSharedPreferences("touch-editor", MODE_PRIVATE);
        android.widget.CheckBox snap = new android.widget.CheckBox(this);
        snap.setText(R.string.touch_editor_snap_to_grid);
        snap.setTextColor(android.graphics.Color.WHITE);
        snap.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF55BCD8));
        snap.setChecked(editorPreferences.getBoolean("snap_to_grid", false));
        raceControls.setSnapToGrid(snap.isChecked());
        snap.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton button, boolean checked) {
                raceControls.setSnapToGrid(checked);
                editorPreferences.edit().putBoolean("snap_to_grid", checked).apply();
            }
        });
        toolbar.addView(snap);
        android.widget.TextView sizeLabel = new android.widget.TextView(this);
        sizeLabel.setTextColor(android.graphics.Color.WHITE);
        toolbar.addView(sizeLabel);
        android.widget.SeekBar sizeSlider = new android.widget.SeekBar(this);
        sizeSlider.setMax(Math.round((TouchLayout.MAX_SIZE - TouchLayout.MIN_SIZE)*100));
        sizeSlider.setContentDescription(getString(R.string.touch_button_size));
        toolbar.addView(sizeSlider);
        String[] buttonNames = getResources().getStringArray(R.array.touch_button_names);
        android.widget.LinearLayout opacityRow = new android.widget.LinearLayout(this);
        opacityRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.TextView opacityLabel = new android.widget.TextView(this);
        opacityLabel.setTextColor(android.graphics.Color.WHITE);
        opacityRow.addView(opacityLabel);
        android.widget.SeekBar opacitySlider = new android.widget.SeekBar(this);
        opacitySlider.setMax(100);
        opacitySlider.setContentDescription(getString(R.string.touch_button_opacity));
        opacityRow.addView(opacitySlider, new android.widget.LinearLayout.LayoutParams(
                0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        toolbar.addView(opacityRow);
        Runnable updateEditor = new Runnable() {
            @Override public void run() {
                int selected = raceControls.getSelectedButton();
                sizeSlider.setEnabled(selected >= 0);
                sizeSlider.setProgress(Math.round((raceControls.getSelectedSize() - TouchLayout.MIN_SIZE)*100));
                sizeLabel.setText(selected < 0 ? getString(R.string.touch_editor_select_button)
                        : getString(R.string.touch_button_size_percent, buttonNames[selected],
                                Math.round(raceControls.getSelectedSize()*100)));
                int opacityPercent = Math.round(raceControls.getButtonOpacity()*100);
                opacitySlider.setProgress(opacityPercent);
                opacityLabel.setText(getString(R.string.touch_button_opacity_percent, opacityPercent));
            }
        };
        raceControls.setSelectionChanged(updateEditor);
        sizeSlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar slider, int progress, boolean fromUser) {
                if (fromUser) {
                    raceControls.resizeSelected(TouchLayout.MIN_SIZE + progress/100f);
                    updateEditor.run();
                }
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar slider) { }
            @Override public void onStopTrackingTouch(android.widget.SeekBar slider) { }
        });
        opacitySlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar slider, int progress, boolean fromUser) {
                if (fromUser) {
                    raceControls.setButtonOpacity(progress/100f);
                    updateEditor.run();
                }
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar slider) { }
            @Override public void onStopTrackingTouch(android.widget.SeekBar slider) { }
        });
        updateEditor.run();
        touchPresets = new TouchPresetController(this, raceControls, gameDirectory(), updateEditor);
        addEditorButton(actions, R.string.touch_editor_presets, new View.OnClickListener() {
            @Override public void onClick(View view) { touchPresets.show(); }
        });
        editorToolbar = toolbar;
        android.widget.RelativeLayout.LayoutParams params = new android.widget.RelativeLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        params.addRule(android.widget.RelativeLayout.CENTER_HORIZONTAL);
        mLayout.addView(toolbar, params);
        updateMenuButton();
    }

    private void addEditorButton(android.widget.LinearLayout parent, int text,
            View.OnClickListener listener) {
        android.widget.Button button = new android.widget.Button(this);
        button.setText(text);
        button.setOnClickListener(listener);
        parent.addView(button);
    }

    private void closeTouchEditor(boolean save) {
        if (editorToolbar == null) return;
        mLayout.removeView(editorToolbar);
        editorToolbar = null;
        touchPresets = null;
        raceControls.setSelectionChanged(null);
        raceControls.endEditing(save);
        updateMenuButton();
    }

    @Override protected void onActivityResult(int request, int result, android.content.Intent data) {
        if (touchPresets != null && touchPresets.onActivityResult(request, result, data)) return;
        super.onActivityResult(request, result, data);
    }

    // Back opens the quick menu; leaving the game is its "Exit game" entry.
    @Override public void onBackPressed() {
        if (editorToolbar != null) closeTouchEditor(false);
        else showQuickMenu();
    }

    private android.app.Dialog quickMenu;
    private boolean selectHeld, startHeld;

    private void showQuickMenu() { showQuickMenu(Estilo.hayMando(), false); }

    private void showQuickMenu(boolean withController) { showQuickMenu(withController, false); }

    /** startSent: Select + Start already reached the game, which paused a race by itself. */
    private void showQuickMenu(boolean withController, boolean startSent) {
        if (isFinishing() || isDestroyed() || (quickMenu != null && quickMenu.isShowing())) return;
        if (raceControls != null) raceControls.cancelInput();
        if (!startSent && LauncherSettings.pauseRace(this)) {
            try {
                nativePauseRace();
            } catch (UnsatisfiedLinkError error) {
                android.util.Log.w("NFSU", "pause: " + error);
            }
        }
        selectHeld = startHeld = false;
        quickMenu = QuickMenuDialog.show(this, withController);
        updateMenuButton();
        quickMenu.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override public void onDismiss(android.content.DialogInterface dialog) {
                quickMenu = null;
                updateMenuButton();
                restoreFullscreen();
            }
        });
    }

    private static boolean fromController(android.view.KeyEvent event) {
        return event.isFromSource(android.view.InputDevice.SOURCE_GAMEPAD)
                || event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK);
    }

    // ---------------------------------------------------------------- on-screen quick-menu button
    /** A small round button for touch-only play: opens the quick menu. Drag it to move it; the place is
     *  remembered. Shown when no controller is connected (or always / never, as the player chose). */
    private android.widget.TextView menuButton;
    private android.hardware.input.InputManager.InputDeviceListener controllerListener;
    private float buttonDownX, buttonDownY, buttonOffsetX, buttonOffsetY;
    private boolean buttonDragged;

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private void createMenuButton() {
        final int size = Estilo.dp(this, 44);
        menuButton = new android.widget.TextView(this);
        menuButton.setText("☰");
        menuButton.setGravity(android.view.Gravity.CENTER);
        menuButton.setTextColor(Estilo.TEXTO);
        menuButton.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 20);
        menuButton.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        menuButton.setIncludeFontPadding(false);
        android.graphics.drawable.GradientDrawable round = new android.graphics.drawable.GradientDrawable();
        round.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        round.setColor(android.graphics.Color.argb(150, 8, 12, 22));
        round.setStroke(Estilo.dp(this, 1.5f), android.graphics.Color.argb(200, 64, 200, 255));
        menuButton.setBackground(round);
        menuButton.setAlpha(0.65f);
        menuButton.setContentDescription(Estilo.t(this, "Menú rápido", "Quick menu"));
        menuButton.setVisibility(View.GONE);
        menuButton.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                switch (e.getActionMasked()) {
                    case android.view.MotionEvent.ACTION_DOWN:
                        buttonDownX = e.getRawX(); buttonDownY = e.getRawY();
                        buttonOffsetX = v.getX() - buttonDownX; buttonOffsetY = v.getY() - buttonDownY;
                        buttonDragged = false;
                        v.setAlpha(1f);
                        v.animate().scaleX(1.15f).scaleY(1.15f).setDuration(80).start();
                        return true;
                    case android.view.MotionEvent.ACTION_MOVE:
                        if (!buttonDragged && Math.hypot(e.getRawX() - buttonDownX, e.getRawY() - buttonDownY)
                                > Estilo.dp(GameActivity.this, 12)) buttonDragged = true;
                        if (buttonDragged) placeMenuButton(e.getRawX() + buttonOffsetX, e.getRawY() + buttonOffsetY);
                        return true;
                    case android.view.MotionEvent.ACTION_UP:
                    case android.view.MotionEvent.ACTION_CANCEL:
                        v.animate().scaleX(1f).scaleY(1f).setDuration(80).start();
                        v.setAlpha(0.65f);
                        if (buttonDragged) {
                            LauncherSettings.prefs(GameActivity.this).edit()
                                    .putFloat("menu_button_x", v.getX() / Math.max(1, mLayout.getWidth() - size))
                                    .putFloat("menu_button_y", v.getY() / Math.max(1, mLayout.getHeight() - size))
                                    .apply();
                            avoidFpsOverlay();
                        } else if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                            Estilo.vibrar(GameActivity.this, LauncherSettings.touchVibration(GameActivity.this), 14);
                            showQuickMenu(false);
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        mLayout.addView(menuButton, new android.widget.RelativeLayout.LayoutParams(size, size));
        // The layout changes size (rotation, split screen): keep the button inside.
        mLayout.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l != or - ol || b - t != ob - ot) defaultMenuButtonPlace();
            }
        });
        android.hardware.input.InputManager input = (android.hardware.input.InputManager) getSystemService(INPUT_SERVICE);
        if (input != null) {
            controllerListener = new android.hardware.input.InputManager.InputDeviceListener() {
                @Override public void onInputDeviceAdded(int id) { updateMenuButton(); }
                @Override public void onInputDeviceRemoved(int id) { updateMenuButton(); }
                @Override public void onInputDeviceChanged(int id) { updateMenuButton(); }
            };
            input.registerInputDeviceListener(controllerListener, new android.os.Handler(android.os.Looper.getMainLooper()));
        }
    }

    /** Inside the screen, clear of the camera cutout. */
    private void placeMenuButton(float x, float y) {
        int size = Estilo.dp(this, 44), m = Estilo.dp(this, 4);
        int left = m, top = m, right = m, bottom = m;
        WindowInsets insets = mLayout.getRootWindowInsets();
        if (insets != null && insets.getDisplayCutout() != null) {
            android.view.DisplayCutout c = insets.getDisplayCutout();
            left += c.getSafeInsetLeft(); top += c.getSafeInsetTop();
            right += c.getSafeInsetRight(); bottom += c.getSafeInsetBottom();
        }
        menuButton.setX(Math.max(left, Math.min(x, mLayout.getWidth() - right - size)));
        menuButton.setY(Math.max(top, Math.min(y, mLayout.getHeight() - bottom - size)));
    }

    /** The place the player dragged it to, or the top right corner. */
    private void defaultMenuButtonPlace() {
        if (menuButton == null || mLayout.getWidth() == 0) return;
        int size = Estilo.dp(this, 44);
        float fx = LauncherSettings.prefs(this).getFloat("menu_button_x", -1f);
        float fy = LauncherSettings.prefs(this).getFloat("menu_button_y", -1f);
        if (fx >= 0 && fy >= 0) placeMenuButton(fx * (mLayout.getWidth() - size), fy * (mLayout.getHeight() - size));
        else placeMenuButton(mLayout.getWidth() - size - Estilo.dp(this, 14), Estilo.dp(this, 10));
        avoidFpsOverlay();
    }

    /** The FPS counter (top left) moves below the button when they would overlap. */
    private void avoidFpsOverlay() {
        if (fpsOverlay == null) return;
        boolean overlap = menuButton != null && menuButton.getVisibility() == View.VISIBLE
                && menuButton.getX() < Estilo.dp(this, 110) && menuButton.getY() < Estilo.dp(this, 36);
        fpsOverlay.setTranslationY(overlap ? menuButton.getY() + menuButton.getHeight() : 0);
    }

    /** Shows or hides the button for the player's choice, the controllers and what is on screen. */
    void updateMenuButton() {
        if (menuButton == null) return;
        int mode = LauncherSettings.menuButton(this);
        boolean busy = editorToolbar != null || (quickMenu != null && quickMenu.isShowing());
        boolean show = !busy && (mode == 1 || (mode == 0 && !Estilo.hayMando()));
        menuButton.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            menuButton.bringToFront();
            mLayout.post(new Runnable() { @Override public void run() { defaultMenuButtonPlace(); } });
        } else {
            avoidFpsOverlay();
        }
    }

    // ---------------------------------------------------------------- screenshot
    /** Copies what the game shows into Pictures/Underground (after the quick menu has gone). */
    void takeScreenshot() {
        final SDLSurface surface = mSurface;
        if (surface == null || surface.getWidth() == 0 || !surface.getHolder().getSurface().isValid()) return;
        final android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(surface.getWidth(), surface.getHeight(),
                android.graphics.Bitmap.Config.ARGB_8888);
        final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
        try {
            android.view.PixelCopy.request(surface, bitmap, new android.view.PixelCopy.OnPixelCopyFinishedListener() {
                @Override public void onPixelCopyFinished(int result) {
                    if (result != android.view.PixelCopy.SUCCESS) {
                        bitmap.recycle();
                        screenshotDone(false);
                        return;
                    }
                    new Thread(new Runnable() {
                        @Override public void run() {
                            final boolean ok = saveScreenshot(bitmap);
                            bitmap.recycle();
                            runOnUiThread(new Runnable() { @Override public void run() { screenshotDone(ok); } });
                        }
                    }, "screenshot").start();
                }
            }, ui);
        } catch (IllegalArgumentException error) {
            bitmap.recycle();
            screenshotDone(false);
        }
    }

    private boolean saveScreenshot(android.graphics.Bitmap bitmap) {
        android.content.ContentValues values = new android.content.ContentValues();
        values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "underground-" + new java.text.SimpleDateFormat(
                "yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(new java.util.Date()) + ".png");
        values.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
        values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_PICTURES + "/Underground");
        values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 1);
        android.content.ContentResolver resolver = getContentResolver();
        Uri uri = null;
        try {
            uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return false;
            try (java.io.OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null || !bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out))
                    throw new java.io.IOException("cannot write the picture");
            }
            values.clear();
            values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
            resolver.update(uri, values, null, null);
            return true;
        } catch (java.io.IOException | RuntimeException error) {
            android.util.Log.w("NFSU", "screenshot", error);
            if (uri != null) resolver.delete(uri, null, null);
            return false;
        }
    }

    private void screenshotDone(boolean ok) {
        if (isFinishing() || isDestroyed()) return;
        if (ok) Estilo.vibrar(this, Math.max(1, LauncherSettings.touchVibration(this)), 20);
        android.widget.Toast.makeText(this, ok
                ? Estilo.t(this, "📷 Captura guardada en Imágenes › Underground", "📷 Screenshot saved to Pictures › Underground")
                : Estilo.t(this, "No se pudo hacer la captura", "Could not take the screenshot"),
                android.widget.Toast.LENGTH_SHORT).show();
    }

    /** Vibration levels from the launcher or the quick menu. */
    void applyVibration() {
        if (raceControls != null) raceControls.setVibration(LauncherSettings.touchVibration(this));
        if (gameRumble != null) gameRumble.setLevel(LauncherSettings.gameVibration(this));
    }

    /** The quick menu's "Exit game": the system back behaviour this activity replaced. */
    void exitGame() {
        super.onBackPressed();
    }

    /** The quick menu's "Launcher": end this game process and show the launcher. */
    void openLauncher() {
        android.content.Intent launcher = new android.content.Intent(this, LauncherActivity.class)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(launcher);
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    /** New settings need a new native game: the launcher starts it again in a fresh :game process. */
    void restartGame() {
        android.content.Intent launcher = new android.content.Intent(this, LauncherActivity.class)
            .putExtra(LauncherActivity.EXTRA_RESTART, true)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(launcher);
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event) {
        if (editorToolbar != null) {
            if (event.getAction() == android.view.KeyEvent.ACTION_UP
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_BACK) closeTouchEditor(false);
            return true;
        }
        // Back key from any source (a handheld's Back/Select button, a remote):
        // SDL takes it as a controller button, so open the quick menu here.
        int code = event.getKeyCode();
        if (code == android.view.KeyEvent.KEYCODE_BACK) {
            if (event.getAction() == android.view.KeyEvent.ACTION_UP && !event.isCanceled())
                showQuickMenu(fromController(event) || Estilo.hayMando());
            return true;
        }
        // Controller: Select + Start together open the quick menu (Start still
        // reaches the game first, which pauses a race).
        if (code == android.view.KeyEvent.KEYCODE_BUTTON_SELECT || code == android.view.KeyEvent.KEYCODE_BUTTON_START) {
            boolean down = event.getAction() == android.view.KeyEvent.ACTION_DOWN;
            if (code == android.view.KeyEvent.KEYCODE_BUTTON_SELECT) selectHeld = down;
            else startHeld = down;
            if (down && event.getRepeatCount() == 0 && selectHeld && startHeld) {
                boolean handled = super.dispatchKeyEvent(event);
                showQuickMenu(true, true);
                return handled;
            }
        }
        return super.dispatchKeyEvent(event);
    }
    // Activity is the sole owner of system bars. SDL owns the surface/events.
    private final Runnable fullscreen = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed()) return;
            Window window = getWindow();
            window.clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN);
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            }
        }
    };

    private void restoreFullscreen() {
        View decor = getWindow().getDecorView();
        decor.removeCallbacks(fullscreen);
        // Run after SDL's initial window-style command and focus processing.
        decor.post(fullscreen);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        CrashLog.install(this);
        super.onCreate(savedInstanceState);
        // Target 36+: the back gesture and the navigation bar's back no longer
        // reach onBackPressed(); they invoke this callback instead.
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                new android.window.OnBackInvokedCallback() {
                    @Override public void onBackInvoked() { onBackPressed(); }
                });
        }
        touchLayoutStore = new TouchLayoutStore(gameDirectory());
        raceControls = new RaceControlsView(this);
        raceControls.setLayout(touchLayoutStore.load());
        raceControls.setEditorRequest(new Runnable() {
            @Override public void run() { openTouchEditor(); }
        });
        mLayout.addView(raceControls, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT));
        setFpsOverlayVisible(LauncherSettings.showFps(this));
        createMenuButton();
        Rendimiento.aplicarSostenido(this);
        restoreFullscreen();
    }

    /** FPS counter in the top-left corner; the quick menu switches it at run time. */
    void setFpsOverlayVisible(boolean show) {
        if (show && fpsOverlay == null) {
            fpsOverlay = new android.widget.TextView(this);
            fpsOverlay.setTextColor(0xFFB8E9F5);
            fpsOverlay.setTextSize(13);
            fpsOverlay.setTypeface(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD);
            fpsOverlay.setShadowLayer(3, 1, 1, android.graphics.Color.BLACK);
            fpsOverlay.setPadding(24, 12, 24, 12);
            fpsOverlay.setText("-- FPS");
            mLayout.addView(fpsOverlay, new android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
            fpsLastFrames = -1;
            fpsOverlay.post(fpsUpdate);
            if (menuButton != null && menuButton.getVisibility() == View.VISIBLE) menuButton.bringToFront();
            avoidFpsOverlay();
        } else if (!show && fpsOverlay != null) {
            fpsOverlay.removeCallbacks(fpsUpdate);
            mLayout.removeView(fpsOverlay);
            fpsOverlay = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gameRumble == null) gameRumble = new GameRumble(this);
        applyVibration();
        gameRumble.setActive(true);
        updateMenuButton();
        if (raceControls != null) raceControls.resumeControls();
        if (fpsOverlay != null) {
            fpsLastFrames = -1;
            fpsOverlay.removeCallbacks(fpsUpdate);
            fpsOverlay.post(fpsUpdate);
        }
        restoreFullscreen();
    }

    @Override
    protected void onPause() {
        // A document picker is part of the editor session, not an abandoned edit.
        if (touchPresets == null || !touchPresets.isPickingDocument()) closeTouchEditor(false);
        if (raceControls != null) raceControls.pauseControls();
        if (fpsOverlay != null) fpsOverlay.removeCallbacks(fpsUpdate);
        if (gameRumble != null) gameRumble.setActive(false);
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) restoreFullscreen();
        else if (raceControls != null) raceControls.cancelInput();
    }

    private static native int nativePresentedFrames();
    // Quick menu (recomp_manual.c, android_perf_hint.c).
    static native int nativeOptionCount();
    static native String nativeOptionLabel(int index);
    static native String[] nativeOptionValues(int index);
    static native int nativeOptionGet(int index);
    static native void nativeOptionSet(int index, int value);
    static native void nativeSetFastCores(boolean on);
    static native boolean nativeTouchWithController();
    static native void nativeSetTouchWithController(boolean on);
    /** Types the game's own cheat code for player one (recomp_manual.c, android_input.c). */
    static native int nativeCheat(String sequence, int delayMs);
    /** Presses Start for the player during a race (the game's pause menu); 1 if it did. */
    static native int nativePauseRace();
    /** Master volume 0..100, applied at once. */
    static native void nativeSetVolume(int percent);

    private static native void nativeSurfaceChanged(Surface surface, int width, int height);

    @Override
    protected SDLSurface createSDLSurface(Context context) {
        return new SDLSurface(context) {
            @Override
            public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
                nativeSurfaceChanged(holder.getSurface(), width, height);
                super.surfaceChanged(holder, format, width, height);
                if (GameActivity.this.hasWindowFocus()) restoreFullscreen();
            }

            @Override
            public void surfaceDestroyed(SurfaceHolder holder) {
                nativeSurfaceChanged(null, 0, 0);
                super.surfaceDestroyed(holder);
            }
        };
    }

    @Override
    protected String[] getLibraries() {
        return new String[] { "c++_shared", "SDL2", "nfsu2_recomp" };
    }

    /**
     * Automatic picture format: unless the launcher or nfsu1x_env.txt sets
     * RECOMP_WIDESCREEN, screens narrower than 3:2 (4:3, 5:4) get the
     * original 4:3 picture instead of a letterboxed 16:9 one.
     */
    private void chooseAspect() {
        try {
            if (new LauncherSettings(this).load().env.containsKey("RECOMP_WIDESCREEN")) return;
        } catch (java.io.IOException exception) {
            android.util.Log.w("NFSU", "Cannot read launcher settings", exception);
        }
        android.graphics.Rect bounds = getWindowManager().getMaximumWindowMetrics().getBounds();
        float ratio = (float) Math.max(bounds.width(), bounds.height())
            / Math.max(1, Math.min(bounds.width(), bounds.height()));
        try {
            android.system.Os.setenv("RECOMP_WIDESCREEN", ratio < 1.45f ? "0" : "1", true);
        } catch (android.system.ErrnoException exception) {
            android.util.Log.w("NFSU", "Cannot set RECOMP_WIDESCREEN", exception);
        }
    }

    @Override
    protected String[] getArguments() {
        File root = gameDirectory();
        String selected = LauncherSettings.prefs(this).getString("tree", null);
        if (selected == null) throw new IllegalStateException("Папка игры не выбрана");
        chooseAspect();
        SafAccess.configure(getContentResolver(), Uri.parse(selected));
        SafAccess.bindNative();
        return new String[] { "/saf-game", root.getAbsolutePath() };
    }
}
