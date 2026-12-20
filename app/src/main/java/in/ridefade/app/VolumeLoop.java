package in.ridefade.app;

import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;

/** Serial audio queue, independent of rendering. At most one pending tick per session. */
final class VolumeLoop implements Runnable {
    private final HandlerThread thread=new HandlerThread("RideFade-volume");
    private final Handler queue;
    private final Music audio;
    private final RideLogic policy;
    private final boolean test;
    volatile String issue;

    VolumeLoop(Music audio, RideLogic policy, boolean test) {
        this.audio=audio;
        this.policy=policy;
        this.test=test;
        thread.start();
        queue=new Handler(thread.getLooper());
        queue.post(this);
    }

    Looper looper() { return queue.getLooper(); }

    @Override public void run() {
        if(audio.cancelled) return;
        long now=SystemClock.elapsedRealtime();
        String problem=audio.tick(policy.target(now),now);
        if(audio.cancelled) return;
        if(problem==null && test && audio.paused)
            problem="Playback paused. Start your music and retry.";
        if(problem!=null) {
            issue=problem;
            return;
        }
        queue.postDelayed(this,audio.nextCheck(SystemClock.elapsedRealtime()));
    }

    void stop() {
        audio.cancelled=true;
        queue.removeCallbacksAndMessages(null);
        thread.quit();
    }
}
