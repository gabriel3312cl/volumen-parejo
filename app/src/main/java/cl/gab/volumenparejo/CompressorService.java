package cl.gab.volumenparejo;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.DynamicsProcessing;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

/** Mantiene un compresor sobre la salida general de audio (sesión 0). */
public class CompressorService extends Service {
    private static final String TAG = "VolumenParejo";
    private static final String CHANNEL = "compresor";
    private static final int GLOBAL_SESSION = 0;
    private static final int CHANNELS = 2; // Android copia el último canal si la salida tiene más.
    private static final long CHECK_MS = 3000;
    private static final int MAX_FAILURES = 5;

    // Todo se usa en el hilo principal.
    private static DynamicsProcessing effect;
    private static String error;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable check = this::checkEffect;
    private int failures;

    static boolean isOn() {
        return effect != null;
    }

    static String error() {
        return error;
    }

    /** Pregunta al sistema, no a nuestra variable: otra app podría haber tomado el control. */
    static boolean isAccepted() {
        try {
            return effect != null && effect.getEnabled() && effect.hasControl();
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Compresor", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
                .setContentTitle("Volumen Parejo activo")
                .build());
        if (effect == null) {
            try {
                error = null;
                create();
            } catch (RuntimeException e) {
                fail(e);
                return START_NOT_STICKY;
            }
        }
        handler.removeCallbacks(check);
        handler.postDelayed(check, CHECK_MS);
        return START_STICKY;
    }

    private static void create() {
        effect = new DynamicsProcessing(Integer.MAX_VALUE, GLOBAL_SESSION, config());
        int result = effect.setEnabled(true);
        if (result != AudioEffect.SUCCESS || !isAccepted()) {
            throw new IllegalStateException("No se pudo activar (código " + result + ")");
        }
        Log.i(TAG, "Compresor activado");
    }

    /** Si el servicio de audio de Android se reinicia, el efecto muere y hay que crearlo de nuevo. */
    private void checkEffect() {
        if (isAccepted()) {
            failures = 0;
        } else {
            Log.w(TAG, "El compresor dejó de actuar; se crea de nuevo");
            release();
            try {
                create();
                failures = 0;
            } catch (RuntimeException e) {
                if (++failures >= MAX_FAILURES) {
                    fail(e);
                    return;
                }
            }
        }
        handler.postDelayed(check, CHECK_MS);
    }

    private void fail(RuntimeException e) {
        Log.e(TAG, "El equipo rechazó el compresor", e);
        error = e.toString();
        release();
        stopSelf();
    }

    /** Lo bajo sube unos 12 dB; lo que pasa de -40 dB se comprime 4:1; el limitador corta picos. */
    private static DynamicsProcessing.Config config() {
        float[] cutoffs = {250f, 4000f, 20000f};
        DynamicsProcessing.Mbc mbc = new DynamicsProcessing.Mbc(true, true, cutoffs.length);
        for (int i = 0; i < cutoffs.length; i++) {
            mbc.setBand(i, new DynamicsProcessing.MbcBand(true, cutoffs[i],
                    5f /* ataque ms */, 200f /* liberación ms */, 4f /* ratio */,
                    -40f /* umbral dB */, 10f /* rodilla dB */,
                    -80f /* puerta de ruido dB */, 1f /* expansor */,
                    0f /* ganancia previa */, 12f /* ganancia posterior */));
        }
        return new DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, CHANNELS,
                false, 0, true, cutoffs.length, false, 0, true)
                .setMbcAllChannelsTo(mbc)
                .setLimiterAllChannelsTo(new DynamicsProcessing.Limiter(
                        true, true, 0, 1f, 60f, 10f, -3f, 0f))
                .build();
    }

    private static void release() {
        if (effect != null) {
            effect.release();
            effect = null;
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(check);
        release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
