package in.ridefade.app;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static in.ridefade.app.Dashboard.*;

/** Launcher shortcuts only. No accessibility, overlay or payment privileges. */
final class QuickApps {
    static final String MAPS="com.google.android.apps.maps";
    static final String PAY="com.google.android.apps.nbu.paisa.user";
    private final MainActivity a;
    private final Dashboard ui;
    private final PackageManager pm;
    private final SharedPreferences prefs;
    final List<String> pins=new ArrayList<>();
    private final Map<String,String> labels=new HashMap<>();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final LruCache<String,Bitmap> icons=new LruCache<>(60);
    private final HorizontalScrollView scroller;
    final LinearLayout strip;
    final TextView add;
    Dialog picker;
    EditText search;
    ListView apps;
    private TextView state;
    private final List<Entry> available=new ArrayList<>(), matches=new ArrayList<>();
    private final Rows rows=new Rows();
    private volatile boolean closed;
    private boolean loaded;
    private int generation;
    private int scrollTo=-1;

    QuickApps(MainActivity activity,Dashboard dashboard) {
        a=activity; ui=dashboard;
        pm=a.getPackageManager();
        prefs=a.getSharedPreferences("quick_apps",Context.MODE_PRIVATE);
        String saved=prefs.getString("pins",MAPS+","+PAY);
        for(String key:saved.split(",")) {
            if(!key.isEmpty() && !key.equals(a.getPackageName()) && !pins.contains(key)) pins.add(key);
        }
        scroller=new HorizontalScrollView(a);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setFillViewport(true);
        strip=ui.box(false);
        scroller.addView(strip,new HorizontalScrollView.LayoutParams(-2,-2));
        ui.shortcuts.addView(scroller,new LinearLayout.LayoutParams(0,-2,1));
        add=ui.label("＋ Add app",14,GREEN,true);
        add.setBackground(ui.press(0xff193022,16));
        add.setContentDescription("Add app or manage shortcuts");
        add.setOnClickListener(v->openPicker());
        ui.shortcuts.addView(add,ui.dp(105),ui.dp(54));
        drawPins();
    }

    void resume() {
        if(closed) return;
        final int token=++generation;
        List<String> current=new ArrayList<>(pins);
        worker.execute(()->{
            Map<String,String> names=new HashMap<>();
            for(String pkg:current) {
                if(closed) return;
                try {
                    ApplicationInfo info=pm.getApplicationInfo(pkg,0);
                    names.put(pkg,info.loadLabel(pm).toString());
                } catch(PackageManager.NameNotFoundException | RuntimeException ignored) {
                    icons.remove(pkg);
                }
            }
            main.post(()->{
                if(closed || token!=generation) return;
                labels.putAll(names);
                drawPins();
            });
        });
        if(showing()) scan();
    }

    void destroy(){
        closed=true;
        if(picker!=null) picker.dismiss();
        worker.shutdownNow();
        main.removeCallbacksAndMessages(null);
        icons.evictAll();
    }

    private String name(String pkg) {
        if(MAPS.equals(pkg)) return "Maps";
        if(PAY.equals(pkg)) return "GPay";
        String label=labels.get(pkg);
        return label==null ? pkg.substring(pkg.lastIndexOf('.')+1) : label;
    }
    private void drawPins() {
        strip.removeAllViews();
        scroller.setVisibility(pins.isEmpty()?View.GONE:View.VISIBLE);
        LinearLayout.LayoutParams plus=(LinearLayout.LayoutParams)add.getLayoutParams();
        plus.width=pins.isEmpty()?-1:ui.dp(105);
        add.setLayoutParams(plus);
        for(String pkg:pins) {
            LinearLayout tile=ui.box(false);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(ui.dp(9),0,ui.dp(9),0);
            tile.setBackground(ui.press(PANEL,16));
            ImageView image=new ImageView(a);
            icon(image,pkg);
            tile.addView(image,ui.dp(25),ui.dp(25));
            TextView label=ui.label(name(pkg),14,INK,true);
            label.setPadding(ui.dp(6),0,0,0);
            label.setSingleLine();
            label.setEllipsize(TextUtils.TruncateAt.END);
            tile.addView(label,new LinearLayout.LayoutParams(-2,-2));
            tile.setContentDescription("Open "+name(pkg)+". Hold for options.");
            tile.setOnClickListener(v->launch(pkg));
            tile.setOnLongClickListener(v->{options(pkg);return true;});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ui.dp(106),ui.dp(54),1);
            lp.rightMargin=ui.dp(8);
            strip.addView(tile,lp);
        }
        if(scrollTo>=0) scroller.post(()->{
            if(closed || scrollTo<0) return;
            scroller.fullScroll(scrollTo==0?View.FOCUS_LEFT:View.FOCUS_RIGHT);
            scrollTo=-1;
        });
    }

    private void icon(ImageView v,String pkg) {
        v.setTag(pkg);
        Bitmap cached=icons.get(pkg);
        if(cached!=null){ v.setImageBitmap(cached); return; }
        v.setImageResource(MAPS.equals(pkg)?R.drawable.ic_route:PAY.equals(pkg)?R.drawable.ic_wallet:android.R.drawable.sym_def_app_icon);
        if(closed) return;
        int size=Math.min(192,ui.dp(42));
        worker.execute(()->{
            if(closed) return;
            Bitmap result=icons.get(pkg);
            if(result==null) {
                try {
                    Drawable source=pm.getApplicationIcon(pkg);
                    result=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
                    source.setBounds(0,0,size,size);
                    source.draw(new Canvas(result));
                    icons.put(pkg,result);
                } catch(PackageManager.NameNotFoundException | RuntimeException ignored) {return;}
            }
            final Bitmap bitmap=result;
            main.post(()->{if(!closed && pkg.equals(v.getTag())) v.setImageBitmap(bitmap);});
        });
    }

    private void save() {
        ++generation;
        prefs.edit().putString("pins",TextUtils.join(",",pins)).apply();
        drawPins();
        if(showing()) filter();
    }
    void pin(String pkg,String title) {
        if(pins.contains(pkg) || a.getPackageName().equals(pkg)) return;
        labels.put(pkg,title);
        pins.add(pkg);
        scrollTo=pins.size()-1;
        save();
    }
    void remove(String pkg) {
        pins.remove(pkg);
        save();
    }
    void first(String pkg) {
        if(!pins.remove(pkg)) return;
        pins.add(0,pkg);
        scrollTo=0;
        save();
    }
    private void options(String pkg) {
        List<String> actions=new ArrayList<>();
        if(MAPS.equals(pkg)) actions.add("Get directions");
        if(pins.indexOf(pkg)>0) actions.add("Move to front");
        actions.add("Remove shortcut");
        new AlertDialog.Builder(a).setTitle(name(pkg))
                .setItems(actions.toArray(new String[0]),(dialog,i)->{
                    String option=actions.get(i);
                    if(option.equals("Get directions")) directions();
                    else if(option.equals("Move to front")) first(pkg);
                    else remove(pkg);
                }).setNegativeButton("Cancel",null).show();
    }

    void launch(String pkg) {
        if(!pins.contains(pkg)) return;
        try {
            Intent intent=pm.getLaunchIntentForPackage(pkg);
            if(intent!=null && intent.getComponent()!=null &&
                    pkg.equals(intent.getComponent().getPackageName())) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                a.startActivity(intent);
                return;
            }
        } catch(ActivityNotFoundException | SecurityException ignored) {}
        unavailable(pkg);
    }

    private void unavailable(String pkg) {
        AlertDialog.Builder notice=new AlertDialog.Builder(a).setTitle(name(pkg)+" unavailable")
                .setMessage("This app could not be opened. Check that it is installed and enabled.")
                .setNegativeButton("Close",null)
                .setNeutralButton("Remove shortcut",(d,i)->remove(pkg));
        if(MAPS.equals(pkg) || PAY.equals(pkg)) {
            notice.setPositiveButton("View in Play Store",(d,i)->{
                try {
                    a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+pkg))
                            .setPackage("com.android.vending"));
                } catch(ActivityNotFoundException | SecurityException ex) {
                    Toast.makeText(a,"Play Store unavailable",Toast.LENGTH_SHORT).show();
                }
            });
        }
        notice.show();
    }

    static Intent routeIntent(String text) {
        Uri uri=Uri.parse("https://www.google.com/maps/dir/").buildUpon()
                .appendQueryParameter("api","1").appendQueryParameter("destination",text.trim()).build();
        return new Intent(Intent.ACTION_VIEW,uri).setPackage(MAPS);
    }
    private void directions() {
        EditText destination=new EditText(a);
        destination.setHint("Place or address");
        destination.setSingleLine();
        destination.setImeOptions(EditorInfo.IME_ACTION_DONE);
        destination.setPadding(ui.dp(22),ui.dp(12),ui.dp(22),ui.dp(12));
        new AlertDialog.Builder(a).setTitle("Directions in Google Maps")
                .setMessage("Choose a destination while parked.").setView(destination)
                .setNegativeButton("Cancel",null).setPositiveButton("Open Maps",(d,i)->{
                    String text=destination.getText().toString().trim();
                    if(text.isEmpty()) {launch(MAPS);return;}
                    try { a.startActivity(routeIntent(text)); }
                    catch(ActivityNotFoundException | SecurityException ex){unavailable(MAPS);}
                }).show();
    }

    private boolean showing(){return picker!=null && picker.isShowing();}
    void openPicker() {
        if(closed || showing()) return;
        picker=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        LinearLayout body=ui.box(true);
        body.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xff163c26,BG,BG,BG}));
        body.setPadding(ui.dp(18),ui.dp(12),ui.dp(18),ui.dp(10));
        Window w=picker.getWindow();
        if(Build.VERSION.SDK_INT>=30) {
            w.setDecorFitsSystemWindows(false);
            body.setOnApplyWindowInsetsListener((v,insets)->{
                Insets i=insets.getInsets(WindowInsets.Type.systemBars()|
                        WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(ui.dp(18)+i.left,ui.dp(12)+i.top,ui.dp(18)+i.right,ui.dp(10)+i.bottom);
                return insets;
            });
        }
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        LinearLayout top=ui.box(false);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(PlayerBar.line(ui,"Quick apps",25,INK,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView done=ui.label("Done",15,BG,true);
        done.setBackground(ui.press(GREEN,24));
        done.setOnClickListener(v->picker.dismiss());
        top.addView(done,ui.dp(80),ui.dp(44));
        ui.add(body,top,0);
        TextView hint=ui.label("Choose shortcuts while parked. Hold a shortcut on the dashboard to move or remove it.",14,MUTED,false);
        hint.setGravity(Gravity.START);
        ui.add(body,hint,12);
        search=new EditText(a);
        search.setTextColor(INK);
        search.setHintTextColor(MUTED);
        search.setTextSize(15);
        search.setHint("Search installed apps");
        search.setSingleLine();
        search.setImeOptions(EditorInfo.IME_ACTION_DONE);
        search.setMinHeight(ui.dp(48));
        search.setPadding(ui.dp(16),0,ui.dp(16),0);
        search.setBackground(ui.shape(0x23ffffff,15));
        search.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int n,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){}
            @Override public void afterTextChanged(Editable e){filter();}
        });
        ui.add(body,search,18);
        state=PlayerBar.line(ui,"Finding apps…",13,MUTED,true);
        ui.add(body,state,17);
        apps=new ListView(a);
        apps.setDivider(null);
        apps.setAdapter(rows);
        apps.setOnItemClickListener((parent,view,index,id)->{
            Entry item=matches.get(index);
            if(pins.contains(item.pkg)) remove(item.pkg);
            else pin(item.pkg,item.title);
        });
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,0,1);
        size.topMargin=ui.dp(7);
        body.addView(apps,size);
        picker.setContentView(body);
        picker.show();
        w.setLayout(-1,-1);
        scan();
    }

    static final class Entry {
        final String pkg,title,terms;
        Entry(String pkg,String title) {
            this.pkg=pkg;
            this.title=title;
            terms=(title+" "+pkg+(PAY.equals(pkg)?" google pay gpay":"")).toLowerCase(Locale.ROOT);
        }
    }
    private void scan() {
        loaded=false;
        filter();
        worker.execute(()->{
            Map<String,Entry> unique=new LinkedHashMap<>();
            try {
                Intent lookup=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                for(ResolveInfo item:pm.queryIntentActivities(lookup,0)) {
                    if(closed) return;
                    ActivityInfo info=item.activityInfo;
                    if(info==null || !info.enabled || !info.exported || info.applicationInfo==null ||
                            !info.applicationInfo.enabled || info.packageName.equals(a.getPackageName())) continue;
                    String pkg=info.packageName;
                    if(unique.containsKey(pkg)) continue;
                    String title=pkg;
                    try {
                        CharSequence label=item.loadLabel(pm);
                        if(label!=null && label.length()>0) title=label.toString().replace('\n',' ').trim();
                    } catch(RuntimeException ignored) {}
                    unique.put(pkg,new Entry(pkg,title));
                }
            } catch(RuntimeException ignored) {}
            List<Entry> sorted=new ArrayList<>(unique.values());
            sorted.sort((e1,e2)->e1.title.compareToIgnoreCase(e2.title));
            main.post(()->{
                if(closed || !showing()) return;
                available.clear();
                available.addAll(sorted);
                loaded=true;
                filter();
            });
        });
    }
    private void filter() {
        if(!showing()) return;
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        matches.clear();
        for(Entry entry:available) if(entry.terms.contains(q)) matches.add(entry);
        String message=matches.isEmpty() ? "No matching apps" : matches.size()+" available";
        state.setText(!loaded?"Finding apps…":pins.size()+" pinned    ·    "+message);
        rows.notifyDataSetChanged();
    }
    private final class Rows extends BaseAdapter {
        @Override public int getCount(){return matches.size();}
        @Override public Entry getItem(int position){return matches.get(position);}
        @Override public long getItemId(int position){return position;}
        @Override public View getView(int position,View convert,ViewGroup parent) {
            Row row=convert==null?new Row():(Row)convert.getTag();
            Entry item=getItem(position);
            if(!item.pkg.equals(row.image.getTag())) icon(row.image,item.pkg);
            row.label.setText(item.title);
            row.id.setText(item.pkg);
            boolean saved=pins.contains(item.pkg);
            row.action.setText(saved?"Remove":"+ Add");
            row.action.setTextColor(saved?MUTED:GREEN);
            row.action.setBackground(ui.shape(saved?PANEL:0xff173321,20));
            return row.line;
        }
    }
    private final class Row {
        final LinearLayout line=ui.box(false);
        final TextView label=PlayerBar.line(ui,"",16,INK,true);
        final TextView id=PlayerBar.line(ui,"",12,MUTED,false);
        final TextView action=ui.label("",13,GREEN,true);
        final ImageView image=new ImageView(a);
        Row(){
            line.setTag(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0,ui.dp(11),0,ui.dp(11));
            line.addView(image,ui.dp(42),ui.dp(42));
            LinearLayout text=ui.box(true);
            text.setPadding(ui.dp(13),0,ui.dp(10),0);
            ui.add(text,label,0);
            ui.add(text,id,3);
            line.addView(text,new LinearLayout.LayoutParams(0,-2,1));
            line.addView(action,ui.dp(80),ui.dp(38));
        }
    }
}
