package in.ridefade.app;
import android.content.Context;
import android.os.Build;
import android.media.*;

public class MusicCheck {
    static int count;
    static void check(boolean ok) {
        count++;
        if(!ok) throw new AssertionError("Music test "+count);
    }
    public static void main(String[] args) {
        RideLogic rule=new RideLogic(8,18,20,70);
        for(int sdk : new int[]{26,31,33,35}){
            Build.VERSION.SDK_INT=sdk;
            Context c=new Context();
            AudioManager a=c.audio;
            Music music=new Music(c);
            check(music.prepare(rule)==null);
            for(long t=1000;t<5000;t+=250) check(music.tick(20,t)==null);
            check(a.volume==3 && a.writes==7);
            for(long t=5000;t<12000;t+=250) check(music.tick(70,t)==null);
            check(a.volume==10 && a.writes==14);
            int before=a.writes;
            music.cancelled=true;
            check(music.tick(20,12000)!=null && a.writes==before);
            check(music.prepare(rule)==null);
            a.playing=false;
            check(music.tick(20,13000)==null && music.paused);
            check(music.tick(20,74000)!=null);
            check(music.prepare(rule)!=null);
            a.playing=true;
            a.mode=2;
            check(music.tick(20,75000)!=null && music.prepare(rule)!=null);
            a.mode=0;
            a.volume=6;
            check(music.tick(20,76000)!=null && a.volume==6);
            a.volume=10;
            a.muted=true;
            check(music.tick(20,77000)!=null && music.prepare(rule)!=null);
            a.muted=false;
            a.device.id++;
            check(music.tick(20,78000)!=null);
            a.device.id--;
            a.device.type=2;
            check(music.tick(20,79000)!=null && music.prepare(rule)!=null);
            a.device.type=8;
            a.routes.add(new AudioDeviceInfo());
            check(music.prepare(rule)!=null);
            a.routes.remove(1);
            a.fixed=true;
            check(music.prepare(rule)!=null);
            a.fixed=false;
            a.volume=3;
            check(music.prepare(rule)!=null);
            a.volume=10;
            a.blocked=true;
            check(music.prepare(rule)==null && music.tick(20,80000)!=null);
            check(a.writes==before);
        }
        Context c=new Context();
        Music ramp=new Music(c);
        check(ramp.prepare(rule,true)==null);
        long now=1000;
        for(int i=0;i<7;i++) {
            check(ramp.tick(20,now)==null && c.audio.volume==9-i);
            now+=320;
        }
        check(ramp.tick(70,now)==null && c.audio.volume==4);
        check(ramp.tick(70,now+200)==null && c.audio.volume==4);
        check(ramp.tick(70,now+600)==null && c.audio.volume==5);
        check(ramp.tick(20,now+750)==null && c.audio.volume==4);
        check(ramp.tick(20,now+1150)==null && c.audio.volume==3);
        check(ramp.tick(70,now+30000)==null && c.audio.volume==4);
        System.out.println("PASS: "+count+" simulated audio checks");
    }
}
