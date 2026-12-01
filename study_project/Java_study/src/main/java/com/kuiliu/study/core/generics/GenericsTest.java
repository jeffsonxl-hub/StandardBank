package com.kuiliu.study.core.generics;

public class GenericsTest {
    public static void main(String[] args) {
        Time<String> time1 = new Time<>("10 Clock");
        System.out.println(time1.getValue());
        Time<Integer> time2 = new Time<>(10);
        System.out.println(time2.getValue().intValue());
    }

}
