package app.peach.music;

import android.content.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.*;
import static org.junit.Assert.*;

/** Uses only a newly created synthetic file in Music/Peach030DeletionFixture. */
@RunWith(AndroidJUnit4.class)
public class SystemFolderDeletionTest {
    void main(Runnable work){InstrumentationRegistry.getInstrumentation().runOnMainSync(work);}
    void click(String label)throws Exception{
        long end=System.currentTimeMillis()+8000;
        while(System.currentTimeMillis()<end){
            AccessibilityNodeInfo root=InstrumentationRegistry.getInstrumentation().getUiAutomation().getRootInActiveWindow();
            if(root!=null)for(AccessibilityNodeInfo node:root.findAccessibilityNodeInfosByText(label)){
                if(node.getText()!=null&&node.getText().toString().equalsIgnoreCase(label)){
                    AccessibilityNodeInfo target=node;while(target!=null&&!target.isClickable())target=target.getParent();
                    if(target!=null&&target.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;
                }
            }Thread.sleep(150);
        }throw new AssertionError("System picker button not found: "+label);
    }
    @Test public void selectedFolderGrantsWriteAndDeletesRealDocument()throws Exception{
        Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();Store store=Store.get(context);
        String name="Peach-delete-"+System.currentTimeMillis()+".wav";ContentValues values=new ContentValues();values.put(MediaStore.Audio.Media.DISPLAY_NAME,name);values.put(MediaStore.Audio.Media.MIME_TYPE,"audio/wav");values.put(MediaStore.Audio.Media.RELATIVE_PATH,"Music/Peach030DeletionFixture");
        Uri media=context.getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,values);assertNotNull(media);MainActivity activity=null;
        try{
            byte[] bytes={5,4,3,2,1};try(OutputStream out=context.getContentResolver().openOutputStream(media)){out.write(bytes);}
            String id=BackupCodec.hash(new ByteArrayInputStream(bytes));store.lib=BackupCodec.fresh();store.local=new JSONObject("{\"sources\":[],\"files\":{}}");store.save();
            activity=(MainActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));MainActivity target=activity;
            Uri folder=DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:Music/Peach030DeletionFixture");
            main(()->target.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(DocumentsContract.EXTRA_INITIAL_URI,folder).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION),101));
            click("Use this folder");click("Allow");click("OK");
            assertEquals(1,store.local.getJSONArray("sources").length());String tree=store.local.getJSONArray("sources").getJSONObject(0).getString("uri");
            assertTrue("Write permission must persist",context.getContentResolver().getPersistedUriPermissions().stream().anyMatch(p->p.getUri().toString().equals(tree)&&p.isWritePermission()));
            store.scan(progress->{});assertNotNull(store.track(id));store.togglePlaylistMembership("favorites",id);assertTrue(store.liked(id));
            main(()->target.removeTrack(id));click("Cancel");assertNotNull(store.track(id));assertTrue(store.liked(id));
            main(()->target.removeTrack(id));click("Delete");
            long deadline=System.currentTimeMillis()+8000;while(store.track(id)!=null&&System.currentTimeMillis()<deadline)Thread.sleep(100);
            assertNull(store.track(id));assertFalse(store.liked(id));
            store.scan(progress->{});assertNull("Deleted file must not return on scan",store.track(id));
            try(InputStream in=context.getContentResolver().openInputStream(media)){fail("The device file still exists");}catch(FileNotFoundException|SecurityException expected){}
        }finally{
            if(activity!=null){MainActivity target=activity;main(target::finish);}
            // Cleanup is scoped to the MediaStore record created by this test.
            try{context.getContentResolver().delete(media,null,null);}catch(SecurityException ignored){/* SAF deletion already removed the owned MediaStore record. */}
        }
    }
}
