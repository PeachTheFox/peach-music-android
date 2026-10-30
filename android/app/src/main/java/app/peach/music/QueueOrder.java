package app.peach.music;

import android.os.Bundle;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.SessionCommand;
import java.util.*;

/** Row positions and player indices differ whenever shuffle is enabled. */
@UnstableApi
final class QueueOrder {
    static final String REORDER="app.peach.music.REORDER_SHUFFLE";
    static final String ENQUEUE="app.peach.music.ENQUEUE";
    static SessionCommand command(String name){return new SessionCommand(name,Bundle.EMPTY);}
    static List<Integer> indices(Player player){return indices(player,player.getShuffleModeEnabled());}
    static List<Integer> indices(Player player,boolean shuffled){
        Timeline timeline=player.getCurrentTimeline();List<Integer> order=new ArrayList<>();
        int index=timeline.getFirstWindowIndex(shuffled);
        // Repeat-one/all affect navigation, not the finite list of queue occurrences.
        while(index!=C.INDEX_UNSET&&order.size()<timeline.getWindowCount()){
            order.add(index);index=timeline.getNextWindowIndex(index,Player.REPEAT_MODE_OFF,shuffled);
        }return order;
    }
    static ArrayList<String> ids(Player player){ArrayList<String> ids=new ArrayList<>();for(int i=0;i<player.getMediaItemCount();i++)ids.add(player.getMediaItemAt(i).mediaId);return ids;}
    static int[] array(List<Integer> list){int[] result=new int[list.size()];for(int i=0;i<list.size();i++)result[i]=list.get(i);return result;}
    /** A fresh permutation for an explicit off-to-on toggle; never reuse the previous order when possible. */
    static int[] reshuffle(int[] previous,Random random){
        int[] order=previous.clone();
        for(int i=order.length-1;i>0;i--){int j=random.nextInt(i+1),value=order[i];order[i]=order[j];order[j]=value;}
        // Random shuffling can return its input. Avoid that visible no-op, including two-item queues.
        if(order.length>1&&Arrays.equals(order,previous)){int value=order[0];order[0]=order[1];order[1]=value;}
        return order;
    }
    static boolean permutation(int[] order,int size){
        if(order==null||order.length!=size)return false;boolean[] seen=new boolean[size];
        for(int index:order){if(index<0||index>=size||seen[index])return false;seen[index]=true;}return true;
    }
    static Bundle request(ArrayList<String> ids,List<Integer> before,List<Integer> after){
        Bundle args=new Bundle();args.putStringArrayList("ids",new ArrayList<>(ids));args.putIntArray("before",array(before));args.putIntArray("after",array(after));return args;
    }
    /** Retain the same shuffled occurrences when unavailable files are skipped on restore. */
    static int[] restore(int[] saved,int originalCount,List<Integer> retained){
        if(!permutation(saved,originalCount))return null;
        int[] indexMap=new int[originalCount];Arrays.fill(indexMap,-1);
        for(int i=0;i<retained.size();i++){int old=retained.get(i);if(old<0||old>=originalCount||indexMap[old]!=-1)return null;indexMap[old]=i;}
        int[] result=new int[retained.size()];int next=0;for(int old:saved)if(indexMap[old]>=0)result[next++]=indexMap[old];return result;
    }
}
