package android.media;
import java.util.*;
public class AudioManager {
    public static final int STREAM_MUSIC=3, MODE_NORMAL=0, GET_DEVICES_OUTPUTS=2;
    public final AudioDeviceInfo device=new AudioDeviceInfo();
    public List<AudioDeviceInfo> routes=new ArrayList<>(Collections.singletonList(device));
    public int mode,volume=10,writes;
    public boolean playing=true,fixed,muted,blocked;
    public List<AudioDeviceInfo> getAudioDevicesForAttributes(AudioAttributes a){return routes;}
    public AudioDeviceInfo[] getDevices(int i){return routes.toArray(new AudioDeviceInfo[0]);}
    public boolean isVolumeFixed(){return fixed;}
    public int getMode(){return mode;}
    public boolean isMusicActive(){return playing;}
    public int getStreamMaxVolume(int s){return 15;}
    public int getStreamVolume(int s){return volume;}
    public boolean isStreamMute(int s){return muted;}
    public void setStreamVolume(int s,int next,int flags){
        if(blocked) throw new SecurityException();
        if(s!=STREAM_MUSIC || !playing || mode!=0 || muted || fixed || next>10 || next<1)
            throw new AssertionError("unsafe write");
        volume=next;
        writes++;
    }
}
