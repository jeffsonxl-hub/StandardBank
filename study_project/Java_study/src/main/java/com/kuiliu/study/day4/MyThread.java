package com.kuiliu.study.day4;

public class MyThread extends Thread {
    public MyThread(Runnable target) {
        super(target);
    }

    @Override
    public void run() {
        super.run();
        String str = "Hello I'm here";
        System.out.println (str);
    }

    public static void main(String[] args) {
        MyRunnable myRunnable = new MyRunnable();
        MyThread myThread = new MyThread(myRunnable);
        myThread.start();


    }
}
