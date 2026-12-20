package in.ridefade.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import static in.ridefade.app.Dashboard.*;

/** The outer arc reads volume. Speed is shown independently in the center. */
final class Dial extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arc=new RectF(-106,-106,106,106);
    private final Typeface bold=Typeface.create("sans-serif",Typeface.BOLD);
    private final Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    private final DecelerateInterpolator ease=new DecelerateInterpolator();
    private int speed=-1, volume=-1, color=GREEN;
    private float shown, velocity;
    private final ValueAnimator motion=ValueAnimator.ofFloat(0f,1f);
    private final float[] marks=new float[41*4];
    private float start,from;
    private String volumeText="", speedText="";
    private int lastShown=-1,lastSpeed=-2;
    private String caption="MEDIA";
    private final Shader band=new LinearGradient(-105,0,105,0,
            new int[]{0xffc6fb9f,0xff64ec8c,GREEN},null,Shader.TileMode.CLAMP);

    Dial(Context ctx) {
        super(ctx);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        for(int i=0;i<=40;i++) {
            double angle=Math.toRadians(146+6.2*i);
            float x=(float)Math.cos(angle), y=(float)Math.sin(angle);
            int inner=i%5==0 ? 84:88;
            marks[4*i]=92*x; marks[4*i+1]=92*y;
            marks[4*i+2]=inner*x; marks[4*i+3]=inner*y;
        }
        motion.setDuration(230);
        motion.setInterpolator(ease);
        motion.addUpdateListener(a -> {
            float t=a.getAnimatedFraction();
            shown=start+(volume-start)*t;
            velocity=from+(Math.max(0,speed)-from)*t;
            invalidate();
        });
    }
    void update(int kph,int gain,int hue,String name) {
        if(speed==kph && gain==volume && color==hue && caption.equals(name)) return;
        boolean initial=volume<0;
        speed=kph; volume=gain; color=hue; caption=name;
        setContentDescription((kph<0 ? "Speed unavailable" : kph+" km/h")+", "+name+" "+gain+" percent");
        motion.cancel();
        lastShown=-1;
        start=shown; from=velocity;
        if(initial || !isShown()) {
            shown=gain; velocity=Math.max(0,kph); invalidate(); return;
        }
        motion.start();
    }
    @Override protected void onDetachedFromWindow() {
        motion.cancel();
        super.onDetachedFromWindow();
    }
    private void label(Canvas c,String text,float size,int ink,float y,Typeface type) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(ink);
        p.setTextSize(size);
        p.setTypeface(type);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(text,0,y,p);
    }
    @Override protected void onDraw(Canvas c) {
        float k=Math.min(getWidth()/270f,getHeight()/205f);
        c.save();
        c.translate(getWidth()/2f,getHeight()/2f+15*k);
        c.scale(k,k);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(9);
        p.setColor(0xff36483b);
        c.drawArc(arc,146,248,false,p);
        float sweep=2.48f*Math.max(0,Math.min(100,shown));
        if(sweep>0) {
            p.setShader(band);
            c.drawArc(arc,146,sweep,false,p);
            p.setShader(null);
            c.save();
            c.rotate(146+sweep);
            p.setStyle(Paint.Style.FILL);
            p.setColor(INK);
            c.drawCircle(106,0,4,p);
            c.restore();
        }
        int lit=4*Math.min(41,1+(int)(shown/2.5f));
        p.setStrokeWidth(1.4f);
        p.setColor(0xff83ea9d);
        if(lit>0) c.drawLines(marks,0,lit,p);
        p.setColor(0xff65756a);
        if(lit<marks.length) c.drawLines(marks,lit,marks.length-lit,p);
        int currentSpeed=speed<0 ? -1 : Math.round(velocity);
        if(currentSpeed!=lastSpeed) {
            speedText=currentSpeed<0 ? "–" : String.valueOf(currentSpeed);
            lastSpeed=currentSpeed;
        }
        int currentVolume=Math.max(0,Math.round(shown));
        if(lastShown!=currentVolume) {
            volumeText=caption+"   "+currentVolume+"%";
            lastShown=currentVolume;
        }
        label(c,speedText,speed>99?54:64,INK,1,bold);
        label(c,"km/h",14,MUTED,22,medium);
        p.setColor(0xff111b13);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(-68,40,68,77,18,18,p);
        label(c,volumeText,14,color,64,medium);
        c.restore();
    }
}
