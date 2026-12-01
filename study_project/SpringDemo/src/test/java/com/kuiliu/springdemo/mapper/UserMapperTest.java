package com.kuiliu.springdemo.mapper;

import com.kuiliu.springdemo.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
public class UserMapperTest {

    @Autowired
    private UserMapper userMapper;

    @Test
    void findUserById(){
        User user = userMapper.findById(1L);
        assert user != null;
        System.out.println(user.getName());
    }

    @Test
    void findUserWithDepartment(){
        User user = userMapper.getUserWithDepartment(1L);
        System.out.println(user);
    }

    @Test
    void findUserByName(){
        List<User> users = userMapper.findByName("Tom");
        for (User user : users){
            System.out.println(user);
        }
//        System.out.println(users.toString());
    }

    @Test
    void getAllUsers(){
        List<User> users = userMapper.getAllUsers();
        for (User user : users){
            System.out.println(user);
        }
    }

    @Test
    void searchUsers(){
        User user = new User();
        user.setId(6L);
        user.setName("Tom");
        user.setAge(55);
        List<User> users = userMapper.searchUsers(user);
        users.forEach(System.out::println);
    }

    @Test
    void addUser(){
        User user = new User();
        user.setName("Tom");
        user.setAge(55);
        int i = userMapper.add(user);
        System.out.println(i);
        assert i > 0;
    }

    @Test
    void updateUser(){
        User user = new User();
        user.setId(3L);
        user.setName("Tom");
        user.setAge(60);
        int i = userMapper.update(user);
        System.out.println(i);
    }

    @Test
    void deleteUserById(){
        int i = userMapper.delete(3L);
        System.out.println(i);
    }
}
