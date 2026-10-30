package app.peach.music;

import org.json.*;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class LibraryOrderTest {
    JSONArray entries() throws Exception {
        JSONArray entries=new JSONArray();
        for(String id:List.of("a","b","c","d"))entries.put(new JSONObject().put("id",id).put("name",id).put("folderId",id.equals("a")||id.equals("c")?"one":"two"));
        return entries;
    }
    List<String> ids(JSONArray entries) throws Exception {
        List<String> result=new ArrayList<>();for(int i=0;i<entries.length();i++)result.add(entries.getJSONObject(i).getString("id"));return result;
    }
    @Test public void reordersEntireGridWithoutChangingEntries() throws Exception {
        JSONArray original=entries(),ordered=LibraryOrder.reorder(original,List.of("d","a","c","b"));
        assertEquals(List.of("d","a","c","b"),ids(ordered));assertSame(original.getJSONObject(3),ordered.getJSONObject(0));
        assertEquals(List.of("a","b","c","d"),ids(original));
    }
    @Test public void reordersOneFolderWithoutMovingOtherFoldersPlaylists() throws Exception {
        JSONArray result=LibraryOrder.reorder(entries(),List.of("c","a"));
        assertEquals(List.of("c","b","a","d"),ids(result));assertEquals("one",result.getJSONObject(0).getString("folderId"));
    }
    @Test public void rejectsDuplicateOrDeletedIdentities() throws Exception {
        JSONArray original=entries();assertThrows(Exception.class,()->LibraryOrder.reorder(original,List.of("a","a")));
        assertThrows(Exception.class,()->LibraryOrder.reorder(original,List.of("a","missing")));
        assertEquals(List.of("a","b","c","d"),ids(original));
    }
}
