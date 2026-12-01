package com.kuiliu.springdemo.jpa.controller;

import com.kuiliu.springdemo.jpa.entity.User;
import com.kuiliu.springdemo.jpa.service.UsersService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/jpa")
public class userController {

    private final UsersService usersSerivce;

    public userController(UsersService usersSerivce) {
        this.usersSerivce = usersSerivce;
    }

    @GetMapping("/users")
    public List<User> findAll() {
        return usersSerivce.findAll();
    }
    @GetMapping("/users/{name}")
    public List<User> findByName(@PathVariable String name){
        return usersSerivce.findByUsername(name);
    }

    @GetMapping("/users/adult")
    public List<User> findAudit(){
        int age = 18;
        return usersSerivce.findAudit(age);
    }


    @PostMapping("/user")
    public void addUser(@RequestBody User user){
        usersSerivce.save(user);
    }

}
