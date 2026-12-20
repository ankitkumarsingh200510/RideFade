package in.ridefade.app;

/** Pure ride policy. All times are elapsed realtime in milliseconds. */
final class RideLogic {
    static final long STALE = 5500, CONFIRM = 2000;
    final int slow, fast, low, high;
    private long last = -1, firstFast = -1;
    private float speed;
    private boolean cruise;

    RideLogic(int slow, int fast, int low, int high) {
        if (slow < 1 || slow + 3 > fast || low < 5 || low >= high || high > 100)
            throw new IllegalArgumentException("Invalid ride levels");
        this.slow = slow;
        this.fast = fast;
        this.low = low;
        this.high = high;
    }

    static boolean reliable(float kph, float accuracy, float speedError, long age) {
        return age >= 0 && age <= 3000 && accuracy >= 0 && accuracy <= 40
                && speedError >= 0 && speedError <= 2.0f && kph >= 0 && kph <= 260;
    }

    synchronized void sample(float kph, long time) {
        if (time <= last || !(kph >= 0 && kph <= 260)) return;
        expire(time);
        if (last < 0 || time - last > 2500) firstFast = -1;
        speed = kph;
        last = time;
        if (kph <= slow) cruise = false;
        if (kph >= fast) {
            if (firstFast < 0) firstFast = time;
            if (time - firstFast >= CONFIRM) cruise = true;
        } else {
            firstFast = -1;
        }
    }

    private void expire(long now) {
        if (last < 0 || now - last >= STALE) {
            firstFast = -1;
            cruise = false;
        }
    }

    synchronized float speed(long now) {
        expire(now);
        return last < 0 || now - last >= STALE ? -1 : speed;
    }

    synchronized boolean cruising(long now) {
        expire(now);
        return cruise;
    }

    int target(long now) {
        return cruising(now) ? high : low;
    }

    static int index(int percent, int max, int cap) {
        return Math.min(cap, Math.max(1, Math.round(max * percent / 100f)));
    }

    // Never catch up with a large upward jump after sleeping.
    static int next(int current, int target, int max) {
        int step = quantum(max);
        return target > current ? Math.min(target, current + step) : Math.max(target, current - step);
    }

    static int quantum(int max) {
        // Use individual Android volume ticks on ordinary phones. Group only on very fine scales.
        return Math.max(1, Math.round(max / 65f));
    }

    static int stepMillis(int start, int end, int max) {
        int step = quantum(max);
        int count = (Math.abs(end - start) + step - 1) / step;
        boolean up = end > start;
        int spacing = (up ? 3550 : 2100) / Math.max(1, count - 1);
        return Math.max(45, Math.min(up ? 600 : 320, spacing));
    }

    static float tuneGain(float from, float to, long elapsed) {
        float t = Math.min(1f, Math.max(0f, elapsed / (to > from ? 3550f : 2100f)));
        if(t>=1f) return to;
        float smooth = t * t * (3f - 2f * t);
        return from + (to - from) * smooth;
    }

    static int demoSpeed(int second, int slow, int fast) {
        if (second < 4) return 0;
        if (second < 12) return fast + 6;
        if (second < 17) return slow / 2;
        return fast + 6;
    }
}
