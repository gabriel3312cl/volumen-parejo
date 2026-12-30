package cl.gab.volumenparejo;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int RATE = 48000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            show();
            handler.postDelayed(this, 500);
        }
    };
    private TextView status;
    private TextView volume;
    private Button toggle;
    private Button sound;
    private Button auto;
    private AudioTrack track;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(96, 24, 96, 24);
        root.setBackgroundColor(Color.rgb(18, 28, 32));

        text(root, 28).setText("Volumen Parejo");
        status = text(root, 24);
        toggle = button(root);
        toggle.setOnClickListener(v -> {
            Intent service = new Intent(this, CompressorService.class);
            if (CompressorService.isOn()) stopService(service);
            else startForegroundService(service);
        });
        sound = button(root);
        sound.setOnClickListener(v -> {
            if (track == null) playTest();
            else stopTest();
            show();
        });
        auto = button(root);
        auto.setOnClickListener(v -> {
            AutoStart.setEnabled(this, !AutoStart.isEnabled(this));
            show();
        });
        text(root, 18).setText("El sonido de prueba alterna 2 segundos bajo y 2 segundos fuerte.\n"
                + "Con el compresor activado, la diferencia debe achicarse.");
        volume = text(root, 18);
        text(root, 16).setText(Build.MANUFACTURER + " " + Build.MODEL
                + " · Android " + Build.VERSION.RELEASE);
        setContentView(root);
        toggle.requestFocus();
    }

    private TextView text(LinearLayout root, int size) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(Color.WHITE);
        view.setGravity(Gravity.CENTER);
        view.setPadding(0, 6, 0, 6);
        root.addView(view);
        return view;
    }

    private Button button(LinearLayout root) {
        Button view = new Button(this);
        view.setTextSize(22);
        // Con control remoto, el foco es el único cursor: debe distinguirse a distancia.
        int[] focused = {android.R.attr.state_focused};
        StateListDrawable background = new StateListDrawable();
        background.addState(focused, box(Color.rgb(255, 200, 87)));
        background.addState(new int[0], box(Color.rgb(48, 66, 74)));
        view.setBackground(background);
        view.setTextColor(new ColorStateList(
                new int[][] {focused, {}}, new int[] {Color.rgb(18, 28, 32), Color.WHITE}));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 8, 0, 8);
        root.addView(view, params);
        return view;
    }

    private static GradientDrawable box(int color) {
        GradientDrawable box = new GradientDrawable();
        box.setColor(color);
        box.setCornerRadius(12);
        box.setStroke(3, Color.rgb(160, 180, 188));
        return box;
    }

    /** Android baja el volumen antes del compresor: con volumen interno bajo, casi no comprime. */
    private void showVolume() {
        AudioManager audio = getSystemService(AudioManager.class);
        int now = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (audio.isVolumeFixed() || now == max) {
            volume.setText("Volumen interno del box: al máximo (correcto para la prueba)");
            volume.setTextColor(Color.LTGRAY);
        } else {
            volume.setText("Volumen interno del box: " + now + " de " + max
                    + ". Si no está al máximo, el compresor actúa menos.");
            volume.setTextColor(Color.rgb(255, 200, 87));
        }
    }

    private void show() {
        showVolume();
        auto.setText("Encender solo al iniciar: " + (AutoStart.isEnabled(this) ? "sí" : "no"));
        boolean on = CompressorService.isOn();
        toggle.setText(on ? "Desactivar compresor" : "Activar compresor");
        sound.setText(track == null ? "Reproducir sonido de prueba" : "Detener sonido de prueba");
        if (CompressorService.isAccepted()) {
            status.setText("ACTIVADO: el equipo aceptó el compresor");
            status.setTextColor(Color.rgb(120, 220, 140));
        } else if (on) {
            status.setText("Creado, pero el equipo no lo mantiene activo");
            status.setTextColor(Color.rgb(255, 200, 87));
        } else if (CompressorService.error() != null) {
            status.setText("RECHAZADO por el equipo\n" + CompressorService.error());
            status.setTextColor(Color.rgb(255, 120, 110));
        } else {
            status.setText("Desactivado");
            status.setTextColor(Color.LTGRAY);
        }
    }

    /** Tono de 440 Hz en bucle: 2 s a -40 dB y 2 s a -8 dB. */
    private void playTest() {
        int frames = RATE * 4;
        short[] pcm = new short[frames * 2];
        for (int i = 0; i < frames; i++) {
            double db = i < frames / 2 ? -40 : -8;
            short s = (short) (32767 * Math.pow(10, db / 20) * Math.sin(2 * Math.PI * 440 * i / RATE));
            pcm[2 * i] = s;
            pcm[2 * i + 1] = s;
        }
        track = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.length * 2)
                .build();
        track.write(pcm, 0, pcm.length);
        track.setLoopPoints(0, frames, -1);
        track.play();
    }

    private void stopTest() {
        if (track != null) {
            track.release();
            track = null;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        handler.post(refresh);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(refresh);
        stopTest();
        super.onStop();
    }
}
