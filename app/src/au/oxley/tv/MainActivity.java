package au.oxley.tv;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.VideoView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.DateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

/**
 * Live-TV style cartoon channels. Whatever is on depends only on the clock, so there is nothing to
 * pause, rewind or skip. Up/down (or CH+/CH-) changes channel, OK shows what's on, digits jump to a channel.
 */
public class MainActivity extends Activity implements MediaPlayer.OnPreparedListener,
        MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener, MediaPlayer.OnInfoListener {

    /** Edit channels.json in the GitHub repo and the TV picks it up the next time the app opens. */
    static final String REMOTE = "https://raw.githubusercontent.com/jakeox-q/Oxley-tv/HEAD/channels.json";
    static final String CACHE = "channels.json";

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Set<String> bad = new HashSet<>();
    private SharedPreferences prefs;

    private VideoView video;
    private StaticView snow;
    private TextView bug, card, bNum, bName, bNow, bNext;
    private View banner;

    private Channels data;
    private int ch;                  // index into data.list
    private Channels.Item playing;
    private boolean prepared;
    private String digits = "";

    // ---------------------------------------------------------------- setup

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        prefs = getSharedPreferences("tv", MODE_PRIVATE);
        buildViews();
        data = loadLocal();
        ch = Math.max(0, data.indexOfNumber(prefs.getInt("ch", data.list.get(0).number)));
    }

    @Override protected void onResume() {
        super.onResume();
        hideSystemUi();
        tune(true);
        refreshFromInternet();
    }

    @Override protected void onPause() {
        super.onPause();
        h.removeCallbacksAndMessages(null);
        video.stopPlayback();
        playing = null;
    }

    private void buildViews() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        video = new VideoView(this);
        video.setOnPreparedListener(this);
        video.setOnCompletionListener(this);
        video.setOnErrorListener(this);
        video.setOnInfoListener(this);
        video.setFocusable(false);
        root.addView(video, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        snow = new StaticView(this);
        root.addView(snow, new FrameLayout.LayoutParams(-1, -1));

        card = text(30, Color.WHITE, true);
        card.setGravity(Gravity.CENTER);
        card.setBackgroundColor(0xFF1B2A6B);
        card.setVisibility(View.GONE);
        root.addView(card, new FrameLayout.LayoutParams(-1, -1));

        // Channel "bug" in the corner, like a 90s network logo.
        bug = text(20, 0xB3FFFFFF, true);
        bug.setShadowLayer(4, 0, 0, Color.BLACK);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        bp.setMargins(0, dp(28), dp(40), 0);
        root.addView(bug, bp);

        // Info banner along the bottom.
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(24), dp(14), dp(24), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE6101830);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(3), 0xFFFFC53D);
        b.setBackground(bg);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        bNum = text(40, 0xFFFFC53D, true);
        bName = text(30, Color.WHITE, true);
        bName.setPadding(dp(18), 0, 0, 0);
        top.addView(bNum);
        top.addView(bName);
        b.addView(top);
        bNow = text(22, Color.WHITE, false);
        bNow.setPadding(0, dp(6), 0, 0);
        bNext = text(18, 0xFFB8C4E0, false);
        b.addView(bNow);
        b.addView(bNext);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lp.setMargins(dp(48), 0, dp(48), dp(36));
        banner = b;
        banner.setVisibility(View.GONE);
        root.addView(banner, lp);

        setContentView(root);
    }

    private TextView text(int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setSingleLine(false);
        t.setMaxLines(2);
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    // ---------------------------------------------------------------- channel data

    private Channels loadLocal() {
        File f = new File(getFilesDir(), CACHE);
        try {
            if (f.exists()) return Channels.parse(read(new java.io.FileInputStream(f)));
        } catch (Exception ignored) { }
        try {
            return Channels.parse(read(getAssets().open(CACHE)));
        } catch (Exception e) {
            throw new RuntimeException("Bundled channels.json is broken", e);
        }
    }

    /** Fetches the latest channels.json. It takes effect from the next cartoon or channel change. */
    private void refreshFromInternet() {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(REMOTE).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                if (c.getResponseCode() != 200) return;
                String json = read(c.getInputStream());
                final Channels fresh = Channels.parse(json);   // only keep it if it's valid
                FileOutputStream out = new FileOutputStream(new File(getFilesDir(), CACHE));
                out.write(json.getBytes("UTF-8"));
                out.close();
                h.post(() -> {
                    int number = data.list.get(ch).number;
                    data = fresh;
                    ch = Math.max(0, data.indexOfNumber(number));
                });
            } catch (Exception ignored) {
                // No internet or a bad file: keep what we have.
            }
        }).start();
    }

    private static String read(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        for (int n; (n = in.read(buf)) > 0; ) bos.write(buf, 0, n);
        in.close();
        return bos.toString("UTF-8");
    }

    // ---------------------------------------------------------------- playback

    private final Runnable watchdog = () -> onError(null, -1, -1);
    private final Runnable retune = () -> tune(false);
    private final Runnable hideSnow = () -> snow.setVisibility(View.GONE);

    /** Play whatever this channel is showing right now. */
    private void tune(boolean showInfo) {
        h.removeCallbacks(watchdog);
        h.removeCallbacks(retune);
        card.setVisibility(View.GONE);
        Channels.Channel c = data.list.get(ch);
        bug.setText(c.number + " " + c.name.toUpperCase());
        Channels.Slot s = data.at(c, System.currentTimeMillis(), bad);
        if (s == null) {   // everything on this channel failed: likely no internet
            showCard("TECHNICAL DIFFICULTIES\n\nPLEASE STAND BY");
            bad.clear();
            h.postDelayed(retune, 30000);
            return;
        }
        if (showInfo) showBanner(c, s);
        if (playing != null && playing.url.equals(s.item.url) && video.isPlaying()) return;
        snow.setVisibility(View.VISIBLE);
        snow.invalidate();
        playing = s.item;
        prepared = false;
        video.setVideoURI(Uri.parse(s.item.url));
        video.start();
        h.postDelayed(watchdog, 30000);
    }

    @Override public void onPrepared(MediaPlayer mp) {
        h.removeCallbacks(watchdog);
        prepared = true;
        // Loading took a moment, so look at the clock again and jump to where the "broadcast" is.
        Channels.Slot s = data.at(data.list.get(ch), System.currentTimeMillis(), bad);
        if (s == null || playing == null || !s.item.url.equals(playing.url)) { tune(false); return; }
        long ms = (long) (s.offset * 1000);
        if (ms > 1500 && ms < s.item.dur * 1000 - 3000) video.seekTo((int) ms);
        h.postDelayed(hideSnow, 1200);
    }

    @Override public boolean onInfo(MediaPlayer mp, int what, int extra) {
        if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) h.postDelayed(hideSnow, 300);
        return false;
    }

    @Override public void onCompletion(MediaPlayer mp) {
        playing = null;
        tune(false);
    }

    @Override public boolean onError(MediaPlayer mp, int what, int extra) {
        h.removeCallbacks(watchdog);
        if (playing != null) bad.add(playing.url);   // treat it as missing from the lineup
        playing = null;
        video.stopPlayback();
        showCard("TECHNICAL DIFFICULTIES\n\nPLEASE STAND BY");
        h.postDelayed(retune, 3000);
        return true;   // no system error dialog
    }

    private void showCard(String msg) {
        snow.setVisibility(View.GONE);
        card.setText(msg);
        card.setVisibility(View.VISIBLE);
    }

    // ---------------------------------------------------------------- banner

    private final Runnable hideBanner = () -> banner.setVisibility(View.GONE);

    private void showBanner(Channels.Channel c, Channels.Slot s) {
        if (s == null) s = data.at(c, System.currentTimeMillis(), bad);
        bNum.setText(String.valueOf(c.number));
        bName.setText(c.name.toUpperCase());
        if (s != null) {
            DateFormat tf = android.text.format.DateFormat.getTimeFormat(this);
            Date at = new Date(System.currentTimeMillis() + (long) (s.remaining * 1000));
            bNow.setText("NOW   " + s.item.title);
            bNext.setText("NEXT  " + tf.format(at) + "  " + s.next.title);
        } else {
            bNow.setText("");
            bNext.setText("");
        }
        banner.setVisibility(View.VISIBLE);
        h.removeCallbacks(hideBanner);
        h.postDelayed(hideBanner, 6000);
    }

    // ---------------------------------------------------------------- remote

    private void changeChannel(int delta) {
        int n = data.list.size();
        goTo((ch + delta % n + n) % n);
    }

    private void goTo(int index) {
        ch = index;
        prefs.edit().putInt("ch", data.list.get(ch).number).apply();
        playing = null;
        video.stopPlayback();
        tune(true);
    }

    private final Runnable digitsDone = () -> {
        int i = -1;
        try { i = data.indexOfNumber(Integer.parseInt(digits)); } catch (NumberFormatException ignored) { }
        digits = "";
        if (i >= 0) goTo(i); else bug.setText(data.list.get(ch).number + " " + data.list.get(ch).name.toUpperCase());
    };

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        switch (k) {
            case KeyEvent.KEYCODE_VOLUME_UP: case KeyEvent.KEYCODE_VOLUME_DOWN: case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_HOME: case KeyEvent.KEYCODE_POWER:
                return super.dispatchKeyEvent(e);
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_CHANNEL_UP: case KeyEvent.KEYCODE_PAGE_UP:
                if (e.getRepeatCount() == 0) changeChannel(+1);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_CHANNEL_DOWN: case KeyEvent.KEYCODE_PAGE_DOWN:
                if (e.getRepeatCount() == 0) changeChannel(-1);
                return true;
        }
        if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) {
            digits += (char) ('0' + k - KeyEvent.KEYCODE_0);
            bug.setText(digits + "-");
            h.removeCallbacks(digitsDone);
            h.postDelayed(digitsDone, 1500);
            return true;
        }
        // OK, info, and every play/pause/skip/seek button: it's live TV, so just show what's on.
        showBanner(data.list.get(ch), null);
        return true;
    }
}
