package org.dnttk.recomp;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.hardware.input.InputManager;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;

/**
 * On-screen controls over the game's picture. They drive a virtual gamepad
 * (android_port.c), so every button here is a pad button and takes the action
 * the pad bindings give it.
 *
 * Layouts: "dual" is a pad's two sticks (left moves, right looks); "single"
 * is one stick that walks and turns, with a button on each side of it that
 * side-steps a few paces to dodge; a finger on the right side, FIRE included,
 * looks about and aims by dragging: the view turns by as much as the finger
 * travels and stays there when it stops (a stick keeps turning while it is
 * held off centre). Walking again with no finger there levels the view. While the game shows a menu the controls
 * are a menu's: four arrows, OK and BACK. SHOW: "auto" hides the controls while a real gamepad is
 * connected, "on" always shows them, "off" never.
 */
public class TouchPad extends View implements InputManager.InputDeviceListener {
    public static final String PREFS = "touch";
    // SDL gamepad buttons.
    private static final int SOUTH = 0, EAST = 1, WEST = 2, NORTH = 3, BACK = 4, START = 6, LSTICK = 7, RSTICK = 8,
        LSHOULDER = 9, RSHOULDER = 10, DUP = 11, DDOWN = 12, DLEFT = 13, DRIGHT = 14;
    // Not pad buttons: the triggers and the two dodge steps.
    private static final int LTRIGGER = 100, RTRIGGER = 101, DODGE_LEFT = 102, DODGE_RIGHT = 103;
    private static final long DODGE_MS = 320;
    private static final float SINGLE_X = 4.6f;   // where the one stick rests, in units from the left

    private static final class Button {
        final String label; final int code; final float x, y, r;   // x, y from the right/top edge, in units
        final boolean left;
        int pointer = -1;
        Button(String label, int code, float x, float y, float r, boolean left) {
            this.label = label; this.code = code; this.x = x; this.y = y; this.r = r; this.left = left;
        }
    }
    private static final class Stick {
        int pointer = -1; float ox, oy, x, y;
    }

    private final ArrayList<Button> play = new ArrayList<>(), menuButtons = new ArrayList<>();
    private ArrayList<Button> buttons = play;
    private boolean menu;
    /** A movie plays: nothing is drawn and a touch anywhere is START, which skips it. */
    private boolean movie;
    private int touches;
    private final Stick left = new Stick(), right = new Stick();
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean single;
    private final String show;
    private final InputManager inputs;
    private boolean shown;
    private long dodgeUntil; private int dodgeSide;
    private float unit = 1;

    static native void nativeState(boolean shown, int lx, int ly, int rx, int ry, int lt, int rt, int buttons, boolean level);
    /** One stick: the look finger travelled this far, in mouse counts. */
    static native void nativeLook(float dx, float dy);
    /** A drag across the whole width of the screen turns the view this many counts (0.12 degrees each: a full turn). */
    private static final float LOOK_COUNTS = 3000f;
    /** Whether the game shows a menu now. */
    static native int nativeMenu();

    public TouchPad(Context context) {
        super(context);
        SharedPreferences p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        single = "single".equals(p.getString("layout", "dual"));
        show = p.getString("show", "auto");
        int alpha = p.getInt("opacity", 45) * 255 / 100;
        ring.setStyle(Paint.Style.STROKE); ring.setColor(0xffffffff); ring.setAlpha(alpha);
        fill.setStyle(Paint.Style.FILL); fill.setColor(0xffffffff);
        text.setColor(0xffffffff); text.setAlpha(Math.min(255, alpha + 60)); text.setTextAlign(Paint.Align.CENTER);
        // The right hand: fire under the thumb, the rest around it.
        add("FIRE", RTRIGGER, 2.5f, 9.3f, 1.6f, false);
        add("JUMP", SOUTH, 5.5f, 11.0f, 1.1f, false);
        add("USE", WEST, 5.3f, 8.6f, 1.0f, false);
        add("CROUCH", EAST, 1.5f, 6.3f, 1.0f, false);
        add("GRAB", LTRIGGER, 3.9f, 6.2f, 1.0f, false);
        add("KICK", RSTICK, 7.5f, 10.0f, 0.85f, false);
        // The top row: weapons and items on the right, the rest on the left.
        add("W-", LSHOULDER, 8.9f, 1.3f, 0.85f, false);
        add("W+", RSHOULDER, 6.9f, 1.3f, 0.85f, false);
        add("I-", DLEFT, 4.7f, 1.3f, 0.8f, false);
        add("ITEM", DUP, 2.9f, 1.3f, 0.8f, false);
        add("I+", DRIGHT, 1.1f, 1.3f, 0.8f, false);
        add("PAUSE", START, 1.3f, 1.3f, 0.85f, true);
        add("VIEW", BACK, 3.4f, 1.3f, 0.85f, true);
        add("JET", DDOWN, 5.5f, 1.3f, 0.85f, true);
        add("HOLST", NORTH, 7.6f, 1.3f, 0.85f, true);
        if (single) {
            // A side-step on each side of the stick.
            add("<", DODGE_LEFT, SINGLE_X - 3.2f, 9.6f, 1.0f, true);
            add(">", DODGE_RIGHT, SINGLE_X + 3.2f, 9.6f, 1.0f, true);
        }
        // A menu: arrows under the left thumb, OK and BACK under the right.
        buttons = menuButtons;
        add("\u25B2", DUP, 3.6f, 6.4f, 1.05f, true);
        add("\u25BC", DDOWN, 3.6f, 10.6f, 1.05f, true);
        add("\u25C0", DLEFT, 1.5f, 8.5f, 1.05f, true);
        add("\u25B6", DRIGHT, 5.7f, 8.5f, 1.05f, true);
        add("OK", SOUTH, 2.6f, 9.6f, 1.6f, false);
        add("BACK", NORTH, 6.1f, 10.2f, 1.2f, false);
        add("\u25A1", WEST, 5.6f, 7.6f, 0.8f, false);
        add("\u25CB", EAST, 2.2f, 6.4f, 0.8f, false);
        add("START", START, 1.3f, 1.3f, 0.85f, true);
        buttons = play;
        inputs = (InputManager) context.getSystemService(Context.INPUT_SERVICE);
    }

    private void add(String label, int code, float x, float y, float r, boolean left) {
        buttons.add(new Button(label, code, x, y, r, left));
    }

    /** A real pad: an external device with sticks. */
    private static boolean realGamepad() {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice d = InputDevice.getDevice(id);
            if (d == null || d.isVirtual()) continue;
            int s = d.getSources();
            if ((s & InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK) continue;
            if (d.getMotionRange(MotionEvent.AXIS_X, InputDevice.SOURCE_JOYSTICK) != null) return true;
        }
        return false;
    }

    private void decide() {
        boolean want = "on".equals(show) || ("auto".equals(show) && !realGamepad());
        if (want == shown) return;
        shown = want;
        setVisibility(shown ? VISIBLE : INVISIBLE);
        release();
        send();
    }
    private void release() {
        left.pointer = right.pointer = -1; left.x = left.y = right.x = right.y = 0;
        for (Button b : play) b.pointer = -1;
        for (Button b : menuButtons) b.pointer = -1;
        dodgeUntil = 0;
        touches = 0;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        inputs.registerInputDeviceListener(this, null);
        decide();
        // The game starts SDL's gamepads a moment after the view exists.
        postDelayed(pulse, 500);
    }
    @Override protected void onDetachedFromWindow() {
        inputs.unregisterInputDeviceListener(this);
        removeCallbacks(pulse);
        super.onDetachedFromWindow();
    }
    @Override public void onInputDeviceAdded(int id) { decide(); }
    @Override public void onInputDeviceRemoved(int id) { decide(); }
    @Override public void onInputDeviceChanged(int id) { decide(); }

    /** Keeps the virtual pad alive and ends a dodge step on time. */
    private final Runnable pulse = new Runnable() {
        @Override public void run() {
            boolean now = menu, film = movie;
            try { int m = nativeMenu(); now = m != 0; film = m == 2; } catch (UnsatisfiedLinkError e) { /* the game's library is not loaded yet */ }
            if (now != menu || film != movie) {
                menu = now;
                movie = film;
                release();
                buttons = menu ? menuButtons : play;
                invalidate();
            }
            send();
            postDelayed(this, dodgeUntil > SystemClock.uptimeMillis() ? 16 : 120);
        }
    };

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        unit = h / 13f;
        ring.setStrokeWidth(unit * 0.07f);
    }
    private float cx(Button b) { return b.left ? b.x * unit : getWidth() - b.x * unit; }
    private float cy(Button b) { return b.y * unit; }
    private float stickRange() { return unit * 1.9f; }
    private float restX() { return (single ? SINGLE_X : 3.2f) * unit; }
    private float restY() { return getHeight() - 3.4f * unit; }

    @Override protected void onDraw(Canvas c) {
        if (!shown || movie) return;
        for (Button b : buttons) {
            float r = b.r * unit;
            fill.setAlpha(b.pointer >= 0 ? 110 : 28);
            c.drawCircle(cx(b), cy(b), r, fill);
            c.drawCircle(cx(b), cy(b), r, ring);
            text.setTextSize(Math.min(r * 0.62f, r * 2.6f / Math.max(2, b.label.length())));
            c.drawText(b.label, cx(b), cy(b) - (text.ascent() + text.descent()) / 2, text);
        }
        if (menu) return;
        drawStick(c, left, restX(), restY());
        if (!single) drawStick(c, right, getWidth() - 11.6f * unit, restY());
    }
    private void drawStick(Canvas c, Stick s, float restX, float restY) {
        float ox = s.pointer >= 0 ? s.ox : restX, oy = s.pointer >= 0 ? s.oy : restY, range = stickRange();
        c.drawCircle(ox, oy, range, ring);
        fill.setAlpha(s.pointer >= 0 ? 110 : 40);
        c.drawCircle(ox + s.x * range, oy + s.y * range, range * 0.42f, fill);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!shown) return false;
        int action = e.getActionMasked(), index = e.getActionIndex(), id = e.getPointerId(index);
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            down(id, e.getX(index), e.getY(index));
        } else if (action == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < e.getPointerCount(); ++i) move(e.getPointerId(i), e.getX(i), e.getY(i));
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            up(id);
        } else if (action == MotionEvent.ACTION_CANCEL) {
            release();
        }
        send();
        invalidate();
        return true;
    }

    private void down(int id, float x, float y) {
        if (movie) { touches++; return; }
        for (Button b : buttons) {
            float dx = x - cx(b), dy = y - cy(b), r = b.r * unit * 1.15f;
            if (dx * dx + dy * dy > r * r) continue;
            b.pointer = id;
            if (b.code == DODGE_LEFT || b.code == DODGE_RIGHT) {
                dodgeSide = b.code == DODGE_LEFT ? -1 : 1;
                dodgeUntil = SystemClock.uptimeMillis() + DODGE_MS;
                removeCallbacks(pulse); post(pulse);
            }
            // One stick: the finger that fires also aims.
            if (single && !menu && b.code == RTRIGGER && right.pointer < 0) {
                right.pointer = id; right.ox = x; right.oy = y; right.x = right.y = 0;
            }
            return;
        }
        // A stick starts wherever the thumb lands, in its half of the screen.
        if (menu) return;
        Stick s = x < getWidth() / 2f ? left : right;
        if (s.pointer >= 0) return;
        s.pointer = id; s.ox = x; s.oy = y; s.x = s.y = 0;
        if (single && s == left) {
            // Between its two buttons the one stick stays where it is drawn.
            s.ox = restX(); s.oy = restY();
            move(id, x, y);
        }
    }
    private void move(int id, float x, float y) {
        for (Stick s : new Stick[] { left, right }) {
            if (s.pointer != id) continue;
            if (single && s == right) {
                // Dragged, not held: only the travel since the last report counts.
                float k = LOOK_COUNTS / Math.max(1, getWidth());
                try { nativeLook((x - s.ox) * k, (y - s.oy) * k); } catch (UnsatisfiedLinkError e) { /* not loaded yet */ }
                s.ox = x; s.oy = y;
                continue;
            }
            float dx = (x - s.ox) / stickRange(), dy = (y - s.oy) / stickRange();
            float len = (float) Math.hypot(dx, dy);
            if (len > 1) { dx /= len; dy /= len; }
            s.x = dx; s.y = dy;
        }
    }
    private void up(int id) {
        if (touches > 0) touches--;
        for (Button b : play) if (b.pointer == id) b.pointer = -1;
        for (Button b : menuButtons) if (b.pointer == id) b.pointer = -1;
        for (Stick s : new Stick[] { left, right }) if (s.pointer == id) { s.pointer = -1; s.x = s.y = 0; }
    }

    private static int axis(float v) { return Math.round(Math.max(-1, Math.min(1, v)) * 32767); }

    private void send() {
        int mask = 0, lt = 0, rt = 0;
        for (Button b : buttons) {
            if (b.pointer < 0) continue;
            if (b.code == LTRIGGER) lt = 1;
            else if (b.code == RTRIGGER) rt = 1;
            else if (b.code < 32) mask |= 1 << b.code;
        }
        if (movie) mask = touches > 0 ? 1 << START : 0;
        float lx = left.x, ly = left.y, rx = right.x, ry = right.y;
        if (single) {
            // One stick walks and turns; the dodge buttons side-step for a moment.
            // (A finger on the right side looks by dragging: nativeLook.)
            rx = left.x; ry = 0; lx = 0;
            if (dodgeUntil > SystemClock.uptimeMillis()) lx = dodgeSide;
        }
        // Walking with no finger on the look side: the game levels the view.
        boolean level = single && !menu && !movie && right.pointer < 0 && Math.abs(left.y) > 0.3f;
        try {
            nativeState(shown, axis(lx), axis(ly), axis(rx), axis(ry), lt, rt, mask, level);
        } catch (UnsatisfiedLinkError e) {
            // The game's library is not loaded yet.
        }
    }
}
