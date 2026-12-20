package in.ridefade.app;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import java.util.*;

final class Songs {
    static final String ACCESS=Build.VERSION.SDK_INT>=33 ?
            Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE;
    static boolean allowed(Context c) {
        return c.checkSelfPermission(ACCESS)==PackageManager.PERMISSION_GRANTED;
    }
    static final class Track {
        final Uri uri;
        final String title,artist,folder,keywords;
        final long duration;
        Track(Uri uri,String title,String artist,String folder,long duration) {
            this.uri=uri;
            this.title=title==null || title.trim().isEmpty() ? "Untitled" : title;
            this.artist=artist==null || artist.isEmpty() || artist.equals("<unknown>") ? "Unknown artist" : artist;
            this.folder=folder;
            this.duration=Math.max(0,duration);
            keywords=(this.title+" "+this.artist).toLowerCase(Locale.ROOT);
        }
    }
    final List<Track> all=new ArrayList<>();
    final Map<String,List<Track>> lists=new LinkedHashMap<>();
    boolean failed;
    private static final Uri AUDIO=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
    private final Map<Long,Track> ids=new HashMap<>();

    static String clock(long millis) {
        long sec=Math.max(0,millis/1000);
        return (sec/60)+":"+(sec%60<10?"0":"")+(sec%60);
    }
    private static String folder(String path) {
        if(path==null || path.isEmpty()) return "Music";
        int end=path.lastIndexOf('/');
        if(end<=0) return "Music";
        return path.substring(path.lastIndexOf('/',end-1)+1,end);
    }
    @SuppressWarnings("deprecation")
    static Songs read(Context context) {
        Songs result=new Songs();
        ContentResolver cr=context.getContentResolver();
        if(allowed(context)) {
            String path=Build.VERSION.SDK_INT>=29?"relative_path":"_data";
            String[] columns={"_id","title","artist","duration",path,"_display_name"};
            String filter="(is_music!=0 OR "+path+" LIKE ? OR "+path+" LIKE ?) AND is_ringtone=0 AND is_alarm=0 AND is_notification=0";
            try(Cursor cursor=cr.query(AUDIO,columns,filter,new String[]{"%Download/%","%Music/%"},"title COLLATE NOCASE ASC")) {
                if(cursor!=null) result.readRows(cursor);
                else result.failed=true;
            } catch(RuntimeException ex) { result.failed=true; }
            result.playlists(cr);
        }
        // The picker grants read access to the selected files only.
        try {
            for(UriPermission grant:cr.getPersistedUriPermissions()) {
                Uri uri=grant.getUri();
                if(!grant.isReadPermission()) continue;
                try {
                    if("com.android.providers.media.documents".equals(uri.getAuthority())) {
                        String doc=android.provider.DocumentsContract.getDocumentId(uri);
                        if(doc.startsWith("audio:") && result.ids.containsKey(Long.parseLong(doc.substring(6)))) continue;
                    }
                    try(Cursor cursor=cr.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
                        if(cursor!=null && cursor.moveToFirst()) result.all.add(new Track(uri,cursor.getString(0),"From files","Imported",0));
                    }
                } catch(RuntimeException ignored) { /* Removed or unmounted file. */ }
            }
        } catch(RuntimeException ignored) {}
        result.all.sort((a,b)->a.title.compareToIgnoreCase(b.title));
        Map<String,List<Track>> folders=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for(Track t:result.all) folders.computeIfAbsent(t.folder,k->new ArrayList<>()).add(t);
        for(Map.Entry<String,List<Track>> e:folders.entrySet())
            result.lists.put("Folder · "+e.getKey(),e.getValue());
        return result;
    }

    void readRows(Cursor cursor) {
        while(cursor.moveToNext()) {
            long id=cursor.getLong(0);
            if(ids.containsKey(id)) continue;
            String title=cursor.getString(1);
            Track t=new Track(ContentUris.withAppendedId(AUDIO,id),
                    title==null || title.isEmpty()?cursor.getString(5):title,cursor.getString(2),
                    folder(cursor.getString(4)),cursor.getLong(3));
            all.add(t);
            ids.put(id,t);
        }
    }
    // Some Android music providers still publish local playlists; others only expose files.
    @SuppressWarnings("deprecation")
    private void playlists(ContentResolver resolver) {
        if(ids.isEmpty()) return;
        try(Cursor p=resolver.query(MediaStore.Audio.Playlists.EXTERNAL_CONTENT_URI,
                new String[]{"_id","name"},null,null,"name ASC")) {
            if(p==null) return;
            while(p.moveToNext()) {
                if(Thread.currentThread().isInterrupted()) return;
                long id=p.getLong(0);
                Uri items=MediaStore.Audio.Playlists.Members.getContentUri("external",id);
                try(Cursor c=resolver.query(items,new String[]{"audio_id"},null,null,"play_order ASC")) {
                    if(c==null) continue;
                    List<Track> playlist=new ArrayList<>();
                    while(c.moveToNext()) {
                        Track t=ids.get(c.getLong(0));
                        if(t!=null) playlist.add(t);
                    }
                    String label="Playlist · "+p.getString(1);
                    if(lists.containsKey(label)) label+=" ("+id+")";
                    if(!playlist.isEmpty()) lists.put(label,playlist);
                } catch(RuntimeException ignored) {}
            }
        } catch(RuntimeException ignored) {}
    }
}
