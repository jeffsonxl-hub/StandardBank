package com.kuiliu.myBatisPlus.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * <p>
 *  前端控制器
 * </p>
 *
 * @author Jeff
 * @since 2026-11-11
 */
@RestController
@RequestMapping("/student")
public class StudentController {

    @Autowired
    com.kuiliu.myBatisPlus.service.IStudentService studentService;

    @GetMapping
    public List<com.kuiliu.myBatisPlus.entity.Student> findAll(){
        return studentService.list();
    }

}
