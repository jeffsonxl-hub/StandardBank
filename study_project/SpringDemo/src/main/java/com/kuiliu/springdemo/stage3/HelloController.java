package com.kuiliu.springdemo.stage3;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/study")
public class HelloController {

    @GetMapping("/hello")
    public String hello(){
        return "hello world";
    }
}
