package app.peach.music;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.util.AtomicFile;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class Store {
    private static Store instance;
    public static synchronized Store get(Context c) { if(instance==null) instance=new Store(c.getApplicationContext()); return instance; }
    final Context context;
    final File artwork, backups;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    volatile JSONObject lib, local;
    volatile boolean busy=false;
    String startupError;
    private Store(Context c) {
        context=c; artwork=new File(c.getFilesDir(),"artwork"); backups=new File(c.getFilesDir(),"backups"); artwork.mkdirs(); backups.mkdirs();
        try { lib=read("library.json"); if(lib==null) lib=BackupCodec.fresh(); else lib=BackupCodec.validate(lib); }
        catch(Exception e) { startupError="Saved library could not be read. Original files were preserved. Restore a backup from Settings."; try { lib=BackupCodec.fresh(); } catch(Exception ignored){} }
        try { local=read("device.json"); if(local==null) local=new JSONObject("{\"sources\":[],\"files\":{},\"trackSort\":\"newest\"}"); }
        catch(Exception e) { try { local=new JSONObject("{\"sources\":[],\"files\":{},\"trackSort\":\"newest\"}"); }catch(Exception ignored){} }
    }
    JSONObject read(String name) throws Exception {
        AtomicFile f=new AtomicFile(new File(context.getFilesDir(),name));
        if(!f.getBaseFile().exists()&&!new File(f.getBaseFile()+".bak").exists()) return null;
        return new JSONObject(new String(f.readFully(),StandardCharsets.UTF_8));
    }
    void write(String name,JSONObject data) throws Exception {
        AtomicFile f=new AtomicFile(new File(context.getFilesDir(),name)); FileOutputStream out=f.startWrite();
        try { out.write(data.toString().getBytes(StandardCharsets.UTF_8)); f.finishWrite(out); }catch(Exception e){ f.failWrite(out);throw e; }
    }
    synchronized void save() throws Exception { if(startupError!=null) throw new IOException(startupError); JSONObject clean=BackupCodec.validate(lib); write("library.json",clean); lib=clean; write("device.json",local); }
    interface Change { void run() throws Exception; }
    synchronized void change(Change edit) throws Exception {
        JSONObject before=new JSONObject(lib.toString());
        try { edit.run();save(); }catch(Exception e){lib=before;throw e;}
    }
    static List<JSONObject> objects(JSONArray a) { List<JSONObject> list=new ArrayList<>(); if(a!=null)for(int i=0;i<a.length();i++)list.add(a.optJSONObject(i));return list; }
    static List<String> strings(JSONArray a) { List<String> list=new ArrayList<>(); if(a!=null)for(int i=0;i<a.length();i++)list.add(a.optString(i));return list; }
    static JSONObject find(JSONArray a,String id) { for(JSONObject o:objects(a))if(o.optString("id").equals(id))return o;return null; }
    synchronized JSONObject track(String id) { return find(lib.optJSONArray("tracks"),id); }
    synchronized JSONObject playlist(String id) { return find(lib.optJSONArray("playlists"),id); }
    synchronized boolean liked(String id) { return strings(playlist("favorites").optJSONArray("trackIds")).contains(id); }
    synchronized String uri(String id) {
        JSONObject files=local.optJSONObject("files"); Iterator<String> keys=files.keys();
        while(keys.hasNext()){String key=keys.next();JSONObject f=files.optJSONObject(key);if(f!=null&&f.optString("id").equals(id)&&f.optBoolean("available"))return key;} return null;
    }
    synchronized List<JSONObject> tracks(String playlistId,String sort,String query) {
        List<JSONObject> result=new ArrayList<>(); JSONObject p=playlistId==null?null:playlist(playlistId);
        if(p==null)result.addAll(objects(lib.optJSONArray("tracks")));else for(String id:strings(p.optJSONArray("trackIds"))){JSONObject t=track(id);if(t!=null)result.add(t);}
        final String ordering=p==null?sort:p.optString("sort","manual"); final JSONObject dates=p==null?null:p.optJSONObject("trackAddedAt");
        Comparator<JSONObject> cmp=null;
        if(ordering.equals("newest")||ordering.equals("oldest")){cmp=Comparator.comparingDouble(t->dates==null?t.optDouble("addedAt",0):dates.optDouble(t.optString("id"),0)); if(ordering.equals("newest"))cmp=cmp.reversed();}
        else if(ordering.equals("duration"))cmp=Comparator.comparingDouble(t->t.optDouble("duration",0));
        else if(Set.of("title","artist","album").contains(ordering))cmp=Comparator.comparing(t->t.optString(ordering).toLowerCase(Locale.ROOT));
        if(cmp!=null)result.sort(cmp);
        if(!query.isBlank()){String q=query.toLowerCase(Locale.ROOT);result.removeIf(t->!(t.optString("title")+" "+t.optString("artist")+" "+t.optString("album")).toLowerCase(Locale.ROOT).contains(q));}return result;
    }
    void addToPlaylist(String pid,List<String> ids) throws Exception {
        JSONObject p=playlist(pid);List<String> old=strings(p.getJSONArray("trackIds")),added=new ArrayList<>();JSONObject dates=p.optJSONObject("trackAddedAt");if(dates==null)dates=new JSONObject();
        for(String id:ids)if(track(id)!=null&&!old.contains(id)&&!added.contains(id)){added.add(id);dates.put(id,System.currentTimeMillis());}
        added.addAll(old);p.put("trackIds",new JSONArray(added)).put("trackAddedAt",dates);
    }
    void favorite(String id) throws Exception { change(()->{if(liked(id))removeFromPlaylist("favorites",id);else addToPlaylist("favorites",List.of(id));}); }
    void togglePlaylistMembership(String pid,String id) throws Exception {
        change(()->{JSONObject p=playlist(pid);if(p==null||track(id)==null)throw new IOException("This track or playlist no longer exists.");
            if(strings(p.getJSONArray("trackIds")).contains(id))removeFromPlaylist(pid,id);else addToPlaylist(pid,List.of(id));});
    }
    void removeFromPlaylist(String pid,String id) throws Exception {JSONObject p=playlist(pid);List<String>a=strings(p.getJSONArray("trackIds"));a.remove(id);p.put("trackIds",new JSONArray(a));JSONObject dates=p.optJSONObject("trackAddedAt");if(dates!=null)dates.remove(id);}
    /** One physical document may be indexed through two overlapping selected folders. */
    static String documentKey(String location) {
        Uri uri=Uri.parse(location);
        try{return uri.getAuthority()+":"+DocumentsContract.getDocumentId(uri);}catch(Exception ignored){return location;}
    }
    boolean canWrite(Uri uri){
        if(context.checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED)return true;
        android.content.pm.ProviderInfo provider=context.getPackageManager().resolveContentProvider(uri.getAuthority(),0);
        // Android does not need an explicit URI grant for documents owned by this application's UID.
        return provider!=null&&provider.applicationInfo.uid==android.os.Process.myUid();
    }
    synchronized List<String> trackFiles(String id){
        Map<String,String> documents=new LinkedHashMap<>();JSONObject files=local.optJSONObject("files");
        for(Iterator<String> it=files.keys();it.hasNext();){String location=it.next();if(id.equals(files.optJSONObject(location).optString("id"))){
            String key=documentKey(location),previous=documents.get(key);
            if(previous==null||canWrite(Uri.parse(location)))documents.put(key,location);
        }}return new ArrayList<>(documents.values());
    }
    private void forgetTrack(String id) throws Exception {
        JSONArray next=new JSONArray();for(JSONObject t:objects(lib.getJSONArray("tracks")))if(!id.equals(t.getString("id")))next.put(t);lib.put("tracks",next);
        for(JSONObject p:objects(lib.getJSONArray("playlists")))removeFromPlaylist(p.getString("id"),id);
        JSONObject files=local.getJSONObject("files");List<String> keys=new ArrayList<>();for(Iterator<String> it=files.keys();it.hasNext();){String key=it.next();if(id.equals(files.getJSONObject(key).optString("id")))keys.add(key);}for(String key:keys)files.remove(key);
    }
    int deleteTrack(String id) throws Exception {
        synchronized(this){if(startupError!=null)throw new IOException(startupError);if(track(id)==null)throw new IOException("This track no longer exists.");}
        List<String> locations=trackFiles(id),existing=new ArrayList<>();ContentResolver resolver=context.getContentResolver();
        // Check every known copy before deleting any. Never delete replacement bytes at an old URI.
        try{
            for(String location:locations){
                Uri uri=Uri.parse(location);
                if(!DocumentsContract.isDocumentUri(context,uri))throw new IOException("This file is not in a selected music folder. Select its folder and scan again.");
                try(Cursor cursor=resolver.query(uri,new String[]{DocumentsContract.Document.COLUMN_FLAGS,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
                    if(cursor==null)throw new IOException("The music folder is unavailable. Reconnect it and try again.");
                    if(!cursor.moveToFirst())continue;
                    if(DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(1)))throw new IOException("The saved audio location points to a folder. Scan again before deleting.");
                    if((cursor.getInt(0)&DocumentsContract.Document.FLAG_SUPPORTS_DELETE)==0)throw new IOException("This music folder does not allow deleting files. Choose the folder again to grant access, or delete the file with your file manager.");
                }
                if(!canWrite(uri))throw new SecurityException();
                try(InputStream in=resolver.openInputStream(uri)){if(in==null||!id.equals(BackupCodec.hash(in)))throw new IOException("The file has changed since it was scanned. Nothing was deleted. Scan again before deleting this track.");}
                existing.add(location);
            }
        }catch(SecurityException e){throw new IOException("Folder access is read-only or has expired. Choose the same music folder again to grant access, then retry deleting. Nothing was deleted.",e);}
        Set<String> deleted=new HashSet<>();
        try{
            for(String location:existing){if(!DocumentsContract.deleteDocument(resolver,Uri.parse(location)))throw new IOException("Android could not delete the file.");deleted.add(documentKey(location));}
        }catch(Exception e){
            synchronized(this){JSONObject files=local.getJSONObject("files");List<String> removed=new ArrayList<>();for(Iterator<String> it=files.keys();it.hasNext();){String key=it.next();if(deleted.contains(documentKey(key)))removed.add(key);}for(String key:removed)files.remove(key);write("device.json",local);}
            throw new IOException((deleted.isEmpty()?"No files were deleted.":deleted.size()+" file(s) were deleted, but another copy could not be deleted.")+" The track and playlist entries were kept. Check folder access and retry.\n\n"+e.getMessage(),e);
        }
        synchronized(this){
            JSONObject beforeLocal=new JSONObject(local.toString());
            try{change(()->forgetTrack(id));}
            catch(Exception e){local=beforeLocal;JSONObject files=local.getJSONObject("files");for(String location:locations)if(files.has(location))files.getJSONObject(location).put("available",false);write("device.json",local);throw new IOException("The audio files were deleted, but saving the library failed. Scan again to refresh it.\n\n"+e.getMessage(),e);}
        }
        return deleted.size();
    }
    synchronized MediaItem item(String id) {
        JSONObject t=track(id);String location=uri(id);if(t==null||location==null)return null;
        MediaMetadata.Builder metadata=new MediaMetadata.Builder().setTitle(t.optString("title")).setArtist(t.optString("artist")).setAlbumTitle(t.optString("album")).setIsPlayable(true).setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC);
        if(!t.isNull("cover"))metadata.setArtworkUri(Uri.fromFile(new File(artwork,t.optString("cover"))));
        return new MediaItem.Builder().setMediaId(id).setUri(location).setMediaMetadata(metadata.build()).build();
    }
    synchronized String storeCover(byte[] bytes) throws Exception {
        BackupCodec.check(bytes.length<=20*1024*1024,"Cover exceeds 20 MB");BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        String ext=switch(String.valueOf(opts.outMimeType)){case "image/png"->"png";case "image/webp"->"webp";case "image/jpeg"->"jpg";default->throw new IOException("Unsupported image");};
        String name=BackupCodec.hash(new ByteArrayInputStream(bytes))+"."+ext;File dest=new File(artwork,name);if(!dest.exists())Files.write(dest.toPath(),bytes);return name;
    }
    void addSource(Uri tree) throws Exception {
        synchronized(this){JSONArray sources=local.getJSONArray("sources");for(JSONObject s:objects(sources))if(s.optString("uri").equals(tree.toString()))return;
            String name=DocumentsContract.getTreeDocumentId(tree);sources.put(new JSONObject().put("uri",tree.toString()).put("name",name));write("device.json",local);}
    }
    interface Progress { void update(String message); }
    private record Audio(Uri uri,String name,long size,long modified,String root,Map<String,Uri> neighbors) {}
    private void walk(Uri tree,String docId,String root,List<Audio> audio,Set<String> visited,int depth) throws Exception {
        BackupCodec.check(depth<100&&visited.size()<200000,"Folder is too large or deeply nested");if(!visited.add(docId))return;
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,docId);List<String> dirs=new ArrayList<>();List<Audio> found=new ArrayList<>();Map<String,Uri> neighbors=new HashMap<>();
        String[] columns={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        try(Cursor c=context.getContentResolver().query(children,columns,null,null,null)){
            if(c==null)throw new IOException("Folder is unavailable");while(c.moveToNext()){
                String id=c.getString(0),name=c.getString(1),mime=c.getString(2);Uri uri=DocumentsContract.buildDocumentUriUsingTree(tree,id);
                if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime))dirs.add(id);
                else { neighbors.put(name.toLowerCase(Locale.ROOT),uri); if(name.toLowerCase(Locale.ROOT).matches(".*\\.(mp3|wav|flac|m4a|aac|ogg|opus)"))found.add(new Audio(uri,name,c.getLong(3),c.getLong(4),root,neighbors)); }
            }
        }
        audio.addAll(found);for(String dir:dirs)walk(tree,dir,root,audio,visited,depth+1);
    }
    public String scan(Progress progress) throws Exception {
        JSONObject nextLib,nextLocal; synchronized(this){nextLib=new JSONObject(lib.toString());nextLocal=new JSONObject(local.toString());}
        List<Audio> files=new ArrayList<>();List<String> errors=new ArrayList<>();JSONArray sources=nextLocal.getJSONArray("sources");
        for(JSONObject source:objects(sources))try{Uri tree=Uri.parse(source.getString("uri"));walk(tree,DocumentsContract.getTreeDocumentId(tree),tree.toString(),files,new HashSet<>(),0);}catch(Exception e){errors.add(source.optString("name")+": "+e.getMessage());}
        JSONObject index=nextLocal.getJSONObject("files");for(Iterator<String> it=index.keys();it.hasNext();)index.getJSONObject(it.next()).put("available",false);
        int added=0,linked=0,position=0;
        for(Audio a:files){progress.update("Scanning "+(++position)+" / "+files.size()+"\n"+a.name);try{
            // Hash on every requested scan: byte identity is authoritative, even if timestamps were retained.
            String hash;try(InputStream in=context.getContentResolver().openInputStream(a.uri)){if(in==null)throw new IOException("Cannot read audio");hash=BackupCodec.hash(in);}
            index.put(a.uri.toString(),new JSONObject().put("id",hash).put("root",a.root).put("name",a.name).put("size",a.size).put("modified",a.modified).put("available",true));
            if(find(nextLib.getJSONArray("tracks"),hash)!=null){linked++;continue;}
            JSONObject t=new JSONObject().put("id",hash).put("filename",a.name).put("title",a.name.replaceFirst("\\.[^.]+$", "")).put("artist","").put("album","").put("duration",0).put("addedAt",System.currentTimeMillis()).put("cover",JSONObject.NULL);
            MediaMetadataRetriever retriever=new MediaMetadataRetriever();try{
                retriever.setDataSource(context,a.uri);String[] keys={"title","artist","album"};int[] mk={MediaMetadataRetriever.METADATA_KEY_TITLE,MediaMetadataRetriever.METADATA_KEY_ARTIST,MediaMetadataRetriever.METADATA_KEY_ALBUM};
                for(int i=0;i<keys.length;i++){String v=retriever.extractMetadata(mk[i]);if(v!=null)t.put(keys[i],v.substring(0,Math.min(v.length(),1000)));}
                String d=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);if(d!=null)t.put("duration",Double.parseDouble(d)/1000);
                byte[] embedded=retriever.getEmbeddedPicture();if(embedded!=null)try{t.put("cover",storeCover(embedded));}catch(Exception ignored){}
            }catch(Exception ignored){ /* Media3 may still decode formats the metadata retriever cannot inspect. */ }finally{try{retriever.release();}catch(Exception ignored){}}
            String base=a.name.replaceFirst("\\.[^.]+$", "").toLowerCase(Locale.ROOT);
            outer:for(String stem:List.of(base,"cover"))for(String ext:List.of(".jpg",".jpeg",".png",".webp")){Uri u=a.neighbors.get(stem+ext);if(u!=null)try(InputStream in=context.getContentResolver().openInputStream(u)){ByteArrayOutputStream bytes=new ByteArrayOutputStream();BackupCodec.copy(in,bytes,20*1024*1024);t.put("cover",storeCover(bytes.toByteArray()));break outer;}catch(Exception ignored){}}
            nextLib.getJSONArray("tracks").put(t);added++;
        }catch(Exception e){errors.add(a.name+": "+e.getMessage());}}
        synchronized(this){lib=nextLib;local=nextLocal;save();}
        return added+" added · "+linked+" linked"+(errors.isEmpty()?"":"\n\n"+String.join("\n",errors));
    }
    synchronized void export(OutputStream out) throws Exception {BackupCodec.write(lib,artwork,out);}
    synchronized File safetyBackup() throws Exception {
        if(startupError!=null)throw new IOException("The existing library could not be read; a reliable safety backup cannot be created. Preserve the original app data before replacing it.");
        File temp=new File(backups,"writing.tmp"),target=new File(backups,"Peach-"+System.currentTimeMillis()+".peachbackup");
        try(OutputStream out=new FileOutputStream(temp)){export(out);}if(!temp.renameTo(target))throw new IOException("Could not save safety backup");return target;
    }
    List<JSONObject> missing(JSONObject incoming) throws Exception {
        Set<String> available=new HashSet<>();JSONObject files; synchronized(this){files=new JSONObject(local.getJSONObject("files").toString());}
        for(Iterator<String> it=files.keys();it.hasNext();){String key=it.next();JSONObject f=files.getJSONObject(key);if(f.optBoolean("available")){
            boolean matches=false;try(InputStream in=context.getContentResolver().openInputStream(Uri.parse(key))){matches=in!=null&&BackupCodec.hash(in).equals(f.getString("id"));}catch(Exception ignored){}
            if(matches)available.add(f.getString("id"));else synchronized(this){local.getJSONObject("files").getJSONObject(key).put("available",false);}
        }}
        synchronized(this){write("device.json",local);}
        List<JSONObject> missing=new ArrayList<>();for(JSONObject t:objects(incoming.getJSONArray("tracks")))if(!available.contains(t.getString("id")))missing.add(t);return missing;
    }
    record RestoreResult(File safetyBackup, int ignored) {}

    RestoreResult restore(JSONObject incoming, File stage, boolean safety, boolean ignoreMissing) throws Exception {
        JSONObject valid = BackupCodec.validate(incoming);
        JSONObject checkedLocal = null;
        int ignored = 0;
        if (ignoreMissing) {
            synchronized (this) {
                checkedLocal = new JSONObject(local.toString());
            }
            Set<String> wanted = new HashSet<>();
            for (JSONObject track : objects(valid.getJSONArray("tracks"))) wanted.add(track.getString("id"));
            Set<String> available = new HashSet<>();
            List<Audio> audio = new ArrayList<>();
            Set<String> visitedUris = new HashSet<>();
            for (JSONObject source : objects(checkedLocal.getJSONArray("sources"))) {
                Uri tree = Uri.parse(source.getString("uri"));
                walk(tree, DocumentsContract.getTreeDocumentId(tree), tree.toString(), audio, new HashSet<>(), 0);
            }
            JSONObject index = checkedLocal.getJSONObject("files");
            for (Iterator<String> keys = index.keys(); keys.hasNext();) index.getJSONObject(keys.next()).put("available", false);
            for (Audio file : audio) {
                String uri = file.uri.toString();
                if (!visitedUris.add(uri)) continue;
                String id;
                try (InputStream in = context.getContentResolver().openInputStream(file.uri)) {
                    if (in == null) throw new IOException("Cannot check audio: " + file.name);
                    id = BackupCodec.hash(in);
                }
                if (wanted.contains(id)) available.add(id);
                index.put(uri, new JSONObject().put("id", id).put("root", file.root).put("name", file.name)
                        .put("size", file.size).put("modified", file.modified).put("available", true));
            }
            JSONArray tracks = new JSONArray();
            for (JSONObject track : objects(valid.getJSONArray("tracks"))) {
                if (available.contains(track.getString("id"))) tracks.put(track);
            }
            ignored = wanted.size() - tracks.length();
            valid.put("tracks", tracks);
            for (JSONObject playlist : objects(valid.getJSONArray("playlists"))) {
                JSONArray members = new JSONArray();
                for (String id : strings(playlist.getJSONArray("trackIds"))) {
                    if (available.contains(id)) members.put(id);
                }
                playlist.put("trackIds", members);
            }
            // Validation trims trackAddedAt to the remaining playlist members.
            valid = BackupCodec.validate(valid);
        }
        synchronized (this) {
            File saved = safety ? safetyBackup() : null;
            for (String name : BackupCodec.covers(valid)) {
                Files.copy(new File(stage, name).toPath(), new File(artwork, name).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            if (checkedLocal != null) {
                write("device.json", checkedLocal);
                local = checkedLocal;
            }
            write("library.json", valid);
            lib = valid;
            startupError = null;
            context.getSharedPreferences("playback", 0).edit().clear().commit();
            return new RestoreResult(saved, ignored);
        }
    }
}
