package com.kuiliu.springdemo.springTest.aop;

import org.aopalliance.intercept.Joinpoint;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Aspect
@Component
public class logAspect {
    //define pointcut rule
    @Pointcut("execution(* com.kuiliu.springdemo.springTest.aop.UserLoginService.*(..))")
    public void serviceMethods(){}

    @Before("serviceMethods()")
    public void before(JoinPoint joinPoint) {
        String methodName = joinPoint.getSignature().getName(); //get method name
        String args = Arrays.toString(joinPoint.getArgs()); // get method args
        System.out.println("the method is " + methodName + " the parameters are " + args);
    }


    @AfterReturning(value = "execution(* com.kuiliu.springdemo.springTest.aop.UserLoginService.*(..))", returning = "returnValue")
    public void afterReturning(JoinPoint joinPoint, Object returnValue) {
        String methodName = joinPoint.getSignature().getName();
        System.out.println("the method is " + methodName + " the returns are " + returnValue);
    }
}
