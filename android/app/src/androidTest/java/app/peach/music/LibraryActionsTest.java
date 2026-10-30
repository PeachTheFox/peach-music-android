package app.peach.music;

import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LibraryActionsTest {
    Store store;Context context;String id;byte[] audio={1,2,3,4,5};
    @Before public void setup() throws Exception {
        context=InstrumentationRegistry.getInstrumentation().getTargetContext();store=Store.get(context);store.lib=BackupCodec.fresh();store.local=new JSONObject("{\"sources\":[],\"files\":{}}");
        id=BackupCodec.hash(new ByteArrayInputStream(audio));
        store.lib.getJSONArray("tracks").put(track(id,"Synthetic audio"));
        store.lib.getJSONArray("playlists").put(new JSONObject("{\"id\":\"test\",\"name\":\"Test playlist\",\"folderId\":null,\"cover\":null,\"trackIds\":[],\"trackAddedAt\":{},\"sort\":\"manual\"}"));
        store.addToPlaylist("test",List.of(id));store.addToPlaylist("favorites",List.of(id));store.save();
    }
    JSONObject track(String key,String name)throws Exception{return new JSONObject().put("id",key).put("title",name).put("artist","").put("album","").put("filename","fixture.wav").put("duration",0).put("addedAt",1).put("cover",JSONObject.NULL);}
    Uri add(String name)throws Exception{
        File directory=new File(context.getFilesDir(),"deletion-fixtures");directory.mkdirs();Files.write(new File(directory,name).toPath(),audio);
        Uri uri=DocumentsContract.buildDocumentUri(context.getPackageName()+".testdocs",name);link(uri);return uri;
    }
    void link(Uri uri)throws Exception{context.grantUriPermission(context.getPackageName(),uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION|android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION);store.local.getJSONObject("files").put(uri.toString(),new JSONObject().put("id",id).put("available",true));store.save();}
    boolean exists(Uri uri)throws Exception{try(android.database.Cursor c=context.getContentResolver().query(uri,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID},null,null,null)){return c!=null&&c.moveToFirst();}}
    void unchanged(String before){assertEquals(before,store.lib.toString());assertNotNull(store.track(id));assertTrue(store.liked(id));}
    @Test public void togglesMembershipAndPersistsOrderWithoutDuplicates() throws Exception {
        String second=BackupCodec.hash(new ByteArrayInputStream(new byte[]{9}));store.lib.getJSONArray("tracks").put(track(second,"Other"));store.addToPlaylist("test",List.of(second));store.save();
        store.togglePlaylistMembership("test",id);assertEquals(List.of(second),Store.strings(store.playlist("test").getJSONArray("trackIds")));assertFalse(store.playlist("test").getJSONObject("trackAddedAt").has(id));
        store.togglePlaylistMembership("test",id);assertEquals(List.of(id,second),Store.strings(store.playlist("test").getJSONArray("trackIds")));assertTrue(store.playlist("test").getJSONObject("trackAddedAt").getLong(id)>0);
        store.togglePlaylistMembership("favorites",id);assertFalse(store.liked(id));store.togglePlaylistMembership("favorites",id);assertTrue(store.liked(id));
        JSONObject saved=store.read("library.json");assertEquals(List.of(id,second),Store.strings(Store.find(saved.getJSONArray("playlists"),"test").getJSONArray("trackIds")));
    }
    @Test public void deletesAllKnownCopiesDeduplicatesAliasesAndRemovesReferences() throws Exception {
        Uri one=add("delete-one.wav"),two=add("delete-two.wav");Uri tree=DocumentsContract.buildTreeDocumentUri(context.getPackageName()+".testdocs","root");link(DocumentsContract.buildDocumentUriUsingTree(tree,"delete-one.wav"));
        assertEquals(2,store.trackFiles(id).size());assertEquals(2,store.deleteTrack(id));assertFalse(exists(one));assertFalse(exists(two));assertNull(store.track(id));assertFalse(store.liked(id));assertEquals(0,store.playlist("test").getJSONArray("trackIds").length());assertEquals(0,store.local.getJSONObject("files").length());assertEquals(0,store.read("library.json").getJSONArray("tracks").length());
    }
    @Test public void refusesChangedBytesAtOldLocation() throws Exception {
        Uri uri=add("changed.wav");Files.write(new File(context.getFilesDir(),"deletion-fixtures/changed.wav").toPath(),new byte[]{8,8});String before=store.lib.toString();
        try{store.deleteTrack(id);fail("Changed bytes must not be deleted");}catch(IOException expected){assertTrue(expected.getMessage().contains("changed"));}assertTrue(exists(uri));unchanged(before);
    }
    @Test public void readOnlyPreflightKeepsEveryFileAndPlaylist() throws Exception {
        Uri good=add("writable.wav"),locked=add("locked.wav");String before=store.lib.toString();try{store.deleteTrack(id);fail("Read-only provider");}catch(IOException expected){assertTrue(expected.getMessage().contains("does not allow"));}assertTrue(exists(good));assertTrue(exists(locked));unchanged(before);
    }
    @Test public void expiredGrantKeepsMetadata() throws Exception {
        add("denied.wav");String before=store.lib.toString();try{store.deleteTrack(id);fail("Expired grant");}catch(IOException expected){assertTrue(expected.getMessage().contains("Choose the same music folder"));}unchanged(before);
    }
    @Test public void failedDeleteKeepsMetadata() throws Exception {
        Uri uri=add("fail-delete.wav");String before=store.lib.toString();try{store.deleteTrack(id);fail("Provider failure");}catch(IOException expected){assertTrue(expected.getMessage().contains("No files were deleted"));}assertTrue(exists(uri));unchanged(before);
    }
    @Test public void partialFailureKeepsEntriesAndRemovesDeletedCopyFromIndex() throws Exception {
        Uri first=add("partial.wav"),failed=add("fail-partial.wav");String before=store.lib.toString();try{store.deleteTrack(id);fail("Second delete should fail");}catch(IOException expected){assertTrue(expected.getMessage().contains("1 file(s) were deleted"));}assertFalse(exists(first));assertTrue(exists(failed));unchanged(before);assertFalse(store.local.getJSONObject("files").has(first.toString()));
    }
    @Test public void alreadyMissingDocumentAndUnlinkedEntryCanBeRemoved() throws Exception {
        Uri uri=DocumentsContract.buildDocumentUri(context.getPackageName()+".testdocs","missing.wav");link(uri);assertEquals(0,store.deleteTrack(id));assertNull(store.track(id));
    }
}
