package com.kuiliu.springdemo.mapper;

import com.kuiliu.springdemo.entity.Student;
import com.kuiliu.springdemo.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
public class StudentMapperTest {
    @Autowired
    private StudentMapper studentMapper;

    @Test
    public void findStudentById() {
        Student student = studentMapper.selectByPrimaryKey(1L);
        System.out.println(student);
    }

    @Test
    public void unenroll() {
        int i= studentMapper.unenroll(1L,101L);
        System.out.println(i);
    }

    @Test
    public void enroll() {
        int i = studentMapper.enroll(3L,102L);
        System.out.println(i);
    }
}
