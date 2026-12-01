package com.kuiliu.springdemo.jpa.entity;

import jakarta.persistence.*;
import lombok.Data;

@Data
@Entity
@Table(name="users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    @Column
    private Integer age;

    @Version
    private Long version;

    protected User(){}

    public User(String name,Integer age){
        this.name=name;
        this.age=age;
    }
}
