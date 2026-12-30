package cl.gab.volumenparejo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

/** Enciende el compresor al iniciar el equipo o al actualizar la app, si la opción está activa. */
public class AutoStart extends BroadcastReceiver {
    private static final String KEY = "encendido_automatico";

    static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY, true);
    }

    static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY, enabled).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("opciones", Context.MODE_PRIVATE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        boolean known = Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
        if (!known || !isEnabled(context)) return;
        Log.i("VolumenParejo", "Encendido automático: " + action);
        context.startForegroundService(new Intent(context, CompressorService.class));
    }
}
