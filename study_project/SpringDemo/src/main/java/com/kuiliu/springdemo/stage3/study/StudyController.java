package com.kuiliu.springdemo.stage3.study;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StudyController {

    private final StudyProperties studyProperties;

    public StudyController(StudyProperties studyProperties) {
        this.studyProperties = studyProperties;
    }

    @GetMapping("/study/config")
    public StudyProperties config(){
        if (studyProperties != null) {
            System.out.println("Shop name = " + studyProperties.shopName());
        }
        return studyProperties;
    }


}
