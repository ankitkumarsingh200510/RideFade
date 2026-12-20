package in.ridefade.app;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.media.AudioManager;
import android.os.*;

public final class RideService extends Service implements LocationListener {
    static final String CHANNEL = "ride";
    private static final String STOP = "in.ridefade.app.STOP";
    private static final int NOTE = 17;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LocationManager gps;
    private VolumeLoop volumes;
    private boolean registered;
    private boolean foreground;
    private String lastStatus = "";
    // Activity and service run on the same main thread. Nothing is persisted between rides.
    static RideService active;
    static String message = "";
    RideLogic logic;
    Music music;

    static RideLogic settings(Context context) {
        SharedPreferences p = context.getSharedPreferences("levels", MODE_PRIVATE);
        return new RideLogic(p.getInt("slow",8), p.getInt("fast",18),
                p.getInt("low",20), p.getInt("high",70));
    }

    static boolean notificationsReady(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        if(channel==null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Active ride",NotificationManager.IMPORTANCE_LOW));
            channel=nm.getNotificationChannel(CHANNEL);
        }
        return channel!=null && nm.areNotificationsEnabled() &&
                channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }

    private Notification notification(String text) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this,MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 1, new Intent(this,RideService.class).setAction(STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder builder = new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.mark)
                .setContentTitle("RideFade  •  Ride active").setContentText(text)
                .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_SERVICE);
        if (Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return builder.addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,
                        "Stop ride",stop).build()).build();
    }

    private final BroadcastReceiver unplug = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())) end("Audio output disconnected.");
        }
    };

    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        if (intent == null || STOP.equals(intent.getAction())) {
            end("Ride stopped.");
            return START_NOT_STICKY;
        }
        if (active == this) return START_NOT_STICKY;
        try {
            if (!notificationsReady(this) ||
                    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                end("Precise location aur ride notifications allow karein.");
                return START_NOT_STICKY;
            }
            startForeground(NOTE,notification("GPS signal ka wait ho raha hai"));
            foreground = true;
            gps = getSystemService(LocationManager.class);
            logic = settings(this);
            music = new Music(this);
            String issue = music.prepare(logic);
            if (issue != null || gps == null || !gps.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                end(issue != null ? issue : "GPS on karein.");
                return START_NOT_STICKY;
            }
            IntentFilter filter = new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(unplug,filter,RECEIVER_NOT_EXPORTED);
            else registerReceiver(unplug,filter);
            registered = true;
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,0f,this,Looper.getMainLooper());
            message = "";
            volumes = new VolumeLoop(music,logic,false);
            active = this;
            handler.post(loop);
        } catch (RuntimeException ex) {
            end("Ride start nahi hui. GPS aur permissions check karein.");
        }
        return START_NOT_STICKY;
    }

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            if (active != RideService.this) return;
            long now = SystemClock.elapsedRealtime();
            String issue = volumes.issue;
            if (issue != null) { end(issue); return; }
            String status = music.paused ? "Music paused" : logic.speed(now) < 0 ?
                    "Waiting for GPS • low volume" : logic.cruising(now) ? "Cruise volume" : "Slow volume";
            if (!status.equals(lastStatus)) {
                try {
                    getSystemService(NotificationManager.class).notify(NOTE,notification(status));
                    lastStatus = status;
                } catch (RuntimeException ex) { end("Notification unavailable."); return; }
            }
            handler.postDelayed(this,250);
        }
    };

    @Override public void onLocationChanged(Location fix) {
        if (active != this || !fix.hasSpeed() || !fix.hasAccuracy()) return;
        long time = fix.getElapsedRealtimeNanos() / 1000000L;
        float speed = fix.getSpeed() * 3.6f;
        if (!fix.hasSpeedAccuracy() && fix.getAccuracy() > 25) return;
        float error = fix.hasSpeedAccuracy() ? fix.getSpeedAccuracyMetersPerSecond() : 2f;
        if (RideLogic.reliable(speed,fix.getAccuracy(),error,SystemClock.elapsedRealtime()-time))
            logic.sample(speed,time);
    }

    @Override public void onProviderDisabled(String provider) { end("GPS band hua."); }
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onStatusChanged(String provider,int status,Bundle extras) {}
    @Override public IBinder onBind(Intent intent) { return null; }

    void end(String reason) {
        message = reason;
        clear();
        stopSelf();
    }

    private void clear() {
        if (volumes!=null) {
            volumes.stop();
            volumes=null;
        }
        if (active == this) active = null;
        handler.removeCallbacksAndMessages(null);
        if (gps != null) {
            try { gps.removeUpdates(this); } catch (RuntimeException ignored) {}
            gps = null;
        }
        if (registered) {
            unregisterReceiver(unplug);
            registered = false;
        }
        if (foreground) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            foreground = false;
        }
    }

    @Override public void onDestroy() {
        clear();
        super.onDestroy();
    }
}
