package com.kuiliu.study.core.collection;

import java.util.LinkedList;

public class LinkedListTest {
    public static void main(String[] args) {
        LinkedList<String> list = new LinkedList<>();
        list.add("a");
        list.add("b");
        list.offer("c");
        list.offer("d");
        System.out.println(list);
        list.push("e"); //add at the first position, same as addFirst(e)
        list.addFirst("f");
        System.out.println(list);
        //get the first element
        String first = list.peekFirst();
        System.out.println(first);
        //get the last element
        String last = list.peekLast();
        System.out.println(last);
        System.out.println(list);
        //get the first and the last element and get them out of list as well.
        String poll_first = list.pollFirst();
        String poll_last = list.pollLast();
        System.out.println(poll_first);
        System.out.println(poll_last);
        System.out.println(list);


    }
}
