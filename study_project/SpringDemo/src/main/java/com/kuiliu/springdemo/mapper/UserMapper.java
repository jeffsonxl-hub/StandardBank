package com.kuiliu.springdemo.mapper;


import com.kuiliu.springdemo.entity.User;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface UserMapper {
    public User findById(Long id);

    public User getUserWithDepartment(Long id);

    public List<User> findByName(String name);

    public int add(User user);

    public int update(User user);

    public int delete(Long id);

    @Select({"SELECT * FROM users"})
    public List<User> getAllUsers();

    public List<User> searchUsers(User user);
}
