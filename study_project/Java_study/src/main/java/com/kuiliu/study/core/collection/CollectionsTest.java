package com.kuiliu.study.core.collection;

import java.util.*;

public class CollectionsTest {
    public static void main(String[] args) {
        List<String> list = new ArrayList<>(Arrays.asList("a", "b", "c"));
        Collections.addAll(list, "a1", "b12", "c1");

        Collections.sort(list);
        System.out.println(list);
        //binarySearch can only work on sorted Collection
        int index = Collections.binarySearch(list, "b12");
        System.out.println(index);

        //sort with Comparable
        Collections.sort(list, new Comparator<String>() {
            @Override
            public int compare(String o1, String o2) {
                if (o1.length() == o2.length()) return 0;
                if (o1.length() < o2.length()) return -1;
                if (o1.length() > o2.length()) return 1;
                return 0;
            }
        });
        System.out.println(list);
    }

}
