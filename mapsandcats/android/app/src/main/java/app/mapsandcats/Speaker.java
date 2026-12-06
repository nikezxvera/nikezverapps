package app.mapsandcats;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Set;

/**
 * The phone's text-to-speech engine, shared by the phone screen and the car screen.
 * Speaks as navigation guidance: asks for audio focus so music ducks, and for a language other than the
 * phone's own picks the best installed voice (a Chinese place name gets a Chinese voice, not an accent).
 */
final class Speaker {
    private static Speaker inst;
    static synchronized Speaker get(Context c) {
        if (inst == null) inst = new Speaker(c.getApplicationContext());
        return inst;
    }

    private final Context ctx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayDeque<String[]> queue = new ArrayDeque<>(); // {text, languageTag or ""}
    private final AudioManager audio;
    private TextToSpeech tts;
    private volatile boolean ready = false;
    private Locale defaultLocale = Locale.getDefault();
    private int utt = 0;
    private boolean hasFocus = false;
    private AudioFocusRequest focusReq;
    private static final AudioAttributes NAV_ATTRS = new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)   // ducks music like a real nav app
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();

    private Speaker(Context c) {
        ctx = c;
        audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        tts = new TextToSpeech(c, status -> {
            if (status != TextToSpeech.SUCCESS) return;
            try { if (tts.getVoice() != null) defaultLocale = tts.getVoice().getLocale(); } catch (Exception ignored) {}
            tts.setAudioAttributes(NAV_ATTRS);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { main.post(Speaker.this::next); }
                @Override public void onError(String id) { main.post(Speaker.this::next); }
            });
            ready = true;
        });
    }

    boolean ready() { return ready; }

    void stop() {
        main.post(() -> { queue.clear(); if (ready) tts.stop(); giveBackFocus(); });
    }

    /** json: [{"text":"...","lang":"ja-JP"}, ...]  Segments are spoken one after another, replacing anything still queued. */
    void speak(String json) {
        main.post(() -> {
            if (!ready) return;
            try {
                JSONArray a = new JSONArray(json);
                queue.clear(); tts.stop();
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    queue.add(new String[]{o.getString("text"), o.optString("lang", "")});
                }
                next();
            } catch (Exception ignored) {}
        });
    }

    private void next() {
        if (!ready) return;
        String[] s = queue.poll();
        if (s == null) { giveBackFocus(); return; }
        takeFocus();
        Locale want = s[1].isEmpty() ? defaultLocale : Locale.forLanguageTag(s[1]);
        int avail = tts.isLanguageAvailable(want);
        Locale use = avail >= TextToSpeech.LANG_AVAILABLE ? want : defaultLocale;
        tts.setLanguage(use);
        // The phone's own language keeps the voice chosen in Android settings; any other language gets the best installed voice.
        if (!use.getLanguage().equals(defaultLocale.getLanguage())) {
            Voice v = bestVoice(use);
            if (v != null) try { tts.setVoice(v); } catch (Exception ignored) {}
        }
        tts.speak(s[0], TextToSpeech.QUEUE_FLUSH, null, "mc" + (utt++));
    }

    private Voice bestVoice(Locale l) {
        Voice best = null; int bestScore = Integer.MIN_VALUE;
        try {
            Set<Voice> all = tts.getVoices();
            if (all == null) return null;
            for (Voice v : all) {
                Locale vl = v.getLocale();
                if (vl == null || !vl.getLanguage().equals(l.getLanguage())) continue;
                Set<String> f = v.getFeatures();
                if (f != null && f.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) continue;
                int score = v.getQuality() * 10 + (vl.getCountry().equals(l.getCountry()) ? 5 : 0) + (v.isNetworkConnectionRequired() ? 0 : 3);
                if (score > bestScore) { bestScore = score; best = v; }
            }
        } catch (Exception ignored) {}
        return best;
    }

    private void takeFocus() {
        if (hasFocus || audio == null) return;
        try {
            int r;
            if (Build.VERSION.SDK_INT >= 26) {
                focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(NAV_ATTRS).setOnAudioFocusChangeListener(c -> {}).build();
                r = audio.requestAudioFocus(focusReq);
            } else {
                r = audio.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            }
            hasFocus = r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Exception ignored) {}
    }

    private void giveBackFocus() {
        if (!hasFocus || audio == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 26) { if (focusReq != null) audio.abandonAudioFocusRequest(focusReq); }
            else audio.abandonAudioFocus(null);
        } catch (Exception ignored) {}
        hasFocus = false;
    }
}
