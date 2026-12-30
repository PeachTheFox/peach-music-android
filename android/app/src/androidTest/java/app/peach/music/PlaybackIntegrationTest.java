package app.peach.music;

import android.content.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.*;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Runs only against an emulator/test installation; creates synthetic local audio. */
@UnstableApi @RunWith(AndroidJUnit4.class)
public class PlaybackIntegrationTest {
    Context context;Store store;MediaController controller;MainActivity activity;
    void main(Runnable work){InstrumentationRegistry.getInstrumentation().runOnMainSync(work);}
    long position(){AtomicLong v=new AtomicLong();main(()->v.set(controller.getCurrentPosition()));return v.get();}
    @Before public void setup() throws Exception {
        context=InstrumentationRegistry.getInstrumentation().getTargetContext();store=Store.get(context);
        File audio=new File(context.getFilesDir(),"integration-tone.wav");
        try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(audio)))){int bytes=44100*2*60;out.writeBytes("RIFF");le32(out,bytes+36);out.writeBytes("WAVEfmt ");le32(out,16);le16(out,1);le16(out,1);le32(out,44100);le32(out,88200);le16(out,2);le16(out,16);out.writeBytes("data");le32(out,bytes);for(int i=0;i<bytes/2;i++)le16(out,0);}
        String hash;try(InputStream in=new FileInputStream(audio)){hash=BackupCodec.hash(in);}
        JSONObject lib=BackupCodec.fresh();lib.getJSONArray("tracks").put(new JSONObject().put("id",hash).put("title","Playback test").put("artist","Peach tests").put("album","Test album").put("filename",audio.getName()).put("duration",60).put("addedAt",1).put("cover",JSONObject.NULL));store.lib=lib;store.local.getJSONObject("files").put(Uri.fromFile(audio).toString(),new JSONObject().put("id",hash).put("available",true));store.save();
        // Android 15+ requires the initial user playback action to originate in a foreground app.
        activity=(MainActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        AtomicReference<ListenableFuture<MediaController>> future=new AtomicReference<>();main(()->future.set(new MediaController.Builder(context,new SessionToken(context,new ComponentName(context,PlaybackService.class))).buildAsync()));controller=future.get().get(15,TimeUnit.SECONDS);
        main(()->{controller.setShuffleModeEnabled(false);controller.setRepeatMode(Player.REPEAT_MODE_OFF);controller.setMediaItem(store.item(hash));controller.prepare();controller.play();});
        long deadline=System.currentTimeMillis()+10000;while(position()<100&&System.currentTimeMillis()<deadline)Thread.sleep(100);assertTrue("Audio clock should advance",position()>0);
    }
    void le16(DataOutputStream o,int n)throws Exception{o.writeByte(n);o.writeByte(n>>>8);}void le32(DataOutputStream o,int n)throws Exception{le16(o,n);le16(o,n>>>16);}
    @After public void clean(){main(()->{if(controller!=null){controller.pause();controller.release();}if(activity!=null)activity.finish();});}
    @Test public void playlistSearchStartsFullPlaylistAtChosenTrack() throws Exception {
        JSONObject selected=store.lib.getJSONArray("tracks").getJSONObject(0);
        String chosen=selected.getString("id");
        JSONObject favorites=store.playlist("favorites");
        String before="a".repeat(64), after="b".repeat(64);
        for(String id:List.of(before,after)){
            JSONObject track=new JSONObject(selected.toString()).put("id",id).put("title",id);
            store.lib.getJSONArray("tracks").put(track);
            String location=Uri.parse(store.uri(chosen)).buildUpon().appendQueryParameter("test",id).build().toString();
            store.local.getJSONObject("files").put(location,new JSONObject().put("id",id).put("available",true));
        }
        List<String> expected=List.of(before,chosen,after);
        favorites.put("trackIds",new JSONArray(expected)).put("sort","manual");
        store.save();
        main(()->{
            activity.tab="Playlists";
            activity.playlistId="favorites";
            activity.search.setText("Playback test");
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        main(()->{
            assertEquals(1,activity.list.getAdapter().getItemCount());
            activity.list.findViewHolderForAdapterPosition(0).itemView.performClick();
        });
        AtomicBoolean correct=new AtomicBoolean();
        for(int i=0;i<50&&!correct.get();i++){
            main(()->correct.set(expected.equals(QueueOrder.ids(controller))
                && controller.getCurrentMediaItemIndex()==1));
            if(!correct.get())Thread.sleep(100);
        }
        assertTrue("The full playlist should start at the matching track",correct.get());
    }
    @Test public void seekPauseQueueAndServiceOutliveActivity() throws Exception {
        main(()->{controller.seekTo(10000);controller.setShuffleModeEnabled(true);controller.setRepeatMode(Player.REPEAT_MODE_ALL);});Thread.sleep(500);assertTrue(position()>=10000);
        context.startActivity(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));Thread.sleep(1200);
        // Removing the UI with back/home does not own the media player's lifecycle.
        InstrumentationRegistry.getInstrumentation().getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
        long before=position();Thread.sleep(1500);assertTrue("Background service should keep playing",position()>before+700);
        main(()->controller.pause());Thread.sleep(200);long paused=position();Thread.sleep(500);assertTrue(Math.abs(position()-paused)<100);
        assertEquals("Playback queue should be checkpointed",1,new JSONArray(context.getSharedPreferences("playback",0).getString("queue","[]")).length());assertTrue(context.getSharedPreferences("playback",0).getLong("position",0)>=10000);
    }
    @Test public void movingDuplicateQueueItemsPreservesCurrentPosition() throws Exception {
        main(()->{
            MediaItem item=controller.getCurrentMediaItem();controller.pause();controller.setMediaItems(List.of(item,item,item),1,12345);
            controller.moveMediaItem(1,0);
            assertEquals(3,controller.getMediaItemCount());assertEquals(0,controller.getCurrentMediaItemIndex());
        });
        Thread.sleep(500);assertEquals(12345,position());
        main(()->{controller.moveMediaItem(2,0);assertEquals(1,controller.getCurrentMediaItemIndex());});
        Thread.sleep(500);assertEquals(12345,position());
        assertEquals(1,context.getSharedPreferences("playback",0).getInt("index",-1));
    }
    int[] bounds(android.view.View view){int[] xy=new int[2];view.getLocationInWindow(xy);return new int[]{xy[0],xy[1],view.getWidth(),view.getHeight()};}
    @Test public void playerGeometryStaysFixedForLongAndEmptyMetadata() throws Exception {
        main(()->{controller.pause();activity.openFull();});Thread.sleep(700);
        AtomicReference<int[]> cover=new AtomicReference<>(),seek=new AtomicReference<>(),controls=new AtomicReference<>(),title=new AtomicReference<>();
        main(()->{cover.set(bounds(activity.fullCover));seek.set(bounds(activity.seek));controls.set(bounds(activity.fullPlay));title.set(bounds(activity.fullTitle));});
        for(String text:List.of("A very long title 日本語 ★ ".repeat(30),"Short","")){
            main(()->{try{JSONObject track=store.track(controller.getCurrentMediaItem().mediaId);track.put("title",text).put("artist",text).put("album",text);activity.updatePlayer();}catch(Exception e){throw new RuntimeException(e);}});
            Thread.sleep(600);
            main(()->{assertArrayEquals(cover.get(),bounds(activity.fullCover));assertArrayEquals(seek.get(),bounds(activity.seek));assertArrayEquals(controls.get(),bounds(activity.fullPlay));assertArrayEquals(title.get(),bounds(activity.fullTitle));assertEquals(3,activity.fullTitle.getMaxLines());});
        }
        main(activity::closeFull);
    }
    void screenshot(String name)throws Exception{
        android.graphics.Bitmap image=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(image);
        try(OutputStream out=new FileOutputStream(new File(context.getExternalFilesDir(null),name+".png"))){image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}image.recycle();
    }
    @Test public void indicatorsFollowPlaybackAndOnlyCurrentQueueOccurrence() throws Exception {
        main(()->{activity.switchTab("Tracks");MediaItem item=controller.getCurrentMediaItem();controller.setMediaItems(List.of(item,item,item),1,1000);controller.prepare();controller.play();});Thread.sleep(800);
        main(()->{
            activity.updatePlayer();MainActivity.TrackHolder row=(MainActivity.TrackHolder)activity.list.findViewHolderForAdapterPosition(0);
            assertTrue(row.cover.current);assertTrue(row.cover.playing);assertNotNull(row.cover.equalizer);activity.queue();
        });Thread.sleep(400);
        main(()->{
            QueueDialog dialog=activity.queueDialog;
            for(int i=0;i<3;i++){QueueDialog.Holder h=(QueueDialog.Holder)dialog.list.findViewHolderForAdapterPosition(i);assertNotNull(h);assertEquals(i==1,h.cover.current);}
            controller.moveMediaItem(1,0);
        });Thread.sleep(400);
        main(()->{
            QueueDialog dialog=activity.queueDialog;QueueDialog.Holder h=(QueueDialog.Holder)dialog.list.findViewHolderForAdapterPosition(0);assertTrue(h.cover.current);assertNotNull(h.cover.equalizer);
        });screenshot("030-playing-queue");
        main(()->controller.pause());Thread.sleep(400);
        main(()->{QueueDialog.Holder h=(QueueDialog.Holder)activity.queueDialog.list.findViewHolderForAdapterPosition(0);assertTrue(h.cover.current);assertFalse(h.cover.playing);assertNull(h.cover.equalizer);activity.queueDialog.dismiss();});
        main(()->{activity.updatePlayer();MainActivity.TrackHolder row=(MainActivity.TrackHolder)activity.list.findViewHolderForAdapterPosition(0);assertTrue(row.cover.current);assertNull(row.cover.equalizer);controller.play();});Thread.sleep(400);screenshot("030-playing-tracks");
    }
    @Test public void playlistChecklistShowsExistingMembershipAndTogglesWithoutClosing() throws Exception {
        String id=store.lib.getJSONArray("tracks").getJSONObject(0).getString("id");
        android.graphics.Bitmap art=android.graphics.Bitmap.createBitmap(48,48,android.graphics.Bitmap.Config.ARGB_8888);art.eraseColor(Ui.PEACH);ByteArrayOutputStream bytes=new ByteArrayOutputStream();art.compress(android.graphics.Bitmap.CompressFormat.PNG,100,bytes);art.recycle();String cover=store.storeCover(bytes.toByteArray());
        store.change(()->{store.lib.getJSONArray("playlists").put(new JSONObject().put("id","evening").put("name","Evening").put("cover",cover).put("folderId",JSONObject.NULL).put("trackIds",new JSONArray()).put("trackAddedAt",new JSONObject()).put("sort","manual"));store.addToPlaylist("favorites",List.of(id));});
        main(()->activity.addTrackToPlaylist(id));Thread.sleep(300);
        main(()->{
            android.widget.ListView rows=activity.membershipDialog.getListView();Ui.CheckRow favorite=(Ui.CheckRow)rows.getChildAt(0),evening=(Ui.CheckRow)rows.getChildAt(1);
            assertTrue(favorite.isChecked());assertTrue(((Ui.Cover)favorite.getChildAt(0)).checked);assertFalse(evening.isChecked());
            rows.performItemClick(favorite,0,0);assertFalse(store.liked(id));assertTrue(activity.membershipDialog.isShowing());
            rows.performItemClick(evening,1,1);assertTrue(Store.strings(store.playlist("evening").optJSONArray("trackIds")).contains(id));
        });Thread.sleep(300);screenshot("030-playlist-checklist");
        main(()->{android.widget.ListView rows=activity.membershipDialog.getListView();Ui.CheckRow evening=(Ui.CheckRow)rows.getChildAt(1);assertTrue(evening.isChecked());assertTrue(((Ui.Cover)evening.getChildAt(0)).checked);activity.membershipDialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();activity.addTrackToPlaylist(id);});Thread.sleep(200);
        main(()->{assertTrue(((Ui.CheckRow)activity.membershipDialog.getListView().getChildAt(1)).isChecked());activity.membershipDialog.dismiss();});
        assertEquals(List.of(id),Store.strings(Store.find(store.read("library.json").getJSONArray("playlists"),"evening").getJSONArray("trackIds")));
    }
    @Test public void rapidTabAndTrackChangesSettleWithoutMovingPlayerControls() throws Exception {
        main(()->{activity.switchTab("Playlists");activity.switchTab("Folders");activity.switchTab("Tracks");});Thread.sleep(400);
        main(()->{assertEquals(1,activity.body.getAlpha(),.001);assertEquals(0,activity.body.getTranslationX(),.001);activity.openFull();});Thread.sleep(400);
        AtomicReference<int[]> seekBounds=new AtomicReference<>(),controlBounds=new AtomicReference<>();
        main(()->{
            try{
                seekBounds.set(bounds(activity.seek));controlBounds.set(bounds(activity.fullPlay));String old=activity.current(),next="a".repeat(64);
                JSONObject track=new JSONObject(store.track(old).toString());track.put("id",next).put("title","Next track");store.lib.getJSONArray("tracks").put(track);
                MediaItem item=controller.getCurrentMediaItem().buildUpon().setMediaId(next).build();controller.setMediaItem(item);controller.prepare();controller.play();
            }catch(Exception e){throw new RuntimeException(e);}
        });Thread.sleep(450);
        main(()->{activity.updatePlayer();assertEquals("Next track",activity.fullTitle.getText().toString());assertEquals(1,activity.fullCover.getAlpha(),.001);assertEquals(0,activity.fullCover.getTranslationX(),.001);assertArrayEquals(seekBounds.get(),bounds(activity.seek));assertArrayEquals(controlBounds.get(),bounds(activity.fullPlay));});screenshot("030-full-player");main(activity::closeFull);
    }
    List<Integer> order(){AtomicReference<List<Integer>> value=new AtomicReference<>();main(()->value.set(QueueOrder.indices(controller)));return value.get();}
    int command(String action,android.os.Bundle args)throws Exception{
        AtomicReference<ListenableFuture<SessionResult>> result=new AtomicReference<>();main(()->result.set(controller.sendCustomCommand(QueueOrder.command(action),args)));return result.get().get(5,TimeUnit.SECONDS).resultCode;
    }
    void shuffleFixture()throws Exception{
        String original=store.lib.getJSONArray("tracks").getJSONObject(0).getString("id");String location=store.uri(original);List<MediaItem> items=new ArrayList<>();
        for(int i=1;i<=4;i++){
            String id=String.format(java.util.Locale.ROOT,"%064x",i);JSONObject track=new JSONObject(store.track(original).toString());track.put("id",id).put("title","Queue track "+i);store.lib.getJSONArray("tracks").put(track);
            String uri=Uri.parse(location).buildUpon().appendQueryParameter("fixture",String.valueOf(i)).build().toString();store.local.getJSONObject("files").put(uri,new JSONObject().put("id",id).put("available",true));items.add(store.item(id));
        }store.save();List<MediaItem> queue=List.of(items.get(0),items.get(1),items.get(0),items.get(2),items.get(3));
        main(()->{controller.pause();controller.setMediaItems(queue,2,12345);controller.prepare();controller.setShuffleModeEnabled(true);});Thread.sleep(350);
        AtomicReference<android.os.Bundle> request=new AtomicReference<>();main(()->request.set(QueueOrder.request(QueueOrder.ids(controller),QueueOrder.indices(controller),List.of(3,1,2,4,0))));
        assertEquals(SessionResult.RESULT_SUCCESS,command(QueueOrder.REORDER,request.get()));Thread.sleep(250);assertEquals(List.of(3,1,2,4,0),order());
        main(()->activity.queue());Thread.sleep(300);
    }
    @Test public void shuffledQueueMatchesActualNextAndTracksModeChanges()throws Exception{
        shuffleFixture();
        for(int repeat:List.of(Player.REPEAT_MODE_OFF,Player.REPEAT_MODE_ONE,Player.REPEAT_MODE_ALL)){
            main(()->{controller.setRepeatMode(repeat);assertEquals(List.of(3,1,2,4,0),activity.queueDialog.indices);assertEquals(5,activity.queueDialog.items.size());});
        }
        main(()->controller.setRepeatMode(Player.REPEAT_MODE_OFF));
        for(int expected:List.of(4,0)){main(controller::seekToNextMediaItem);Thread.sleep(200);main(()->{assertEquals(expected,controller.getCurrentMediaItemIndex());assertEquals(expected,activity.queueDialog.playerIndex(activity.queueDialog.indices.indexOf(expected)));});}
        main(()->controller.setShuffleModeEnabled(false));Thread.sleep(200);main(()->assertEquals(List.of(0,1,2,3,4),activity.queueDialog.indices));
        main(()->controller.setShuffleModeEnabled(true));Thread.sleep(200);main(()->{assertNotEquals(List.of(3,1,2,4,0),activity.queueDialog.indices);assertEquals(QueueOrder.indices(controller),activity.queueDialog.indices);});screenshot("050-shuffled-queue");
    }
    @Test public void eachShuffleEnableFromCompactFullAndControllerRefreshesOrderWithoutSeeking()throws Exception{
        shuffleFixture();List<Integer> previous=order();
        for(int source=0;source<3;source++){
            int control=source;
            main(()->{if(control==0)activity.miniShuffle.performClick();else if(control==1){activity.openFull();activity.shuffle.performClick();}else controller.setShuffleModeEnabled(false);});Thread.sleep(200);
            main(()->{assertFalse(controller.getShuffleModeEnabled());assertEquals(List.of(0,1,2,3,4),activity.queueDialog.indices);});
            main(()->{if(control==0)activity.miniShuffle.performClick();else if(control==1)activity.shuffle.performClick();else controller.setShuffleModeEnabled(true);});Thread.sleep(250);
            List<Integer> fresh=order();assertNotEquals(previous,fresh);assertEquals(12345,position());
            main(()->{assertTrue(controller.getShuffleModeEnabled());assertEquals(2,controller.getCurrentMediaItemIndex());assertFalse(controller.getPlayWhenReady());assertEquals(QueueOrder.indices(controller),activity.queueDialog.indices);});
            JSONArray saved=new JSONArray(context.getSharedPreferences("playback",0).getString("shuffleOrder","[]"));List<Integer> savedOrder=new ArrayList<>();for(int i=0;i<saved.length();i++)savedOrder.add(saved.getInt(i));assertEquals(fresh,savedOrder);
            previous=fresh;if(control==1)main(activity::closeFull);
        }
        main(controller::play);Thread.sleep(300);long before=position();List<Integer> old=order();
        main(()->controller.setShuffleModeEnabled(false));Thread.sleep(150);main(()->controller.setShuffleModeEnabled(true));Thread.sleep(300);
        assertNotEquals(old,order());assertTrue(position()>before);main(()->{assertTrue(controller.getPlayWhenReady());assertEquals(2,controller.getCurrentMediaItemIndex());controller.pause();});
        int at=order().indexOf(2);if(at+1<order().size()){int expected=order().get(at+1);main(controller::seekToNextMediaItem);Thread.sleep(200);main(()->assertEquals(expected,controller.getCurrentMediaItemIndex()));}
    }
    @Test public void twoOccurrenceQueueAlternatesWithoutChangingCurrentDuplicate()throws Exception{
        main(()->{MediaItem item=controller.getCurrentMediaItem();controller.pause();controller.setMediaItems(List.of(item,item),1,12345);controller.prepare();controller.setShuffleModeEnabled(true);});Thread.sleep(250);
        for(int i=0;i<4;i++){
            List<Integer> before=order();main(()->controller.setShuffleModeEnabled(false));Thread.sleep(100);main(()->controller.setShuffleModeEnabled(true));Thread.sleep(150);
            assertNotEquals(before,order());assertEquals(12345,position());main(()->assertEquals(1,controller.getCurrentMediaItemIndex()));
        }
    }
    @Test public void shuffledRowsPlayAndRemoveTheDisplayedOccurrence()throws Exception{
        shuffleFixture();main(()->{QueueDialog.Holder row=(QueueDialog.Holder)activity.queueDialog.list.findViewHolderForAdapterPosition(1);row.itemView.performClick();});Thread.sleep(250);
        main(()->{assertEquals(1,controller.getCurrentMediaItemIndex());controller.pause();QueueDialog.Holder row=(QueueDialog.Holder)activity.queueDialog.list.findViewHolderForAdapterPosition(4);row.remove.performClick();});Thread.sleep(250);
        main(()->{assertEquals(4,controller.getMediaItemCount());assertEquals(0,controller.getCurrentMediaItemIndex());assertEquals("Queue track 2",store.track(controller.getCurrentMediaItem().mediaId).optString("title"));assertEquals(QueueOrder.indices(controller),activity.queueDialog.indices);});
    }
    @Test public void shuffledDraggingPreservesPositionAndRejectsStaleOrder()throws Exception{
        shuffleFixture();AtomicReference<android.os.Bundle> stale=new AtomicReference<>();main(()->{
            stale.set(QueueOrder.request(QueueOrder.ids(controller),QueueOrder.indices(controller),List.of(0,1,2,3,4)));assertTrue(activity.queueDialog.move(2,0));
        });Thread.sleep(300);assertEquals(List.of(2,3,1,4,0),order());assertEquals(12345,position());
        main(()->{assertEquals(2,controller.getCurrentMediaItemIndex());assertTrue(((QueueDialog.Holder)activity.queueDialog.list.findViewHolderForAdapterPosition(0)).cover.current);assertTrue(activity.queueDialog.move(4,1));assertTrue(activity.queueDialog.move(3,2));});Thread.sleep(350);
        assertEquals(List.of(2,0,1,3,4),order());assertEquals(SessionResult.RESULT_ERROR_BAD_VALUE,command(QueueOrder.REORDER,stale.get()));assertEquals(List.of(2,0,1,3,4),order());
        main(controller::seekToNextMediaItem);Thread.sleep(200);main(()->assertEquals(0,controller.getCurrentMediaItemIndex()));
    }
    @Test public void playNextAndAppendRespectShuffledOrder()throws Exception{
        shuffleFixture();String id=store.lib.getJSONArray("tracks").getJSONObject(0).getString("id");android.os.Bundle args=new android.os.Bundle();args.putString("id",id);args.putBoolean("next",true);
        assertEquals(SessionResult.RESULT_SUCCESS,command(QueueOrder.ENQUEUE,args));Thread.sleep(250);assertEquals(List.of(3,1,2,5,4,0),order());
        args.putBoolean("next",false);assertEquals(SessionResult.RESULT_SUCCESS,command(QueueOrder.ENQUEUE,args));Thread.sleep(250);assertEquals(List.of(3,1,2,5,4,0,6),order());
        main(controller::seekToNextMediaItem);Thread.sleep(200);main(()->{assertEquals(5,controller.getCurrentMediaItemIndex());assertEquals(QueueOrder.indices(controller),activity.queueDialog.indices);});
    }
    @Test public void shuffledOrderAndDuplicatePositionSurviveServiceRestart()throws Exception{
        shuffleFixture();main(()->{activity.queueDialog.dismiss();controller.release();activity.finish();});Thread.sleep(300);context.stopService(new Intent(context,PlaybackService.class));Thread.sleep(500);
        activity=(MainActivity)InstrumentationRegistry.getInstrumentation().startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        AtomicReference<ListenableFuture<MediaController>> future=new AtomicReference<>();main(()->future.set(new MediaController.Builder(context,new SessionToken(context,new ComponentName(context,PlaybackService.class))).buildAsync()));controller=future.get().get(10,TimeUnit.SECONDS);Thread.sleep(300);
        assertEquals(List.of(3,1,2,4,0),order());assertEquals(12345,position());main(()->{assertEquals(2,controller.getCurrentMediaItemIndex());assertFalse(controller.getPlayWhenReady());});
    }

}
