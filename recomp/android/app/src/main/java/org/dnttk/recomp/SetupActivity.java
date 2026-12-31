package org.dnttk.recomp;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;

/**
 * First screen: puts the packaged files in the app's folder and, when the disc
 * image is not there yet, has the player pick their own dump (the .bin). The
 * image is copied, its cue written and the game executable taken out of it,
 * as the desktop launcher prepares disc/.
 */
public class SetupActivity extends Activity {
    private static final int PICK = 1;
    private static final long DISC_BYTES = 449772960L;
    private static final String EXE = "SLUS_005.83";
    private TextView status;
    private Button pick, play;
    private LinearLayout options;

    private File base() { return getExternalFilesDir(null); }
    private File disc() { return new File(base(), "disc"); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (GameActivity.running) {
            // The app's icon was tapped while a game waits in the background.
            startActivity(new Intent(this, GameActivity.class));
            finish();
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(64, 64, 64, 64);
        status = new TextView(this);
        status.setTextSize(18);
        status.setGravity(Gravity.CENTER);
        pick = new Button(this);
        pick.setText("Choose the disc image (.bin)");
        pick.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, PICK);
        });
        play = new Button(this);
        play.setText("PLAY");
        play.setTextSize(22);
        play.setOnClickListener(v -> play());
        options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        option("Touch controls", "show", new String[] { "auto", "on", "off" },
            new String[] { "Automatic: hidden while a gamepad is connected", "Always shown", "Off" });
        option("Touch layout", "layout", new String[] { "dual", "single" },
            new String[] { "Two sticks, as a gamepad", "One stick: dodge buttons, aim with the right thumb" });
        // 30 first, the default: on the phones tried 60 does not hold (README).
        option("Frame rate", "frame_rate", new String[] { "original", "60" },
            new String[] { "30, as the original", "60: experimental; too heavy with Ultra graphics" });
        option("Auto-aim", "aim_assist", new String[] { "original-lock", "eduke32", "hitscan", "off" },
            new String[] { "As the original game: locks on", "Soft, as EDuke32", "Bullets only", "Off" });
        option("Graphics", "graphics", new String[] { "balanced", "simple", "pretty", "ultra" },
            new String[] { "Balanced: light from shots and blasts", "Simple: the original look, lightest",
                           "Pretty: lamps and shadows, sharper", "Ultra: lamps and shadows, sharpest" });
        option("Touch opacity", "opacity", new String[] { "25", "45", "70" }, new String[] { "Light", "Medium", "Strong" });
        box.addView(status);
        box.addView(pick);
        box.addView(options);
        box.addView(play);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        try {
            copyAssets("", base());
        } catch (Exception e) {
            status.setText("Could not prepare the game files: " + e);
            pick.setEnabled(false);
            return;
        }
        if (ready()) { showReady(); return; }
        options.setVisibility(View.GONE);
        play.setVisibility(View.GONE);
        status.setText("Duke Nukem: Time to Kill (SLUS-00583)\n\nChoose your own dump of the disc: the .bin file.\nIt is copied into the app's folder (about 450 MB).\n");
    }

    private boolean ready() {
        return new File(disc(), "time-to-kill.bin").length() > 0 && new File(disc(), "time-to-kill.cue").exists()
            && new File(disc(), EXE).length() > 0;
    }

    private void showReady() {
        status.setText("Duke Nukem: Time to Kill\n");
        pick.setVisibility(View.GONE);
        options.setVisibility(View.VISIBLE);
        play.setVisibility(View.VISIBLE);
    }

    /** One saved choice: a label and a drop-down. The opacity is stored as a number. */
    private void option(String label, final String key, final String[] values, String[] names) {
        final SharedPreferences prefs = getSharedPreferences(TouchPad.PREFS, MODE_PRIVATE);
        final boolean number = key.equals("opacity");
        String now = number ? String.valueOf(prefs.getInt(key, 45)) : prefs.getString(key, values[0]);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 12, 0, 12);
        TextView name = new TextView(this);
        name.setText(label);
        name.setTextSize(16);
        name.setWidth((int) (180 * getResources().getDisplayMetrics().density));
        Spinner pickOne = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        pickOne.setAdapter(adapter);
        for (int i = 0; i < values.length; ++i) if (values[i].equals(now)) pickOne.setSelection(i);
        pickOne.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int at, long id) {
                if (number) prefs.edit().putInt(key, Integer.parseInt(values[at])).apply();
                else prefs.edit().putString(key, values[at]).apply();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        row.addView(name);
        row.addView(pickOne);
        options.addView(row);
    }

    private void play() {
        startActivity(new Intent(this, GameActivity.class));
        finish();
    }

    /** Packaged files, newer than the ones in place when the app was updated. */
    private void copyAssets(String path, File to) throws Exception {
        AssetManager am = getAssets();
        String[] names = am.list(path);
        if (names == null || names.length == 0) return;
        to.mkdirs();
        for (String n : names) {
            String child = path.isEmpty() ? n : path + "/" + n;
            // The platform adds folders of its own to every APK's assets.
            if (path.isEmpty() && (n.equals("images") || n.equals("webkit") || n.equals("sounds") || n.equals("geoid_height_map"))) continue;
            String[] sub = am.list(child);
            if (sub != null && sub.length > 0) { copyAssets(child, new File(to, n)); continue; }
            try (InputStream in = am.open(child); OutputStream out = new FileOutputStream(new File(to, n))) {
                byte[] buf = new byte[1 << 16];
                for (int k; (k = in.read(buf)) > 0; ) out.write(buf, 0, k);
            }
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK || result != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        pick.setEnabled(false);
        new Thread(() -> {
            String error = null;
            try { importDisc(uri); } catch (Exception e) { error = String.valueOf(e.getMessage() != null ? e.getMessage() : e); }
            final String message = error;
            runOnUiThread(() -> {
                if (message == null) { showReady(); return; }
                status.setText("That file was not accepted: " + message + "\n");
                pick.setEnabled(true);
            });
        }).start();
    }

    private void say(final String text) { runOnUiThread(() -> status.setText(text)); }

    private void importDisc(Uri uri) throws Exception {
        disc().mkdirs();
        File part = new File(disc(), "time-to-kill.bin.part"), bin = new File(disc(), "time-to-kill.bin");
        long done = 0;
        try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(part)) {
            byte[] buf = new byte[1 << 20];
            int last = -1;
            for (int k; (k = in.read(buf)) > 0; ) {
                out.write(buf, 0, k);
                done += k;
                int pct = (int) (done * 100 / DISC_BYTES);
                if (pct != last) { last = pct; say("Copying the disc image: " + Math.min(pct, 100) + "%\n"); }
            }
        }
        try {
            if (done % 2352 != 0) throw new Exception("not a raw 2352-byte-sector image (pick the .bin, not the .cue)");
            byte[] exe = readFile(part, EXE + ";1");
            if (exe == null) throw new Exception("no " + EXE + " on this disc (another game or region)");
            try (OutputStream out = new FileOutputStream(new File(disc(), EXE))) { out.write(exe); }
        } catch (Exception e) {
            part.delete();
            throw e;
        }
        if (!part.renameTo(bin)) throw new Exception("could not store the image");
        try (OutputStream out = new FileOutputStream(new File(disc(), "time-to-kill.cue"))) {
            out.write("FILE \"time-to-kill.bin\" BINARY\n  TRACK 01 MODE2/2352\n    INDEX 01 00:00:00\n".getBytes("US-ASCII"));
        }
    }

    /** One 2048-byte block of a MODE2/2352 image. */
    private static void block(RandomAccessFile f, long lba, byte[] out) throws Exception {
        f.seek(lba * 2352 + 24);
        f.readFully(out, 0, 2048);
    }
    private static int le32(byte[] b, int o) {
        return (b[o] & 255) | (b[o + 1] & 255) << 8 | (b[o + 2] & 255) << 16 | (b[o + 3] & 255) << 24;
    }
    /** A file of the ISO 9660 root directory. */
    private static byte[] readFile(File image, String name) throws Exception {
        try (RandomAccessFile f = new RandomAccessFile(image, "r")) {
            byte[] s = new byte[2048];
            block(f, 16, s);
            if (s[1] != 'C' || s[2] != 'D' || s[3] != '0' || s[4] != '0' || s[5] != '1') return null;
            int dir = le32(s, 156 + 2), dirBytes = le32(s, 156 + 10);
            for (int b = 0; b * 2048 < dirBytes; ++b) {
                block(f, dir + b, s);
                for (int o = 0; o < 2048 && (s[o] & 255) != 0; o += s[o] & 255) {
                    int n = s[o + 32] & 255;
                    if (!new String(s, o + 33, n, "US-ASCII").equals(name)) continue;
                    int at = le32(s, o + 2), size = le32(s, o + 10);
                    if (size <= 0 || size > (16 << 20)) return null;
                    byte[] out = new byte[size], blk = new byte[2048];
                    for (int got = 0, k = 0; got < size; got += 2048, ++k) {
                        block(f, at + k, blk);
                        System.arraycopy(blk, 0, out, got, Math.min(2048, size - got));
                    }
                    return out;
                }
            }
        }
        return null;
    }
}
