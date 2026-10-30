package app.peach.music;

import org.json.*;
import java.util.*;

/** Reorders a visible group without moving or dropping entries in other folders. */
final class LibraryOrder {
    static JSONArray reorder(JSONArray original, List<String> orderedIds) throws Exception {
        Map<String,JSONObject> entries = new HashMap<>();
        for(int i=0;i<original.length();i++) {
            JSONObject entry=original.getJSONObject(i);
            entries.put(entry.getString("id"),entry);
        }
        Set<String> selected=new HashSet<>(orderedIds);
        if(selected.size()!=orderedIds.size() || !entries.keySet().containsAll(selected))
            throw new IllegalArgumentException("The collection changed. Open reordering again.");
        JSONArray result=new JSONArray();int next=0;
        for(int i=0;i<original.length();i++) {
            JSONObject entry=original.getJSONObject(i);
            result.put(selected.contains(entry.getString("id"))?entries.get(orderedIds.get(next++)):entry);
        }
        return result;
    }
}
