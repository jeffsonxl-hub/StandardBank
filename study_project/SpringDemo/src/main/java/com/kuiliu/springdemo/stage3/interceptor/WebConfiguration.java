package com.kuiliu.springdemo.stage3.interceptor;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class WebConfiguration implements WebMvcConfigurer {
    private final StudyInterceptor studyInterceptor;

    public WebConfiguration(StudyInterceptor studyInterceptor) {
        this.studyInterceptor = studyInterceptor;
    }

    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(studyInterceptor)
                .addPathPatterns("/study/**");
    }
}
