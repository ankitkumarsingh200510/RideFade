package in.ridefade.app;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaRouter;
import android.os.Build;
import java.util.List;

/** Keep a ride attached to the original Bluetooth output. No pairing, names or addresses needed. */
final class Music {
    private static final int STREAM = AudioManager.STREAM_MUSIC;
    private final AudioManager audio;
    private final MediaRouter router;
    private final AudioAttributes media = new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
    volatile int level;
    int max, cap;
    volatile boolean cancelled;
    private int destination = -1;
    private int spacing;
    private long nextWrite;
    private int output;
    private boolean parked;
    private int pendingLevel = -1;
    private long lastChange;
    private long pausedSince = -1;
    volatile boolean paused;

    Music(Context context) {
        audio = context.getSystemService(AudioManager.class);
        router = context.getSystemService(MediaRouter.class);
    }

    private int device() {
        if (Build.VERSION.SDK_INT >= 33) {
            List<AudioDeviceInfo> routes = audio.getAudioDevicesForAttributes(media);
            if (routes.size() != 1) return -1;
            return bluetoothId(routes.get(0));
        }
        // Older Android versions expose only a coarser selected-route description.
        MediaRouter.RouteInfo route = router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO);
        if (route == null || route.getDeviceType() != MediaRouter.RouteInfo.DEVICE_TYPE_BLUETOOTH)
            return -1;
        int id = -1;
        for (AudioDeviceInfo d : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int next = bluetoothId(d);
            if (next < 0) continue;
            if (id >= 0) return -1;
            id = next;
        }
        return id;
    }

    private int bluetoothId(AudioDeviceInfo d) {
        int type = d.getType();
        return type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= 31 && type == AudioDeviceInfo.TYPE_BLE_HEADSET)
                ? d.getId() : -1;
    }

    boolean connected() {
        try { return device() >= 0; } catch (RuntimeException ex) { return false; }
    }

    int percent() {
        return Math.round(level * 100f / Math.max(1, max));
    }

    // A parked session can run on the phone speaker, a wired output or Bluetooth.
    // Track a change in routing even when Android does not expose a Bluetooth device ID.
    int testRoute() {
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                List<AudioDeviceInfo> routes = audio.getAudioDevicesForAttributes(media);
                if (!routes.isEmpty()) {
                    int key = 71;
                    for (AudioDeviceInfo d : routes) key = key * 31 + d.getId();
                    return key;
                }
            } catch (RuntimeException ignored) { }
        }
        MediaRouter.RouteInfo selected = router.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO);
        int key = selected == null ? 0 : selected.getDeviceType();
        for (AudioDeviceInfo d : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
            key = 31 * key + d.getId();
        return key;
    }

    private int route() { return parked ? testRoute() : device(); }
    boolean playing() { return audio.isMusicActive(); }
    int phonePercent() {
        return Math.round(100f * audio.getStreamVolume(STREAM) /
                Math.max(1, audio.getStreamMaxVolume(STREAM)));
    }

    String prepare(RideLogic settings) { return prepare(settings, false); }

    String prepare(RideLogic settings, boolean test) {
        parked = test;
        pendingLevel = -1;
        destination = -1;
        nextWrite = 0;
        cancelled = false;
        try {
            output = route();
            if (!parked && output < 0) return "Intercom connect karein aur Media output mein Bluetooth select karein.";
            if (audio.isVolumeFixed()) return "Is device par Android media volume fixed hai.";
            if (audio.getMode() != AudioManager.MODE_NORMAL) return "Call khatam hone ke baad try karein.";
            if (!audio.isMusicActive()) return "Pehle music play karein.";
            max = audio.getStreamMaxVolume(STREAM);
            level = audio.getStreamVolume(STREAM);
            cap = RideLogic.index(settings.high, max, Math.min(level, max));
            if (audio.isStreamMute(STREAM) || cap <= RideLogic.index(settings.low, max, max))
                return "Slow aur ride volume ek hi level par hain. Slow % ghatayein ya comfortable start level set karein.";
            paused = false;
            pausedSince = -1;
            lastChange = 0;
            return null;
        } catch (RuntimeException ex) {
            return "Android ne media control allow nahi kiya.";
        }
    }

    long nextCheck(long now) {
        if (pendingLevel >= 0) return 80;
        if (paused || level == destination) return 250;
        return Math.min(250, Math.max(18, nextWrite - now));
    }

    // Returns a stop reason, or null to continue. Manual changes always win.
    String tick(int targetPercent, long now) {
        try {
            if (cancelled) return "Stopped";
            if (audio.getMode() != AudioManager.MODE_NORMAL) return "Call ya audio mode badla.";
            if (route() != output) return "Audio output changed. Test ya ride dobara start karein.";
            if (audio.getStreamMaxVolume(STREAM) != max || audio.isStreamMute(STREAM))
                return "Media volume badla. Automatic control stopped.";
            int actual = audio.getStreamVolume(STREAM);
            if (pendingLevel >= 0) {
                if (actual == pendingLevel) {
                    level = actual;
                    pendingLevel = -1;
                } else if (actual == level) {
                    // Some Bluetooth stacks apply an accepted change asynchronously.
                    if (now - lastChange < 900) return null;
                    return "Android ne volume change apply nahi kiya. Media output check karein.";
                } else return "Media volume externally change hua. Control stopped.";
            }
            if (actual != level) return "Volume manually change hua.";
            paused = !audio.isMusicActive();
            if (paused) {
                destination = -1;
                if (pausedSince < 0) pausedSince = now;
                return now - pausedSince >= 60000 ? "Music ek minute se paused hai." : null;
            }
            pausedSince = -1;
            int target = RideLogic.index(targetPercent, max, cap);
            if (target != destination) {
                destination = target;
                spacing = RideLogic.stepMillis(level, target, max);
                nextWrite = lastChange == 0 ? now : Math.max(now, lastChange + 45);
            }
            if (level == target || now < nextWrite) return null;
            int next = RideLogic.next(level, target, max);
            if (route() != output || audio.getStreamVolume(STREAM) != level)
                return "Output ya volume badla.";
            if (cancelled) return "Stopped";
            audio.setStreamVolume(STREAM, next, 0);
            nextWrite = now + spacing;
            pendingLevel = next;
            if (audio.getStreamVolume(STREAM) == next) {
                level = next;
                pendingLevel = -1;
            }
            lastChange = now;
            return null;
        } catch (RuntimeException ex) {
            return "Android ne volume change rok diya.";
        }
    }
}
