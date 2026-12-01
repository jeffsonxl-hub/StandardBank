package com.kuiliu.springdemo.mapper;

import com.kuiliu.springdemo.entity.Student;

public interface StudentMapper {

    public Student selectByPrimaryKey(Long id);

    public int enroll (Long studentId, Long courseId);

    public int unenroll(Long studentId, Long courseId);
}
