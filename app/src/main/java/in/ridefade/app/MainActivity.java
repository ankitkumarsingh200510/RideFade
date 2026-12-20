package in.ridefade.app;

import android.Manifest;
import android.app.*;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

import static in.ridefade.app.Dashboard.*;

public final class MainActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Dashboard screen;
    Library library;
    QuickApps apps;
    RideGuide guide;
    private Music monitor, trial;
    private RideLogic rules, demo;
    private long started, nextBT;
    private int demoSecond, idleLevel;
    private TestTone tone;
    VolumeLoop volumes;
    private boolean setupReady;
    private boolean wasBusy;
    private String hint="";
    private boolean resumed, requesting;
    private static final int LOCATION = 50, NOTIFY = 51, AUDIO = 52;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        if (RideService.active==null && state==null) RideService.message="";
        monitor = new Music(this);
        screen = new Dashboard(this);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            screen.setOnApplyWindowInsetsListener((v,w) -> {
                Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left,i.top,i.right,i.bottom);
                return w;
            });
        }
        setContentView(screen);
        library=new Library(this,screen);
        apps=new QuickApps(this,screen);
        refreshRules();
        screen.primary.setOnClickListener(v -> {
            if (demo != null) finishTest("Test stopped.");
            else if (RideService.active != null) RideService.active.end("Ride stopped. Volume current level par rahega.");
            else if (!requesting) confirmRide();
            render();
        });
        TestTone.preload();
        screen.testBox.setOnClickListener(v -> startTest());
        screen.quietCard.setOnClickListener(v -> edit(true));
        screen.cruiseCard.setOnClickListener(v -> edit(false));
        screen.help.setOnClickListener(v -> setup());
        screen.guide.setOnClickListener(v -> {
            if(demo!=null || RideService.active!=null || (guide!=null && guide.isShowing())) return;
            guide=new RideGuide(this,screen,this::startTest);
            guide.show();
        });
    }

    private void refreshRules() {
        rules = RideService.settings(this);
        screen.rules(rules);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if(guide!=null) guide.foreground();
        library.resume();
        apps.resume();
        nextBT = 0;
        ui.post(this::askNext);
        ui.post(refresh);
    }

    @Override protected void onPause() {
        resumed = false;
        if(guide!=null) guide.background();
        library.pause();
        ui.removeCallbacksAndMessages(null);
        if (demo != null) finishTest("Test stopped. Test ke liye app khula rakhein.");
        super.onPause();
    }

    @Override protected void onDestroy(){
        if(guide!=null) guide.dismiss();
        apps.destroy();
        library.destroy();
        super.onDestroy();
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        library.picked(request,result,data);
    }

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            if (!resumed) return;
            render();
            ui.postDelayed(this, demo == null && RideService.active == null ? 600 : 250);
        }
    };

    private boolean allowed(String p) {
        return checkSelfPermission(p)==PackageManager.PERMISSION_GRANTED;
    }
    private boolean precise() { return allowed(Manifest.permission.ACCESS_FINE_LOCATION); }
    private boolean notifyAllowed() {
        return Build.VERSION.SDK_INT<33 || allowed(Manifest.permission.POST_NOTIFICATIONS);
    }
    private boolean gpsReady() {
        LocationManager gps=getSystemService(LocationManager.class);
        return gps!=null && gps.isProviderEnabled(LocationManager.GPS_PROVIDER);
    }
    private boolean permissionsOk() {
        return precise() && notifyAllowed() && RideService.notificationsReady(this);
    }

    // One system prompt at a time. A denial never blocks the parked sound test.
    private void askNext() {
        if(!resumed || requesting || demo!=null || RideService.active!=null) return;
        android.content.SharedPreferences p=getSharedPreferences("onboarding",MODE_PRIVATE);
        if(!precise() && !p.getBoolean("askedLocation",false)) {
            requesting=true;
            p.edit().putBoolean("askedLocation",true).apply();
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION},LOCATION);
        } else if(!notifyAllowed() && !p.getBoolean("askedNotification",false)) {
            requesting=true;
            p.edit().putBoolean("askedNotification",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);
        } else if(!Songs.allowed(this) && !p.getBoolean("askedAudio",false)) {
            requestMusic();
        }
    }

    void requestMusic() {
        if(requesting) return;
        android.content.SharedPreferences p=getSharedPreferences("onboarding",MODE_PRIVATE);
        if(p.getBoolean("askedAudio",false) && !shouldShowRequestPermissionRationale(Songs.ACCESS)) {
            openSettings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));
            return;
        }
        requesting=true;
        p.edit().putBoolean("askedAudio",true).apply();
        requestPermissions(new String[]{Songs.ACCESS},AUDIO);
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] grants) {
        super.onRequestPermissionsResult(code,names,grants);
        if(code==AUDIO) {
            requesting=false;
            library.scan();
            return;
        }
        if(code!=LOCATION && code!=NOTIFY) return;
        requesting=false;
        nextBT=0;
        ui.post(this::askNext);
    }

    private void setup() {
        LinearLayout form=screen.box(true);
        form.setPadding(screen.dp(20),screen.dp(4),screen.dp(20),screen.dp(16));
        screen.add(form,screen.label("RideFade uses GPS speed only during a ride. No route is saved or uploaded.",14,MUTED,false),10);
        boolean alerts=notifyAllowed() && RideService.notificationsReady(this);
        setupRow(form,"Precise location",precise(),"Allow while using the app");
        setupRow(form,"Ride notifications",alerts,"Stop from the notification");
        setupRow(form,"Music and audio",Songs.allowed(this),"Optional for offline songs. You can also use + Files.");
        setupRow(form,"Phone GPS",gpsReady(),"Turn on Location");
        setupRow(form,"Bluetooth audio",monitor.connected(),"Only needed for a GPS ride");
        screen.add(form,screen.label("For the parked test, play a song first or let RideFade play a tune. The test works on the phone speaker too.",14,MUTED,false),18);
        screen.add(form,screen.label("Tap Add app to pin shortcuts. Hold Maps for directions or hold any app to move or remove it. Set up while parked.",14,MUTED,false),16);
        screen.add(form,screen.label("RideFade  0.6.0",12,MUTED,false),14);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(form);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("Ride setup").setView(scroll)
                .setPositiveButton("Done",null)
                .setNegativeButton("App settings",(d,i)->openSettings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:"+getPackageName()))));
        if(!gpsReady()) builder.setNeutralButton("GPS",(d,i)->openSettings(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
        else if(!precise() && shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) ||
            !notifyAllowed() && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            builder.setNeutralButton("Retry",(d,i)-> {
                getSharedPreferences("onboarding",MODE_PRIVATE).edit().clear().apply();
                askNext();
            });
        }
        rounded(builder);
    }
    private void setupRow(LinearLayout form,String label,boolean ok,String hint) {
        TextView row=screen.label(label+"   ·   "+(ok ? "Ready" : "Off"),16,ok ? GREEN:PEACH,true);
        row.setGravity(Gravity.START);
        screen.add(form,row,17);
        if(!ok) {
            TextView note=screen.label(hint,13,MUTED,false);
            note.setGravity(Gravity.START);
            screen.add(form,note,3);
        }
    }
    private void openSettings(Intent i) {
        try { startActivity(i); }
        catch(RuntimeException e){error("Open phone Settings → Apps → RideFade.");}
    }
    private void rounded(AlertDialog.Builder builder) {
        AlertDialog dialog=builder.create();
        dialog.show();
        if(dialog.getWindow()!=null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(
                    screen.shape(PANEL,26),screen.dp(12)));
        }
    }
    private void render() {
        long now=SystemClock.elapsedRealtime();
        boolean busy=demo!=null || RideService.active!=null;
        if(wasBusy && !busy) nextBT=0;
        wasBusy=busy;
        if(!busy && now>=nextBT) {
            boolean bt=monitor.connected();
            String output=bt ? "Bluetooth" : "Device audio";
            if(!output.contentEquals(screen.bluetooth.getText())) {
                screen.bluetooth.setText(output);
                screen.bluetooth.setTextColor(bt ? GREEN : MUTED);
            }
            if(nextBT==0) {
                setupReady=permissionsOk() && gpsReady();
                screen.help.setText(setupReady ? "Setup" : "Setup  •");
                screen.help.setTextColor(setupReady ? INK : PEACH);
            }
            {
                String hintText=monitor.playing() ? "25 sec   ·   Adjusts your music" : "25 sec   ·   Plays a test tune";
                if(!hintText.contentEquals(screen.testHint.getText())) screen.testHint.setText(hintText);
                idleLevel=monitor.phonePercent();
                hint=!setupReady ? "Allow location and notifications in Setup.\nYou can try the sound test now." :
                        bt ? "Play music and start when parked.\nYour starting volume is the limit." :
                        "Connect your intercom for a GPS ride.\nOr try the sound test below.";
            }
            nextBT=now+1200;
        }
        RideService ride=RideService.active;
        if(demo!=null && ride!=null) finishTest("");
        if(demo!=null && drawTest(now)) return;
        if(ride==null) {
            String msg=RideService.message;
            screen.render(false,false,"STANDBY",msg.isEmpty()?hint:msg,-1,idleLevel,GREEN,"Media");
            return;
        }
        Music audio=ride.music;
        RideLogic policy=ride.logic;
        int speed=Math.round(policy.speed(now));
        boolean cruise=policy.cruising(now);
        String mode=audio.paused?"PAUSED":speed<0?"FINDING GPS":cruise?"CRUISE":"SLOW / STOP";
        String detail=audio.paused ? "Resume music within one minute." :
                speed<0 ? "Waiting for reliable speed.\nLow volume is active." :
                "Automatic volume  ·  Limit "+Math.round(100f*audio.cap/audio.max)+"%";
        screen.render(true,false,mode,detail,speed,audio.percent(),cruise?GREEN:BLUE,"Media");
    }

    private void startTest() {
        if(RideService.active!=null || requesting || demo!=null) return;
        String issue;
        if(monitor.playing()) {
            trial=new Music(this);
            issue=trial.prepare(rules,true);
        } else {
            tone=new TestTone(this,monitor);
            issue=tone.start(rules.high);
        }
        if(issue!=null) { finishTest(issue); error(issue); return; }
        RideService.message="";
        demo=RideService.settings(this);
        started=SystemClock.elapsedRealtime();
        demoSecond=-1;
        if(trial!=null) volumes=new VolumeLoop(trial,demo,true);
        screen.setKeepScreenOn(true);
        ui.removeCallbacks(refresh);
        refresh.run();
    }

    private boolean drawTest(long now) {
        int elapsed=(int)(now-started);
        int s=elapsed/1000;
        if(s>=25) {
            finishTest(tone!=null?"Tune complete. For a media volume test, play a song and tap Test again." :
                    "Music test complete. Media volume is at "+trial.percent()+"%.");
            return false;
        }
        if(s!=demoSecond) {
            demoSecond=s;
            demo.sample(RideLogic.demoSpeed(s,demo.slow,demo.fast),now);
        }
        int goal=demo.target(now);
        String issue=tone!=null?tone.tick(goal):volumes.issue;
        if(issue!=null) {
            finishTest(issue);
            return false;
        }
        boolean up=demo.cruising(now);
        String kind=tone!=null?"TUNE":"MUSIC";
        screen.time.setProgress(elapsed,false);
        screen.history.add(elapsed,tone!=null?tone.level:trial.percent());
        screen.render(true,true,kind+" TEST   ·   "+(25-s)+"s",
                "Simulated speed  ·  "+(up?"Cruise":"Slow / stop")+
                (tone!=null?"\nOnly the test tune changes":"\nAdjusting phone media volume"),
                Math.round(demo.speed(now)),tone!=null?tone.level:trial.percent(),up?GREEN:BLUE,
                tone!=null?"Tune":"Media");
        return true;
    }
    private void finishTest(String msg) {
        if(volumes!=null) {
            volumes.stop();
            volumes=null;
        }
        if(tone!=null) tone.close();
        tone=null;
        demo=null;
        trial=null;
        screen.setKeepScreenOn(false);
        nextBT=0;
        RideService.message=msg;
    }

    private void error(String text) {
        rounded(new AlertDialog.Builder(this).setTitle("RideFade").setMessage(text).setPositiveButton("OK",null));
    }
    private void confirmRide() {
        if(!permissionsOk() || !gpsReady()) { setup(); return; }
        String issue=monitor.prepare(rules);
        if(issue!=null) {error(issue);return;}
        rounded(new AlertDialog.Builder(this).setTitle("Start GPS ride?")
                .setMessage("Slow "+rules.low+"%    ·    Cruise limit "+Math.round(100f*monitor.cap/monitor.max)+"%\n\nGPS speed controls media volume even with the screen locked. Stop from the notification. No routes are stored.\n\nSet up while parked. Keep traffic audible.")
                .setPositiveButton("Start",(d,i)-> {
                    try {
                        RideService.message="Starting ride…";
                        startForegroundService(new Intent(this,RideService.class));
                    } catch(RuntimeException ex) {RideService.message="Ride start nahi hui. Check Setup.";}
                }).setNegativeButton("Cancel",null));
    }
    private SeekBar slider(LinearLayout form,String label,int min,int max,int value,String unit) {
        TextView valueText=screen.label("",16,INK,true);
        screen.add(form,valueText,16);
        SeekBar bar=new SeekBar(this);
        bar.setContentDescription(label);
        bar.setMax(max);
        bar.setMin(min);
        bar.setMinimumHeight(screen.dp(52));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar v) {}
            @Override public void onStopTrackingTouch(SeekBar v) {}
            @Override public void onProgressChanged(SeekBar v,int n,boolean fromUser) {
                valueText.setText(label+"   "+n+unit);
            }
        });
        bar.setProgress(value);
        valueText.setText(label+"   "+value+unit);
        screen.add(form,bar,0);
        return bar;
    }

    private void edit(boolean quiet) {
        if (demo!=null || RideService.active!=null) return;
        LinearLayout form=screen.box(true);
        form.setPadding(screen.dp(20),0,screen.dp(20),screen.dp(10));
        SeekBar speed=quiet ? slider(form,"At or below",1,Math.min(40,rules.fast-3),rules.slow," km/h")
                : slider(form,"At or above",rules.slow+3,90,rules.fast," km/h");
        SeekBar volume=quiet ? slider(form,"Slow volume",5,rules.high-5,rules.low,"%")
                : slider(form,"Cruise limit",rules.low+5,100,rules.high,"%");
        screen.add(form,screen.label(quiet ? "Slow speed par volume kam hoga." :
                "Start volume se upar nahi jayega.",14,MUTED,false),6);
        ScrollView scroller=new ScrollView(this);
        scroller.addView(form);
        rounded(new AlertDialog.Builder(this).setTitle(quiet ? "Slow / stop" : "Cruise")
                .setView(scroller)
                .setPositiveButton("Save",(d,i) -> {
                    getSharedPreferences("levels",MODE_PRIVATE).edit()
                        .putInt(quiet?"slow":"fast",speed.getProgress())
                        .putInt(quiet?"low":"high",volume.getProgress()).apply();
                    refreshRules();
                    RideService.message="";
                }).setNegativeButton("Cancel",null));
    }
}
