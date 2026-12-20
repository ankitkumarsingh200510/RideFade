package in.ridefade.app;

import android.app.*;
import android.content.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static in.ridefade.app.Dashboard.*;
import static in.ridefade.app.Songs.Track;

final class Library {
    private static final String ALL="All songs",LIKED="Liked";
    private static final int PICK=53;
    private final MainActivity a;
    private final Dashboard d;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService scanner=Executors.newSingleThreadExecutor();
    private final Runnable changed=this::update;
    private final Set<String> liked;
    private final SharedPreferences prefs;
    private boolean scanning,destroyed,resumed,dragging,scanAgain;
    private boolean seenAccess;
    private long lastScan=-60000;
    Songs catalog=new Songs();
    private String group=ALL;
    Dialog dialog;
    private LinearLayout chips,nowPanel;
    private TextView count,empty,allow,elapsed,length;
    private PlayerBar bar;
    private SeekBar seek;
    EditText search;
    ListView songs;
    private final Rows rows=new Rows();
    private final List<Track> visible=new ArrayList<>();
    private final Runnable filterLater=this::filter;

    Library(MainActivity a,Dashboard dashboard) {
        this.a=a;
        d=dashboard;
        prefs=a.getSharedPreferences("library",Context.MODE_PRIVATE);
        liked=new HashSet<>(prefs.getStringSet("likes",Collections.emptySet()));
        d.player.browse=this::open;
        d.player.play.setOnClickListener(v->{
            if(PlayerService.live!=null) PlayerService.live.toggle();
            else if(!catalog.all.isEmpty()) PlayerService.play(a,catalog.all,0);
            else open();
        });
    }
    void resume() {
        resumed=true;
        PlayerService.observer=changed;
        if(seenAccess!=Songs.allowed(a) || SystemClock.elapsedRealtime()-lastScan>30000) scan();
        update();
    }
    void pause() {
        resumed=false;
        if(PlayerService.observer==changed) PlayerService.observer=null;
        main.removeCallbacks(progress);
    }
    void destroy() {
        destroyed=true;
        pause();
        if(dialog!=null) dialog.dismiss();
        scanner.shutdownNow();
        main.removeCallbacksAndMessages(null);
    }
    void scan() {
        if(destroyed) return;
        if(scanning) {scanAgain=true;return;}
        scanning=true;
        seenAccess=Songs.allowed(a);
        lastScan=SystemClock.elapsedRealtime();
        if(showing()) filter();
        Context context=a.getApplicationContext();
        scanner.execute(()->{
            Songs found=Songs.read(context);
            main.post(()->{
                if(destroyed) return;
                scanning=false;
                if(scanAgain || seenAccess!=Songs.allowed(a)) {
                    scanAgain=false;
                    scan();
                    return;
                }
                catalog=found;
                if(showing()) {
                    if(!group.equals(ALL) && !group.equals(LIKED) && !catalog.lists.containsKey(group)) group=ALL;
                    rebuildChips();
                    filter();
                }
                update();
            });
        });
    }
    private void pick() {
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("audio/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true)
                .putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {a.startActivityForResult(i,PICK);}
        catch(ActivityNotFoundException ex){Toast.makeText(a,"File picker unavailable",Toast.LENGTH_SHORT).show();}
    }
    void picked(int request,int result,Intent data) {
        if(request!=PICK || result!=Activity.RESULT_OK || data==null) return;
        Set<Uri> chosen=new LinkedHashSet<>();
        if(data.getData()!=null) chosen.add(data.getData());
        ClipData clips=data.getClipData();
        if(clips!=null) for(int i=0;i<clips.getItemCount();i++) chosen.add(clips.getItemAt(i).getUri());
        int failed=0;
        for(Uri uri:chosen) {
            if(uri==null || !"content".equals(uri.getScheme())) continue;
            try {a.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}
            catch(RuntimeException e){failed++;}
        }
        if(failed>0) Toast.makeText(a,"Some files could not be added. Try a local folder.",Toast.LENGTH_LONG).show();
        group=ALL;
        if(showing()) search.setText("");
        scan();
    }
    boolean showing(){return dialog!=null && dialog.isShowing();}
    private TextView pill(String name,boolean bright) {
        TextView v=d.label(name,14,bright?BG:INK,true);
        v.setBackground(d.press(bright?GREEN:0xff303532,26));
        v.setPadding(d.dp(16),0,d.dp(16),0);
        v.setMinHeight(d.dp(42));
        return v;
    }
    void open() {
        if(showing() || destroyed) return;
        dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        LinearLayout root=d.box(true);
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xff174329,0xff111511,BG,BG});
        root.setBackground(bg);
        root.setPadding(d.dp(18),d.dp(10),d.dp(18),d.dp(12));
        Window win=dialog.getWindow();
        if(Build.VERSION.SDK_INT>=30) {
            win.setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v,w)->{
                android.graphics.Insets in=w.getInsets(WindowInsets.Type.systemBars()|
                        WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(d.dp(18)+in.left,d.dp(10)+in.top,d.dp(18)+in.right,d.dp(12)+in.bottom);
                return w;
            });
        }
        win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        LinearLayout top=d.box(false);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView back=PlayerBar.button(d,R.drawable.ic_back,"Back to ride",INK);
        back.setOnClickListener(v->dialog.dismiss());
        top.addView(back,d.dp(44),d.dp(48));
        TextView heading=PlayerBar.line(d,"Offline music",23,INK,true);
        heading.setLetterSpacing(-.035f);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        ImageView reload=PlayerBar.button(d,R.drawable.ic_refresh,"Scan phone again",INK);
        reload.setOnClickListener(v->scan());
        top.addView(reload,d.dp(44),d.dp(48));
        TextView add=pill("+ Files",false);
        add.setOnClickListener(v->pick());
        top.addView(add);
        d.add(root,top,0);

        search=new EditText(a);
        search.setSingleLine();
        search.setImeOptions(EditorInfo.IME_ACTION_DONE);
        search.setHint("Search songs or artists");
        search.setHintTextColor(MUTED);
        search.setTextColor(INK);
        search.setTextSize(15);
        search.setBackground(d.shape(0x21ffffff,14));
        search.setPadding(d.dp(16),0,d.dp(12),0);
        search.setMinHeight(d.dp(48));
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int i,int c,int n){}
            public void onTextChanged(CharSequence s,int i,int c,int n){}
            public void afterTextChanged(Editable s){
                main.removeCallbacks(filterLater);
                main.postDelayed(filterLater,120);
            }
        });
        d.add(root,search,15);
        HorizontalScrollView scroller=new HorizontalScrollView(a);
        chips=d.box(false);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.addView(chips);
        d.add(root,scroller,14);
        allow=pill("Allow music access",false);
        allow.setOnClickListener(v->a.requestMusic());
        d.add(root,allow,10);
        LinearLayout actions=d.box(false);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        count=PlayerBar.line(d,"",14,MUTED,true);
        actions.addView(count,new LinearLayout.LayoutParams(0,-2,1));
        TextView shuffle=d.label("Shuffle",14,GREEN,true);
        shuffle.setMinHeight(d.dp(44));
        shuffle.setPadding(d.dp(12),0,d.dp(16),0);
        shuffle.setOnClickListener(v->{
            if(!visible.isEmpty()) {
                List<Track> shuffled=new ArrayList<>(visible);
                Collections.shuffle(shuffled);
                PlayerService.play(a,shuffled,0);
            }
        });
        actions.addView(shuffle);
        TextView play=pill("Play all",true);
        play.setOnClickListener(v->{if(!visible.isEmpty()) PlayerService.play(a,visible,0);});
        actions.addView(play);
        d.add(root,actions,13);
        FrameLayout tracks=new FrameLayout(a);
        empty=d.label("",15,MUTED,false);
        empty.setPadding(d.dp(14),0,d.dp(14),0);
        tracks.addView(empty,-1,-1);
        songs=new ListView(a);
        songs.setDivider(null);
        songs.setVerticalScrollBarEnabled(false);
        songs.setAdapter(rows);
        songs.setOnItemClickListener((p,v,index,id)->PlayerService.play(a,visible,index));
        tracks.addView(songs,-1,-1);
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,0,1);
        size.topMargin=d.dp(8);
        root.addView(tracks,size);
        nowPanel=d.box(true);
        bar=new PlayerBar(d);
        bar.browse=()->dialog.dismiss();
        d.add(nowPanel,bar,6);
        LinearLayout scrub=d.box(false);
        scrub.setGravity(Gravity.CENTER_VERTICAL);
        elapsed=d.label("0:00",12,MUTED,false);
        length=d.label("0:00",12,MUTED,false);
        seek=new SeekBar(a);
        seek.setContentDescription("Song position");
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){dragging=true;}
            public void onStopTrackingTouch(SeekBar b){
                dragging=false;
                if(PlayerService.live!=null) PlayerService.live.seek(b.getProgress());
            }
            public void onProgressChanged(SeekBar b,int n,boolean user){
                if(user) elapsed.setText(Songs.clock(n));
            }
        });
        scrub.addView(elapsed);
        scrub.addView(seek,new LinearLayout.LayoutParams(0,d.dp(40),1));
        scrub.addView(length);
        d.add(nowPanel,scrub,0);
        d.add(root,nowPanel,0);
        dialog.setContentView(root);
        dialog.setOnDismissListener(x->{
            main.removeCallbacks(progress);
            main.removeCallbacks(filterLater);
            dragging=false;
        });
        dialog.show();
        win.setLayout(-1,-1);
        rebuildChips();
        filter();
        update();
        if(!scanning && SystemClock.elapsedRealtime()-lastScan>5000) scan();
    }
    private void rebuildChips(){
        chips.removeAllViews();
        List<String> names=new ArrayList<>();
        names.add(ALL); names.add(LIKED);
        names.addAll(catalog.lists.keySet());
        for(String label:names){
            TextView chip=pill(label,label.equals(group));
            chip.setOnClickListener(v->{group=label;rebuildChips();filter();songs.setSelection(0);});
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,-2);
            size.rightMargin=d.dp(8);
            chips.addView(chip,size);
        }
    }
    private void filter(){
        if(!showing()) return;
        visible.clear();
        String query=search.getText().toString().toLowerCase(Locale.ROOT).trim();
        List<Track> source=catalog.lists.get(group);
        if(source==null) source=catalog.all;
        for(Track t:source) {
            if(group.equals(LIKED) && !liked.contains(t.uri.toString())) continue;
            if(query.isEmpty() || t.keywords.contains(query)) visible.add(t);
        }
        allow.setVisibility(Songs.allowed(a)?View.GONE:View.VISIBLE);
        count.setText(scanning?"Scanning…":visible.size()+(visible.size()==1?" song":" songs"));
        empty.setVisibility(visible.isEmpty()?View.VISIBLE:View.GONE);
        empty.setText(scanning?"Looking for offline music…":!query.isEmpty()?"No matching songs":
                group.equals(LIKED)?"Tap the heart next to a song to save it here.":
                catalog.failed?"Could not read the music library. Try + Files.":
                "No local songs yet.\nAdd an audio file with + Files.");
        rows.notifyDataSetChanged();
    }

    private void update() {
        if(destroyed) return;
        d.player.update(catalog.all.size());
        if(!showing()) return;
        main.removeCallbacks(progress);
        PlayerService service=PlayerService.live;
        nowPanel.setVisibility(service==null?View.GONE:View.VISIBLE);
        rows.notifyDataSetChanged();
        if(service!=null){
            bar.update(catalog.all.size());
            seek.setMax(service.duration());
            length.setText(Songs.clock(service.duration()));
            progress.run();
        }
    }
    private final Runnable progress=new Runnable(){
        @Override public void run(){
            PlayerService service=PlayerService.live;
            if(!resumed || service==null || !showing()) return;
            if(!dragging) {
                int n=service.position();
                seek.setProgress(n);
                elapsed.setText(Songs.clock(n));
            }
            if(service.playing) main.postDelayed(this,500);
        }
    };

    private final class Rows extends BaseAdapter {
        public int getCount(){return visible.size();}
        public Track getItem(int pos){return visible.get(pos);}
        public long getItemId(int pos){return pos;}
        public View getView(int pos,View convert,ViewGroup parent){
            Row r=convert==null?new Row():(Row)convert.getTag();
            r.bind(getItem(pos));
            return r.root;
        }
    }
    private final class Row {
        final LinearLayout root=d.box(false);
        final TextView title=PlayerBar.line(d,"",16,INK,true);
        final TextView artist=PlayerBar.line(d,"",13,MUTED,false);
        final ImageView cover=new ImageView(a);
        final ImageView heart=PlayerBar.button(d,R.drawable.ic_heart,"Like",MUTED);
        Track track;
        Row() {
            root.setGravity(Gravity.CENTER_VERTICAL);
            root.setPadding(0,d.dp(9),0,d.dp(9));
            root.setTag(this);
            cover.setPadding(d.dp(10),d.dp(10),d.dp(10),d.dp(10));
            root.addView(cover,d.dp(50),d.dp(50));
            LinearLayout text=d.box(true);
            text.setPadding(d.dp(13),0,d.dp(4),0);
            d.add(text,title,0);d.add(text,artist,4);
            root.addView(text,new LinearLayout.LayoutParams(0,-2,1));
            heart.setOnClickListener(v->{
                String key=track.uri.toString();
                if(!liked.remove(key)) liked.add(key);
                prefs.edit().putStringSet("likes",new HashSet<>(liked)).apply();
                if(group.equals(LIKED)) filter(); else bind(track);
            });
            heart.setFocusable(false);
            root.addView(heart,d.dp(48),d.dp(48));
        }
        void bind(Track t){
            track=t;
            Track current=PlayerService.live==null?null:PlayerService.live.current();
            title.setText(t.title);
            title.setTextColor(current!=null && current.uri.equals(t.uri)?GREEN:INK);
            artist.setText(t.artist+(t.duration>0?"   ·   "+Songs.clock(t.duration):""));
            PlayerBar.cover(cover,t,d);
            boolean saved=liked.contains(t.uri.toString());
            heart.setColorFilter(saved?GREEN:0xff616963);
            heart.setContentDescription((saved?"Unlike ":"Like ")+t.title);
        }
    }
}
