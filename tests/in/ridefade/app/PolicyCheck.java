package in.ridefade.app;

public final class PolicyCheck {
    private static int checks;
    private static void check(boolean ok,String msg) {
        if (!ok) throw new AssertionError(msg);
        checks++;
    }
    public static void main(String[] args) {
        RideLogic ride = new RideLogic(8,18,20,70);
        check(ride.speed(0) < 0 && ride.target(0)==20,"waiting for GPS");
        ride.sample(0,1000);
        check(ride.target(1000)==20,"stop");
        ride.sample(35,2000);
        check(ride.target(2000)==20,"one spike");
        ride.sample(14,3000);
        ride.sample(18,4000);
        ride.sample(19,5000);
        check(ride.target(5000)==20,"not confirmed yet");
        ride.sample(18,6000);
        check(ride.target(6000)==70,"cruise");
        ride.sample(12,7000);
        check(ride.target(7000)==70,"hysteresis high");
        ride.sample(8,8000);
        check(ride.target(8000)==20,"slow");
        ride.sample(14,9000);
        check(ride.target(9000)==20,"hysteresis low");
        ride.sample(25,10000);
        ride.sample(25,14000);
        check(ride.target(14000)==20,"gap resets confirmation");
        ride.sample(25,16000);
        check(ride.target(16000)==70,"confirmed after gap");
        ride.sample(0,10000);
        check(ride.target(16000)==70,"out of order");
        check(ride.target(21500)==20 && ride.speed(21500)<0,"stale");
        ride.sample(12,22500);
        check(ride.target(22500)==20,"recovery");
        check(!RideLogic.reliable(Float.NaN,1,1,0),"NaN");
        check(!RideLogic.reliable(50,41,1,1),"uncertain position");
        check(!RideLogic.reliable(50,10,3,100),"uncertain speed");
        check(!RideLogic.reliable(50,5,1,3001),"old fix");
        check(RideLogic.reliable(0,4,0.5f,90),"valid fix");
        for(int max : new int[] {7,15,25,30,100,150}) {
            for(int start=1;start<=max;start++) {
                int high=RideLogic.index(70,max,start);
                int low=RideLogic.index(20,max,start);
                check(high <= start && high >= low && low > 0,"start cap");
                int v = start;
                for(int i=0;i<160;i++) {
                    int next=RideLogic.next(v,low,max);
                    check(next>=low && next<=v,"fade down");
                    v=next;
                }
                check(v==low,"quiet reached");
                for(int i=0;i<160;i++) {
                    int next=RideLogic.next(v,high,max);
                    check(next<=high && next>=v,"fade up");
                    v=next;
                }
                check(v==high,"cap reached");
            }
        }
        for(int max : new int[]{7,15,25,30,64,100,150}) {
            int hi=RideLogic.index(70,max,max), lo=RideLogic.index(20,max,max);
            for(boolean rising : new boolean[]{false,true}) {
                int start=rising ? lo:hi, goal=rising ? hi:lo;
                int spacing=RideLogic.stepMillis(start,goal,max);
                check(spacing>=45 && spacing<=600,"bounded write rate");
                int steps=0;
                for(int n=start;n!=goal;steps++) {
                    int next=RideLogic.next(n,goal,max);
                    check(Math.abs(next-n)<=Math.max(1,Math.round(.02f*max)),"small changes");
                    n=next;
                }
                check((steps-1)*spacing <= (rising ? 4000:3000),"timely fade");
            }
        }
        float previous=70;
        for(int t=0;t<=2200;t+=16) {
            float current=RideLogic.tuneGain(70,20,t);
            check(previous>=current && previous-current<0.6f,"smooth tune down");
            previous=current;
        }
        check(previous==20,"tune low");
        for(int t=0;t<=3600;t+=16) {
            float current=RideLogic.tuneGain(20,70,t);
            check(previous<=current && current-previous<0.4f,"smooth tune up");
            previous=current;
        }
        check(previous==70,"tune high");
        RideLogic demo = new RideLogic(5,12,10,60);
        for(int s=0;s<25;s++) {
            demo.sample(RideLogic.demoSpeed(s,5,12),1000L*s);
            check(demo.target(1000L*s)==((s>=6 && s<12 || s>=19)?60:10),"demo second "+s);
        }
        System.out.println("PASS: " + checks + " policy checks");
    }
}
