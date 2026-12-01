package com.kuiliu.study.core.collection;

import java.util.ArrayList;
import java.util.Iterator;

public class ListTest {
    public static void main(String[] args) {
        ArrayList<String> list = new ArrayList<>();
        list.add("a");
        list.add("b");
        list.add("c");
        list.add("d");
        list.add("e");
        System.out.println(list.toString());
        System.out.println(list.size());
        boolean isContains = list.contains("a");
        System.out.println(isContains);
        Iterator<String> iterator = list.iterator();
        while (iterator.hasNext()) {
            String next = iterator.next();
            System.out.println(next);
        }
        list.remove("a");
        System.out.println(list.toString());
        list.remove(1);
        System.out.println(list.toString());
        list.set(0,"zz");
        System.out.println(list.toString());
        list.add(0,"aa");
        System.out.println(list.toString());
        int  i = list.indexOf("zz");
        System.out.println(i);
        i = list.lastIndexOf("zz");
        System.out.println(i);
    }
}
