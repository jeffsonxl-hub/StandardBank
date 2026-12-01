AOP 是对OOP的一种补充，是在另外一个维度上抽象出对象，具体是指程序运行时动态将非业务切入到业务代码中，实现了业务代码和非业务代码的解耦合
```java
package com.kuiliu.springdemo.springTest.aop;  
  
import org.springframework.stereotype.Component;  
  
@Component  
public class UserLoginService {  
  
    public String register(String name) {  
        System.out.printf("user %s is regsitering! %n", name);  
        return "User has been registered successfully!";  
    }  
  
    public boolean login(String name, String password) {  
        System.out.printf("user %s is logining! with password %s %n", name, password);  
        return true;  
    }  
}
```

```java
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
        String methodName = joinPoint.getSignature().getName();  
        String args = Arrays.toString(joinPoint.getArgs());  
        System.out.println("the method is " + methodName + " the parameters are " + args);  
    }  
  
  
    @AfterReturning(value = "execution(* com.kuiliu.springdemo.springTest.aop.UserLoginService.*(..))", returning = "returnValue")  
    public void afterReturning(JoinPoint joinPoint, Object returnValue) {  
        String methodName = joinPoint.getSignature().getName();  
        System.out.println("the method is " + methodName + " the returns are " + returnValue);  
    }  
}
```
```java
package com.kuiliu.springdemo.springTest;  
  
import com.kuiliu.springdemo.springTest.ioc.Address;  
import org.springframework.context.annotation.Bean;  
import org.springframework.context.annotation.ComponentScan;  
import org.springframework.context.annotation.Configuration;  
import org.springframework.context.annotation.EnableAspectJAutoProxy;  
  
@Configuration  
@ComponentScan("com.kuiliu.springdemo.springTest")  
@EnableAspectJAutoProxy  
public class AppConfig {  
  
}
```

```java
try(AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(AppConfig.class)) {  
	//call AOP example  
	UserLoginService userLoginService = (UserLoginService)context.getBean(UserLoginService.class);  
	userLoginService.register("jeff");  
	userLoginService.login("jeff","123456");
}
```

Spring AOP 的用法可以记为：**定义切面 → 配置切点 → 编写通知 → 开启代理 → 通过 Spring Bean 调用。** 常用于日志、耗时统计、权限检查等公共逻辑。

**1. 开启 AOP**

普通 Spring 项目需要 `spring-context`、`spring-aop` 和 `aspectjweaver` 依赖，再配置：

```java
@Configuration
@ComponentScan("com.example")
@EnableAspectJAutoProxy
public class AppConfig {
}
```

**2. 编写业务类**

```java
package com.example.service;

@Service
public class UserService {

    public String register(String name) {
        System.out.println("注册用户：" + name);
        return "注册成功";
    }
}
```

**3. 定义切面、切点和通知**

```java
@Aspect
@Component
public class LogAspect {

    // 匹配 service 包及子包中的所有方法
    @Pointcut("execution(* com.example.service..*.*(..))")
    public void serviceMethods() {
    }

    @Before("serviceMethods()")
    public void before(JoinPoint joinPoint) {
        System.out.println("执行前：" + joinPoint.getSignature().getName());
    }

    @AfterReturning(pointcut = "serviceMethods()", returning = "result")
    public void afterReturning(Object result) {
        System.out.println("正常返回：" + result);
    }

    @AfterThrowing(pointcut = "serviceMethods()", throwing = "error")
    public void afterThrowing(Throwable error) {
        System.out.println("发生异常：" + error.getMessage());
    }

    @After("serviceMethods()")
    public void after() {
        System.out.println("方法结束");
    }
}
```

相关类型来自：

```java
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;
```

|注解|用途|
|---|---|
|`@Aspect`|声明切面|
|`@Pointcut`|定义可复用的方法匹配规则|
|`@Before`|方法执行前运行|
|`@AfterReturning`|正常返回后运行|
|`@AfterThrowing`|抛出异常后运行|
|`@After`|无论成功还是异常，结束时运行|
|`@Around`|包围整个调用，可以控制执行、参数和返回值|

**4. 环绕通知：适合统计耗时**

下面可以作为独立的通知使用：

```java
@Around("serviceMethods()")
public Object measureTime(ProceedingJoinPoint joinPoint) throws Throwable {
    long start = System.nanoTime();

    try {
        return joinPoint.proceed(); // 执行后续通知链及目标方法
    } finally {
        double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
        System.out.println("耗时：" + elapsedMs + " ms");
    }
}
```

使用 `@Around` 时要注意：

- 调用 `proceed()` 才会继续执行后续通知链及目标方法。
- 返回执行结果，避免丢失业务返回值。
- 不要随意吞掉异常，以免改变业务行为。

**5. 常见切点写法**

|匹配目标|表达式|
|---|---|
|service 包及子包的所有方法|`execution(* com.example.service..*.*(..))`|
|`UserService` 的所有方法|`execution(* com.example.service.UserService.*(..))`|
|所有以 `save` 开头的方法|`execution(* com.example.service..*.save*(..))`|
|标注指定注解的方法|`@annotation(com.example.annotation.LogExecution)`|

切点可以用 `&&`、`||`、`!` 组合：

```java
@Pointcut("serviceMethods() && !execution(* *.get*(..))")
public void nonGetterServiceMethods() {
}
```

**6. 必须通过 Spring 代理调用**

```java
try (AnnotationConfigApplicationContext context =
         new AnnotationConfigApplicationContext(AppConfig.class)) {

    UserService service = context.getBean(UserService.class);
    service.register("张三"); // 经过代理，触发切面
}
```

几个常见失效原因：

|情况|原因|
|---|---|
|自己 `new UserService()`|对象没有经过 Spring 代理|
|类内部 `this.register()`|内部直接调用绕过代理|
|增强 `private` 方法|代理无法拦截|
|CGLIB 增强 `final` 方法|子类无法重写该方法|
|切面只加 `@Aspect`|切面还没有注册到容器，需要 `@Component` 或 `@Bean`|

记住这组对应关系：**`@Aspect` 定义切面，`@Pointcut` 选择方法，通知注解定义执行时机，`@EnableAspectJAutoProxy` 开启代理支持。**