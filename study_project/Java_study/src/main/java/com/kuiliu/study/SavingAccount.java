package com.kuiliu.study;

import java.util.concurrent.CopyOnWriteArrayList;

public class SavingAccount extends BankAccount {
    private String concurrecy;
    public SavingAccount(String accountNumber) {
        super(accountNumber);
    }

    public void setConcurrecy(String concurrecy) {
       this.concurrecy = concurrecy;
    }

    public String getConcurrecy() {
        return concurrecy;
    }

    /**
     * CopyOnWriteArrayList example
     * CopyOnWriteArraylist is suit for the scenarios like reading frequently and change rarely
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
        subscriber.remove("John");
        subscriber.iterator().forEachRemaining(System.out::println);
        System.out.println("current List is: " + subscriber);
    }

    public static void main (String[] args) {
        SavingAccount savingAccount = new SavingAccount("102202");
        savingAccount.setConcurrecy("RMB");
        System.out.println(savingAccount.getConcurrecy());
        //copyOnWriteArraylist example
        savingAccount.copyOnWriteArraylistExample();
    }
}
