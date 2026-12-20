package in.ridefade.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import static in.ridefade.app.Dashboard.*;

/** Show the actual level history over 25 seconds, sampled four times per second. */
final class History extends View {
    private final int[] series=new int[101];
    private int count;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path curve=new Path();
    private final float unit;
    private Shader fill;
    History(Context c) {
        super(c);
        unit=getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void add(int elapsed,int volume) {
        int end=Math.max(0,Math.min(100,elapsed/250));
        if(end==0) count=0;
        while(count<=end) series[count++]=volume;
        invalidate();
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        fill=new LinearGradient(0,0,0,h,0x641ed760,0x001ed760,Shader.TileMode.CLAMP);
    }
    @Override protected void onDraw(Canvas c) {
        if(count==0) return;
        float x0=5*unit, width=getWidth()-2*x0, base=getHeight()-5*unit, height=base-5*unit;
        p.setStrokeWidth(unit);
        p.setColor(0xff374239);
        for(int j=0;j<=2;j++) c.drawLine(x0,base-height*j/2,width+x0,base-height*j/2,p);
        curve.reset();
        float x=x0, y=0;
        for(int i=0;i<count;i++) {
            x=x0+width*i/100f;
            y=base-height*series[i]/100f;
            if(i==0) curve.moveTo(x,y); else curve.lineTo(x,y);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f*unit);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(GREEN);
        c.drawPath(curve,p);
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x,y,4*unit,p);
        curve.lineTo(x,base); curve.lineTo(x0,base); curve.close();
        p.setShader(fill);
        c.drawPath(curve,p);
        p.setShader(null);
    }
}
