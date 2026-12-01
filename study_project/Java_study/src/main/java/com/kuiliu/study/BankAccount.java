package com.kuiliu.study;

public class BankAccount {

    private final String accountNumber;
    private long balance;

    public BankAccount(String accountNumber){
        this.accountNumber = accountNumber;
    }

    public void deposit(long amount){
        if (amount <=0){
            throw new IllegalArgumentException("Amount must be positive");
        }
        balance += amount;
    }

    public void withdraw(long amount){
        if (amount <=0){
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (balance < amount){
            throw new IllegalArgumentException("Insufficient Balance");
        }

        balance -= amount;
    }

    public long getBalance(){
        return balance;
    }


    public static void main(String[] args){
        BankAccount bankAccount = new BankAccount("102202");
        bankAccount.deposit(2000);
        bankAccount.withdraw(500);
        System.out.println(bankAccount.getBalance());
    }
}
