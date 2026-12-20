package in.ridefade.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

final class Dashboard extends ScrollView {
    static final int BG=0xff101010,PANEL=0xff222222,INK=0xfffafafa,MUTED=0xffb6beb8;
    static final int GREEN=0xff1ed760,BLUE=0xffb7f5cc,PEACH=0xffffb99a;
    final TextView guide;
    final TextView status,info,primary,test,bluetooth,help,low,high,slow,fast,heading,testHint;
    final LinearLayout quietCard,cruiseCard,testBox;
    final ProgressBar time;
    final Dial dial;
    final PlayerBar player;
    final LinearLayout shortcuts;
    final History history;
    final LinearLayout trace;
    private boolean running;

    Dashboard(Context c) {
        super(c);
        setFillViewport(true);
        setBackgroundColor(BG);
        setVerticalScrollBarEnabled(false);
        LinearLayout body=box(true);
        addView(body,new ScrollView.LayoutParams(-1,-2));
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(20),dp(12),dp(20),dp(18));
        LinearLayout top=box(false);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon=new ImageView(c);
        icon.setImageResource(R.drawable.mark);
        boolean tight=getResources().getConfiguration().screenWidthDp<370 ||
                getResources().getConfiguration().fontScale>1.18f;
        top.addView(icon,dp(tight?32:40),dp(tight?32:40));
        TextView title=label(" RideFade",tight?19:22,INK,true);
        title.setSingleLine();
        title.setAutoSizeTextTypeUniformWithConfiguration(12,tight?19:22,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        title.setLetterSpacing(-.04f);
        title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        top.addView(title,new LinearLayout.LayoutParams(0,dp(46),1));
        guide=label("How to use",tight?12:14,GREEN,true);
        int pad=dp(tight?8:11);
        guide.setPadding(pad,0,pad,0);
        if(!tight){
            android.graphics.drawable.Drawable play=c.getDrawable(R.drawable.ic_play).mutate();
            play.setTint(GREEN);
            play.setBounds(0,0,dp(17),dp(17));
            guide.setCompoundDrawables(play,null,null,null);
            guide.setCompoundDrawablePadding(dp(3));
        }
        guide.setBackground(press(0xff193222,24));
        top.addView(guide,-2,dp(44));
        top.addView(new Space(c),dp(7),1);
        help=label("Setup",tight?12:14,INK,true);
        help.setPadding(pad,0,pad,0);
        help.setContentDescription("Setup and permissions");
        help.setBackground(press(PANEL,24));
        top.addView(help,-2,dp(44));
        add(body,top,0);

        LinearLayout hero=box(true);
        GradientDrawable panel=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff16452a,0xff17271c,0xff1c1d1c});
        panel.setCornerRadius(dp(24));
        panel.setStroke(dp(1),0xff293f30);
        hero.setBackground(panel);
        hero.setPadding(dp(18),dp(16),dp(18),dp(14));
        LinearLayout line=box(false);
        status=label("STANDBY",12,GREEN,true);
        status.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        status.setLetterSpacing(.08f);
        bluetooth=label("Phone",12,MUTED,false);
        line.addView(status,new LinearLayout.LayoutParams(0,-2,1));
        line.addView(bluetooth);
        add(hero,line,0);
        dial=new Dial(c);
        int h=getResources().getDisplayMetrics().heightPixels;
        hero.addView(dial,new LinearLayout.LayoutParams(-1,Math.max(dp(144),Math.min(dp(192),h*22/100)),1));
        info=label("",14,MUTED,false);
        info.setLineSpacing(dp(2),1);
        info.setMinLines(2);
        add(hero,info,0);
        time=new ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);
        time.setMax(25000);
        time.setProgressTintList(ColorStateList.valueOf(GREEN));
        time.setVisibility(GONE);
        hero.addView(time,-1,dp(10));
        LinearLayout.LayoutParams heroSize=new LinearLayout.LayoutParams(-1,-2,2);
        heroSize.topMargin=dp(14);
        body.addView(hero,heroSize);

        player=new PlayerBar(this);
        add(body,player,12);
        shortcuts=box(false);
        shortcuts.setGravity(Gravity.CENTER_VERTICAL);
        add(body,shortcuts,10);
        heading=label("Volume profile",16,INK,true);
        heading.setGravity(Gravity.START);
        add(body,heading,14);
        LinearLayout levels=box(false);
        low=label("",29,BLUE,true); high=label("",29,GREEN,true);
        slow=label("",13,MUTED,false); fast=label("",13,MUTED,false);
        quietCard=card("Slow / stop",low,slow);
        cruiseCard=card("Cruise",high,fast);
        levels.addView(quietCard,new LinearLayout.LayoutParams(0,-2,1));
        levels.addView(new Space(c),dp(12),dp(104));
        levels.addView(cruiseCard,new LinearLayout.LayoutParams(0,-2,1));
        add(body,levels,10);
        trace=box(true);
        trace.setPadding(dp(15),dp(12),dp(15),dp(10));
        trace.setBackground(shape(PANEL,20));
        TextView legend=label("Volume history     /     25 sec",13,MUTED,true);
        legend.setGravity(Gravity.START);
        add(trace,legend,0);
        history=new History(c);
        trace.addView(history,-1,dp(64));
        trace.setVisibility(GONE);
        add(body,trace,12);
        body.addView(new Space(c),new LinearLayout.LayoutParams(-1,dp(18),1));

        primary=label("Start ride",17,BG,true);
        primary.setBackground(press(GREEN,32));
        primary.setMinHeight(dp(57));
        add(body,primary,0);
        testBox=box(true);
        testBox.setBackground(press(PANEL,19));
        testBox.setPadding(dp(8),dp(10),dp(8),dp(10));
        test=label("Test while parked",16,INK,true);
        testHint=label("25 sec  ·  Built-in tune",13,MUTED,false);
        add(testBox,test,0);
        add(testBox,testHint,3);
        add(body,testBox,10);
    }

    void rules(RideLogic r) {
        low.setText(r.low+"%"); high.setText(r.high+"%");
        slow.setText("≤ "+r.slow+" km/h");
        fast.setText("≥ "+r.fast+" km/h");
    }

    void render(boolean busy,boolean demo,String mode,String details,int speed,int volume,int color,String caption) {
        player.setVisibility(demo?GONE:VISIBLE);
        shortcuts.setVisibility(demo?GONE:VISIBLE);
        if(running!=busy) {
            running=busy;
            primary.setBackground(press(busy?PEACH:GREEN,32));
            testBox.setVisibility(busy ? GONE:VISIBLE);
            quietCard.setEnabled(!busy);
            cruiseCard.setEnabled(!busy);
            heading.setText(busy ? "Active profile" : "Volume profile");
            guide.setEnabled(!busy);
            guide.setAlpha(busy ? .45f:1f);
            help.setEnabled(!busy);
            help.setAlpha(busy ? .45f : 1f);
            if(busy) smoothScrollTo(0,0);
        }
        time.setVisibility(demo ? VISIBLE:GONE);
        trace.setVisibility(demo ? VISIBLE:GONE);
        String action=busy ? (demo?"Stop test":"Stop ride") : "Start ride";
        if(!primary.getText().equals(action)) primary.setText(action);
        if(!status.getText().equals(mode)) status.setText(mode);
        if(status.getCurrentTextColor()!=color) status.setTextColor(color);
        if(!info.getText().equals(details)) info.setText(details);
        dial.update(speed,volume,color,caption);
    }

    private LinearLayout card(String title,TextView number,TextView rule) {
        LinearLayout layout=box(true);
        layout.setPadding(dp(16),dp(13),dp(14),dp(14));
        layout.setBackground(press(PANEL,21));
        LinearLayout row=box(false);
        TextView name=label(title,14,INK,true);
        name.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        row.addView(label("›",17,MUTED,true));
        add(layout,row,0);
        number.setGravity(Gravity.START); rule.setGravity(Gravity.START);
        add(layout,number,3);
        add(layout,rule,0);
        return layout;
    }
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    LinearLayout box(boolean vertical) {
        LinearLayout result=new LinearLayout(getContext());
        result.setOrientation(vertical ? LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        return result;
    }
    void add(LinearLayout parent,View view,int gap) {
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.topMargin=dp(gap);
        parent.addView(view,params);
    }
    TextView label(String value,int size,int color,boolean bold) {
        TextView v=new TextView(getContext());
        v.setText(value); v.setTextColor(color); v.setTextSize(size); v.setGravity(Gravity.CENTER);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        if(size>=22) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }
    GradientDrawable shape(int color,int radius) {
        GradientDrawable g=new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }
    RippleDrawable press(int color,int radius) {
        return new RippleDrawable(ColorStateList.valueOf(0x55717e89),shape(color,radius),null);
    }
}
