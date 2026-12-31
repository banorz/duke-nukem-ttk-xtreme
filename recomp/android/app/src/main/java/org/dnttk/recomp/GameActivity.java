package org.dnttk.recomp;

import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.os.Build;
import android.os.Bundle;
import android.system.Os;
import android.util.Log;
import android.view.Choreographer;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.ViewGroup;
import org.libsdl.app.SDLActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

/** The game itself: SDL's activity, with the launch options a desktop launcher passes. */
public class GameActivity extends SDLActivity {
    /** A game is open (perhaps behind another app): the first screen goes straight back to it. */
    static volatile boolean running;

    private File base() { return getExternalFilesDir(null); }

    @Override protected String[] getLibraries() { return new String[] { "main" }; }

    /** The GRAPHICS grades of the game's own menu (game_menu.cpp, grade_rows): what each one sets. */
    private static final String[][] GRADES = {
        // grade, resolution, lighting, live shadows, draw distance
        { "simple", "2", "off", "simple", "original" },
        { "balanced", "2", "on", "simple", "extended" },
        { "pretty", "3", "relit", "smooth", "extended" },
        { "ultra", "4", "relit", "smooth", "extended" },
    };

    private String[] grade() {
        String wanted = getSharedPreferences(TouchPad.PREFS, MODE_PRIVATE).getString("graphics", "balanced");
        for (String[] g : GRADES) if (g[0].equals(wanted)) return g;
        return GRADES[1];
    }

    @Override protected String[] getArguments() {
        String b = base().getAbsolutePath();
        return new String[] {
            "--game", b + "/game.toml",
            "--disc", b + "/disc/time-to-kill.cue",
            "--memcard-dir", b + "/saves",
            "--renderer", "opengl",   // the one renderer: its calls run on the Vulkan device (gl_remote.h)
            "--internal-scale", grade()[1],
            "--display", "borderless",
            "--fullscreen-mode", "borderless",
            "--no-launcher"
        };
    }

    /** Always landscape, whatever the window asks for. */
    @Override public void setOrientationBis(int w, int h, boolean resizable, String hint) {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
    }

    /** env.txt (KEY=VALUE lines) is the profile a desktop launch gives as environment. */
    @Override protected void onCreate(Bundle state) {
        // env.local.txt: a developer's own additions, never packaged.
        for (String name : new String[] { "env.txt", "env.local.txt" }) {
            File env = new File(base(), name);
            if (!env.exists() && name.contains("local")) continue;
            try (BufferedReader r = new BufferedReader(new FileReader(env))) {
                for (String line; (line = r.readLine()) != null; ) {
                    int eq = line.indexOf('=');
                    if (eq <= 0 || line.startsWith("#")) continue;
                    Os.setenv(line.substring(0, eq).trim(), line.substring(eq + 1).trim(), true);
                }
            } catch (Exception e) {
                Log.w("dnttk", "no " + name + ": " + e);
            }
        }
        // Options of the app's own first screen win over the packaged profile.
        SharedPreferences prefs = getSharedPreferences(TouchPad.PREFS, MODE_PRIVATE);
        try {
            String aim = prefs.getString("aim_assist", "original-lock");
            Os.setenv("DNTTK_AIM_ASSIST", aim, true);
            // The original's lock shows its marker on the enemy it holds, as on the console.
            if (aim.equals("original-lock")) Os.setenv("DNTTK_RED_DOT", "1", true);
            Os.setenv("DNTTK_FRAME_RATE", prefs.getString("frame_rate", "original"), true);
            String[] g = grade();
            Os.setenv("DNTTK_GRAPHICS", g[0], true);
            Os.setenv("DNTTK_LIGHTS", g[2], true);
            Os.setenv("DNTTK_SHADOW_EDGES", g[3], true);
            Os.setenv("DNTTK_DRAW_DISTANCE", g[4], true);
            Os.setenv("DNTTK_MENU_PRESENTATION", "renderer=opengl,internal_scale=" + g[1] + ",display=fullscreen,output_filter=linear", true);
        } catch (Exception e) {
            Log.w("dnttk", "aim assist: " + e);
        }
        super.onCreate(state);
        // The library is loaded now, by this thread; the game will run in another (see psx_rl_loader_keep).
        try { nativeLoaded(); } catch (UnsatisfiedLinkError e) { Log.w("dnttk", "startup values: " + e); }
        running = true;
        // The renderer draws from its own thread and has to know which window is the app's now:
        // Android takes it away in the background and gives another on the way back.
        if (mSurface != null) {
            SurfaceHolder holder = mSurface.getHolder();
            holder.addCallback(new SurfaceHolder.Callback() {
                @Override public void surfaceCreated(SurfaceHolder h) { rate(h.getSurface()); nativeSurface(h.getSurface()); }
                @Override public void surfaceChanged(SurfaceHolder h, int format, int width, int height) { }
                @Override public void surfaceDestroyed(SurfaceHolder h) { nativeSurface(null); }
            });
            if (holder.getSurface() != null && holder.getSurface().isValid()) { rate(holder.getSurface()); nativeSurface(holder.getSurface()); }
        }
        if (mLayout != null) {
            mLayout.addView(new TouchPad(this), new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
    }

    private static native void nativeLoaded();
    private static native void nativeSurface(Surface surface);
    private static native void nativeVsync(long nanos);

    /** The display's refreshes, for the game to place each picture in its own (display_clock.h). */
    private final Choreographer.FrameCallback vsync = new Choreographer.FrameCallback() {
        @Override public void doFrame(long nanos) {
            try { nativeVsync(nanos); } catch (UnsatisfiedLinkError e) { /* the game's library is not loaded yet */ }
            Choreographer.getInstance().postFrameCallback(this);
        }
    };
    @Override protected void onResume() {
        super.onResume();
        Choreographer.getInstance().removeFrameCallback(vsync);
        Choreographer.getInstance().postFrameCallback(vsync);
    }
    @Override protected void onPause() {
        Choreographer.getInstance().removeFrameCallback(vsync);
        super.onPause();
    }
    /** The game shows 60 pictures a second at most: an adaptive display then runs at 60 or a multiple. */
    private static void rate(Surface surface) {
        if (Build.VERSION.SDK_INT >= 30 && surface != null && surface.isValid()) {
            try { surface.setFrameRate(60f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT); } catch (Exception e) { Log.w("dnttk", "frame rate: " + e); }
        }
    }

    @Override protected void onDestroy() {
        running = false;
        super.onDestroy();
    }
}
