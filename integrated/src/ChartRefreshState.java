/* SPDX-License-Identifier: GPL-3.0-or-later */
package tw.music.top10;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Activity main-thread state for independent region refreshes. */
final class ChartRefreshState {
    private final Set<String> running=new HashSet<>();
    private final Map<String,String> errors=new HashMap<>();
    boolean begin(String source){
        if(!ChartRegions.valid(source)||!running.add(source))return false;
        errors.remove(source);
        return true;
    }
    void complete(String source,String error){
        if(!running.remove(source))return;
        if(error==null||error.isEmpty())errors.remove(source);
        else errors.put(source,error);
    }
    boolean updating(String source){return running.contains(source);}
    int pending(){return running.size();}
    String error(String source){return errors.get(source);}
}
