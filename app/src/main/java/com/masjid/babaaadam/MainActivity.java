package com.masjid.babaaadam;

import android.app.Activity;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class MainActivity extends Activity {
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUI();

        webView = new WebView(this);
        webView.setBackgroundColor(0xFF0B0B0B);
        webView.setFocusable(true);
        webView.setFocusableInTouchMode(true);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);

        webView.addJavascriptInterface(new AndroidBeep(), "AndroidBeep");
        webView.setWebViewClient(new WebViewClient());

        String html = loadAssetText("masjid_display.html");
        webView.loadDataWithBaseURL("https://masjid.local/", html, "text/html", "UTF-8", null);
        webView.requestFocus();
    }

    private String loadAssetText(String filename) {
        try (InputStream is = getAssets().open(filename);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = is.read(buffer)) != -1) {
                baos.write(buffer, 0, read);
            }
            return baos.toString("UTF-8");
        } catch (Exception e) {
            return "<html><body style='background:#000;color:#fff;font-size:28px;padding:40px;'>Error loading "
                    + filename + ": " + e.getMessage() + "</body></html>";
        }
    }

    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUI();
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_CENTER) {
            return super.dispatchKeyEvent(new KeyEvent(event.getAction(), KeyEvent.KEYCODE_ENTER));
        }
        if (event.getKeyCode() == KeyEvent.KEYCODE_MENU && event.getAction() == KeyEvent.ACTION_DOWN) {
            webView.loadUrl("javascript:if(typeof openModal==='function')openModal();");
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    public void onBackPressed() {
        webView.evaluateJavascript(
                "(function(){ if (typeof handleBackPress === 'function') { return handleBackPress(); } return 'exit'; })()",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if (!"\"handled\"".equals(value)) {
                            finish();
                        }
                    }
                }
        );
    }

    public static class AndroidBeep {
        @JavascriptInterface
        public void play(final String kind) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        if ("azan".equals(kind)) {
                            playSequence(new int[]{880, 660, 880}, new int[]{240, 240, 380}, 150);
                        } else if ("jamaat".equals(kind)) {
                            playSequence(new int[]{988, 988}, new int[]{320, 620}, 180);
                        } else if ("sahar".equals(kind)) {
                            playSequence(new int[]{784, 659, 523}, new int[]{260, 260, 420}, 160);
                        } else if ("iftar".equals(kind)) {
                            playSequence(new int[]{523, 659, 784, 1046}, new int[]{220, 220, 220, 460}, 130);
                        } else {
                            playSequence(new int[]{880}, new int[]{280}, 0);
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }).start();
        }

        private void playSequence(int[] freqs, int[] durs, int gapMs) {
            final int sampleRate = 22050;
            for (int i = 0; i < freqs.length; i++) {
                int numSamples = (sampleRate * durs[i]) / 1000;
                short[] pcm = new short[numSamples];
                int fadeSamples = Math.min(numSamples / 5, (sampleRate * 20) / 1000);
                double freq = freqs[i];

                for (int s = 0; s < numSamples; s++) {
                    double env = 1.0;
                    if (s < fadeSamples) {
                        env = (double) s / fadeSamples;
                    } else if (s > numSamples - fadeSamples) {
                        env = (double) (numSamples - s) / fadeSamples;
                    }
                    double angle = 2.0 * Math.PI * s * freq / sampleRate;
                    pcm[s] = (short) (Math.sin(angle) * env * 22000);
                }

                AudioTrack track = new AudioTrack(
                        AudioManager.STREAM_MUSIC,
                        sampleRate,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        pcm.length * 2,
                        AudioTrack.MODE_STATIC
                );
                track.write(pcm, 0, pcm.length);
                track.play();
                try {
                    Thread.sleep(durs[i] + (i < freqs.length - 1 ? gapMs : 60));
                } catch (InterruptedException ignored) {
                }
                track.stop();
                track.release();
            }
        }
    }
}
