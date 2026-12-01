package com.kuiliu.study;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CopyOnWriteArrayList;

public class StudyExample {

    /**
     * CopyOnWriteArrayList example
     * CopyOnWriteArraylist is suit for the scenarios like reading frequently and chage rarely
     * @param args
     */
    public void copyOnWriteArraylistExample(){
        CopyOnWriteArrayList<String> subscriber = new CopyOnWriteArrayList<>();
        subscriber.add("Jeff");
        subscriber.add("John");
        for (String s : subscriber){
            System.out.println(s);
            if ("John".equals(s))
                subscriber.add("Tom");
        }
        subscriber.addIfAbsent("John"); //don't use two steps to add, like contain() and add()
        subscriber.iterator().forEachRemaining(System.out::println); //pass a function.
        System.out.println("current List is: " + subscriber);
    }

    //the opened file will automatically closed.
    public void trywithresourceExample(String path){
        try (BufferedReader br = Files.newBufferedReader(Path.of(path))) {
            System.out.println(br.read());
        }catch (IOException ie){
            System.out.println("Could not open file " + ie.getMessage());
        }
    }


    public static void main(String[] args) throws IOException {
        StudyExample studyExample = new StudyExample();
        studyExample.trywithresourceExample("hello.md");
    }

}
