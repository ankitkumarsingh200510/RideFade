package in.ridefade.app;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Insets;
import android.os.*;
import android.view.*;
import android.widget.*;
import static in.ridefade.app.Dashboard.*;

/** Offline walkthrough. Only the separate, explicit parked-test action touches audio. */
final class RideGuide extends Dialog {
    private final Dashboard ui;
    final RideScene scene;
    final TextView language,toggle,done,tryTest;
    final SeekBar timeline;
    private final TextView lead,description,clock,note,sub;
    private final TextView[] names=new TextView[4],steps=new TextView[4];
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean playing,restore,scrubResume,english;
    private long origin;
    private int lastSecond=-1;

    RideGuide(MainActivity a,Dashboard d,Runnable test) {
        super(a,android.R.style.Theme_Material_NoActionBar);
        ui=d;
        english=a.getSharedPreferences("guide",Context.MODE_PRIVATE).getBoolean("english",false);
        LinearLayout root=d.box(true);
        root.setBackgroundColor(BG);
        root.setPadding(d.dp(18),d.dp(10),d.dp(18),d.dp(10));
        Window window=getWindow();
        if(Build.VERSION.SDK_INT>=30){
            window.setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v,w)->{
                Insets in=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(d.dp(18)+in.left,d.dp(8)+in.top,d.dp(18)+in.right,d.dp(10)+in.bottom);
                return w;
            });
        }
        LinearLayout top=d.box(false);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView back=PlayerBar.button(d,R.drawable.ic_back,"Back to dashboard",INK);
        back.setOnClickListener(v->dismiss());
        top.addView(back,d.dp(44),d.dp(48));
        top.addView(PlayerBar.line(d,"How to use",22,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        language=pill("English",PANEL,GREEN);
        language.setOnClickListener(v->{
            english=!english;
            a.getSharedPreferences("guide",Context.MODE_PRIVATE).edit().putBoolean("english",english).apply();
            words();
        });
        top.addView(language);
        d.add(root,top,0);

        ScrollView scroll=new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content=d.box(true);
        scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
        content.setPadding(0,0,0,d.dp(12));
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        lead=left(20,INK,true);
        description=left(14,MUTED,false);
        d.add(content,lead,12);
        d.add(content,description,5);

        LinearLayout movie=d.box(true);
        movie.setBackground(d.shape(0xff121f1a,20));
        movie.setClipToOutline(true);
        scene=new RideScene(a);
        movie.addView(scene,-1,-2);
        LinearLayout controls=d.box(false);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setPadding(d.dp(12),0,d.dp(14),d.dp(10));
        toggle=pill("Pause",0xff244634,GREEN);
        toggle.setMinWidth(d.dp(84));
        toggle.setOnClickListener(v->{ if(playing) pause(); else play(); });
        controls.addView(toggle);
        timeline=new SeekBar(a);
        timeline.setContentDescription("Animation position");
        timeline.setMax(RideScene.DURATION);
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar bar){scrubResume=playing;pause();}
            @Override public void onProgressChanged(SeekBar bar,int ms,boolean manual){
                if(manual){frame(ms);origin=SystemClock.uptimeMillis()-ms;}
            }
            @Override public void onStopTrackingTouch(SeekBar bar){
                if(scrubResume && scene.time<RideScene.DURATION) play();
                else pause();
            }
        });
        controls.addView(timeline,new LinearLayout.LayoutParams(0,d.dp(44),1));
        clock=d.label("",12,INK,false);
        clock.setTypeface(android.graphics.Typeface.MONOSPACE);
        controls.addView(clock);
        movie.addView(controls,-1,-2);
        d.add(content,movie,14);
        sub=left(13,0xffa4d8b8,false);
        d.add(content,sub,9);

        for(int i=0;i<names.length;i++){
            LinearLayout row=d.box(false);
            TextView index=d.label(String.valueOf(i+1),15,GREEN,true);
            index.setBackground(d.shape(0xff193222,17));
            row.addView(index,d.dp(32),d.dp(32));
            LinearLayout copy=d.box(true);
            copy.setPadding(d.dp(12),0,0,0);
            names[i]=left(16,INK,true);
            steps[i]=left(14,MUTED,false);
            d.add(copy,names[i],0);
            d.add(copy,steps[i],4);
            row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));
            d.add(content,row,18);
        }
        note=left(13,PEACH,false);
        d.add(content,note,17);
        LinearLayout foot=d.box(false);
        done=pill("Done",PANEL,INK);
        done.setOnClickListener(v->dismiss());
        foot.addView(done,new LinearLayout.LayoutParams(0,d.dp(52),1));
        foot.addView(new Space(a),d.dp(10),1);
        tryTest=pill("Test while parked",GREEN,BG);
        tryTest.setOnClickListener(v->{
            dismiss();
            if(RideService.active==null && !a.isFinishing()) test.run();
        });
        foot.addView(tryTest,new LinearLayout.LayoutParams(0,d.dp(52),2));
        d.add(root,foot,9);
        words();
        frame(0);
        setContentView(root);
        window.setLayout(-1,-1);
    }

    private TextView pill(String s,int bg,int color) {
        TextView v=ui.label(s,14,color,true);
        v.setBackground(ui.press(bg,26));
        v.setPadding(ui.dp(13),0,ui.dp(13),0);
        v.setMinHeight(ui.dp(44));
        return v;
    }
    private TextView left(int size,int color,boolean bold) {
        TextView v=ui.label("",size,color,bold);
        v.setGravity(Gravity.START);
        v.setLineSpacing(ui.dp(2),1f);
        return v;
    }
    private void words(){
        scene.setLanguage(english);
        language.setText(english?"Hinglish":"English");
        lead.setText(english?"Slow down, turn the music down":"Bike slow, music low");
        description.setText(english?
                "RideFade adjusts music using GPS speed. It cannot detect the colour of a traffic light.":
                "RideFade GPS speed se music ka volume badalta hai. Ye traffic light ka rang nahi pehchanta.");
        sub.setText(english?"18-second demo with default settings. Your audio is unchanged.":"18 sec ka demo hai. Isse phone ki awaaz nahi badlegi.");
        names[0].setText(english?"Set up while parked":"Pehle bike park karein");
        steps[0].setText(english?
                "Select your Bluetooth intercom for media. In Setup, allow precise location and notifications, and turn on GPS.":
                "Bluetooth intercom ko media output banayein. Setup mein precise location aur notifications allow karein. GPS on rakhein.");
        names[1].setText(english?"Choose your music":"Apna gaana chunein");
        steps[1].setText(english?
                "Open Offline music or your usual player. Set a comfortable volume that lets you hear traffic. This is the upper limit.":
                "Offline music ya apne player mein gaana chalayein. Volume itna rakhein ki traffic sunai de. Yahi maximum limit hogi.");
        names[2].setText(english?"Adjust the volume profile":"Volume profile set karein");
        steps[2].setText(english?
                "Tap Slow / stop or Cruise to edit. Defaults are 20% at 8 km/h or less, and up to 70% after 2 seconds at 18 km/h or more.":
                "Slow / stop aur Cruise par tap karke settings badlein. Default mein 8 km/h ya kam par 20%, aur 18 km/h ya zyada par 2 second baad 70% tak.");
        names[3].setText(english?"Start and stop a ride":"Start ride dabayein");
        steps[3].setText(english?
                "Start before moving. Screen lock is fine. Once parked, use Stop ride in the app or notification. A manual volume change stops automatic control.":
                "Chalne se pehle Start ride dabayein. Screen lock kar sakte hain. Park karke app ya notification se Stop ride karein. Khud volume badalne par auto control rukta hai.");
        note.setText(english?
                "Test while parked runs a separate 25-second sound test. It adjusts playing music or plays a sample tune.":
                "Test while parked mein 25 sec tak gaane ki asli awaaz badlegi. Gaana band ho toh test tune bajegi.");
    }
    @Override protected void onStart() {
        super.onStart();
        if(ValueAnimator.areAnimatorsEnabled()) play(); else pause();
    }
    private final Runnable tick=new Runnable() {
        @Override public void run(){
            if(!playing) return;
            int ms=(int)Math.min(RideScene.DURATION,SystemClock.uptimeMillis()-origin);
            frame(ms);
            if(ms>=RideScene.DURATION) pause();
            else handler.postDelayed(this,Math.min(32,RideScene.DURATION-ms));
        }
    };
    void frame(int ms){
        scene.setFrame(ms);
        if(timeline.getProgress()!=ms) timeline.setProgress(ms);
        int seconds=ms/1000;
        if(lastSecond!=seconds){
            lastSecond=seconds;
            clock.setText(Songs.clock(ms)+" / 0:18");
        }
    }
    private void play(){
        if(scene.time>=RideScene.DURATION) frame(0);
        origin=SystemClock.uptimeMillis()-scene.time;
        handler.removeCallbacks(tick);
        playing=true;
        toggle.setText("Pause");
        handler.post(tick);
    }
    private void pause(){
        handler.removeCallbacks(tick);
        playing=false;
        toggle.setText(scene.time>=RideScene.DURATION?"Replay":scene.time==0?"Play":"Resume");
    }
    void background(){restore=playing;pause();}
    void foreground(){if(restore && isShowing()) play();restore=false;}
    @Override protected void onStop(){
        restore=false;
        pause();
        super.onStop();
    }
}
