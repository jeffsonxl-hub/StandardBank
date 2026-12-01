package com.kuiliu.springdemo.springTest.ioc;

import lombok.Data;

@Data
public class Address {

    private String city;
    private String street;

    public Address(String city,String street){
        this.city = city;
        this.street = street;
    }
}
