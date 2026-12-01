package com.kuiliu.study.core.collection;

import java.io.ObjectStreamException;
import java.util.*;

public class SetTest {
    public static void main(String[] args) {
        HashSet<String> set = new HashSet<String>();
        set.add("a");
        set.add("b");
        set.add("c");
        set.add("a"); //the element in set must be unique, so "a" wouldn't be added to set again.
        System.out.println(set);
        //get element from Set
        for (String value : set) {
            System.out.println(value);
        }

        set.forEach((value)->{
            System.out.println(value);
        });

        //remove element
        set.remove("a");
        System.out.println(set);

        //LinkedHashSet example, ordered and unique values
        LinkedHashSet<String> linkedSet = new LinkedHashSet<String>();
        linkedSet.add("A");
        linkedSet.add("B");
        linkedSet.add("C");
        linkedSet.add("D");
        Iterator<String> iterator = linkedSet.iterator();
        while (iterator.hasNext()) {
            System.out.println(iterator.next());
        }
        //唯一性
        LinkedHashSet<A>  linkedHashSet = new LinkedHashSet<A>();
        linkedHashSet.add(new A(1));
        linkedHashSet.add(new A(1));
        System.out.println(linkedHashSet.size()); //size =1, only one A is added

        //TreeSet example
        TreeSet<Integer> treeSet = new TreeSet<Integer>();
        treeSet.add(1);
        treeSet.add(6);
        treeSet.add(4);
        treeSet.add(8);
        treeSet.add(9);
        treeSet.add(2);
        Iterator itr = treeSet.iterator();
        while (itr.hasNext()) {
            System.out.println(itr.next());
        }
        //same as while loop.
        for (Integer integer : treeSet) {
            System.out.println(integer);
        }

        TreeSet<A> treeSet1 = new TreeSet<A>();
        treeSet1.add(new A(1));
        treeSet1.add(new A(6));
        treeSet1.add(new A(3));
        treeSet1.add(new A(5));
        for (A a : treeSet1) {
            System.out.println(a);
        }

    }
}
class A implements Comparable<A> {
    private int num;
    public A(int number){
        this.num = number;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        A a = (A) o;
        return num == a.num;
    }

    @Override
    public int hashCode() {
        return Objects.hash(num);
    }

    /**
     * A大于B 返回值大于0
     * A等于B 返回值等于0
     * A小于B 返回值小于0
     * @param o the object to be compared.
     * @return
     */
    @Override
    public int compareTo(A o) {
        return this.num - o.num;
    }

    @Override
    public String toString() {
        String rt = "A { " +  num + " }";
        return rt;
    }
}