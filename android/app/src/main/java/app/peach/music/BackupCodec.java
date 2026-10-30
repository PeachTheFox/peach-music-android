package app.peach.music;

import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.zip.*;

/** The same version-1 portable document used by the desktop app; never contains device URIs. */
public final class BackupCodec {
    public static final long MAX = 512L * 1024 * 1024;
    public static final Set<String> SORTS = Set.of("manual", "newest", "oldest", "title", "artist", "album", "duration");
    public static JSONObject fresh() throws JSONException {
        return new JSONObject("{\"schemaVersion\":1,\"tracks\":[],\"playlists\":[{\"id\":\"favorites\",\"name\":\"Favorites\",\"folderId\":null,\"cover\":null,\"trackIds\":[],\"sort\":\"manual\",\"trackAddedAt\":{}}],\"folders\":[],\"settings\":{\"volume\":0.75,\"shuffle\":false,\"repeat\":\"off\"}}");
    }
    static void check(boolean ok, String message) throws IOException { if (!ok) throw new IOException(message); }
    static String text(JSONObject o, String key, int max) throws Exception {
        Object v = o.get(key); check(v instanceof String && ((String)v).length() <= max, "Invalid " + key);
        return ((String)v).trim();
    }
    static String id(JSONObject o, Set<String> ids, boolean hash) throws Exception {
        String id = text(o, "id", 100);
        check(id.matches(hash ? "[a-f0-9]{64}" : "[\\w-]{1,100}") && ids.add(id), "Invalid or duplicate identity"); return id;
    }
    static Object cover(JSONObject o) throws Exception {
        if (o.isNull("cover")) return JSONObject.NULL;
        String s = text(o, "cover", 100); check(s.matches("[a-f0-9]{64}\\.(png|jpg|webp)"), "Invalid cover name"); return s;
    }
    static double number(JSONObject o, String key) throws Exception {
        Object n = o.get(key); check(n instanceof Number && Double.isFinite(((Number)n).doubleValue()), "Invalid " + key); return ((Number)n).doubleValue();
    }
    static JSONArray array(JSONObject o, String key) throws Exception {
        JSONArray a = o.getJSONArray(key); check(a.length() <= 100000, "Too many " + key); return a;
    }
    public static JSONObject validate(JSONObject in) throws Exception {
        check(in.getInt("schemaVersion") == 1, "Unsupported library version");
        JSONObject out = fresh(); JSONArray tracks = new JSONArray(), lists = new JSONArray(), folders = new JSONArray();
        Set<String> tids = new HashSet<>(), pids = new HashSet<>(), fids = new HashSet<>();
        JSONArray a = array(in,"tracks");
        for (int i=0;i<a.length();i++) {
            JSONObject t=a.getJSONObject(i), v=new JSONObject(); v.put("id",id(t,tids,true));
            for (String k: List.of("title","artist","album","filename")) v.put(k,text(t,k,1000));
            double duration=number(t,"duration"); check(duration>=0,"Negative duration");
            v.put("duration",duration).put("addedAt",number(t,"addedAt")).put("cover",cover(t)); tracks.put(v);
        }
        a=array(in,"folders");
        for(int i=0;i<a.length();i++) { JSONObject f=a.getJSONObject(i); folders.put(new JSONObject().put("id",id(f,fids,false)).put("name",text(f,"name",200)).put("cover",cover(f))); }
        a=array(in,"playlists");
        for(int i=0;i<a.length();i++) {
            JSONObject p=a.getJSONObject(i),v=new JSONObject(); String pid=id(p,pids,false); v.put("id",pid).put("name",text(p,"name",200)).put("cover",cover(p));
            check(p.isNull("folderId") || fids.contains(p.getString("folderId")),"Unknown playlist folder"); v.put("folderId",p.isNull("folderId")?JSONObject.NULL:p.getString("folderId"));
            JSONArray members=array(p,"trackIds"), clean=new JSONArray(); Set<String> seen=new HashSet<>(); JSONObject dates=new JSONObject(), old=p.optJSONObject("trackAddedAt");
            for(int j=0;j<members.length();j++) {
                String tid=members.getString(j); check(tids.contains(tid)&&seen.add(tid),"Invalid playlist membership"); clean.put(tid);
                Object n=old==null?null:old.opt(tid); double d=n instanceof Number?((Number)n).doubleValue():0;
                dates.put(tid,Double.isFinite(d)&&d>=0?d:0);
            }
            String sort=p.optString("sort","manual"); v.put("trackIds",clean).put("trackAddedAt",dates).put("sort",SORTS.contains(sort)?sort:"manual"); lists.put(v);
        }
        check(pids.contains("favorites"),"Favorites is missing"); JSONObject settings=in.optJSONObject("settings");
        if(settings!=null) { String repeat=settings.optString("repeat","off"); out.getJSONObject("settings").put("shuffle",settings.optBoolean("shuffle",false)).put("repeat",Set.of("off","all","one").contains(repeat)?repeat:"off").put("volume",Math.max(0,Math.min(1,settings.optDouble("volume",0.75)))); }
        return out.put("tracks",tracks).put("playlists",lists).put("folders",folders);
    }
    public static Set<String> covers(JSONObject lib) throws Exception {
        Set<String> names=new HashSet<>(); for(String k:List.of("tracks","playlists","folders")) { JSONArray a=lib.getJSONArray(k); for(int i=0;i<a.length();i++) { JSONObject t=a.getJSONObject(i); if(!t.isNull("cover")) names.add(t.getString("cover")); } } return names;
    }
    public static String hash(InputStream in) throws Exception {
        MessageDigest md=MessageDigest.getInstance("SHA-256"); byte[] buf=new byte[65536]; int n; while((n=in.read(buf))!=-1) md.update(buf,0,n); return hex(md.digest());
    }
    public static String hex(byte[] b) { StringBuilder s=new StringBuilder(); for(byte v:b)s.append(String.format(Locale.ROOT,"%02x",v&255)); return s.toString(); }
    public static long copy(InputStream in,OutputStream out,long limit) throws IOException {
        byte[] b=new byte[65536]; long size=0; int n; while((n=in.read(b))!=-1) { size+=n; check(size<=limit,"File exceeds the supported size"); out.write(b,0,n); } return size;
    }
    public static void write(JSONObject library,File artwork,OutputStream output) throws Exception {
        JSONObject lib=validate(library); JSONObject manifest=new JSONObject().put("format","peach-music-backup").put("version",1).put("createdAt",Instant.now().toString()).put("fingerprint","sha256-file").put("library",lib);
        byte[] json=manifest.toString().getBytes(StandardCharsets.UTF_8); check(json.length<=64*1024*1024,"Manifest too large"); long total=json.length;
        try(ZipOutputStream zip=new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("manifest.json")); zip.write(json); zip.closeEntry();
            for(String name:covers(lib)) {
                File file=new File(artwork,name); check(file.length()<=20*1024*1024,"Cover too large");
                try(InputStream in=new FileInputStream(file)) { check(hash(in).equals(name.split("\\.")[0]),"Cover is damaged"); }
                zip.putNextEntry(new ZipEntry("artwork/"+name)); try(InputStream in=new FileInputStream(file)) { total+=copy(in,zip,Math.min(20*1024*1024,MAX-total)); } zip.closeEntry();
            }
        }
    }
    public static JSONObject read(InputStream input,File stage) throws Exception {
        check(stage.exists()||stage.mkdirs(),"Cannot prepare backup"); Set<String> names=new HashSet<>(); long total=0; byte[] manifest=null;
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(input))) {
            ZipEntry e; while((e=zip.getNextEntry())!=null) {
                String name=e.getName(); boolean isManifest=name.equals("manifest.json");
                check(!e.isDirectory() && names.add(name) && names.size()<=100001 && (isManifest||name.matches("artwork/[a-f0-9]{64}\\.(png|jpg|webp)")),"Unexpected or duplicate backup entry");
                long limit=Math.min((isManifest?64L:20L)*1024*1024,MAX-total);
                if(isManifest) { ByteArrayOutputStream out=new ByteArrayOutputStream(); total+=copy(zip,out,limit); manifest=out.toByteArray(); }
                else { File dest=new File(stage,name.substring(8)); try(OutputStream out=new FileOutputStream(dest)) { total+=copy(zip,out,limit); } try(InputStream in=new FileInputStream(dest)) { check(hash(in).equals(dest.getName().split("\\.")[0]),"Damaged cover image"); } }
                zip.closeEntry();
            }
        }
        check(manifest!=null,"Backup manifest is missing"); JSONObject m=new JSONObject(new String(manifest,StandardCharsets.UTF_8));
        check(m.getString("format").equals("peach-music-backup")&&m.getInt("version")==1&&m.getString("fingerprint").equals("sha256-file"),"Unsupported Peach backup");
        JSONObject lib=validate(m.getJSONObject("library")); for(String name:covers(lib)) check(new File(stage,name).isFile(),"A cover is missing"); return lib;
    }
}
