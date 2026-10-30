package app.peach.music;

import android.app.Dialog;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.recyclerview.widget.*;
import org.json.JSONObject;
import java.io.File;
import java.util.*;

/** Edits the live player queue by position, so repeated copies of a track remain distinct. */
@UnstableApi
final class QueueDialog extends Dialog {
    final MainActivity activity;
    final MediaController player;
    final Store store;
    final List<MediaItem> items=new ArrayList<>();
    final List<Integer> indices=new ArrayList<>();
    ArrayList<String> sourceIds=new ArrayList<>();
    boolean shuffled;int pendingMoves;
    final QueueAdapter adapter=new QueueAdapter();
    final RecyclerView list;
    final TextView empty;
    final ItemTouchHelper drag;
    boolean dragging;
    final Player.Listener listener=new Player.Listener(){
        @Override public void onEvents(Player p,Player.Events events){
            if(!dragging&&pendingMoves==0&&(events.contains(Player.EVENT_TIMELINE_CHANGED)||events.contains(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)))refresh();else updateIndicators();
        }
    };

    QueueDialog(MainActivity activity,MediaController player,Store store) {
        super(activity);this.activity=activity;this.player=player;this.store=store;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel=Ui.column(activity);Ui.padding(panel,12,8);
        panel.setBackground(Ui.background(Ui.CARD,20,activity));
        LinearLayout header=Ui.row(activity);
        TextView title=Ui.title(activity,"Playback queue",21);
        Ui.padding(title,8,0);header.addView(title,new LinearLayout.LayoutParams(0,dp(56),1));
        header.addView(Ui.icon(activity,"close","Close queue",this::dismiss));panel.addView(header);
        list=new RecyclerView(activity);list.setLayoutManager(new LinearLayoutManager(activity));
        list.setAdapter(adapter);list.setClipToPadding(false);list.setPadding(0,0,0,dp(8));
        panel.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        empty=Ui.text(activity,"The queue is empty",16,Ui.MUTED);empty.setGravity(Gravity.CENTER);
        panel.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(panel);
        drag=new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP|ItemTouchHelper.DOWN,0){
            @Override public boolean isLongPressDragEnabled(){return false;}
            @Override public boolean onMove(RecyclerView rv,RecyclerView.ViewHolder from,RecyclerView.ViewHolder to){
                int a=from.getBindingAdapterPosition(),b=to.getBindingAdapterPosition();
                return move(a,b);
            }
            @Override public void onSwiped(RecyclerView.ViewHolder h,int direction){}
            @Override public void onSelectedChanged(RecyclerView.ViewHolder holder,int state){
                if(state==ItemTouchHelper.ACTION_STATE_DRAG)dragging=true;
                super.onSelectedChanged(holder,state);
                if(holder!=null){holder.itemView.setBackground(Ui.background(Ui.RAISED,12,activity));holder.itemView.setElevation(dp(8));}
            }
            @Override public void clearView(RecyclerView rv,RecyclerView.ViewHolder holder){
                super.clearView(rv,holder);holder.itemView.setElevation(0);holder.itemView.setBackgroundColor(Color.TRANSPARENT);
                dragging=false;if(pendingMoves==0)list.post(QueueDialog.this::refresh);
            }
        });
        drag.attachToRecyclerView(list);
        setOnDismissListener(d->{player.removeListener(listener);drag.attachToRecyclerView(null);});
    }
    int dp(float value){return Ui.dp(activity,value);}
    @Override public void show(){
        super.show();Window window=getWindow();
        if(window!=null){window.setBackgroundDrawableResource(android.R.color.transparent);window.setLayout(Math.min(activity.root.getWidth()-dp(24),dp(600)),Math.max(dp(240),(int)(activity.root.getHeight()*.78f)));}
        player.addListener(listener);refresh();
        int current=indices.indexOf(player.getCurrentMediaItemIndex());if(current>=0)list.scrollToPosition(current);
    }
    void refresh(){
        if(!isShowing()||pendingMoves>0)return;
        indices.clear();indices.addAll(QueueOrder.indices(player));shuffled=player.getShuffleModeEnabled();sourceIds=QueueOrder.ids(player);
        items.clear();for(int index:indices)items.add(player.getMediaItemAt(index));
        adapter.notifyDataSetChanged();empty.setVisibility(items.isEmpty()?View.VISIBLE:View.GONE);list.setVisibility(items.isEmpty()?View.GONE:View.VISIBLE);
    }
    int playerIndex(int row){return row>=0&&row<indices.size()?indices.get(row):C.INDEX_UNSET;}
    boolean move(int from,int to){
        if(from<0||to<0||from>=items.size()||to>=items.size()||from==to||shuffled!=player.getShuffleModeEnabled()||!sourceIds.equals(QueueOrder.ids(player)))return false;
        List<Integer> before=new ArrayList<>(indices);
        items.add(to,items.remove(from));adapter.notifyItemMoved(from,to);
        if(shuffled){
            indices.add(to,indices.remove(from));pendingMoves++;
            var request=player.sendCustomCommand(QueueOrder.command(QueueOrder.REORDER),QueueOrder.request(sourceIds,before,indices));
            request.addListener(()->{
                pendingMoves--;boolean ok=false;try{ok=request.get().resultCode==androidx.media3.session.SessionResult.RESULT_SUCCESS;}catch(Exception ignored){}
                if(!ok)activity.toast("The queue changed. Try moving the track again.");
                if(pendingMoves==0&&!dragging)refresh();updateIndicators();
            },androidx.core.content.ContextCompat.getMainExecutor(activity));
        }else{
            // Native moves preserve the current occurrence and position. Row indices remain sequential.
            sourceIds.add(to,sourceIds.remove(from));player.moveMediaItem(from,to);
        }
        list.post(this::updateIndicators);return true;
    }
    void updateIndicators(){
        if(!isShowing())return;
        for(int i=0;i<list.getChildCount();i++){Holder h=(Holder)list.getChildViewHolder(list.getChildAt(i));updateIndicator(h,h.getBindingAdapterPosition());}
    }
    void updateIndicator(Holder holder,int position){
        boolean current=position>=0&&playerIndex(position)==player.getCurrentMediaItemIndex(),playing=player.isPlaying();
        holder.title.setTextColor(current?Ui.PEACH:Ui.TEXT);holder.cover.playback(current,playing);
        holder.cover.setContentDescription((current?(playing?"Playing: ":"Paused: "):"Play ")+holder.title.getText());
    }
    final class Holder extends RecyclerView.ViewHolder {
        final Ui.Cover cover;
        final TextView title,artist;
        final Ui.Icon remove,handle;
        Holder(){
            super(Ui.row(activity));LinearLayout row=(LinearLayout)itemView;
            row.setLayoutParams(new RecyclerView.LayoutParams(-1,dp(76)));Ui.padding(row,4,6);
            cover=new Ui.Cover(activity);row.addView(cover,new LinearLayout.LayoutParams(dp(48),dp(48)));
            LinearLayout labels=Ui.column(activity);Ui.padding(labels,10,0);
            title=Ui.line(activity,"",15,Ui.TEXT);artist=Ui.line(activity,"",12,Ui.MUTED);
            labels.addView(title);labels.addView(artist);row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
            remove=Ui.icon(activity,"close","Remove from queue",()->{});row.addView(remove,new LinearLayout.LayoutParams(dp(40),dp(48)));
            handle=Ui.icon(activity,"drag","Drag queued track",()->{});row.addView(handle,new LinearLayout.LayoutParams(dp(44),dp(48)));
            View.OnClickListener play=v->{int pos=playerIndex(getBindingAdapterPosition());if(pendingMoves>0||pos<0||pos>=player.getMediaItemCount())return;player.seekToDefaultPosition(pos);if(player.getPlaybackState()==Player.STATE_IDLE)player.prepare();player.play();activity.notificationPermission();};
            row.setOnClickListener(play);cover.setOnClickListener(play);labels.setOnClickListener(play);
            remove.setOnClickListener(v->{int pos=playerIndex(getBindingAdapterPosition());if(pendingMoves==0&&pos>=0&&pos<player.getMediaItemCount())player.removeMediaItem(pos);});
            handle.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_DOWN)drag.startDrag(this);return true;});
        }
    }
    final class QueueAdapter extends RecyclerView.Adapter<Holder> {
        @Override public int getItemCount(){return items.size();}
        @Override public Holder onCreateViewHolder(ViewGroup parent,int type){return new Holder();}
        @Override public void onBindViewHolder(Holder holder,int position){
            MediaItem item=items.get(position);JSONObject track=store.track(item.mediaId);
            String title=track==null?Objects.toString(item.mediaMetadata.title,""):track.optString("title");
            String artist=track==null?Objects.toString(item.mediaMetadata.artist,""):track.optString("artist");
            holder.title.setText(title);holder.artist.setText(artist);
            holder.cover.set(track==null||track.isNull("cover")?null:new File(store.artwork,track.optString("cover")));
            updateIndicator(holder,position);
            holder.handle.setContentDescription("Drag "+title);
            holder.remove.setContentDescription("Remove "+title+" from queue");
        }
    }
}
