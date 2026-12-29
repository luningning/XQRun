package local.xq.run;

import java.util.*;

/** Optional metadata shared by local and full NAS backups. */
final class ThemePrefs {
    static final String[] KEYS={"glass","glassOpacity","glow","motion","reduceMotion","systemFont",
        "immersive","hideStatus","hideNavigation","useCutout","compactCards"};
    static boolean isKey(String k){return Arrays.asList(KEYS).contains(k);}
    static Map<String,Object> export(Map<String,?> raw){
        Map<String,Object> result=new LinkedHashMap<>();
        for(String k:KEYS){
            Object value=raw.get(k);
            if(k.equals("glassOpacity")){
                if(value==null)value=60;
                if(!(value instanceof Integer)||!Goals.valid(k,(Integer)value))throw new IllegalArgumentException(k);
            }else{
                if(value==null)value=!k.equals("glass")&&!k.equals("reduceMotion");
                if(!(value instanceof Boolean))throw new IllegalArgumentException(k);
            }
            result.put(k,value);
        }
        return result;
    }
    static Map<String,Object> restore(Map<String,?> saved,Map<String,?> local,boolean replace){
        Map<String,Object> merged=new LinkedHashMap<>();
        if(!replace)for(String key:KEYS)if(local.containsKey(key))merged.put(key,local.get(key));
        if(saved!=null)merged.putAll(saved);
        return export(merged);
    }
}
