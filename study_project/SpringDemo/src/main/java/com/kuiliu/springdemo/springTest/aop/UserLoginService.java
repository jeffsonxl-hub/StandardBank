package com.kuiliu.springdemo.springTest.aop;

import org.springframework.stereotype.Component;

@Component
public class UserLoginService {

    public String register(String name) {
        System.out.printf("user %s is regsitering! %n", name);
        return "User has been registered successfully!";
    }

    public boolean login(String name, String password) {
        System.out.printf("user %s is logining! with password %s %n", name, password);
        return true;
    }
}
