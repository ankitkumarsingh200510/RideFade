package android.media;
public class MediaRouter {
    public static final int ROUTE_TYPE_LIVE_AUDIO=1;
    public final RouteInfo route=new RouteInfo();
    public RouteInfo getSelectedRoute(int t){return route;}
    public static class RouteInfo {
        public static final int DEVICE_TYPE_BLUETOOTH=3;
        public int type=3;
        public int getDeviceType(){return type;}
    }
}
