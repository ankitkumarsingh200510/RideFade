package in.ridefade.app;
import android.app.*;
import android.graphics.*;
import android.widget.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.media.*;
import android.Manifest;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.*;
import static org.robolectric.Shadows.*;
import static org.junit.Assert.*;
import java.io.*;
import java.time.Duration;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35, qualifiers="w412dp-h900dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ScreenCheck {
  void shot(Activity a, String name) throws Exception {
    shotWindow(a.getWindow(),name);
  }
  void shotWindow(Window window,String name) throws Exception {
    View v=window.getDecorView();
    v.measure(View.MeasureSpec.makeMeasureSpec(824,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1800,View.MeasureSpec.EXACTLY));
    v.layout(0,0,824,1800);
    Bitmap b=Bitmap.createBitmap(824,1800,Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(b));
    new File("build/screens").mkdirs();
    try(FileOutputStream f=new FileOutputStream("build/screens/"+name+".png")) { b.compress(Bitmap.CompressFormat.PNG,100,f); }
  }
  Dashboard dash(MainActivity a) {
    return (Dashboard)((ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0);
  }
  MainActivity active;
  MainActivity launch() {
    MainActivity a=Robolectric.buildActivity(MainActivity.class).setup().get();
    shadowOf(Looper.getMainLooper()).idle();
    active=a;
    return a;
  }
  void deny(MainActivity a) {
    // A manual test callback bypasses Activity's OS dispatch, which normally resets this flag.
    org.robolectric.util.ReflectionHelpers.setField(a,"mHasCurrentPermissionsRequest",false);
    a.onRequestPermissionsResult(50,new String[]{Manifest.permission.ACCESS_FINE_LOCATION},new int[]{-1});
    shadowOf(Looper.getMainLooper()).idle();
    // A manual test callback bypasses Activity's OS dispatch, which normally resets this flag.
    org.robolectric.util.ReflectionHelpers.setField(a,"mHasCurrentPermissionsRequest",false);
    a.onRequestPermissionsResult(51,new String[]{Manifest.permission.POST_NOTIFICATIONS},new int[]{-1});
    shadowOf(Looper.getMainLooper()).idle();
    assertArrayEquals(new String[]{Songs.ACCESS},shadowOf(a).getLastRequestedPermission().requestedPermissions);
    // A manual test callback bypasses Activity's OS dispatch, which normally resets this flag.
    org.robolectric.util.ReflectionHelpers.setField(a,"mHasCurrentPermissionsRequest",false);
    a.onRequestPermissionsResult(52,new String[]{Songs.ACCESS},new int[]{-1});
    shadowOf(Looper.getMainLooper()).idle();
  }
  void waitMs(int ms) {
    long end=SystemClock.elapsedRealtime()+ms;
    while(SystemClock.elapsedRealtime()<end) {
      long step=Math.min(40,end-SystemClock.elapsedRealtime());
      if(active.volumes!=null) shadowOf(active.volumes.looper()).idle();
      shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(step));

    }
  }
  @Test public void firstOpen() throws Exception {
    shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS,Songs.ACCESS);
    MainActivity a=launch();
    assertArrayEquals(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},shadowOf(a).getLastRequestedPermission().requestedPermissions);
    // A manual test callback bypasses Activity's OS dispatch, which normally resets this flag.
    org.robolectric.util.ReflectionHelpers.setField(a,"mHasCurrentPermissionsRequest",false);
    a.onRequestPermissionsResult(50,new String[]{Manifest.permission.ACCESS_FINE_LOCATION},new int[]{-1});
    shadowOf(Looper.getMainLooper()).idle();
    assertArrayEquals(new String[]{Manifest.permission.POST_NOTIFICATIONS},shadowOf(a).getLastRequestedPermission().requestedPermissions);
    // A manual test callback bypasses Activity's OS dispatch, which normally resets this flag.
    org.robolectric.util.ReflectionHelpers.setField(a,"mHasCurrentPermissionsRequest",false);
    a.onRequestPermissionsResult(51,new String[]{Manifest.permission.POST_NOTIFICATIONS},new int[]{-1});
    shadowOf(Looper.getMainLooper()).idle();
    assertArrayEquals(new String[]{Songs.ACCESS},shadowOf(a).getLastRequestedPermission().requestedPermissions);
    // A manual test callback bypasses Activity's OS dispatch, which normally resets this flag.
    org.robolectric.util.ReflectionHelpers.setField(a,"mHasCurrentPermissionsRequest",false);
    a.onRequestPermissionsResult(52,new String[]{Songs.ACCESS},new int[]{-1});
    waitMs(1000);
    AudioManager m=a.getSystemService(AudioManager.class);
    m.setStreamVolume(3,8,0);
    waitMs(1500);
    assertTrue(dash(a).low.getHeight()>0);
    assertTrue(dash(a).testBox.isShown());
    shot(a,"dashboard");
    dash(a).help.performClick();
    assertTrue(org.robolectric.shadows.ShadowDialog.getLatestDialog().isShowing());
  }
  @Test public void parkedPhoneMusic() throws Exception {
    MainActivity a=launch(); deny(a);
    AudioManager m=a.getSystemService(AudioManager.class);
    shadowOf(m).setIsMusicActive(true);
    m.setStreamVolume(3,10,0);
    Dashboard d=dash(a);
    d.testBox.performClick();
    waitMs(3000);
    assertEquals(d.info.getText().toString(),"Stop test",d.primary.getText().toString());
    int low=m.getStreamVolume(3);
    assertTrue("Low: "+low,low<10);
    waitMs(7500);
    shot(a,"music");
    assertEquals(10,m.getStreamVolume(3));
    waitMs(5000);
    assertEquals(low,m.getStreamVolume(3));
    waitMs(7500);
    shot(a,"final");
    waitMs(3000);
    assertEquals(10,m.getStreamVolume(3));
    assertEquals("Start ride",d.primary.getText().toString());
  }
  @Test public void alreadyGranted() throws Exception {
    shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.POST_NOTIFICATIONS,Songs.ACCESS);
    MainActivity a=launch();
    assertNull(shadowOf(a).getLastRequestedPermission());
    Dashboard d=dash(a);
    d.quietCard.performClick();
    assertTrue(org.robolectric.shadows.ShadowDialog.getLatestDialog().isShowing());
  }
  @Test public void movingThenSlow() throws Exception {
    MainActivity a=launch(); deny(a);
    AudioManager m=a.getSystemService(AudioManager.class);
    shadowOf(m).setIsMusicActive(true);
    m.setStreamVolume(3,10,0);
    RideLogic gps=new RideLogic(8,18,20,70);
    Music music=new Music(a);
    // Permit simulated phone audio only in this fixture, then run the live scheduling path.
    assertNull(music.prepare(gps,true));
    a.volumes=new VolumeLoop(music,gps,false);
    try {
      waitMs(3000);
      assertEquals(3,m.getStreamVolume(3));
      for(int i=0;i<3;i++){
        gps.sample(24,SystemClock.elapsedRealtime());
        waitMs(1000);
      }
      int climbing=m.getStreamVolume(3);
      assertTrue("upward progress "+climbing,climbing>3 && climbing<10);
      gps.sample(0,SystemClock.elapsedRealtime());
      waitMs(1300);
      assertEquals(3,m.getStreamVolume(3));
      for(int i=0;i<7;i++){
        gps.sample(25,SystemClock.elapsedRealtime());
        waitMs(1000);
      }
      assertEquals(10,m.getStreamVolume(3));
      waitMs(8000);
      assertEquals(3,m.getStreamVolume(3));
    } finally { a.volumes.stop(); a.volumes=null; }
  }
  @Test public void manualOverride() throws Exception {
    MainActivity a=launch(); deny(a);
    AudioManager m=a.getSystemService(AudioManager.class);
    shadowOf(m).setIsMusicActive(true);
    m.setStreamVolume(3,10,0);
    Dashboard d=dash(a);
    d.testBox.performClick();
    waitMs(2200);
    m.setStreamVolume(3,6,0);
    waitMs(5000);
    assertEquals(6,m.getStreamVolume(3));
    assertEquals("Start ride",d.primary.getText().toString());
  }
  @Test public void stopDuringFade() throws Exception {
    MainActivity a=launch(); deny(a);
    AudioManager m=a.getSystemService(AudioManager.class);
    shadowOf(m).setIsMusicActive(true);
    m.setStreamVolume(3,10,0);
    Dashboard d=dash(a);
    d.testBox.performClick();
    assertNotSame(Looper.getMainLooper(),a.volumes.looper());
    waitMs(500);
    int level=m.getStreamVolume(3);
    assertTrue(level<10 && level>3);
    d.primary.performClick();
    assertNull(a.volumes);
    waitMs(3500);
    assertEquals(level,m.getStreamVolume(3));
  }
  @Test public void libraryPlayback() throws Exception {
    shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.POST_NOTIFICATIONS,Songs.ACCESS);
    MainActivity a=launch(); waitMs(500);
    Songs data=new Songs();
    android.database.MatrixCursor cursor=new android.database.MatrixCursor(
        new String[]{"_id","title","artist","duration","relative_path","_display_name"});
    String[] tracks={"Amber Roads","Blue Hour","First Light","Hill Station","Into the Night","On the Move","Silver Lake","The Coast","The Last Mile","Valley Run"};
    for(int i=0;i<tracks.length;i++) cursor.addRow(new Object[]{i+1,tracks[i],i%2==0?"Westbound":"Indigo Lane",195000+i*5000,"Download/",tracks[i]+".mp3"});
    data.readRows(cursor);
    cursor.close();
    assertEquals("Download",data.all.get(0).folder);
    assertEquals(10,data.all.size());
    data.lists.put("Folder · Download",data.all);
    a.library.catalog=data;
    Dashboard d=dash(a);
    d.player.performClick();
    waitMs(300);
    assertTrue(a.library.showing());
    assertEquals(10,a.library.songs.getCount());
    a.library.search.setText("indigo"); waitMs(300);
    assertEquals(5,a.library.songs.getCount());
    a.library.search.setText(""); waitMs(300);
    org.robolectric.shadows.ShadowMediaPlayer.setMediaInfoProvider(src ->
        new org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(195000,10));
    a.library.songs.performItemClick(null,1,1);
    Intent command=shadowOf(a).getNextStartedService();
    assertNotNull(command);
    ServiceController<PlayerService> c=Robolectric.buildService(PlayerService.class,command).create().startCommand(0,1);
    waitMs(300);
    PlayerService service=c.get();
    assertSame(service,PlayerService.live);
    assertEquals("Blue Hour",service.current().title);
    assertTrue(service.playing);
    d.player.play.performClick();
    assertFalse(service.playing);
    d.player.play.performClick();
    assertTrue(service.playing);
    d.player.next.performClick(); waitMs(300);
    assertEquals("First Light",service.current().title);
    d.player.prev.performClick(); waitMs(300);
    assertEquals("Blue Hour",service.current().title);
    service.seek(46000);
    waitMs(600);
    shotWindow(a.library.dialog.getWindow(),"library");
    a.library.dialog.dismiss();
    shadowOf(a.getSystemService(AudioManager.class)).setIsMusicActive(true);
    a.getSystemService(AudioManager.class).setStreamVolume(3,10,0);
    waitMs(1600);
    shot(a,"player");
    c.destroy();
    assertNull(PlayerService.live);
  }
  void fixture(String pkg,String title){
    android.content.pm.PackageInfo p=new android.content.pm.PackageInfo();
    p.packageName=pkg;
    p.applicationInfo=new android.content.pm.ApplicationInfo();
    p.applicationInfo.packageName=pkg;
    p.applicationInfo.nonLocalizedLabel=title;
    p.applicationInfo.enabled=true;
    android.content.pm.ActivityInfo ai=new android.content.pm.ActivityInfo();
    ai.applicationInfo=p.applicationInfo;
    ai.packageName=pkg;
    ai.name=pkg+".Home";
    ai.nonLocalizedLabel=title;
    ai.enabled=true;
    ai.exported=true;

    org.robolectric.shadows.ShadowPackageManager pm=shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
    pm.installPackage(p);
    pm.addActivityIfNotPresent(new ComponentName(pkg,ai.name));
    pm.addOrUpdateActivity(ai);
    IntentFilter f=new IntentFilter(Intent.ACTION_MAIN);
    f.addCategory(Intent.CATEGORY_LAUNCHER);
    pm.addIntentFilterForActivity(new ComponentName(pkg,ai.name),f);
  }

  @Test public void shortcuts() throws Exception {
    shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.POST_NOTIFICATIONS,Songs.ACCESS);
    fixture(QuickApps.MAPS,"Google Maps");
    fixture(QuickApps.PAY,"Google Pay");
    fixture("example.fuel","Fuel log");
    fixture("example.weather","Weather");
    MainActivity a=launch();
    QuickApps q=a.apps;
    assertEquals(2,q.pins.size());
    q.strip.getChildAt(0).performClick();
    Intent map=shadowOf(a).getNextStartedActivity();
    assertNotNull(map);
    assertEquals(QuickApps.MAPS,map.getComponent().getPackageName());
    q.strip.getChildAt(1).performClick();
    Intent pay=shadowOf(a).getNextStartedActivity();
    assertNotNull(pay);
    assertEquals(QuickApps.PAY,pay.getComponent().getPackageName());
    assertNull(pay.getData());
    assertEquals(Intent.ACTION_MAIN,pay.getAction());
    q.add.performClick();
    q.search.setText("fuel");
    for(int i=0;i<200 && q.apps.getCount()==0;i++){Thread.sleep(10);waitMs(10);}
    assertEquals(1,q.apps.getCount());
    q.apps.performItemClick(null,0,0);
    assertEquals(3,q.pins.size());
    q.search.setText("");
    waitMs(200);
    shotWindow(q.picker.getWindow(),"picker");
    q.picker.dismiss();
    assertTrue(q.pins.contains("example.fuel"));
    q.first("example.fuel");
    assertEquals("example.fuel",q.pins.get(0));
    q.strip.getChildAt(0).performClick();
    assertEquals("example.fuel",shadowOf(a).getNextStartedActivity().getComponent().getPackageName());
    q.remove(QuickApps.PAY);
    MainActivity reopened=launch();
    assertEquals(q.pins,reopened.apps.pins);
    assertFalse(reopened.apps.pins.contains(QuickApps.PAY));
    String destination="Sector 17 & 18, Chandigarh";
    Intent route=QuickApps.routeIntent(destination);
    assertEquals(QuickApps.MAPS,route.getPackage());
    assertEquals(destination,route.getData().getQueryParameter("destination"));
  }

  @Test public void unavailableShortcut() throws Exception {
    MainActivity a=launch();deny(a);
    a.apps.pin("example.gone","Missing");
    a.apps.launch("example.gone");
    assertTrue(org.robolectric.shadows.ShadowDialog.getLatestDialog().isShowing());
    a.apps.remove("example.gone");
    assertFalse(a.apps.pins.contains("example.gone"));
  }

  @Test public void guidePlayback() throws Exception {
    MainActivity a=launch(); deny(a);
    AudioManager m=a.getSystemService(AudioManager.class);
    m.setStreamVolume(3,8,0);
    Dashboard d=dash(a);
    d.guide.performClick();
    waitMs(100);
    RideGuide g=a.guide;
    assertTrue(g.isShowing());
    if(g.toggle.getText().toString().equals("Play")) g.toggle.performClick();
    waitMs(800);
    assertTrue(g.scene.time>0);
    g.toggle.performClick();
    int paused=g.scene.time;
    waitMs(600);
    assertEquals(paused,g.scene.time);
    g.frame(7000);
    shotWindow(g.getWindow(),"guide");
    assertEquals(0,RideScene.speed(7000));
    assertEquals(20,RideScene.volume(7000));
    assertEquals(70,RideScene.volume(0));
    assertEquals(8,RideScene.speed(4200));
    assertEquals(18,RideScene.speed(10500));
    assertEquals(20,RideScene.volume(12500));
    assertEquals(70,RideScene.volume(16100));
    g.language.performClick();
    assertTrue(g.scene.english);
    g.language.performClick();
    g.toggle.performClick();
    waitMs(400);
    g.background();
    int frozen=g.scene.time;
    waitMs(200);
    assertEquals(frozen,g.scene.time);
    g.foreground();
    waitMs(100);
    assertTrue(g.scene.time>frozen);
    g.toggle.performClick();
    g.frame(17700);
    g.toggle.performClick();
    waitMs(650);
    assertEquals("Replay",g.toggle.getText().toString());
    g.toggle.performClick();
    waitMs(80);
    assertTrue(g.scene.time<500);
    g.done.performClick();
    waitMs(100);
    assertFalse(g.isShowing());
    int atClose=g.scene.time;
    waitMs(500);
    assertEquals(atClose,g.scene.time);
    assertEquals(8,m.getStreamVolume(3));
    assertNull(RideService.active);
    assertNull(a.volumes);
  }
  @Test public void tune() throws Exception {
    MainActivity a=launch(); deny(a);
    AudioManager m=a.getSystemService(AudioManager.class);
    shadowOf(m).setIsMusicActive(false);
    m.setStreamVolume(3,9,0);
    Dashboard d=dash(a);
    d.testBox.performClick();
    waitMs(2400);
    shot(a,"tune");
    assertEquals(d.info.getText().toString(),"Stop test",d.primary.getText().toString());
    assertTrue(d.dial.getContentDescription().toString(),d.dial.getContentDescription().toString().contains("Tune 20"));
    waitMs(7900);
    assertTrue(d.status.getText()+" "+d.dial.getContentDescription(),d.dial.getContentDescription().toString().contains("Tune 70"));
    d.primary.performClick();
    assertEquals(9,m.getStreamVolume(3));
    assertEquals("Start ride",d.primary.getText().toString());
  }
}
