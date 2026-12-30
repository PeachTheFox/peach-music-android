package app.peach.music;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.*;
import androidx.media3.session.MediaController;
import androidx.recyclerview.widget.*;
import com.google.common.util.concurrent.ListenableFuture;
import org.json.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

@UnstableApi
public final class MainActivity extends ComponentActivity {
    Store store; MediaController player; ListenableFuture<MediaController> connection;
    FrameLayout root,body;LinearLayout page,mini,tabs;RecyclerView list;EditText search;TextView heading;TextView playlistCaption;
    String tab="Tracks",playlistId=null,folderId=null,query="",coverEntity,coverId;boolean manual=false,arranging=false,full=false,seeking=false;
    Ui.Cover miniCover,fullCover;TextView miniTitle,miniArtist,fullTitle,fullArtist,fullAlbum,elapsed,total;
    Ui.Icon miniPlay,miniHeart,miniShuffle,miniRepeat,fullPlay,fullHeart,shuffle,repeat;SeekBar seek;View fullView;QueueDialog queueDialog;
    String presentedTrack;boolean presentedPlayer;View miniInfo;AlertDialog membershipDialog;
    final Handler handler=new Handler(Looper.getMainLooper()); JSONObject lastLibrary;boolean lastBusy;
    final Runnable ticker=new Runnable(){public void run(){if(isDestroyed())return;updatePlayer();if(lastLibrary!=store.lib||lastBusy!=store.busy){lastLibrary=store.lib;lastBusy=store.busy;renderContent();}handler.postDelayed(this,500);}};
    int dp(float n){return Ui.dp(this,n);} LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);store=Store.get(this);SharedPreferences p=getPreferences(0);tab=p.getString("tab","Tracks");playlistId=p.getString("playlist",null);folderId=p.getString("folder",null);query=p.getString("query","");
        if(playlistId!=null&&store.playlist(playlistId)==null)playlistId=null;
        Ui.PEACH=getPreferences(0).getInt("accent",android.graphics.Color.rgb(247,173,153));Ui.PINK=Ui.PEACH;
        build();
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){public void handleOnBackPressed(){if(full)closeFull();else if(arranging){arranging=false;renderContent();}else if(playlistId!=null){playlistId=null;manual=false;renderContent();}else if(folderId!=null){folderId=null;renderContent();}else if(!query.isEmpty()){search.setText("");}else{moveTaskToBack(true);}}});
        connection=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,PlaybackService.class))).buildAsync();
        connection.addListener(()->{try{if(isDestroyed())return;player=connection.get();player.addListener(new Player.Listener(){@Override public void onEvents(Player p,Player.Events e){updatePlayer();}});updatePlayer();}catch(Exception e){message("Playback unavailable",e.getMessage());}},androidx.core.content.ContextCompat.getMainExecutor(this));
        handler.post(ticker);if(store.startupError!=null)message("Library recovery",store.startupError);
    }
    @Override protected void onPause(){super.onPause();getPreferences(0).edit().putString("tab",tab).putString("playlist",playlistId).putString("folder",folderId).putString("query",query).apply();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(progress!=null&&progress.isShowing())progress.dismiss();if(queueDialog!=null)queueDialog.dismiss();if(connection!=null)MediaController.releaseFuture(connection);super.onDestroy();}
    void build(){
        root=new FrameLayout(this);root.setBackgroundColor(Ui.BG);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,insets.getInsets(WindowInsets.Type.ime()).bottom));}else v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;});
        page=Ui.column(this);root.addView(page,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout header=Ui.row(this);Ui.padding(header,20,6);TextView brand=Ui.title(this,"peach.",30);brand.setTextColor(Ui.PEACH);header.addView(brand,new LinearLayout.LayoutParams(0,dp(48),1));header.addView(Ui.icon(this,"settings","Settings and backups",this::settings));page.addView(header);
        tabs=Ui.row(this);Ui.padding(tabs,16,0);for(String name:List.of("Tracks","Playlists","Folders")){TextView t=Ui.button(this,name,()->switchTab(name));LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(48),1);params.setMargins(dp(3),0,dp(3),0);tabs.addView(t,params);}page.addView(tabs);
        search=new EditText(this);search.setSingleLine(true);search.setHint("Search "+tab.toLowerCase(Locale.ROOT));search.setTextColor(Ui.TEXT);search.setHintTextColor(Ui.MUTED);search.setTextSize(15);search.setBackground(Ui.background(Ui.CARD,14,this));Ui.padding(search,16,10);search.setText(query);
        LinearLayout.LayoutParams sp=lp(-1,48);sp.setMargins(dp(20),dp(14),dp(20),dp(8));page.addView(search,sp);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){query=s.toString();if(!query.isBlank()){manual=false;arranging=false;}renderContent();}public void afterTextChanged(Editable e){}});
        body=new FrameLayout(this);page.addView(body,new LinearLayout.LayoutParams(-1,0,1));buildMini();renderContent();
    }
    void switchTab(String name){
        int before=List.of("Tracks","Playlists","Folders").indexOf(tab),after=List.of("Tracks","Playlists","Folders").indexOf(name);
        tab=name;playlistId=null;folderId=null;manual=false;arranging=false;query="";search.setText("");renderContent();
        if(before!=after)Ui.enter(body,after>before?16:-16);
    }
    void renderContent(){
        if(body==null)return;body.removeAllViews();lastLibrary=store.lib;lastBusy=store.busy;
        for(int i=0;i<tabs.getChildCount();i++){TextView t=(TextView)tabs.getChildAt(i);boolean active=t.getText().toString().equals(tab);t.setTextColor(active?Ui.PEACH:Ui.MUTED);t.setBackground(Ui.background(active?Ui.RAISED:Ui.BG,12,this));}
        search.setHint(playlistId==null?"Search "+tab.toLowerCase(Locale.ROOT):"Search playlist");
        if(playlistId!=null&&store.playlist(playlistId)==null)playlistId=null;
        if(folderId!=null&&Store.find(store.lib.optJSONArray("folders"),folderId)==null)folderId=null;
        LinearLayout content=Ui.column(this);body.addView(content,new FrameLayout.LayoutParams(-1,-1));LinearLayout toolbar=Ui.row(this);Ui.padding(toolbar,16,4);content.addView(toolbar);
        if(playlistId!=null){JSONObject p=store.playlist(playlistId);toolbar.addView(Ui.icon(this,"back","Back to playlists",()->{playlistId=null;manual=false;renderContent();}));heading=Ui.line(this,p.optString("name"),20,Ui.TEXT);toolbar.addView(heading,new LinearLayout.LayoutParams(0,dp(48),1));toolbar.addView(Ui.icon(this,"plus","Add tracks",this::addTracks));Ui.Icon drag=Ui.icon(this,"drag","Toggle manual reordering",()->{if(!query.isBlank()){search.setText("");}manual=!manual;if(manual)action(()->store.playlist(playlistId).put("sort","manual"));else renderContent();});drag.active=manual;toolbar.addView(drag);toolbar.addView(Ui.icon(this,"sort","Sort playlist",this::sort));toolbar.addView(Ui.icon(this,"more","Playlist options",()->playlistMenu(store.playlist(playlistId))));}
        else {
            String title=folderId==null?tab:Objects.requireNonNull(Store.find(store.lib.optJSONArray("folders"),folderId)).optString("name");
            if(folderId!=null)toolbar.addView(Ui.icon(this,"back","Back to folders",()->{folderId=null;arranging=false;renderContent();}));
            heading=Ui.line(this,title,24,Ui.TEXT);toolbar.addView(heading,new LinearLayout.LayoutParams(0,dp(48),1));
            if(tab.equals("Tracks"))toolbar.addView(Ui.icon(this,"sort","Sort tracks",this::sort));
            else {
                String kind=tab.equals("Folders")&&folderId==null?"folders":"playlists";
                Ui.Icon reorder=Ui.icon(this,arranging?"check":"drag",arranging?"Finish reordering":"Reorder "+kind,()->{
                    if(!query.isBlank())search.setText("");arranging=!arranging;renderContent();
                });reorder.active=arranging;toolbar.addView(reorder);
                toolbar.addView(Ui.icon(this,"plus",kind.equals("folders")?"New playlist folder":"New playlist",()->{if(kind.equals("folders"))createFolder();else createPlaylist();}));
            }
        }
        list=new RecyclerView(this);list.setClipToPadding(false);list.setPadding(dp(16),0,dp(16),dp(12));content.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        if(tab.equals("Tracks")||playlistId!=null){List<JSONObject> tracks=store.tracks(playlistId,store.local.optString("trackSort","newest"),query);list.setLayoutManager(new LinearLayoutManager(this));TrackAdapter adapter=new TrackAdapter(tracks);list.setAdapter(adapter);if(manual&&playlistId!=null)attachDrag(adapter);if(tracks.isEmpty())empty(content,playlistId==null?"No tracks":"No tracks in this playlist",playlistId==null?"Choose music folders in Settings, then tap Scan now.":"Use + to add tracks.");}
        else renderCollections(content,tab.equals("Folders")&&folderId==null?"folders":"playlists");
    }
    void empty(LinearLayout content,String title,String detail){list.setVisibility(View.GONE);LinearLayout box=Ui.column(this);box.setGravity(Gravity.CENTER);Ui.padding(box,28,32);box.addView(Ui.title(this,title,20));TextView text=Ui.text(this,detail,14,Ui.MUTED);text.setGravity(Gravity.CENTER);Ui.padding(text,0,12);box.addView(text);content.addView(box,new LinearLayout.LayoutParams(-1,0,1));}
    final class TrackHolder extends RecyclerView.ViewHolder {
        String trackId;
        final LinearLayout row;final Ui.Cover cover;final TextView title,artist;final Ui.Icon heart,more,handle;
        TrackHolder(){super(Ui.row(MainActivity.this));row=(LinearLayout)itemView;row.setLayoutParams(new RecyclerView.LayoutParams(-1,dp(76)));Ui.padding(row,0,6);
            handle=Ui.icon(MainActivity.this,"drag","Drag track",()->{});row.addView(handle,lp(36,48));cover=new Ui.Cover(MainActivity.this);row.addView(cover,lp(52,52));LinearLayout labels=Ui.column(MainActivity.this);Ui.padding(labels,12,0);title=Ui.line(MainActivity.this,"",15,Ui.TEXT);artist=Ui.line(MainActivity.this,"",12,Ui.MUTED);labels.addView(title);LinearLayout.LayoutParams ap=lp(-1,-2);ap.topMargin=dp(5);labels.addView(artist,ap);row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));heart=Ui.icon(MainActivity.this,"heart","Like",()->{});more=Ui.icon(MainActivity.this,"more","Track options",()->{});row.addView(heart,lp(44,48));row.addView(more,lp(40,48));
        }
    }
    ItemTouchHelper dragHelper;
    final class TrackAdapter extends RecyclerView.Adapter<TrackHolder> {
        final List<JSONObject> data;TrackAdapter(List<JSONObject> a){data=a;setHasStableIds(true);}
        @Override public long getItemId(int pos){return Long.parseLong(data.get(pos).optString("id").substring(0,15),16);}
        public TrackHolder onCreateViewHolder(android.view.ViewGroup parent,int type){return new TrackHolder();}
        public int getItemCount(){return data.size();}
        public void onBindViewHolder(TrackHolder h,int pos){JSONObject t=data.get(pos);String id=t.optString("id");boolean available=store.uri(id)!=null;h.title.setText(t.optString("title"));h.artist.setText((available?"":"Missing file · ")+t.optString("artist",""));h.row.setAlpha(available?1:.55f);h.trackId=id;h.cover.set(coverFile(t));updateTrackIndicator(h);h.heart.state("heart",store.liked(id));h.heart.setContentDescription(store.liked(id)?"Unlike "+t.optString("title"):"Like "+t.optString("title"));h.heart.setOnClickListener(v->like(id));h.more.setOnClickListener(v->trackMenu(t));View.OnClickListener play=v->playTrackFromView(data,id);h.cover.setOnClickListener(play);h.title.setOnClickListener(play);h.artist.setOnClickListener(play);h.row.setOnClickListener(play);h.handle.setVisibility(manual?View.VISIBLE:View.GONE);h.handle.setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&dragHelper!=null)dragHelper.startDrag(h);return true;});}
    }
    void attachDrag(TrackAdapter adapter){dragHelper=new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP|ItemTouchHelper.DOWN,0){
        boolean changed=false;
        public boolean isLongPressDragEnabled(){return false;}
        public boolean onMove(RecyclerView rv,RecyclerView.ViewHolder from,RecyclerView.ViewHolder to){int a=from.getBindingAdapterPosition(),b=to.getBindingAdapterPosition();if(a<0||b<0)return false;JSONObject t=adapter.data.remove(a);adapter.data.add(b,t);adapter.notifyItemMoved(a,b);changed=true;return true;}
        public void onSwiped(RecyclerView.ViewHolder h,int direction){}
        @Override public void onSelectedChanged(RecyclerView.ViewHolder h,int state){super.onSelectedChanged(h,state);if(h!=null){h.itemView.setBackground(Ui.background(Ui.RAISED,12,MainActivity.this));h.itemView.setElevation(dp(8));}}
        @Override public void clearView(RecyclerView rv,RecyclerView.ViewHolder holder){super.clearView(rv,holder);holder.itemView.setBackgroundColor(Ui.BG);holder.itemView.setElevation(0);if(changed){changed=false;saveDragOrder(()->{JSONArray ids=new JSONArray();for(JSONObject t:adapter.data)ids.put(t.getString("id"));store.playlist(playlistId).put("trackIds",ids).put("sort","manual");});}}
    });dragHelper.attachToRecyclerView(list);}
    final class CollectionHolder extends RecyclerView.ViewHolder {
        final Ui.Cover cover;final TextView name,count;final Ui.Icon more,handle;
        CollectionHolder(){
            super(Ui.column(MainActivity.this));LinearLayout box=(LinearLayout)itemView;
            box.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));Ui.padding(box,6,8);
            cover=new Ui.Cover(MainActivity.this);
            int size=(getResources().getConfiguration().screenWidthDp-32)/Math.max(2,getResources().getConfiguration().screenWidthDp/190)-12;
            box.addView(cover,lp(-1,size));LinearLayout row=Ui.row(MainActivity.this);
            LinearLayout labels=Ui.column(MainActivity.this);labels.setGravity(Gravity.CENTER_VERTICAL);
            name=Ui.line(MainActivity.this,"",16,Ui.TEXT);count=Ui.line(MainActivity.this,"",12,Ui.MUTED);
            labels.addView(name);labels.addView(count);row.addView(labels,new LinearLayout.LayoutParams(0,dp(56),1));
            more=Ui.icon(MainActivity.this,"more","Options",()->{});row.addView(more,lp(40,48));
            handle=Ui.icon(MainActivity.this,"drag","Drag",()->{});row.addView(handle,lp(40,48));box.addView(row);
        }
    }
    final class CollectionAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        final String collection;final List<JSONObject> data;ItemTouchHelper helper;
        CollectionAdapter(String collection,List<JSONObject> data){this.collection=collection;this.data=data;}
        boolean folders(){return collection.equals("folders");}
        public int getItemCount(){return data.size()+(folders()?1:0);}
        @Override public int getItemViewType(int position){return position==data.size()?1:0;}
        public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent,int type){
            if(type==0)return new CollectionHolder();
            LinearLayout locations=Ui.column(MainActivity.this);locations.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));Ui.padding(locations,6,12);
            TextView label=Ui.text(MainActivity.this,"MUSIC LOCATIONS",12,Ui.MUTED);Ui.padding(label,0,12);locations.addView(label);
            for(JSONObject source:Store.objects(store.local.optJSONArray("sources"))){TextView text=Ui.text(MainActivity.this,source.optString("name"),14,Ui.TEXT);Ui.padding(text,0,12);locations.addView(text);}
            locations.addView(Ui.button(MainActivity.this,"Choose music folder",MainActivity.this::chooseFolder));
            LinearLayout.LayoutParams margin=lp(-1,-2);margin.topMargin=dp(8);locations.addView(Ui.button(MainActivity.this,"Scan now",MainActivity.this::scan),margin);
            return new RecyclerView.ViewHolder(locations){};
        }
        public void onBindViewHolder(RecyclerView.ViewHolder holder,int pos){
            if(!(holder instanceof CollectionHolder h))return;
            JSONObject entity=data.get(pos);String id=entity.optString("id");h.cover.folder=folders();h.cover.set(coverFile(entity));h.cover.invalidate();
            h.name.setText(entity.optString("name"));
            if(folders()){
                int count=0;for(JSONObject p:Store.objects(store.lib.optJSONArray("playlists")))if(p.optString("folderId").equals(id))count++;
                h.count.setText(count+(count==1?" playlist":" playlists"));
            }else{
                JSONObject folder=Store.find(store.lib.optJSONArray("folders"),entity.optString("folderId"));
                h.count.setText(entity.optJSONArray("trackIds").length()+" tracks"+(folder==null?"":" · "+folder.optString("name")));
            }
            h.itemView.setOnClickListener(v->{if(arranging)return;if(folders())folderId=id;else playlistId=id;manual=false;arranging=false;query="";search.setText("");renderContent();});
            h.more.setContentDescription(folders()?"Folder options":"Playlist options");
            h.more.setOnClickListener(v->{if(folders())folderMenu(entity);else playlistMenu(entity);});
            h.more.setVisibility(arranging?View.GONE:View.VISIBLE);h.handle.setVisibility(arranging?View.VISIBLE:View.GONE);
            h.handle.setContentDescription("Drag "+entity.optString("name"));
            h.handle.setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&helper!=null)helper.startDrag(h);return true;});
        }
    }
    void renderCollections(LinearLayout content,String collection){
        List<JSONObject> data=new ArrayList<>();
        for(JSONObject entity:Store.objects(store.lib.optJSONArray(collection)))
            if((collection.equals("folders")||folderId==null||entity.optString("folderId").equals(folderId))&&entity.optString("name").toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))data.add(entity);
        int columns=Math.max(2,getResources().getConfiguration().screenWidthDp/190);
        CollectionAdapter adapter=new CollectionAdapter(collection,data);GridLayoutManager grid=new GridLayoutManager(this,columns);
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup(){public int getSpanSize(int position){return adapter.getItemViewType(position)==1?columns:1;}});
        list.setLayoutManager(grid);list.setAdapter(adapter);
        if(arranging){
            adapter.helper=new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP|ItemTouchHelper.DOWN|ItemTouchHelper.LEFT|ItemTouchHelper.RIGHT,0){
                boolean changed;
                public boolean isLongPressDragEnabled(){return false;}
                @Override public int getMovementFlags(RecyclerView rv,RecyclerView.ViewHolder holder){return holder instanceof CollectionHolder?super.getMovementFlags(rv,holder):0;}
                public boolean onMove(RecyclerView rv,RecyclerView.ViewHolder from,RecyclerView.ViewHolder to){
                    int a=from.getBindingAdapterPosition(),b=to.getBindingAdapterPosition();if(a<0||b<0||a>=data.size()||b>=data.size())return false;
                    data.add(b,data.remove(a));adapter.notifyItemMoved(a,b);changed=true;return true;
                }
                public void onSwiped(RecyclerView.ViewHolder holder,int direction){}
                @Override public void onSelectedChanged(RecyclerView.ViewHolder holder,int state){super.onSelectedChanged(holder,state);if(holder!=null){holder.itemView.setBackground(Ui.background(Ui.RAISED,12,MainActivity.this));holder.itemView.setElevation(dp(8));}}
                @Override public void clearView(RecyclerView rv,RecyclerView.ViewHolder holder){
                    super.clearView(rv,holder);holder.itemView.setBackgroundColor(Ui.BG);holder.itemView.setElevation(0);
                    if(changed){changed=false;List<String> ids=new ArrayList<>();for(JSONObject entity:data)ids.add(entity.optString("id"));saveDragOrder(()->store.lib.put(collection,LibraryOrder.reorder(store.lib.getJSONArray(collection),ids)));}
                }
            });adapter.helper.attachToRecyclerView(list);
        }
        if(data.isEmpty()&&collection.equals("playlists"))empty(content,"No playlists","Create a playlist with +.");
    }

    File coverFile(JSONObject t){return t==null||t.isNull("cover")?null:new File(store.artwork,t.optString("cover"));}
    void saveDragOrder(Store.Change change){
        if(store.busy){toast("Wait for the current operation to finish.");renderContent();return;}
        try{store.change(change);lastLibrary=store.lib;}catch(Exception e){renderContent();message("Could not save order",e.getMessage());}
    }
    void action(Store.Change change){if(store.busy){toast("Wait for the current operation to finish.");return;}try{store.change(change);renderContent();updatePlayer();}catch(Exception e){message("Could not save",e.getMessage());}}
    void like(String id){if(store.busy)return;try{store.favorite(id);renderContent();updatePlayer();}catch(Exception e){message("Could not save",e.getMessage());}}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void message(String title,String body){if(!isDestroyed())new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK",null).show();}
    void menu(String title,String[] choices,Consumer<Integer> callback){new AlertDialog.Builder(this).setTitle(title).setItems(choices,(d,i)->callback.accept(i)).setNegativeButton("Cancel",null).show();}
    void iconMenu(String title,String[] choices,String[] icons,Consumer<Integer> callback){
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return choices.length;}public String getItem(int i){return choices[i];}public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                LinearLayout row=Ui.row(MainActivity.this);Ui.padding(row,12,2);
                Ui.Icon icon=new Ui.Icon(MainActivity.this,icons[i]);icon.color=Ui.MUTED;icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.addView(icon,lp(44,48));TextView label=Ui.text(MainActivity.this,choices[i],16,Ui.TEXT);
                row.addView(label,new LinearLayout.LayoutParams(0,-2,1));return row;
            }
        };
        new AlertDialog.Builder(this).setTitle(title).setAdapter(adapter,(d,i)->callback.accept(i)).setNegativeButton("Cancel",null).show();
    }
    void input(String title,String initial,Consumer<String> callback){EditText edit=new EditText(this);edit.setSingleLine(true);edit.setText(initial);edit.setSelectAllOnFocus(true);Ui.padding(edit,20,16);edit.setFilters(new InputFilter[]{new InputFilter.LengthFilter(200)});AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setView(edit).setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{String s=edit.getText().toString().trim();if(s.isEmpty()){edit.setError("Enter a name");return;}d.dismiss();callback.accept(s);}));d.show();}
    void sort(){String[] values=playlistId==null?new String[]{"newest","oldest","title","artist","album","duration"}:new String[]{"manual","newest","oldest","title","artist","album","duration"};String[] labels=playlistId==null?new String[]{"Newest first","Oldest first","Title","Artist","Album","Duration"}:new String[]{"Manual order","Newest added first","Oldest added first","Title","Artist","Album","Duration"};menu("Sort",labels,i->{manual=false;if(playlistId!=null)action(()->store.playlist(playlistId).put("sort",values[i]));else try{store.local.put("trackSort",values[i]);store.write("device.json",store.local);renderContent();}catch(Exception e){message("Could not save",e.getMessage());}});}
    void createPlaylist(){input("New playlist","",name->action(()->store.lib.getJSONArray("playlists").put(new JSONObject().put("id",UUID.randomUUID().toString()).put("name",name).put("folderId",folderId==null?JSONObject.NULL:folderId).put("cover",JSONObject.NULL).put("trackIds",new JSONArray()).put("sort","manual").put("trackAddedAt",new JSONObject()))));}
    void createFolder(){input("New playlist folder","",name->action(()->store.lib.getJSONArray("folders").put(new JSONObject().put("id",UUID.randomUUID().toString()).put("name",name).put("cover",JSONObject.NULL))));}
    void addTracks(){List<JSONObject> all=store.tracks(null,"newest","");String[] names=new String[all.size()];boolean[] checked=new boolean[all.size()];for(int i=0;i<all.size();i++)names[i]=all.get(i).optString("title")+" — "+all.get(i).optString("artist");new AlertDialog.Builder(this).setTitle("Add tracks").setMultiChoiceItems(names,checked,(d,i,on)->checked[i]=on).setPositiveButton("Add",(d,w)->{List<String> ids=new ArrayList<>();for(int i=0;i<all.size();i++)if(checked[i])ids.add(all.get(i).optString("id"));action(()->store.addToPlaylist(playlistId,ids));}).setNegativeButton("Cancel",null).show();}
    void addTrackToPlaylist(String id){
        if(store.track(id)==null)return;
        List<String> playlistIds=new ArrayList<>();for(JSONObject p:Store.objects(store.lib.optJSONArray("playlists")))playlistIds.add(p.optString("id"));
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return playlistIds.size();}public JSONObject getItem(int i){return store.playlist(playlistIds.get(i));}public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                JSONObject playlist=getItem(i);Ui.CheckRow row=new Ui.CheckRow(MainActivity.this);Ui.padding(row,20,10);
                if(playlist==null)return row;
                boolean included=Store.strings(playlist.optJSONArray("trackIds")).contains(id);row.setChecked(included);
                Ui.Cover cover=new Ui.Cover(MainActivity.this);cover.set(coverFile(playlist));cover.checked(included);cover.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(cover,lp(48,48));
                LinearLayout labels=Ui.column(MainActivity.this);Ui.padding(labels,14,0);
                labels.addView(Ui.line(MainActivity.this,playlist.optString("name"),16,Ui.TEXT));
                JSONObject folder=Store.find(store.lib.optJSONArray("folders"),playlist.optString("folderId"));
                int count=playlist.optJSONArray("trackIds").length();String detail=count+(count==1?" track":" tracks")+(folder==null?"":" · "+folder.optString("name"));
                labels.addView(Ui.line(MainActivity.this,detail,12,Ui.MUTED));row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
                row.setContentDescription(playlist.optString("name")+", "+detail+", "+(included?"in playlist":"not in playlist"));return row;
            }
        };
        membershipDialog=new AlertDialog.Builder(this).setTitle("Add/remove playlists").setAdapter(adapter,null).setPositiveButton("Done",null).create();
        membershipDialog.show();membershipDialog.getListView().setOnItemClickListener((parent,view,i,rowId)->{
            if(store.busy){toast("Wait for the current operation to finish.");return;}
            try{store.togglePlaylistMembership(playlistIds.get(i),id);adapter.notifyDataSetChanged();renderContent();updatePlayer();}
            catch(Exception e){message("Could not save",e.getMessage());}
        });
    }
    void trackMenu(JSONObject track){
        String id=track.optString("id");
        List<String> items=new ArrayList<>(List.of("Edit title, artist and album","Set cover","Remove cover","Add/remove playlists","Play next","Add to queue"));
        List<String> icons=new ArrayList<>(List.of("edit","image","imageOff","playlistAdd","next","queue"));
        if(playlistId!=null){items.add("Remove from this playlist");icons.add("close");}
        items.add("Delete from device and library");icons.add("delete");
        iconMenu(track.optString("title"),items.toArray(new String[0]),icons.toArray(new String[0]),i->{switch(i){
            case 0->editTrack(id);case 1->pickCover("track",id);
            case 2->{action(()->store.track(id).put("cover",JSONObject.NULL));refreshQueueMetadata(id);}
            case 3->addTrackToPlaylist(id);case 4->enqueue(id,true);case 5->enqueue(id,false);
            case 6->{if(playlistId!=null)action(()->store.removeFromPlaylist(playlistId,id));else removeTrack(id);}
            case 7->removeTrack(id);
        }});
    }

    void removeTrack(String id){
        JSONObject track=store.track(id);if(track==null)return;
        List<String> files=store.trackFiles(id);List<String> names=new ArrayList<>();
        for(String location:files){try{names.add(android.provider.DocumentsContract.getDocumentId(Uri.parse(location)));}catch(Exception ignored){names.add(track.optString("filename"));}}
        String detail=files.isEmpty()?"No local file is linked. Remove this missing track from your library and every playlist?":
            "Permanently delete "+(files.size()==1?"this audio file":"these "+files.size()+" known audio copies")+" from your device and remove the track from every playlist?\n\n"+String.join("\n",names)+"\n\nThis cannot be undone. Peach backups do not contain audio files.";
        new AlertDialog.Builder(this).setTitle(files.isEmpty()?"Remove missing track?":"Delete from device and library?").setMessage(track.optString("title")+"\n\n"+detail)
            .setNegativeButton("Cancel",null).setPositiveButton(files.isEmpty()?"Remove":"Delete",(d,w)->job("Deleting track…",()->store.deleteTrack(id),count->{
                if(player!=null)for(int i=player.getMediaItemCount()-1;i>=0;i--)if(id.equals(player.getMediaItemAt(i).mediaId))player.removeMediaItem(i);
                updatePlayer();toast(count==0?"Missing track removed":"Track deleted");
            },error->new AlertDialog.Builder(this).setTitle("Could not delete track").setMessage(error.getMessage())
                .setNegativeButton("Close",null).setPositiveButton("Choose music folder",(dialog,which)->chooseFolder()).show())).show();
    }
    void editTrack(String id){JSONObject t=store.track(id);LinearLayout box=Ui.column(this);Ui.padding(box,20,4);String[] keys={"title","artist","album"};EditText[] fields=new EditText[3];for(int i=0;i<3;i++){box.addView(Ui.text(this,keys[i].substring(0,1).toUpperCase(Locale.ROOT)+keys[i].substring(1),12,Ui.MUTED));EditText e=new EditText(this);e.setSingleLine(true);e.setText(t.optString(keys[i]));e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});fields[i]=e;box.addView(e);}new AlertDialog.Builder(this).setTitle("Track information").setView(box).setPositiveButton("Save",(d,w)->{action(()->{for(int i=0;i<3;i++)store.track(id).put(keys[i],fields[i].getText().toString().trim());});refreshQueueMetadata(id);}).setNegativeButton("Cancel",null).show();}
    void playlistMenu(JSONObject playlist){
        if(playlist==null)return;String id=playlist.optString("id");
        List<String> items=new ArrayList<>(List.of("Rename","Set cover","Remove cover","Move to folder"));
        List<String> icons=new ArrayList<>(List.of("edit","image","imageOff","folder"));
        if(!id.equals("favorites")){items.add("Delete playlist");icons.add("delete");}
        iconMenu(playlist.optString("name"),items.toArray(new String[0]),icons.toArray(new String[0]),i->{switch(i){
            case 0->input("Rename playlist",playlist.optString("name"),name->action(()->store.playlist(id).put("name",name)));
            case 1->pickCover("playlist",id);
            case 2->action(()->store.playlist(id).put("cover",JSONObject.NULL));
            case 3->movePlaylist(id);
            case 4->new AlertDialog.Builder(this).setTitle("Delete playlist?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->action(()->{JSONArray a=new JSONArray();for(JSONObject p:Store.objects(store.lib.getJSONArray("playlists")))if(!id.equals(p.getString("id")))a.put(p);store.lib.put("playlists",a);})).show();
        }});
    }

    void movePlaylist(String id){List<JSONObject> folders=Store.objects(store.lib.optJSONArray("folders"));List<String> names=new ArrayList<>();names.add("No folder");for(JSONObject f:folders)names.add(f.optString("name"));menu("Move to folder",names.toArray(new String[0]),i->action(()->store.playlist(id).put("folderId",i==0?JSONObject.NULL:folders.get(i-1).optString("id"))));}
    void folderMenu(JSONObject folder){
        String id=folder.optString("id");
        iconMenu(folder.optString("name"),new String[]{"Rename","Set cover","Remove cover","Delete folder"},new String[]{"edit","image","imageOff","delete"},i->{switch(i){
            case 0->input("Rename folder",folder.optString("name"),name->action(()->Store.find(store.lib.getJSONArray("folders"),id).put("name",name)));
            case 1->pickCover("folder",id);
            case 2->action(()->Store.find(store.lib.getJSONArray("folders"),id).put("cover",JSONObject.NULL));
            case 3->new AlertDialog.Builder(this).setTitle("Delete folder?").setMessage("Its playlists will stay in your library.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->action(()->{List<JSONObject> fs=Store.objects(store.lib.getJSONArray("folders"));fs.removeIf(f->f.optString("id").equals(id));store.lib.put("folders",new JSONArray(fs));for(JSONObject p:Store.objects(store.lib.getJSONArray("playlists")))if(p.optString("folderId").equals(id))p.put("folderId",JSONObject.NULL);})).show();
        }});
    }


    void buildMini(){
        mini=Ui.column(this);mini.setBackground(Ui.background(Ui.CARD,18,this));
        LinearLayout.LayoutParams mp=lp(-1,-2);mp.setMargins(dp(12),dp(4),dp(12),dp(8));page.addView(mini,mp);Ui.padding(mini,8,6);mini.setOnClickListener(v->openFull());
        LinearLayout info=Ui.row(this);miniInfo=info;info.setGravity(Gravity.CENTER_VERTICAL);
        miniCover=new Ui.Cover(this);info.addView(miniCover,lp(44,44));
        LinearLayout text=Ui.column(this);text.setGravity(Gravity.CENTER_VERTICAL);Ui.padding(text,12,0);
        miniTitle=Ui.line(this,"Select a track",14,Ui.TEXT);miniArtist=Ui.line(this,"",12,Ui.MUTED);text.addView(miniTitle);text.addView(miniArtist);
        info.addView(text,new LinearLayout.LayoutParams(0,dp(48),1));
        miniHeart=Ui.icon(this,"heart","Like current track",()->{String id=current();if(id!=null)like(id);});info.addView(miniHeart,lp(48,48));mini.addView(info,lp(-1,48));
        LinearLayout controls=Ui.row(this);controls.setGravity(Gravity.CENTER);
        miniShuffle=Ui.icon(this,"shuffle","Toggle shuffle",this::toggleShuffle);
        miniPlay=Ui.icon(this,"play","Play",this::toggle);
        miniRepeat=Ui.icon(this,"repeat","Repeat off",this::cycleRepeat);
        for(View control:List.of(miniShuffle,Ui.icon(this,"previous","Previous track",()->{if(player!=null)player.seekToPrevious();}),miniPlay,Ui.icon(this,"next","Next track",()->{if(player!=null)player.seekToNext();}),miniRepeat,Ui.icon(this,"queue","Playback queue",this::queue)))
            controls.addView(control,new LinearLayout.LayoutParams(0,dp(48),1));
        mini.addView(controls,lp(-1,48));
    }
    void toggleShuffle(){if(player!=null){player.setShuffleModeEnabled(!player.getShuffleModeEnabled());savePlaybackOptions();}}
    void cycleRepeat(){if(player!=null){player.setRepeatMode((player.getRepeatMode()+1)%3);savePlaybackOptions();}}
    void updateModes(Ui.Icon shuffleButton,Ui.Icon repeatButton){
        if(player==null)return;
        shuffleButton.state("shuffle",player.getShuffleModeEnabled());shuffleButton.setContentDescription("Shuffle: "+(player.getShuffleModeEnabled()?"on":"off"));
        repeatButton.state(player.getRepeatMode()==Player.REPEAT_MODE_ONE?"repeatOne":"repeat",player.getRepeatMode()!=Player.REPEAT_MODE_OFF);
        repeatButton.setContentDescription("Repeat: "+(player.getRepeatMode()==Player.REPEAT_MODE_ONE?"track":player.getRepeatMode()==Player.REPEAT_MODE_ALL?"queue":"off"));
    }

    String current(){return player==null||player.getCurrentMediaItem()==null?null:player.getCurrentMediaItem().mediaId;}
    void toggle(){if(player==null){toast("Player is connecting.");return;}if(player.isPlaying()||player.getPlayWhenReady())player.pause();else if(player.getMediaItemCount()>0){if(player.getPlaybackState()==Player.STATE_ENDED)player.seekToDefaultPosition();if(player.getPlaybackState()==Player.STATE_IDLE)player.prepare();player.play();notificationPermission();}else toast("Select a track to play.");}
    void notificationPermission(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!getPreferences(0).getBoolean("notificationAsked",false)){getPreferences(0).edit().putBoolean("notificationAsked",true).apply();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},9);}}
    void playTrackFromView(List<JSONObject> visibleTracks,String selected){
        List<JSONObject> queue=playlistId!=null&&!query.isBlank()?store.tracks(playlistId,"newest",""):visibleTracks;
        play(queue,selected);
    }
    void play(List<JSONObject> tracks,String selected){if(player==null){toast("Player is connecting.");return;}if(store.uri(selected)==null){message("Missing audio","Choose the folder containing this file, then tap Scan now. The playlist entry and its edits will be kept.");return;}List<MediaItem> items=new ArrayList<>();int index=0;for(JSONObject t:tracks){String id=t.optString("id");MediaItem item=store.item(id);if(item!=null){if(id.equals(selected))index=items.size();items.add(item);}}if(items.isEmpty())return;getSharedPreferences("playback",0).edit().putString("sourcePlaylist",playlistId).apply();player.setMediaItems(items,index,0);player.prepare();player.play();notificationPermission();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);search.clearFocus();}
    void enqueue(String id,boolean next){
        if(player==null)return;Bundle args=new Bundle();args.putString("id",id);args.putBoolean("next",next);
        var request=player.sendCustomCommand(QueueOrder.command(QueueOrder.ENQUEUE),args);
        request.addListener(()->{try{if(request.get().resultCode==SessionResult.RESULT_SUCCESS)toast(next?"Added next":"Added to queue");else toast("Audio file is missing or the queue is unavailable.");}catch(Exception e){toast("Could not update the queue.");}},androidx.core.content.ContextCompat.getMainExecutor(this));
    }
    void refreshQueueMetadata(String id){if(player==null)return;MediaItem item=store.item(id);if(item==null)return;for(int i=0;i<player.getMediaItemCount();i++)if(player.getMediaItemAt(i).mediaId.equals(id))player.replaceMediaItem(i,item);updatePlayer();}
    void updatePlayer(){
        if(playlistCaption!=null){String source=getSharedPreferences("playback",0).getString("sourcePlaylist",null);JSONObject p=source==null?null:store.playlist(source);playlistCaption.setText(p==null?"All tracks":p.optString("name"));}

        if(miniTitle==null)return;String id=current();boolean changed=presentedPlayer&&!Objects.equals(presentedTrack,id);presentedTrack=id;presentedPlayer=true;JSONObject t=id==null?null:store.track(id);boolean playing=player!=null&&player.getPlayWhenReady();miniTitle.setText(t==null?"Select a track":t.optString("title"));miniArtist.setText(t==null?"":t.optString("artist"));miniCover.set(coverFile(t));miniPlay.state(playing?"pause":"play",true);miniPlay.setContentDescription(playing?"Pause":"Play");miniHeart.state("heart",id!=null&&store.liked(id));updateModes(miniShuffle,miniRepeat);
        if(full&&fullTitle!=null){fullTitle.setText(t==null?"Select a track":t.optString("title"));fullArtist.setText(t==null?"":t.optString("artist"));fullAlbum.setText(t==null?"":t.optString("album"));fullCover.set(coverFile(t));fullPlay.state(playing?"pause":"play",true);fullPlay.setContentDescription(playing?"Pause":"Play");fullHeart.state("heart",id!=null&&store.liked(id));if(player!=null){updateModes(shuffle,repeat);long duration=player.getDuration();if(duration==C.TIME_UNSET)duration=0;total.setText(Ui.time(duration));if(!seeking){long pos=player.getCurrentPosition();seek.setProgress(duration>0?(int)(pos*1000/duration):0);elapsed.setText(Ui.time(pos));}}}
        if(changed){Ui.enter(miniInfo,10);if(full){Ui.enter(fullCover,12);Ui.enter(fullTitle,12);Ui.enter(fullArtist,12);Ui.enter(fullAlbum,12);}}
        updateTrackIndicators();
        String error=getSharedPreferences("playback",0).getString("error",null);if(error!=null&&!isFinishing()){getSharedPreferences("playback",0).edit().remove("error").apply();message("Playback problem",error);}
    }
    void updateTrackIndicator(TrackHolder holder){
        boolean active=holder.trackId!=null&&holder.trackId.equals(current());boolean playing=player!=null&&player.isPlaying();
        holder.cover.playback(active,playing);holder.title.setTextColor(active?Ui.PEACH:Ui.TEXT);
        holder.cover.setContentDescription((active?(playing?"Playing: ":"Paused: "):"Play ")+holder.title.getText());
    }
    void updateTrackIndicators(){
        if(list==null)return;
        for(int i=0;i<list.getChildCount();i++){RecyclerView.ViewHolder holder=list.getChildViewHolder(list.getChildAt(i));if(holder instanceof TrackHolder track)updateTrackIndicator(track);}
    }
    void openFull(){
        if(full)return;full=true;
        LinearLayout panel=Ui.column(this);panel.setBackgroundColor(Ui.BG);panel.setGravity(Gravity.CENTER_HORIZONTAL);panel.setClickable(true);fullView=panel;
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.addView(panel,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout top=Ui.row(this);Ui.padding(top,16,8);
        top.addView(Ui.icon(this,"down","Minimize player",this::closeFull));
        TextView now=Ui.text(this,"NOW PLAYING",12,Ui.MUTED);now.setGravity(Gravity.CENTER);
        LinearLayout caption=Ui.column(this);caption.setGravity(Gravity.CENTER);caption.addView(now);playlistCaption=Ui.line(this,"",14,Ui.TEXT);playlistCaption.setGravity(Gravity.CENTER);caption.addView(playlistCaption,new LinearLayout.LayoutParams(-1,dp(24)));top.addView(caption,new LinearLayout.LayoutParams(0,dp(48),1));
        top.addView(Ui.icon(this,"more","Current track options",()->{String id=current();if(id!=null&&store.track(id)!=null)trackMenu(store.track(id));}));
        panel.addView(top,lp(-1,64));swipeDown(top);
        // The metadata area has fixed text slots. Only this middle area scrolls on short screens.
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setVerticalScrollBarEnabled(false);
        panel.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout center=Ui.column(this);center.setGravity(Gravity.CENTER);Ui.padding(center,24,8);sc.addView(center);
        int width=Math.min(480,getResources().getConfiguration().screenWidthDp-48);
        Ui.Cover cover=new Ui.Cover(this);fullCover=cover;center.addView(cover,lp(width,width));swipeDown(cover);
        LinearLayout labels=Ui.column(this);Ui.padding(labels,0,16);
        fullTitle=Ui.title(this,"",25);fullTitle.setLines(3);fullTitle.setEllipsize(TextUtils.TruncateAt.END);fullTitle.setGravity(Gravity.TOP);
        if(Build.VERSION.SDK_INT>=28)fullTitle.setFallbackLineSpacing(false);
        labels.addView(fullTitle,new LinearLayout.LayoutParams(-1,fullTitle.getLineHeight()*3+dp(4)));
        fullArtist=Ui.line(this,"",17,Ui.MUTED);fullArtist.setGravity(Gravity.CENTER_VERTICAL);
        labels.addView(fullArtist,new LinearLayout.LayoutParams(-1,fullArtist.getLineHeight()+dp(8)));
        fullAlbum=Ui.line(this,"",13,Ui.MUTED);fullAlbum.setGravity(Gravity.CENTER_VERTICAL);
        labels.addView(fullAlbum,new LinearLayout.LayoutParams(-1,fullAlbum.getLineHeight()+dp(4)));
        center.addView(labels,lp(width,-2));
        sc.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            int size=Math.max(dp(144),Math.min(dp(width),b-t-labels.getMeasuredHeight()-dp(16)));
            if(cover.getLayoutParams().height!=size){cover.getLayoutParams().height=size;cover.getLayoutParams().width=size;cover.requestLayout();}
        });
        // Actions and transport are anchored below the artwork/metadata, independent of title length.
        LinearLayout bottom=Ui.column(this);bottom.setGravity(Gravity.CENTER_HORIZONTAL);Ui.padding(bottom,0,4);panel.addView(bottom,lp(width,-2));
        LinearLayout actions=Ui.row(this);actions.setGravity(Gravity.CENTER);
        fullHeart=Ui.icon(this,"heart","Like current track",()->{String id=current();if(id!=null)like(id);});
        for(View action:List.of(fullHeart,Ui.icon(this,"queue","Playback queue",this::queue),Ui.icon(this,"playlistAdd","Add/remove current track from playlists",()->{String id=current();if(id!=null)addTrackToPlaylist(id);})))
            actions.addView(action,new LinearLayout.LayoutParams(0,dp(48),1));
        bottom.addView(actions,lp(-1,48));
        seek=new SeekBar(this);seek.setMax(1000);seek.setProgressTintList(ColorStateList.valueOf(Ui.PEACH));seek.setThumbTintList(ColorStateList.valueOf(Ui.PEACH));seek.setContentDescription("Playback position");bottom.addView(seek,lp(-1,36));
        LinearLayout times=Ui.row(this);elapsed=Ui.text(this,"0:00",12,Ui.MUTED);total=Ui.text(this,"0:00",12,Ui.MUTED);
        times.addView(elapsed,new LinearLayout.LayoutParams(0,-2,1));times.addView(total);bottom.addView(times,lp(-1,-2));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){seeking=true;}public void onProgressChanged(SeekBar b,int value,boolean user){if(user&&player!=null&&player.getDuration()>0)elapsed.setText(Ui.time(player.getDuration()*value/1000));}public void onStopTrackingTouch(SeekBar b){if(player!=null&&player.getDuration()>0)player.seekTo(player.getDuration()*b.getProgress()/1000);seeking=false;}});
        LinearLayout controls=Ui.row(this);controls.setGravity(Gravity.CENTER);
        shuffle=Ui.icon(this,"shuffle","Toggle shuffle",this::toggleShuffle);controls.addView(shuffle,new LinearLayout.LayoutParams(0,dp(48),1));
        controls.addView(Ui.icon(this,"previous","Previous track",()->{if(player!=null)player.seekToPrevious();}),new LinearLayout.LayoutParams(0,dp(48),1));
        fullPlay=Ui.icon(this,"play","Play",this::toggle);fullPlay.setBackground(Ui.background(Ui.RAISED,36,this));
        LinearLayout.LayoutParams playSize=lp(72,72);playSize.setMargins(dp(8),dp(12),dp(8),dp(12));controls.addView(fullPlay,playSize);
        controls.addView(Ui.icon(this,"next","Next track",()->{if(player!=null)player.seekToNext();}),new LinearLayout.LayoutParams(0,dp(48),1));
        repeat=Ui.icon(this,"repeat","Repeat off",this::cycleRepeat);controls.addView(repeat,new LinearLayout.LayoutParams(0,dp(48),1));bottom.addView(controls,lp(-1,-2));
        panel.setTranslationY(dp(100));panel.setAlpha(0);panel.animate().translationY(0).alpha(1).setDuration(180).start();updatePlayer();
    }

    void closeFull(){if(fullView==null)return;View closing=fullView;full=false;fullView=null;page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);closing.animate().translationY(root.getHeight()).setDuration(200).withEndAction(()->root.removeView(closing)).start();}
    void swipeDown(View view){view.setOnTouchListener(new View.OnTouchListener(){float startY,startX;boolean dragging;public boolean onTouch(View v,android.view.MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_DOWN){startY=e.getRawY();startX=e.getRawX();dragging=false;return true;}float y=e.getRawY()-startY;if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&y>dp(12)&&Math.abs(e.getRawX()-startX)<y){dragging=true;v.getParent().requestDisallowInterceptTouchEvent(true);if(fullView!=null)fullView.setTranslationY(Math.max(0,y));return true;}if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){if(dragging&&y>dp(100))closeFull();else if(fullView!=null)fullView.animate().translationY(0).setDuration(150).start();return true;}return true;}});}
    void savePlaybackOptions(){action(()->store.lib.getJSONObject("settings").put("shuffle",player.getShuffleModeEnabled()).put("repeat",switch(player.getRepeatMode()){case Player.REPEAT_MODE_ONE->"one";case Player.REPEAT_MODE_ALL->"all";default->"off";}));}
    void queue(){
        if(player==null)return;if(queueDialog!=null&&queueDialog.isShowing())return;
        queueDialog=new QueueDialog(this,player,store);queueDialog.show();
    }

    String appVersion(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(PackageManager.NameNotFoundException e){return "";}}
    void accentColor(){
        LinearLayout box=Ui.column(this);Ui.padding(box,24,12);
        TextView preview=Ui.text(this,"Accent preview",20,Ui.PEACH);box.addView(preview);
        int[] rgb={android.graphics.Color.red(Ui.PEACH),android.graphics.Color.green(Ui.PEACH),android.graphics.Color.blue(Ui.PEACH)};
        String[] names={"Red","Green","Blue"};
        for(int i=0;i<3;i++){final int channel=i;TextView label=Ui.text(this,names[i]+" : "+rgb[i],14,Ui.TEXT);box.addView(label);SeekBar slider=new SeekBar(this);slider.setMax(255);slider.setProgress(rgb[i]);slider.setContentDescription(names[i]);box.addView(slider);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int v,boolean user){rgb[channel]=v;label.setText(names[channel]+" : "+v);preview.setTextColor(android.graphics.Color.rgb(rgb[0],rgb[1],rgb[2]));}});}
        new AlertDialog.Builder(this).setTitle("Accent color").setView(box).setNegativeButton("Cancel",null).setNeutralButton("Reset",(d,w)->saveAccent(android.graphics.Color.rgb(247,173,153))).setPositiveButton("Apply",(d,w)->saveAccent(android.graphics.Color.rgb(rgb[0],rgb[1],rgb[2]))).show();
    }
    void saveAccent(int color){getPreferences(0).edit().putInt("accent",color).apply();recreate();}
    void settings(){menu("Settings",new String[]{"Music folders","Scan now","Export backup","Restore backup","Local safety backups","Background playback","About Peach Music","Accent color"},i->{switch(i){case 7->accentColor();case 0->sources();case 1->scan();case 2->exportPicker(null);case 3->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),104);case 4->localBackups();case 5->message("Background playback","Music continues when the screen is locked or Peach is swiped out of Recents. Use Pause in the media notification to pause it.\n\nIf Samsung puts Peach to sleep, set its battery use to Unrestricted in Android Settings → Apps → Peach Music → Battery. Android Force stop and the system Stop action will stop playback.");case 6->message("Peach Music · "+appVersion(),"Offline music for Android 8.0 and later.\n\nMusic stays in your selected folders. Scanning is manual. Title, artist, album and cover edits are stored in Peach backups; audio files are never rewritten.\n\nBuilt with AndroidX Media3 and RecyclerView. No account, ads, analytics or Internet access.");}});}
    void chooseFolder(){if(store.busy){toast("Wait for the current operation to finish.");return;}startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION),101);}
    void sources(){List<JSONObject> sources=Store.objects(store.local.optJSONArray("sources"));List<String> names=new ArrayList<>();for(JSONObject s:sources)names.add(s.optString("name"));names.add("+ Choose music folder");menu("Music folders",names.toArray(new String[0]),i->{if(i==sources.size()){chooseFolder();return;}JSONObject source=sources.get(i);new AlertDialog.Builder(this).setTitle("Remove this music location?").setMessage("Tracks and playlists remain. Audio in this location will be marked unavailable until the folder is selected and scanned again.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{if(store.busy)return;try{String uri=source.getString("uri");sources.remove(i);store.local.put("sources",new JSONArray(sources));JSONObject files=store.local.getJSONObject("files");for(Iterator<String> it=files.keys();it.hasNext();){JSONObject f=files.getJSONObject(it.next());if(uri.equals(f.optString("root")))f.put("available",false);}store.write("device.json",store.local);try{getContentResolver().releasePersistableUriPermission(Uri.parse(uri),Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(Exception ignored){}renderContent();}catch(Exception e){message("Could not remove folder",e.getMessage());}}).show();});}
    ProgressDialog progress;
    <T> void job(String label,Callable<T> work,Consumer<T> done){job(label,work,done,e->message("Could not complete",e.getMessage()==null?e.toString():e.getMessage()));}
    <T> void job(String label,Callable<T> work,Consumer<T> done,Consumer<Exception> failed){if(store.busy){toast("Wait for the current operation to finish.");return;}store.busy=true;progress=new ProgressDialog(this);progress.setMessage(label);progress.setCancelable(false);progress.show();ProgressDialog dialog=progress;
        store.worker.execute(()->{T result=null;Exception error=null;try{result=work.call();}catch(Exception e){error=e;}finally{store.busy=false;}T value=result;Exception failure=error;handler.post(()->{if(dialog.isShowing()&&!isDestroyed())dialog.dismiss();if(isDestroyed())return;renderContent();if(failure!=null)failed.accept(failure);else done.accept(value);});});}
    void scan(){if(store.local.optJSONArray("sources").length()==0){chooseFolder();return;}job("Scanning music…",()->store.scan(s->handler.post(()->{if(progress!=null&&progress.isShowing()&&!isDestroyed())progress.setMessage(s);})),report->message("Scan complete",report));}
    File exportSource;
    void exportPicker(File source){exportSource=source;getPreferences(0).edit().putString("exportSourceName",source==null?null:source.getName()).apply();String name=source==null?"Peach-"+java.time.LocalDate.now()+".peachbackup":source.getName();startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.peach.music-backup").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,name),103);}
    void localBackups(){File[] files=store.backups.listFiles((d,n)->n.endsWith(".peachbackup"));if(files==null||files.length==0){message("Safety backups","No local safety backups yet. Restore can save your current library here before replacing it.");return;}Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());menu("Local safety backups",Arrays.stream(files).map(File::getName).toArray(String[]::new),i->menu(files[i].getName(),new String[]{"Restore","Save a copy to a folder"},choice->{if(choice==0)previewRestore(Uri.fromFile(files[i]));else exportPicker(files[i]);}));}
    record Restore(JSONObject library,File stage,List<JSONObject> missing){}
    Restore prepareRestore(Uri uri) throws Exception {
        File stage=new File(getCacheDir(),"restore-"+UUID.randomUUID());
        stage.mkdirs();
        try {
            File archive=new File(stage,"incoming.zip");
            try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(archive)) {
                if(in==null)throw new IOException("Could not open backup");
                BackupCodec.copy(in,out,BackupCodec.MAX);
            }
            JSONObject incoming;
            try(InputStream in=new FileInputStream(archive)){incoming=BackupCodec.read(in,stage);}
            archive.delete();
            return new Restore(incoming,stage,store.missing(incoming));
        }catch(Exception e){clearStage(stage);throw e;}
    }
    void previewRestore(Uri uri) {
        job("Checking backup…", () -> prepareRestore(uri), r -> {
            LinearLayout box = Ui.column(this);
            Ui.padding(box, 24, 8);
            JSONObject incoming = r.library;
            box.addView(Ui.text(this, incoming.optJSONArray("tracks").length() + " tracks · "
                    + incoming.optJSONArray("playlists").length() + " playlists · "
                    + incoming.optJSONArray("folders").length() + " folders\n\n"
                    + "This replaces your current library organization. Music files stay where they are.\n\n"
                    + r.missing.size() + " unmatched tracks in your scanned library", 14, Ui.TEXT));
            if (!r.missing.isEmpty()) {
                box.addView(Ui.button(this, "View unmatched tracks", () -> {
                    StringBuilder details = new StringBuilder();
                    for (JSONObject track : r.missing) {
                        details.append(track.optString("title")).append(" — ").append(track.optString("filename")).append('\n');
                    }
                    message("Unmatched tracks", details.toString());
                }));
            }
            RadioGroup missingFiles = new RadioGroup(this);
            RadioButton keep = new RadioButton(this);
            keep.setId(View.generateViewId());
            keep.setText("Show as missing");
            missingFiles.addView(keep);
            RadioButton ignore = new RadioButton(this);
            ignore.setId(View.generateViewId());
            ignore.setText("Ignore missing files");
            missingFiles.addView(ignore);
            missingFiles.check(keep.getId());
            box.addView(missingFiles);
            box.addView(Ui.text(this, "Ignore checks your selected music folders and leaves unmatched tracks out of the library, playlists and Favorites.", 13, Ui.MUTED));
            CheckBox safety = new CheckBox(this);
            safety.setText("Save a local backup first");
            safety.setChecked(true);
            box.addView(safety);
            ScrollView scroll = new ScrollView(this);
            scroll.addView(box);
            new AlertDialog.Builder(this).setTitle("Restore backup?").setView(scroll)
                    .setNegativeButton("Cancel", (dialog, button) -> clearStage(r.stage))
                    .setOnCancelListener(dialog -> clearStage(r.stage))
                    .setPositiveButton("Restore", (dialog, button) -> {
                        boolean makeSafety = safety.isChecked();
                        boolean ignoreMissing = missingFiles.getCheckedRadioButtonId() == ignore.getId();
                        job("Restoring…", () -> {
                            try {
                                return store.restore(r.library, r.stage, makeSafety, ignoreMissing);
                            } finally {
                                clearStage(r.stage);
                            }
                        }, result -> {
                            playlistId = null;
                            folderId = null;
                            manual = false;
                            if (player != null) {
                                player.pause();
                                player.clearMediaItems();
                                JSONObject options = store.lib.optJSONObject("settings");
                                player.setShuffleModeEnabled(options.optBoolean("shuffle"));
                                player.setRepeatMode(switch (options.optString("repeat")) {
                                    case "one" -> Player.REPEAT_MODE_ONE;
                                    case "all" -> Player.REPEAT_MODE_ALL;
                                    default -> Player.REPEAT_MODE_OFF;
                                });
                            }
                            renderContent();
                            String status = ignoreMissing ? result.ignored() + " missing tracks ignored."
                                    : r.missing.size() + " missing tracks retained. Select their music folders and run Scan now to reconnect them.";
                            if (result.safetyBackup() != null) status += "\n\nSafety copy is available in Settings → Local safety backups.";
                            message("Backup restored", status);
                        });
                    }).show();
        });
    }
    void clearStage(File stage){File[] files=stage.listFiles();if(files!=null)for(File f:files)if(f.isFile())f.delete();stage.delete();}
    void pickCover(String entity,String id){coverEntity=entity;coverId=id;getPreferences(0).edit().putString("coverEntity",entity).putString("coverId",id).apply();startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),102);}
    void crop(Uri uri){job("Opening image…",()->{byte[] bytes;try(InputStream in=getContentResolver().openInputStream(uri)){ByteArrayOutputStream out=new ByteArrayOutputStream();BackupCodec.copy(in,out,20*1024*1024);bytes=out.toByteArray();}BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);options.inSampleSize=1;while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>2048)options.inSampleSize*=2;options.inJustDecodeBounds=false;Bitmap image=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);if(image==null)throw new IOException("Use a JPEG, PNG or WebP image");try{android.media.ExifInterface exif=new android.media.ExifInterface(new ByteArrayInputStream(bytes));int orientation=exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);android.graphics.Matrix transform=new android.graphics.Matrix();switch(orientation){case 2->transform.setScale(-1,1);case 3->transform.setRotate(180);case 4->transform.setScale(1,-1);case 5->{transform.setRotate(90);transform.postScale(-1,1);}case 6->transform.setRotate(90);case 7->{transform.setRotate(270);transform.postScale(-1,1);}case 8->transform.setRotate(270);}if(!transform.isIdentity()){Bitmap oriented=Bitmap.createBitmap(image,0,0,image.getWidth(),image.getHeight(),transform,true);if(oriented!=image)image.recycle();image=oriented;}}catch(IOException ignored){}return image;},image->{int size=Math.min(getResources().getConfiguration().screenWidthDp-64,480);CropView crop=new CropView(this,image);LinearLayout box=Ui.column(this);box.setGravity(Gravity.CENTER);box.addView(crop,lp(size,size));TextView instruction=Ui.text(this,"Drag to position · Pinch to zoom",13,Ui.MUTED);Ui.padding(instruction,8,12);box.addView(instruction);new AlertDialog.Builder(this).setTitle("Crop cover").setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{String entity=coverEntity==null?getPreferences(0).getString("coverEntity","track"):coverEntity;String id=coverId==null?getPreferences(0).getString("coverId",""):coverId;Bitmap cropped=crop.snapshot();job("Saving cover…",()->{try{ByteArrayOutputStream bytes=new ByteArrayOutputStream();cropped.compress(Bitmap.CompressFormat.PNG,100,bytes);return store.storeCover(bytes.toByteArray());}finally{cropped.recycle();}},name->{action(()->{JSONObject target=switch(entity){case "track"->store.track(id);case "folder"->Store.find(store.lib.optJSONArray("folders"),id);default->store.playlist(id);};if(target!=null)target.put("cover",name);});if(entity.equals("track"))refreshQueueMetadata(id);});}).show();});}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();switch(request){
        case 101->{try{if((data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0)throw new IOException("The selected folder did not grant read access.");getContentResolver().takePersistableUriPermission(uri,(data.getFlags()&Intent.FLAG_GRANT_WRITE_URI_PERMISSION)!=0?Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION:Intent.FLAG_GRANT_READ_URI_PERMISSION);store.addSource(uri);renderContent();message("Music folder added","Tap Scan now in Folders or Settings when you want to import or refresh its tracks.");}catch(Exception e){message("Folder unavailable",e.getMessage());}}
        case 102->crop(uri);
        case 103->{String savedSource=getPreferences(0).getString("exportSourceName",null);File source=exportSource!=null?exportSource:savedSource!=null&&savedSource.matches("Peach-[0-9]+\\.peachbackup")?new File(store.backups,savedSource):null;job("Exporting backup…",()->{File prepared=new File(getCacheDir(),"export-"+UUID.randomUUID()+".peachbackup");try{if(source==null){try(OutputStream out=new FileOutputStream(prepared)){store.export(out);}}else Files.copy(source.toPath(),prepared.toPath());try(InputStream in=new FileInputStream(prepared);OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Could not write backup");BackupCodec.copy(in,out,BackupCodec.MAX);}return true;}finally{prepared.delete();}},ok->toast("Backup exported"));}
        case 104->previewRestore(uri);
    }}
}
