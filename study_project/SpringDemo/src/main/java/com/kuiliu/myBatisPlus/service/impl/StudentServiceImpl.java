package com.kuiliu.myBatisPlus.service.impl;

import com.kuiliu.myBatisPlus.entity.Student;
import com.kuiliu.myBatisPlus.mapper.StudentMapper;
import com.kuiliu.myBatisPlus.service.IStudentService;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author Jeff
 * @since 2026-11-11
 */
@Service
public class StudentServiceImpl extends ServiceImpl<StudentMapper, Student> implements IStudentService {

}
