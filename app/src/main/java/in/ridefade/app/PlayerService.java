package in.ridefade.app;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.widget.Toast;
import java.util.*;
import static in.ridefade.app.Songs.Track;

/** Local queue. The activity, transport callbacks and player events are serialized on the main looper. */
public final class PlayerService extends Service {
    private static final String CHANNEL="local_audio";
    private static final int ID=44;
    private static final String OPEN="open",PREV="prev",TOGGLE="toggle",NEXT="next",STOP="stop";
    private static List<Track> pending;
    static PlayerService live;
    static Runnable observer;
    static void changed() { if(observer!=null) observer.run(); }

    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable timeout=()->{ if(!this.playing) finish(); };
    private List<Track> queue=Collections.emptyList();
    private int index;
    private MediaPlayer player;
    private MediaSession session;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private boolean registered,ready,requested,focused,returnAfterFocus,closed;
    boolean playing;
    private final AudioAttributes attributes=new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();

    static void play(Context c,List<Track> list,int position) {
        if(position<0 || position>=list.size()) return;
        pending=new ArrayList<>(list);
        try {
            c.startForegroundService(new Intent(c,PlayerService.class).setAction(OPEN).putExtra("index",position));
        } catch(RuntimeException ex) {
            pending=null;
            Toast.makeText(c,"Open RideFade to start playback.",Toast.LENGTH_SHORT).show();
        }
    }

    Track current() { return queue.isEmpty()?null:queue.get(index); }
    int position() {
        try { return ready?player.getCurrentPosition():0; } catch(RuntimeException e) {return 0;}
    }
    int duration() {
        try { return ready?Math.max(0,player.getDuration()):0; } catch(RuntimeException e) {return 0;}
    }
    void seek(int ms) {
        if(!ready) return;
        try { player.seekTo(Math.max(0,Math.min(ms,duration()))); publish(); }
        catch(RuntimeException e) { failure(); }
    }
    void toggle() { if(playing || requested) pause(false); else resume(); }
    void skip(int amount) {
        if(!queue.isEmpty()) load((index+amount+queue.size())%queue.size());
    }
    private final BroadcastReceiver unplug=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i) {
            if(AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())) pause(false);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        audio=getSystemService(AudioManager.class);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL,"Offline music",NotificationManager.IMPORTANCE_LOW));
        session=new MediaSession(this,"RideFade player");
        session.setCallback(new MediaSession.Callback(){
            @Override public void onPlay(){resume();}
            @Override public void onPause(){pause(false);}
            @Override public void onSkipToNext(){skip(1);}
            @Override public void onSkipToPrevious(){skip(-1);}
            @Override public void onStop(){finish();}
            @Override public void onSeekTo(long ms){seek((int)ms);}
        },handler);
        session.setPlaybackToLocal(attributes);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attributes).setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener(change->{
                    if(closed) return;
                    if(change==AudioManager.AUDIOFOCUS_GAIN) {
                        if(returnAfterFocus) resume();
                    } else if(change==AudioManager.AUDIOFOCUS_LOSS) pause(false);
                    else if(change<0 && (playing || requested)) pause(true);
                },handler).build();
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(unplug,filter,RECEIVER_NOT_EXPORTED);
        else registerReceiver(unplug,filter);
        registered=true;
    }

    @Override public int onStartCommand(Intent i,int flags,int startId) {
        String action=i==null?STOP:i.getAction();
        if(OPEN.equals(action) && pending!=null) {
            queue=pending;
            pending=null;
            index=Math.min(queue.size()-1,Math.max(0,i.getIntExtra("index",0)));
            live=this;
            try {
                startForeground(ID,notice());
                session.setActive(true);
                load(index);
            } catch(RuntimeException e) {failure();}
        } else if(queue.isEmpty() || STOP.equals(action)) finish();
        else if(NEXT.equals(action)) skip(1);
        else if(PREV.equals(action)) skip(-1);
        else if(TOGGLE.equals(action)) toggle();
        return START_NOT_STICKY;
    }
    private void load(int item) {
        if(closed) return;
        index=item;
        handler.removeCallbacks(timeout);
        releasePlayer();
        requested=true;
        returnAfterFocus=false;
        Track song=current();
        try {
            MediaPlayer mp=new MediaPlayer();
            player=mp;
            mp.setAudioAttributes(attributes);
            mp.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
            mp.setOnErrorListener((p,what,extra)->{ if(player==p) failure(); return true; });
            mp.setOnPreparedListener(p->{
                if(player!=p || closed) return;
                ready=true;
                if(requested) resume(); else publish();
            });
            mp.setOnCompletionListener(p->{
                if(player!=p || closed) return;
                if(index+1<queue.size()) load(index+1);
                else {pause(false);seek(0);}
            });
            mp.setDataSource(this,song.uri);
            mp.prepareAsync();
            publish();
        } catch(Exception ex) { failure(); }
    }
    private void resume() {
        if(closed || player==null) return;
        handler.removeCallbacks(timeout);
        returnAfterFocus=false;
        requested=true;
        if(!ready) {publish();return;}
        try {
            if(!focused && audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                pause(false);
                Toast.makeText(this,"Audio busy. Try Play again.",Toast.LENGTH_SHORT).show();
                return;
            }
            focused=true;
            if(!playing) player.start();
            playing=true;
            publish();
        } catch(RuntimeException ex) {failure();}
    }
    private void pause(boolean temporary) {
        if(closed) return;
        returnAfterFocus=temporary;
        requested=false;
        try { if(ready && playing) player.pause(); } catch(RuntimeException ex) {failure();return;}
        playing=false;
        if(!temporary) audio.abandonAudioFocusRequest(focus);
        focused=false;
        handler.removeCallbacks(timeout);
        handler.postDelayed(timeout,300000);
        publish();
    }
    private PendingIntent action(String command) {
        return PendingIntent.getService(this,0,new Intent(this,PlayerService.class).setAction(command),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    private Notification notice() {
        Track song=current();
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.mark)
                .setContentTitle(song.title).setContentText(song.artist).setOnlyAlertOnce(true)
                .setContentIntent(open).setOngoing(playing).setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .addAction(R.drawable.ic_prev,"Previous",action(PREV))
                .addAction(playing?R.drawable.ic_pause:R.drawable.ic_play,playing?"Pause":"Play",action(TOGGLE))
                .addAction(R.drawable.ic_next,"Next",action(NEXT))
                .addAction(R.drawable.ic_stop,"Stop",action(STOP))
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0,1,2)).build();
    }
    private void publish() {
        Track t=current();
        if(t==null || closed) return;
        int state=playing?PlaybackState.STATE_PLAYING:requested?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PAUSED;
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,t.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST,t.artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION,ready?duration():t.duration).build());
        session.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|
                        PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|
                        PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_STOP)
                .setState(state,position(),playing?1f:0f).build());
        getSystemService(NotificationManager.class).notify(ID,notice());
        changed();
    }
    private void failure() {
        Toast.makeText(this,"Cannot play this file. Check access or try another song.",Toast.LENGTH_LONG).show();
        finish();
    }
    private void releasePlayer(){
        MediaPlayer old=player;
        player=null;
        playing=ready=false;
        if(old!=null) old.release();
    }
    private void finish() {
        if(closed) return;
        closed=true;
        handler.removeCallbacksAndMessages(null);
        if(live==this) live=null;
        releasePlayer();
        audio.abandonAudioFocusRequest(focus);
        session.setActive(false);
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        changed();
    }
    @Override public void onDestroy() {
        finish();
        session.release();
        if(registered) unregisterReceiver(unplug);
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
