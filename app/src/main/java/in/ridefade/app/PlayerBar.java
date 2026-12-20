package in.ridefade.app;

import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import static in.ridefade.app.Dashboard.*;

final class PlayerBar extends LinearLayout {
    final TextView title,subtitle;
    final ImageView play,prev,next,art;
    final Dashboard ui;
    Runnable browse;

    PlayerBar(Dashboard d) {
        super(d.getContext());
        ui=d;
        setGravity(Gravity.CENTER_VERTICAL);
        setOrientation(HORIZONTAL);
        setPadding(d.dp(10),d.dp(10),d.dp(6),d.dp(10));
        setBackground(d.press(0xff183b24,18));
        art=new ImageView(getContext());
        art.setPadding(d.dp(7),d.dp(7),d.dp(7),d.dp(7));
        art.setBackground(d.shape(0xff102416,10));
        art.setImageResource(R.drawable.mark);
        addView(art,d.dp(44),d.dp(44));
        LinearLayout text=d.box(true);
        text.setPadding(d.dp(10),0,d.dp(4),0);
        title=line(d,"Offline music",15,INK,true);
        subtitle=line(d,"Open library  ›",12,MUTED,false);
        d.add(text,title,0);
        d.add(text,subtitle,3);
        addView(text,new LayoutParams(0,-2,1));
        prev=button(d,R.drawable.ic_prev,"Previous song",INK);
        play=button(d,R.drawable.ic_play,"Play",BG);
        play.setBackground(d.press(GREEN,30));
        next=button(d,R.drawable.ic_next,"Next song",INK);
        addView(prev,d.dp(43),d.dp(48));
        addView(play,d.dp(44),d.dp(44));
        addView(next,d.dp(43),d.dp(48));
        setOnClickListener(v->{if(browse!=null) browse.run();});
        prev.setOnClickListener(v->{if(PlayerService.live!=null) PlayerService.live.skip(-1);});
        next.setOnClickListener(v->{if(PlayerService.live!=null) PlayerService.live.skip(1);});
        play.setOnClickListener(v->{
            if(PlayerService.live!=null) PlayerService.live.toggle();
            else if(browse!=null) browse.run();
        });
        update(0);
    }

    static TextView line(Dashboard d,String value,int size,int color,boolean bold) {
        TextView v=d.label(value,size,color,bold);
        v.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        v.setSingleLine();
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }
    static ImageView button(Dashboard d,int res,String label,int tint) {
        ImageView v=new ImageView(d.getContext());
        v.setImageResource(res);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setColorFilter(tint);
        v.setContentDescription(label);
        v.setBackground(d.press(0x00000000,24));
        return v;
    }
    static void cover(ImageView image,Songs.Track t,Dashboard d) {
        int[] colors={0xff266a47,0xff675597,0xffbc5845,0xff276483,0xffa6663e,0xff985c79};
        int seed=t.title.hashCode()&0x7fffffff;
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{colors[seed%colors.length],0xff181b1d});
        g.setCornerRadius(d.dp(9));
        image.setBackground(g);
        image.setImageResource(R.drawable.ic_disc);
        image.setColorFilter(0xb5ffffff);
    }
    void update(int count) {
        PlayerService live=PlayerService.live;
        Songs.Track now=live==null?null:live.current();
        boolean active=now!=null && live.playing;
        title.setText(now!=null ? now.title : "Offline music");
        subtitle.setText(now!=null ? now.artist+"   ›" : count>0 ? count+" songs   ·   Library  ›" : "Open library  ›");
        play.setImageResource(active ? R.drawable.ic_pause:R.drawable.ic_play);
        play.setContentDescription(active?"Pause":"Play");
        prev.setVisibility(now==null?GONE:VISIBLE);
        next.setVisibility(now==null?GONE:VISIBLE);
        if(now!=null) cover(art,now,ui);
        else {
            art.setBackground(ui.shape(0xff102416,10));
            art.setImageResource(R.drawable.mark);
            art.clearColorFilter();
        }
    }
}
