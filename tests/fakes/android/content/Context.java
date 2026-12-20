package android.content;
import android.media.*;
public class Context {
    public final AudioManager audio = new AudioManager();
    public final MediaRouter router = new MediaRouter();
    public <T> T getSystemService(Class<T> cls) {
        return cls.cast(cls == AudioManager.class ? audio : router);
    }
}
