Spring MVC 的传统配置方式，通常指**不使用 Spring Boot，通过 `web.xml` 和 Spring XML 文件手动配置项目**。

整体结构通常是：

```
浏览器请求
   ↓
DispatcherServlet（前端控制器）
   ↓
Controller
   ↓
Service
   ↓
返回 ModelAndView
   ↓
ViewResolver（视图解析器）
   ↓
JSP 页面
```

### 1. 典型项目结构

```
src/main/java
└── com.example
    ├── controller
    ├── service
    └── repository

src/main/resources
└── applicationContext.xml

src/main/webapp
├── WEB-INF
│   ├── web.xml
│   ├── spring-mvc.xml
│   └── views
│       └── hello.jsp
└── static
```

### 2. 添加 Maven 依赖

```xml
<dependency>
    <groupId>org.springframework</groupId>
    <artifactId>spring-webmvc</artifactId>
    <version>5.3.39</version>
</dependency>

<dependency>
    <groupId>javax.servlet</groupId>
    <artifactId>javax.servlet-api</artifactId>
    <version>4.0.1</version>
    <scope>provided</scope>
</dependency>
```

如果使用 Spring 6，需要使用 Jakarta Servlet：

```xml
<dependency>
    <groupId>jakarta.servlet</groupId>
    <artifactId>jakarta.servlet-api</artifactId>
    <scope>provided</scope>
</dependency>
```

Spring 5 通常使用 `javax.servlet`，Spring 6 使用 `jakarta.servlet`，两套 API 不能混用。

### 3. 配置 `web.xml`

`web.xml` 是 Web 应用的入口配置。

```xml
<web-app xmlns="http://xmlns.jcp.org/xml/ns/javaee"
         version="4.0">

    <!-- Spring MVC 前端控制器 -->
    <servlet>
        <servlet-name>springMvc</servlet-name>
        <servlet-class>
            org.springframework.web.servlet.DispatcherServlet
        </servlet-class>

        <init-param>
            <param-name>contextConfigLocation</param-name>
            <param-value>/WEB-INF/spring-mvc.xml</param-value>
        </init-param>

        <load-on-startup>1</load-on-startup>
    </servlet>

    <servlet-mapping>
        <servlet-name>springMvc</servlet-name>
        <url-pattern>/</url-pattern>
    </servlet-mapping>

</web-app>
```

关键配置：

|配置|作用|
|---|---|
|`DispatcherServlet`|接收并分发请求|
|`contextConfigLocation`|指定 Spring MVC 配置文件|
|`load-on-startup`|容器启动时创建 Servlet|
|`url-pattern` 为 `/`|让 Spring MVC 处理大多数请求|

### 4. 配置 `spring-mvc.xml`

这个文件主要配置 Controller、请求映射和页面解析。

```xml
<beans xmlns="http://www.springframework.org/schema/beans"
       xmlns:context="http://www.springframework.org/schema/context"
       xmlns:mvc="http://www.springframework.org/schema/mvc"
       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
       xsi:schemaLocation="
           http://www.springframework.org/schema/beans
           https://www.springframework.org/schema/beans/spring-beans.xsd
           http://www.springframework.org/schema/context
           https://www.springframework.org/schema/context/spring-context.xsd
           http://www.springframework.org/schema/mvc
           https://www.springframework.org/schema/mvc/spring-mvc.xsd">

    <!-- 扫描 Controller -->
    <context:component-scan
            base-package="com.example.controller"/>

    <!-- 开启 @RequestMapping 等 MVC 注解 -->
    <mvc:annotation-driven/>

    <!-- 静态资源 -->
    <mvc:resources mapping="/static/**"
                   location="/static/"/>

    <!-- JSP 视图解析器 -->
    <bean class="org.springframework.web.servlet.view.InternalResourceViewResolver">
        <property name="prefix" value="/WEB-INF/views/"/>
        <property name="suffix" value=".jsp"/>
    </bean>

</beans>
```

假设 Controller 返回：

```java
return "hello";
```

视图解析器会把它转换成：

```txt
/WEB-INF/views/hello.jsp
```

### 5. 编写 Controller

```java
package com.example.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HelloController {

    @GetMapping("/hello")
    public String hello(Model model) {
        model.addAttribute("message", "Hello Spring MVC");
        return "hello";
    }
}
```

访问：

```
http://localhost:8080/项目名/hello
```

### 6. 编写 JSP 页面

`/WEB-INF/views/hello.jsp`：

```html
<%@ page contentType="text/html;charset=UTF-8" %>

<html>
<body>
    <h1>${message}</h1>
</body>
</html>
```

把 JSP 放在 `WEB-INF` 下面，可以避免用户绕过 Controller 直接访问页面。

### 7. 配置业务层容器

较完整的传统项目通常有两个 Spring 容器：

```
根容器 applicationContext.xml
├── Service
├── Repository
├── 数据源
└── 事务

MVC 子容器 spring-mvc.xml
├── Controller
├── ViewResolver
├── 拦截器
└── MVC 相关组件
```

在 `web.xml` 中加载根容器：

```xml
<context-param>
    <param-name>contextConfigLocation</param-name>
    <param-value>
        classpath:applicationContext.xml
    </param-value>
</context-param>

<listener>
    <listener-class>
        org.springframework.web.context.ContextLoaderListener
    </listener-class>
</listener>
```

`applicationContext.xml` 扫描 Service 和 Repository：

```xml
<context:component-scan base-package="com.example">
    <context:exclude-filter
        type="annotation"
        expression="org.springframework.stereotype.Controller"/>
</context:component-scan>
```

这样可以避免根容器重复扫描 Controller。

### 8. 中文编码过滤器

传统项目通常需要在 `web.xml` 中配置：

```xml
<filter>
    <filter-name>encodingFilter</filter-name>
    <filter-class>
        org.springframework.web.filter.CharacterEncodingFilter
    </filter-class>

    <init-param>
        <param-name>encoding</param-name>
        <param-value>UTF-8</param-value>
    </init-param>

    <init-param>
        <param-name>forceEncoding</param-name>
        <param-value>true</param-value>
    </init-param>
</filter>

<filter-mapping>
    <filter-name>encodingFilter</filter-name>
    <url-pattern>/*</url-pattern>
</filter-mapping>
```

### 9. 配置拦截器

```xml
<mvc:interceptors>
    <mvc:interceptor>
        <mvc:mapping path="/admin/**"/>

        <bean class="com.example.interceptor.LoginInterceptor"/>
    </mvc:interceptor>
</mvc:interceptors>
```

拦截器可以用于登录检查、权限检查、日志记录等。

### 10. 传统 Spring MVC 的核心配置

可以简单记成下面几项：

|配置位置|主要职责|
|---|---|
|`web.xml`|注册 `DispatcherServlet`、过滤器和监听器|
|`spring-mvc.xml`|Controller、MVC 注解、视图解析器和拦截器|
|`applicationContext.xml`|Service、Repository、数据库和事务|
|Controller|接收请求并调用业务代码|
|ViewResolver|将逻辑视图名转换成实际 JSP 路径|
|JSP|展示页面|

最小配置只需要：

```
web.xml
    + DispatcherServlet

spring-mvc.xml
    + component-scan
    + annotation-driven
    + ViewResolver

Controller
    + @Controller
    + @RequestMapping / @GetMapping
```

传统配置的特点是所有组件都需要手动声明，配置过程比较清楚，但 XML 较多。Spring Boot 则会自动完成其中的大部分配置。




因为传统 Spring MVC 项目通常会创建两个 Spring 容器，分别管理不同类型的对象：

|配置文件|由谁加载|管理内容|
|---|---|---|
|`applicationContext.xml`|`ContextLoaderListener`|Service、Repository、数据源、事务等公共组件|
|`spring-mvc.xml`|`DispatcherServlet`|Controller、视图解析器、拦截器等 Web 组件|

它们的关系可以理解为：

```
根容器 applicationContext.xml
├── Service
├── Repository
├── DataSource
└── TransactionManager
          ↑
          │ 子容器可以使用父容器中的 Bean
          │
MVC 子容器 spring-mvc.xml
├── Controller
├── ViewResolver
└── Interceptor
```

你给出的配置是 Web 应用级别的参数：

```xml
<context-param>
    <param-name>contextConfigLocation</param-name>
    <param-value>classpath:applicationContext.xml</param-value>
</context-param>
```

它通常与监听器一起使用：

```xml
<listener>
    <listener-class>
        org.springframework.web.context.ContextLoaderListener
    </listener-class>
</listener>
```

`ContextLoaderListener` 读取这个参数，创建根容器。

而 `spring-mvc.xml` 通常配置在 `DispatcherServlet` 内部：

```xml
<servlet>
    <servlet-name>springMvc</servlet-name>
    <servlet-class>
        org.springframework.web.servlet.DispatcherServlet
    </servlet-class>

    <init-param>
        <param-name>contextConfigLocation</param-name>
        <param-value>/WEB-INF/spring-mvc.xml</param-value>
    </init-param>
</servlet>
```

虽然参数名都叫 `contextConfigLocation`，但作用范围不同：

- `<context-param>` 属于整个 Web 应用，由 `ContextLoaderListener` 使用。
- `<init-param>` 属于 `DispatcherServlet`，由这个 Servlet 使用。

Controller 可以注入根容器中的 Service：

```java
@Controller
public class UserController {

    @Autowired
    private UserService userService;
}
```

因为 MVC 子容器可以访问根容器中的 Bean。反过来，根容器通常不能访问 MVC 子容器中的 Bean。

这样分开的主要目的，是让职责更清楚，并避免重复扫描：

```xml
<!-- applicationContext.xml -->
<context:component-scan base-package="com.example.service"/>
<context:component-scan base-package="com.example.repository"/>
```

```
<!-- spring-mvc.xml -->
<context:component-scan base-package="com.example.controller"/>
```

小型项目也可以只使用 `spring-mvc.xml`，把 Controller、Service、Repository 都放在同一个容器中。分成两个配置文件并非强制要求，但在传统大型项目中比较常见