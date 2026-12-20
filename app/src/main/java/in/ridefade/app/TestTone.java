package in.ridefade.app;

import android.content.Context;
import android.media.*;
import android.os.Handler;
import android.os.Looper;

/** A short original arpeggio. Only the preview track gain changes, never system volume. */
final class TestTone {
    private static final int RATE = 22050;
    private static volatile byte[] notes;
    private final AudioManager manager;
    private final Music monitor;
    private AudioTrack track;
    private AudioFocusRequest focus;
    private boolean lost;
    private int output;
    int level;
    private final Handler gainHandler=new Handler(Looper.getMainLooper());
    private float gain, from;
    private int target;
    private long fadeStart;
    private boolean failed;
    // Interpolate only the local track gain here. Route and permission queries stay out of the fade.
    private final Runnable fade=new Runnable() {
        @Override public void run() {
            if (track==null || lost || failed) return;
            gain=RideLogic.tuneGain(from,target,android.os.SystemClock.elapsedRealtime()-fadeStart);
            level=Math.round(gain);
            try {
                if(track.setVolume(gain/100f)!=AudioTrack.SUCCESS) failed=true;
            } catch(RuntimeException ex) { failed=true; }
            if(!failed && gain!=target) gainHandler.postDelayed(this,16);
        }
    };

    TestTone(Context context, Music monitor) {
        manager = context.getSystemService(AudioManager.class);
        this.monitor = monitor;
    }

    static void preload() {
        if (notes == null) new Thread(TestTone::generate,"RideFade-sound").start();
    }

    private static synchronized void generate() {
        if (notes != null) return;
        int[] tune={294,370,440,554,494,440,370,330,247,294,370,440,392,330,294,220};
        int frames=RATE/3;
        byte[] pcm=new byte[2*frames*tune.length];
        for(int i=0;i<pcm.length/2;i++) {
            int note=i/frames;
            double t=(i%frames)/(double)RATE;
            double angle=2*Math.PI*t*tune[note];
            double env=Math.min(1,t*90)*Math.exp(-4*t)*Math.min(1,(frames-i%frames)/450.0);
            double wave=Math.sin(angle)+.22*Math.sin(angle*2)+.28*Math.sin(angle*.5);
            short sample=(short)(15400*wave*env);
            pcm[i*2]=(byte)sample;
            pcm[i*2+1]=(byte)(sample>>8);
        }
        notes=pcm;
    }

    String start(int high) {
        try {
            if (manager.getMode()!=AudioManager.MODE_NORMAL) return "Call ke baad test karein.";
            if (manager.isStreamMute(AudioManager.STREAM_MUSIC) || monitor.phonePercent()==0)
                return "Media volume mute hai. Comfortable level set karke test dabayein.";
            output=monitor.testRoute();
            if (notes==null) generate();
            AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
            focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs).setOnAudioFocusChangeListener(change -> {
                        if (change<0) {
                            lost=true;
                            if (track!=null) track.setVolume(0f);
                        }
                    },new Handler(Looper.getMainLooper())).build();
            if (manager.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
                return "Audio busy hai. Call ya playback rok kar dobara test karein.";
            track=new AudioTrack.Builder().setAudioAttributes(attrs)
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(notes.length).build();
            if (track.write(notes,0,notes.length)!=notes.length ||
                    track.setLoopPoints(0,notes.length/2,-1)!=AudioTrack.SUCCESS)
                return "Test tune load nahi hui. Apna music play karke test karein.";
            gain=level=target=high;
            if (track.setVolume(level/100f)!=AudioTrack.SUCCESS) return "Test volume unavailable.";
            track.play();
            return null;
        } catch(RuntimeException e) {
            return "Tune play nahi hui. Apna music play karke test dobara dabayein.";
        }
    }

    String tick(int goal) {
        try {
            if (lost || manager.getMode()!=AudioManager.MODE_NORMAL || monitor.testRoute()!=output)
                return "Audio interrupted. Test stopped.";
            if (manager.isStreamMute(AudioManager.STREAM_MUSIC) || monitor.phonePercent()==0)
                return "Media muted. Test stopped.";
            if(failed) return "Audio change failed.";
            if (target!=goal) {
                target=goal;
                from=gain;
                fadeStart=android.os.SystemClock.elapsedRealtime();
                gainHandler.removeCallbacks(fade);
                gainHandler.post(fade);
            }
            return null;
        } catch(RuntimeException e) { return "Test audio unavailable."; }
    }

    void close() {
        gainHandler.removeCallbacks(fade);
        if(track!=null) {
            track.release();
            track=null;
        }
        if(focus!=null) {
            manager.abandonAudioFocusRequest(focus);
            focus=null;
        }
    }
}
