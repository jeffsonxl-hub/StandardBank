package com.kuiliu.springdemo.springTest;

import com.kuiliu.springdemo.springTest.aop.UserLoginService;
import com.kuiliu.springdemo.springTest.ioc.UserService;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class SpringTest {
    public static void main(String[] args) {
        try(AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            UserService userService = (UserService)context.getBean(UserService.class);
            //UserService userService = (UserService)context.getBean("userService");
            userService.save();

            //AOP example
            UserLoginService userLoginService = (UserLoginService)context.getBean(UserLoginService.class);
            userLoginService.register("jeff");
            userLoginService.login("jeff","123456");
        }
    }
}
