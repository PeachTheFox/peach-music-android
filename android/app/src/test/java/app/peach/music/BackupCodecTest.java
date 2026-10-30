package app.peach.music;

import org.json.*;
import org.junit.*;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public class BackupCodecTest {
    File root;
    final String a="a".repeat(64),b="b".repeat(64);
    @Before public void setup() throws Exception {root=Files.createTempDirectory("peach-codec-test").toFile();}
    JSONObject track(String id) throws Exception {return new JSONObject().put("id",id).put("title","Edited в™Ґ / ж—Ґжњ¬иЄћ").put("artist","Artist").put("album","Album").put("filename","song.mp3").put("duration",120.3).put("addedAt",123456789L).put("cover",JSONObject.NULL);}
    JSONObject library() throws Exception {JSONObject lib=BackupCodec.fresh();lib.getJSONArray("tracks").put(track(a)).put(track(b));lib.getJSONArray("folders").put(new JSONObject().put("id","folder-1").put("name","Night"));lib.getJSONArray("playlists").getJSONObject(0).put("name","Liked songs").put("folderId","folder-1").put("trackIds",new JSONArray(List.of(b,a))).put("sort","artist").put("trackAddedAt",new JSONObject().put(a,20).put(b,30));return lib;}
    @Test public void roundTripPreservesMetadataOrderingFoldersFavoritesAndCovers() throws Exception {
        JSONObject lib=library();byte[] cover={1,2,3,4};String name=BackupCodec.hash(new ByteArrayInputStream(cover))+".png";Files.write(new File(root,name).toPath(),cover);lib.getJSONArray("tracks").getJSONObject(0).put("cover",name);lib.getJSONArray("playlists").getJSONObject(0).put("cover",name);
        ByteArrayOutputStream out=new ByteArrayOutputStream();BackupCodec.write(lib,root,out);JSONObject restored=BackupCodec.read(new ByteArrayInputStream(out.toByteArray()),new File(root,"stage"));assertEquals(BackupCodec.validate(lib).toString(),restored.toString());assertArrayEquals(cover,Files.readAllBytes(new File(root,"stage/"+name).toPath()));
    }
    @Test public void legacyPlaylistsReceiveSafeDefaults() throws Exception {JSONObject lib=library();JSONObject p=lib.getJSONArray("playlists").getJSONObject(0);p.remove("sort");p.remove("trackAddedAt");JSONObject actual=BackupCodec.validate(lib).getJSONArray("playlists").getJSONObject(0);assertEquals("manual",actual.getString("sort"));assertEquals(0,actual.getJSONObject("trackAddedAt").getLong(a));assertEquals(b,actual.getJSONArray("trackIds").getString(0));}
    @Test public void folderOnlyCoverSurvivesExportRestoreAndLegacyFoldersStillLoad() throws Exception {
        JSONObject lib=library();assertTrue(BackupCodec.validate(lib).getJSONArray("folders").getJSONObject(0).isNull("cover"));
        byte[] bytes={7,8,9};String name=BackupCodec.hash(new ByteArrayInputStream(bytes))+".png";
        Files.write(new File(root,name).toPath(),bytes);lib.getJSONArray("folders").getJSONObject(0).put("cover",name);
        ByteArrayOutputStream out=new ByteArrayOutputStream();BackupCodec.write(lib,root,out);
        File stage=new File(root,"folder-stage");JSONObject restored=BackupCodec.read(new ByteArrayInputStream(out.toByteArray()),stage);
        assertEquals(name,restored.getJSONArray("folders").getJSONObject(0).getString("cover"));
        assertArrayEquals(bytes,Files.readAllBytes(new File(stage,name).toPath()));
        assertEquals(Set.of(name),BackupCodec.covers(restored));
    }
    @Test public void rejectsUnsafeOrMissingFolderCovers() throws Exception {
        JSONObject lib=library();lib.getJSONArray("folders").getJSONObject(0).put("cover","../escape.png");
        assertThrows(Exception.class,()->BackupCodec.validate(lib));
        lib.getJSONArray("folders").getJSONObject(0).put("cover",a+".png");
        byte[] missing=zip(Map.of("manifest.json",manifest(lib)));
        assertThrows(Exception.class,()->BackupCodec.read(new ByteArrayInputStream(missing),new File(root,"folder-missing")));
    }
    @Test public void rejectsDuplicateTracksUnknownReferencesAndMissingFavorites() throws Exception {
        JSONObject lib=library();lib.getJSONArray("tracks").put(track(a));assertThrows(Exception.class,()->BackupCodec.validate(lib));
        JSONObject bad=library();bad.getJSONArray("playlists").getJSONObject(0).getJSONArray("trackIds").put("c".repeat(64));assertThrows(Exception.class,()->BackupCodec.validate(bad));
        JSONObject noFav=library();noFav.put("playlists",new JSONArray());assertThrows(Exception.class,()->BackupCodec.validate(noFav));
    }
    byte[] zip(Map<String,byte[]> entries) throws Exception {ByteArrayOutputStream out=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(out)){for(var e:entries.entrySet()){zip.putNextEntry(new ZipEntry(e.getKey()));zip.write(e.getValue());zip.closeEntry();}}return out.toByteArray();}
    byte[] manifest(JSONObject lib) throws Exception {return new JSONObject().put("format","peach-music-backup").put("version",1).put("fingerprint","sha256-file").put("library",lib).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);}
    @Test public void rejectsTraversalAndUnexpectedFiles() throws Exception {for(String path:List.of("../escape","artwork/../../escape","music/song.mp3")){byte[] zip=zip(Map.of("manifest.json",manifest(library()),path,new byte[]{1}));assertThrows(Exception.class,()->BackupCodec.read(new ByteArrayInputStream(zip),new File(root,"stage")));}assertFalse(new File(root,"escape").exists());}
    @Test public void rejectsMissingOrTamperedArtwork() throws Exception {JSONObject lib=library();lib.getJSONArray("tracks").getJSONObject(0).put("cover",a+".png");byte[] missing=zip(Map.of("manifest.json",manifest(lib)));assertThrows(Exception.class,()->BackupCodec.read(new ByteArrayInputStream(missing),new File(root,"missing")));byte[] tampered=zip(Map.of("manifest.json",manifest(lib),"artwork/"+a+".png",new byte[]{1}));assertThrows(Exception.class,()->BackupCodec.read(new ByteArrayInputStream(tampered),new File(root,"tampered")));}
    @Test public void limitsStreamingBeforeExcessiveAllocation() throws Exception {assertThrows(IOException.class,()->BackupCodec.copy(new ByteArrayInputStream(new byte[100]),new ByteArrayOutputStream(),99));}
    @Test public void desktopFixtureRoundTrip() throws Exception {
        String fixture=System.getProperty("peach.fixture");if(fixture==null)return;File source=new File(fixture);JSONObject lib;File stage=new File(root,"desktop");try(InputStream in=new FileInputStream(source)){lib=BackupCodec.read(in,stage);}assertEquals("Desktop edited title",lib.getJSONArray("tracks").getJSONObject(0).getString("title"));assertEquals("artist",lib.getJSONArray("playlists").getJSONObject(0).getString("sort"));try(OutputStream out=new FileOutputStream(new File(root,"android-roundtrip.peachbackup"))){BackupCodec.write(lib,stage,out);}
    }
    @Test public void windowsFolderCoverFixtureRoundTrip() throws Exception {
        String fixture=System.getProperty("peach.fixture");org.junit.Assume.assumeNotNull(fixture);
        File source=new File(new File(fixture).getParentFile(),"desktop-030-roundtrip.peachbackup");org.junit.Assume.assumeTrue(source.isFile());
        File stage=new File(root,"windows-folder-cover");JSONObject lib;
        try(InputStream in=new FileInputStream(source)){lib=BackupCodec.read(in,stage);}
        assertEquals("Evening",lib.getJSONArray("folders").getJSONObject(0).getString("name"));
        assertFalse(lib.getJSONArray("folders").getJSONObject(1).isNull("cover"));
        assertEquals("Mobile mix",lib.getJSONArray("playlists").getJSONObject(0).getString("name"));
        try(OutputStream out=new FileOutputStream(new File(root,"android-030-roundtrip.peachbackup"))){BackupCodec.write(lib,stage,out);}
    }
}
