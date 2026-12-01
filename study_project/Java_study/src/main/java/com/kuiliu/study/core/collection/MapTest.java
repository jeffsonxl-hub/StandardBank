package com.kuiliu.study.core.collection;

import java.util.*;

public class MapTest {
    public static void main(String[] args) {
        //HashMap example
        HashMap<String,String> map = new HashMap<>();
        map.put("a", "a");
        map.put("b", "b");
        map.put("c", "c");
        map.put("d", "d");
        System.out.println(map);
        map.put("c", "e");
        System.out.println(map);
        map.forEach((k,v)->{
            System.out.println(k + ": " + v);
        });

        map.remove("a");
        System.out.println(map);
        //containsKey(Object), containsValue(Object)
        boolean haskey = map.containsKey("a");
        System.out.println(haskey);
        boolean hasValue = map.containsValue("a");
        System.out.println(hasValue);
        //keySet()
        Set keySet = map.keySet();
        Iterator iterator = keySet.iterator();
        while(iterator.hasNext()){
            Object key = iterator.next();
            Object value = map.get(key);
            System.out.println(key + ": " + value);
        }
        //values()
        Collection<String> values = map.values();
        for (String v : values){
            System.out.println(v);
        }
        //entrySet()
        Set<Map.Entry<String,String>> entrySet = map.entrySet();
        Iterator<Map.Entry<String,String>> iterator2 = entrySet.iterator();
        while(iterator2.hasNext()){
            System.out.println(iterator2.next());
        }

    }
}
