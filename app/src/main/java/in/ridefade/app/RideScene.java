package in.ridefade.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** A self-contained illustration. Its clock never talks to the location or audio services. */
final class RideScene extends View {
    static final int DURATION=18000;
    private static final int NIGHT=0xff0e1918, DARK=0xff132622, GREEN=0xff36e679, WHITE=0xfff7fff6;
    private static final int ROAD=0xff364143;
    private static final int W=720,H=490;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape=new Path();
    private final Typeface bold=Typeface.create("sans-serif",Typeface.BOLD);
    private final Typeface medium=Typeface.create("sans-serif-medium",0);
    private final Shader sky=new LinearGradient(0,0,0,232,
            new int[]{0xff498c91,0xffa5d6c0,0xffffdf9f,0xffffab70},null,Shader.TileMode.CLAMP);
    private final Shader sun=new RadialGradient(537,116,112,
            new int[]{0xffffec9e,0x69ffdf82,0x00ffdf82},null,Shader.TileMode.CLAMP);
    private static final String[] HINDI={
        "GPS speed se music volume badalta hai.",
        "Bike slow ho rahi hai…",
        "8 km/h ya kam par awaaz ghatne lagti hai.",
        "Bike ruki. Music ab 20% par hai.",
        "Bike chali. Abhi volume low hai.",
        "18 km/h ya zyada, lagataar 2 second…",
        "Volume dheere se wapas badhta hai.",
        "Starting volume se upar nahi jayega."
    };
    private static final String[] ENGLISH={
        "GPS speed controls music volume.",
        "The bike is slowing down…",
        "At 8 km/h or less, the music fades down.",
        "Stopped. Music is now at 20%.",
        "Moving again. Music stays low for now.",
        "At least 18 km/h for 2 seconds…",
        "The music gently fades back up.",
        "It never exceeds the starting volume."
    };
    private static final String[] SPEED=new String[31],VOLUME=new String[101];
    static {
        for(int i=0;i<SPEED.length;i++) SPEED[i]=i+"";
        for(int i=0;i<VOLUME.length;i++) VOLUME[i]=i+"%";
    }
    int time;
    boolean english;
    private int lastPhase=-1;

    RideScene(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setFrame(0);
    }
    @Override protected void onMeasure(int w,int h) {
        int width=MeasureSpec.getSize(w);
        setMeasuredDimension(width,resolveSize(Math.round(width*H/(float)W),h));
    }
    static int speed(int ms) {
        if(ms<2000) return 30;
        if(ms<5000) return (5000-ms+99)/100;
        if(ms<8700) return 0;
        return Math.min(30,(ms-8700)/100);
    }
    static int volume(int ms) {
        if(ms<4200) return 70;
        if(ms<12500) return Math.round(RideLogic.tuneGain(70,20,ms-4200));
        return Math.round(RideLogic.tuneGain(20,70,ms-12500));
    }
    static int phase(int ms) {
        return ms<2000?0:ms<4200?1:ms<6300?2:ms<8700?3:ms<10500?4:
                ms<12500?5:ms<16050?6:7;
    }
    void setLanguage(boolean en) { english=en;lastPhase=-1;setFrame(time); }
    void setFrame(int ms) {
        time=Math.min(DURATION,Math.max(0,ms));
        int phase=phase(time);
        if(lastPhase!=phase){
            lastPhase=phase;
            setContentDescription((english?ENGLISH:HINDI)[phase]);
        }
        invalidate();
    }
    private void fill(int color) {
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(color);
    }
    private void box(Canvas c,float x,float y,float w,float h,float r,int color){
        fill(color);
        c.drawRoundRect(x,y,x+w,y+h,r,r,ink);
    }
    private void disc(Canvas c,float x,float y,float r,int color){
        fill(color); c.drawCircle(x,y,r,ink);
    }
    private void ring(Canvas c,float x,float y,float r,float stroke,int color) {
        ink.setStyle(Paint.Style.STROKE); ink.setStrokeWidth(stroke);
        ink.setColor(color); c.drawCircle(x,y,r,ink);
    }
    private void line(Canvas c,float x,float y,float xx,float yy,float size,int color){
        ink.setStrokeCap(Paint.Cap.ROUND); ink.setStrokeWidth(size);
        ink.setColor(color); c.drawLine(x,y,xx,yy,ink);
    }
    private void text(Canvas c,String s,float x,float y,float size,int color,boolean strong){
        fill(color); ink.setTypeface(strong?bold:medium); ink.setTextSize(size);
        c.drawText(s,x,y,ink);
    }
    private void start(float x,float y) {shape.rewind();shape.moveTo(x,y);}
    private void to(float x,float y) {shape.lineTo(x,y);}
    private void poly(Canvas c,int color){shape.close();fill(color);c.drawPath(shape,ink);}

    // Integral of the piecewise linear road speed. Scenery and wheels stop together.
    static float travel(float t) {
        float d=t-2f, r=t-8.7f;
        return 170*(t<=2?t:t<5?2+d-d*d/6:t<8.7f?3.5f:t<11.7f?3.5f+r*r/6:5f+t-11.7f);
    }
    private void landscape(Canvas c,float dist) {
        fill(WHITE);
        ink.setShader(sky); c.drawRect(0,0,W,244,ink); ink.setShader(null);
        ink.setShader(sun); c.drawCircle(537,116,112,ink); ink.setShader(null);
        disc(c,537,116,54,0xfffff3bf);
        for(int i=-1;i<5;i++){
            float x=i*236-(dist*.065f)%236;
            float y=(i&1)==0?76:106;
            box(c,x,y,102,5,3,0x68fffbe2);
            box(c,x+24,y-7,56,11,6,0x68fffbe2);
        }
        for(int layer=0;layer<2;layer++){
            float shift=dist*(layer==0?.095f:.22f)+layer*155;
            float y=layer==0?182:211;
            for(int j=-1;j<4;j++){
                float x=400*j-shift%400;
                start(x,y+70);to(x,y-4);to(x+55,y-48);to(x+100,y-28);
                to(x+202,y-95);to(x+220,y-88);to(x+273,y-41);to(x+302,y-57);
                to(x+400,y-4);to(x+400,y+70);poly(c,layer==0?0xff7fa798:0xff47796d);
                start(x+202,y-95);to(x+183,y-52);to(x+211,y-65);
                to(x+273,y-41);to(x+220,y-88);poly(c,layer==0?0xffa8c2a4:0xff609383);
            }
        }
        box(c,0,215,W,52,0,0xff275649);
        for(int j=-2;j<20;j++){
            float x=j*48-(dist*.39f)%144;
            float h=32+((j+9)%3)*14;
            start(x-23,227);to(x,227-h);to(x+23,227);poly(c,0xff275649);
        }
        box(c,0,237,W,13,0,0xff6d9168);
        for(int j=0;j<8;j++) box(c,j*123-(dist*.78f)%123,224,7,26,1,0xff3b5448);
        box(c,0,223,W,6,0,0xffbbc6a7);
        box(c,0,229,W,4,0,0xff567369);
        box(c,0,248,W,96,0,ROAD);
        box(c,0,251,W,3,0,0xffe9d8a3);
        for(int j=0;j<7;j++) {
            float x=j*164-dist%164;
            box(c,x,313,86,5,1,0xffdedfc9);
            box(c,x+18,268,43,2,1,0xff4c5856);
        }
        box(c,0,333,W,6,0,0xffe6c481);
        box(c,0,339,W,5,0,0xff242e2e);
    }

    private void signal(Canvas c,float x,boolean green){
        if(x<-190 || x>805) return;
        c.save();c.translate(x,0);
        for(int j=0;j<4;j++){
            float sx=j*33;
            start(sx+12,258);to(sx+29,258);to(sx+4,304);to(sx-15,304);
            poly(c,0xffa3aca2);
        }
        start(-32,257);to(-23,257);to(-50,307);to(-59,307);poly(c,0xfff8f2dd);
        box(c,-5,150,11,100,2,0xff1c3736);
        box(c,-13,239,27,11,3,0xff1c3736);
        box(c,-23,59,46,107,12,0xff142627);
        box(c,-20,62,40,101,10,0xff294040);
        for(int i=0;i<3;i++) {
            int y=80+i*32;
            disc(c,0,y,14,0xff102425);
            boolean on=green?i==2:i==0;
            if(on) disc(c,0,y,23,green?0x553dff8b:0x55ff6154);
            disc(c,0,y,11,on?(green?0xff47ff8b:0xffff5043):0xff385150);
            if(on)disc(c,-3,y-3,4,0x77ffffff);
        }
        c.restore();
    }

    private void wheel(Canvas c,float x,float spin) {
        c.save();c.translate(x,263);
        disc(c,0,0,38,0xff0a1518);
        ring(c,0,0,32,1.5f,0xff445054);
        disc(c,0,0,27,ROAD);
        ring(c,0,0,27,3,0xff60ce93);
        c.rotate(spin);
        for(int j=0;j<6;j++){
            line(c,0,0,25,5,5,0xff101b20);
            line(c,27,0,31,0,2,0xffcce7c8);
            c.rotate(60);
        }
        ring(c,0,0,14,4,0xff92a1a0);
        disc(c,0,0,7,0xff23363a);
        c.restore();
    }

    // Articulated rider, telescopic front fork and a chain-driven rear wheel.
    private void motorcycle(Canvas c,float dist,float t,int kmh) {
        fill(0x66081114); c.drawOval(118,293,420,308,ink);
        float spin=(float)(dist/38*180/Math.PI);
        wheel(c,185,spin);wheel(c,365,spin);
        float brake=t>2 && t<5?(float)Math.sin((t-2)*Math.PI/3):0;
        float bounce=(float)Math.sin(dist/19)*kmh/40f;
        float foot=Math.max(0,Math.min(1,(6-kmh)/6f));
        line(c,185,263,266,253,14,NIGHT);
        line(c,185,263,261,254,5,0xff627477);
        line(c,365,263,327,180+brake*4,10,0xff141f24);
        line(c,365,263,332,190+brake*4,5,0xffddad67);
        line(c,365,263,350,231,7,0xff586972);
        disc(c,365,263,5,0xffc6caba);
        c.save();
        c.translate(0,bounce);
        c.rotate(brake*1.4f,185,263);
        line(c,188,259,218,214,9,0xffc5843b);
        for(int i=0;i<6;i++) line(c,192+i*4,246-i*6,201+i*4,251-i*6,3,NIGHT);
        // Engine and exhaust
        start(196,210);to(255,199);to(331,192);to(315,251);to(295,276);
        to(253,272);to(235,243);poly(c,NIGHT);
        line(c,209,219,273,249,5,0xff829a92);
        line(c,267,249,239,216,5,0xff829a92);
        for(int i=0;i<5;i++)line(c,276+i,222+i*5,302+i,219+i*5,3,0xff647876);
        disc(c,270,249,19,0xff495960);disc(c,270,249,12,0xff1f2c32);
        disc(c,270,249,4,0xff8e9e97);
        line(c,292,268,217,272,8,0xff909e9b);
        line(c,225,272,159,249,14,0xff15252c);
        line(c,217,267,163,248,5,0xff9caeae);
        line(c,146,191,178,201,8,NIGHT);
        line(c,148,191,157,194,6,brake>.05f||kmh<5?0xffff5244:0xffc04233);
        if(brake>.05f || kmh<5)disc(c,148,191,12,0x44ff5544);
        // Raked tail, saddle, tank, fairing and lamps
        start(151,189);to(210,191);to(236,202);to(267,200);to(275,213);
        to(232,218);to(178,207);poly(c,0xff0b181d);
        start(152,192);to(204,199);to(236,212);to(197,209);poly(c,GREEN);
        start(248,203);shape.quadTo(278,167,314,185);to(334,202);
        to(294,211);to(267,213);poly(c,GREEN);
        start(266,193);shape.quadTo(292,175,311,188);to(284,192);poly(c,0xffb4ffc1);
        start(287,202);to(335,193);to(318,229);to(290,245);
        to(301,215);to(268,213);poly(c,0xff13945b);
        start(301,212);to(323,206);to(305,224);poly(c,NIGHT);
        start(327,192);to(323,163);to(350,177);to(359,198);to(333,212);
        poly(c,0xff132126);
        start(343,185);to(356,190);to(358,198);to(347,195);poly(c,0xfffff6c2);
        start(356,191);to(453,204);to(453,224);to(357,198);poly(c,0x22fff9ab);
        line(c,326,187,320,166,6,NIGHT);line(c,319,165,334,145,3,NIGHT);
        box(c,328,140,16,7,3,NIGHT);
        // Rider's leg reaches the road only at low speed.
        float kneeX=268-foot*13, kneeY=220+foot*9;
        float ankleX=232+foot*2,ankleY=255+foot*36;
        line(c,220,196,kneeX,kneeY,24,0xff1a2632);
        line(c,kneeX,kneeY,ankleX,ankleY,18,0xff1a2632);
        line(c,224,192,kneeX+1,kneeY-4,5,0xff354958);
        line(c,kneeX-3,kneeY+5,ankleX,ankleY-5,5,0xff324555);
        line(c,ankleX-1,ankleY,ankleX+17,ankleY+3,12,NIGHT);
        line(c,ankleX-4,ankleY+5,ankleX+21,ankleY+7,3,0xffb9ccc0);
        float lean=foot*11-brake*4;
        c.save();c.rotate(-lean,224,193);
        // Jacket, reflective piping and backpack
        start(204,192);to(218,139);shape.quadTo(229,111,252,121);
        to(268,140);to(237,198);poly(c,0xff112029);
        start(213,185);to(224,143);to(238,124);to(248,126);
        to(230,188);poly(c,0xff345148);
        line(c,212,177,240,184,4,GREEN);
        line(c,205,169,218,135,20,0xff1a2d34);
        line(c,199,163,207,141,4,0xff607a70);
        line(c,247,129,256,108,16,NIGHT);
        // Full-face helmet and visor
        disc(c,258,97,29,0xff111d24);
        start(231,96);shape.cubicTo(229,72,258,60,279,78);
        to(288,89);to(262,89);to(252,110);to(234,107);poly(c,GREEN);
        start(263,93);to(288,91);to(289,103);to(272,105);poly(c,0xff478d94);
        line(c,273,94,285,93,2,0xffc5f4e6);
        start(252,109);to(289,106);to(286,119);to(265,124);
        to(251,117);poly(c,0xff19b765);
        disc(c,247,103,7,NIGHT);disc(c,247,103,3,0xffeef3cf);
        line(c,235,88,253,82,4,0xffdbffbb);
        c.restore();
        float shoulder=248-lean*1.05f;
        line(c,shoulder,138,274-lean*.45f,170,18,0xff172631);
        line(c,274-lean*.45f,170,316,164,14,0xff1a2d34);
        line(c,shoulder-3,134,266-lean*.5f,154,4,0xff4c655b);
        line(c,284,166,302,164,3,GREEN);
        disc(c,319,164,8,NIGHT);
        c.restore();
    }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth()/(float)W,getHeight()/(float)H);
        int kmh=speed(time), gain=volume(time);
        float t=time*.001f;
        float dist=travel(t);
        landscape(c,dist);
        signal(c,490+595-dist,time>=8500);
        motorcycle(c,dist,t,kmh);
        box(c,20,18,151,44,22,0xdf0e211c);
        disc(c,42,40,6,GREEN);
        text(c,"RideFade",57,48,23,WHITE,true);
        box(c,526,18,175,44,22,0xc410221e);
        text(c,"GPS example",545,47,22,WHITE,false);

        box(c,0,344,W,146,0,0xff121f1a);
        text(c,SPEED[kmh],27,408,50,WHITE,true);
        text(c,"km/h",98,405,26,0xffc8d9ce,false);
        line(c,184,370,184,410,2,0xff3b5145);
        text(c,"Music",210,404,27,0xffe0ece3,true);
        box(c,306,381,271,15,8,0xff374e43);
        box(c,306,381,271*gain/100f,15,8,GREEN);
        disc(c,306+271*gain/100f,388.5f,11,WHITE);
        text(c,VOLUME[gain],598,406,38,GREEN,true);
        text(c,(english?ENGLISH:HINDI)[phase(time)],27,462,27,WHITE,false);
        c.restore();
    }
}
