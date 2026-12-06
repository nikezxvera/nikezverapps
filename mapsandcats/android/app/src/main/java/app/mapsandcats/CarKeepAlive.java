package app.mapsandcats;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import androidx.core.content.ContextCompat;

/** Keeps the app's location and voice alive while the car screen is in use (the phone is usually locked in a pocket). */
public class CarKeepAlive extends Service {
    private static final String CH = "car_nav";

    static void start(Context c) {
        try { ContextCompat.startForegroundService(c, new Intent(c, CarKeepAlive.class)); } catch (Exception ignored) {}
    }
    static void stop(Context c) {
        try { c.stopService(new Intent(c, CarKeepAlive.class)); } catch (Exception ignored) {}
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel(CH, "Car navigation", NotificationManager.IMPORTANCE_LOW));
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
        Notification n = b.setSmallIcon(R.drawable.ic_stat_cat).setContentTitle("Maps and Cats").setContentText("Navigating on the car screen").setOngoing(true).build();
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(41, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            else startForeground(41, n);
        } catch (Exception e) { stopSelf(); }
        return START_NOT_STICKY;
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
