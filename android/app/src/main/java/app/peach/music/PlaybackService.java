package app.peach.music;

import android.app.PendingIntent;
import android.content.*;
import android.os.*;
import androidx.annotation.Nullable;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.ShuffleOrder;
import androidx.media3.session.*;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.*;
import java.util.*;

@UnstableApi
public final class PlaybackService extends MediaSessionService {
    private ExoPlayer player;
    private MediaSession session;
    private Store store;
    private final Random shuffleRandom=new Random();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable checkpoint=new Runnable(){public void run(){
        // A deletion can finish after the Activity has gone away. Drop removed tracks here too.
        if(player!=null&&!store.busy)for(int i=player.getMediaItemCount()-1;i>=0;i--)if(store.track(player.getMediaItemAt(i).mediaId)==null)player.removeMediaItem(i);
        persist();handler.postDelayed(this,5000);
    }};
    @Override public void onCreate(){
        super.onCreate();store=Store.get(this);
        player=new ExoPlayer.Builder(this).setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true).setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_LOCAL).build();
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        session=new MediaSession.Builder(this,player).setSessionActivity(open).setCallback(new MediaSession.Callback(){
            @Override public MediaSession.ConnectionResult onConnect(MediaSession session,MediaSession.ControllerInfo controller){
                MediaSession.ConnectionResult base=MediaSession.Callback.super.onConnect(session,controller);
                if(controller.getUid()!=android.os.Process.myUid())return base;
                return new MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(base.availableSessionCommands.buildUpon().add(QueueOrder.command(QueueOrder.REORDER)).add(QueueOrder.command(QueueOrder.ENQUEUE)).build()).build();
            }
            @Override public ListenableFuture<SessionResult> onCustomCommand(MediaSession session,MediaSession.ControllerInfo controller,SessionCommand command,Bundle args){
                if(controller.getUid()!=android.os.Process.myUid())return Futures.immediateFuture(new SessionResult(SessionError.ERROR_PERMISSION_DENIED));
                if(command.customAction.equals(QueueOrder.REORDER)){
                    int[] desired=args.getIntArray("after");
                    boolean valid=player.getShuffleModeEnabled()&&QueueOrder.ids(player).equals(args.getStringArrayList("ids"))
                        &&Arrays.equals(QueueOrder.array(QueueOrder.indices(player)),args.getIntArray("before"))&&QueueOrder.permutation(desired,player.getMediaItemCount());
                    if(!valid)return Futures.immediateFuture(new SessionResult(SessionError.ERROR_BAD_VALUE));
                    player.setShuffleOrder(new ShuffleOrder.DefaultShuffleOrder(desired,System.nanoTime()));persist();
                    return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
                }
                if(command.customAction.equals(QueueOrder.ENQUEUE)){
                    MediaItem item=store.item(args.getString("id",""));if(item==null)return Futures.immediateFuture(new SessionResult(SessionError.ERROR_BAD_VALUE));
                    boolean next=args.getBoolean("next");
                    if(player.getShuffleModeEnabled()){
                        List<Integer> order=QueueOrder.indices(player);int added=player.getMediaItemCount(),current=player.getCurrentMediaItemIndex();
                        int position=next?Math.max(0,order.indexOf(current)+1):order.size();
                        player.addMediaItem(item);order.add(position,added);player.setShuffleOrder(new ShuffleOrder.DefaultShuffleOrder(QueueOrder.array(order),System.nanoTime()));
                    }else player.addMediaItem(next?Math.max(0,player.getCurrentMediaItemIndex()+1):player.getMediaItemCount(),item);
                    if(player.getPlaybackState()==Player.STATE_IDLE)player.prepare();persist();
                    return Futures.immediateFuture(new SessionResult(SessionResult.RESULT_SUCCESS));
                }
                return MediaSession.Callback.super.onCustomCommand(session,controller,command,args);
            }
        }).build();
        // Restore before registering the toggle listener: reopening must keep its saved order.
        restore();
        player.addListener(new Player.Listener(){
            @Override public void onShuffleModeEnabledChanged(boolean enabled){
                if(enabled){
                    int[] previous=QueueOrder.array(QueueOrder.indices(player,true));
                    player.setShuffleOrder(new ShuffleOrder.DefaultShuffleOrder(QueueOrder.reshuffle(previous,shuffleRandom),shuffleRandom.nextLong()));
                }
            }
            @Override public void onEvents(Player p,Player.Events events){persist();}
            @Override public void onPlayerError(PlaybackException error){
                getSharedPreferences("playback",0).edit().putString("error","This file could not be played. Check folder access, then run a manual scan.\n"+error.getErrorCodeName()).apply();
            }
        });handler.post(checkpoint);
    }
    private void restore(){
        SharedPreferences prefs=getSharedPreferences("playback",0);
        try{
            List<String> ids=Store.strings(new JSONArray(prefs.getString("queue","[]")));List<MediaItem> items=new ArrayList<>();List<Integer> retained=new ArrayList<>();String current=prefs.getString("current","");int index=0;boolean found=false;
            int originalIndex=prefs.getInt("index",ids.indexOf(current));
            for(int i=0;i<ids.size();i++){MediaItem item=store.item(ids.get(i));if(item!=null){if(i==originalIndex){index=items.size();found=true;}items.add(item);retained.add(i);}}
            JSONObject settings=store.lib.getJSONObject("settings");player.setShuffleModeEnabled(prefs.getBoolean("shuffle",settings.optBoolean("shuffle")));
            player.setRepeatMode(prefs.getInt("repeat",switch(settings.optString("repeat")){case "all"->Player.REPEAT_MODE_ALL;case "one"->Player.REPEAT_MODE_ONE;default->Player.REPEAT_MODE_OFF;}));
            if(!items.isEmpty()){
                player.setMediaItems(items,index,found?Math.max(0,prefs.getLong("position",0)):0);
                JSONArray stored=new JSONArray(prefs.getString("shuffleOrder","[]"));int[] saved=new int[stored.length()];for(int i=0;i<saved.length;i++)saved[i]=stored.optInt(i,-1);
                int[] order=QueueOrder.restore(saved,ids.size(),retained);if(order!=null)player.setShuffleOrder(new ShuffleOrder.DefaultShuffleOrder(order,System.nanoTime()));
                player.prepare();
            }
            // Restoring a stopped process never starts sound unexpectedly. A live service keeps its state.
            player.setPlayWhenReady(false);
        }catch(Exception ignored){}
    }
    private void persist(){
        if(player==null)return;
        JSONArray ids=new JSONArray();for(int i=0;i<player.getMediaItemCount();i++)ids.put(player.getMediaItemAt(i).mediaId);
        MediaItem current=player.getCurrentMediaItem();JSONArray order=new JSONArray(QueueOrder.indices(player,true));
        getSharedPreferences("playback",0).edit().putString("queue",ids.toString()).putString("shuffleOrder",order.toString()).putString("current",current==null?"":current.mediaId).putInt("index",player.getCurrentMediaItemIndex()).putLong("position",Math.max(0,player.getCurrentPosition())).putBoolean("shuffle",player.getShuffleModeEnabled()).putInt("repeat",player.getRepeatMode()).apply();
    }
    @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo controllerInfo){return session;}
    @Override public void onTaskRemoved(@Nullable Intent rootIntent){
        persist();
        // Recents removes the Activity's task, not this foreground playback service.
        if(player!=null&&player.getPlayWhenReady()&&player.getMediaItemCount()>0&&player.getPlaybackState()!=Player.STATE_ENDED)return;
        stopSelf();
    }
    @Override public void onDestroy(){handler.removeCallbacksAndMessages(null);persist();if(session!=null)session.release();if(player!=null){player.release();player=null;}super.onDestroy();}
}
