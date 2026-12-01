package com.kuiliu.springdemo.springTest.ioc;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

    @Autowired
    private Address address;

    public void save(){
        System.out.println("User Saved.");
    }

    public void printAddress() {
        System.out.println(address);
    }
}
