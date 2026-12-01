
两者都能在 Controller 前后工作，但所处层次不同。

|对比|Filter|Interceptor|
|---|---|---|
|所属体系|Servlet|Spring MVC|
|执行位置|DispatcherServlet 外层|MVC 内部|
|是否直接知道目标 Controller 方法|通常不知道|可以通过 `handler` 判断|
|常见用途|请求包装、关联 ID、通用请求日志|根据处理方法检查条件、MVC 调用日志|

**Filter 示例：记录请求总耗时。**

```java
package com.kuiliu.springdemo.stage3;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class RequestTimingFilter extends OncePerRequestFilter {

    private static final Logger log =
        LoggerFactory.getLogger(RequestTimingFilter.class);

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain chain
    ) throws ServletException, IOException {

        long start = System.nanoTime();

        try {
            log.info("Filter before: {}", request.getRequestURI());
            chain.doFilter(request, response);
        } finally {
            long elapsedMs =
                (System.nanoTime() - start) / 1_000_000;

            log.info("Filter after: {}, elapsed={}ms",
                request.getRequestURI(), elapsedMs);
        }
    }
}
```

`chain.doFilter(...)` 的意思是继续后续处理。忘记调用它，请求通常就不会到达 Controller。

**Interceptor 示例：观察 MVC 执行过程。**

```java
package com.kuiliu.springdemo.stage3;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class StudyInterceptor implements HandlerInterceptor {

    private static final Logger log =
        LoggerFactory.getLogger(StudyInterceptor.class);

    @Override
    public boolean preHandle(
        HttpServletRequest request,
        HttpServletResponse response,
        Object handler
    ) {
        log.info("Interceptor preHandle");
        return true;
    }

    @Override
    public void afterCompletion(
        HttpServletRequest request,
        HttpServletResponse response,
        Object handler,
        Exception exception
    ) {
        log.info("Interceptor afterCompletion");
    }
}
```

注册到 MVC：

```java
package com.kuiliu.springdemo.stage3;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;

@Configuration(proxyBeanMethods = false)
public class WebConfiguration implements WebMvcConfigurer {

    private final StudyInterceptor interceptor;

    public WebConfiguration(StudyInterceptor interceptor) {
        this.interceptor = interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor)
            .addPathPatterns("/study/**");
    }
}
```

正常同步请求中，观察日志顺序：

```
Filter before
Interceptor preHandle
Controller 执行
Interceptor afterCompletion
Filter after
```

**实验：** 把 `preHandle()` 返回值改为 `false`，观察 Controller 是否执行。拦截请求时，应主动设置合适的响应状态和正文。

同时要理解：Controller Advice 通常无法处理进入 DispatcherServlet 之前由 Filter 抛出的异常，因为它们处于不同的处理层。



**Filter 类型**

|类型|来源|适用场景|
|---|---|---|
|`Filter`|Jakarta Servlet|直接实现底层过滤器接口，控制最灵活|
|`GenericFilter`|Jakarta Servlet|提供初始化、配置等通用支持|
|`HttpFilter`|Jakarta Servlet|专门处理 HTTP 请求，参数直接是 HTTP 类型|
|`GenericFilterBean`|Spring|方便集成 Spring 的 Filter 基类|
|`OncePerRequestFilter`|Spring|简化每次请求分派中的重复执行控制|

**1. 直接实现 `Filter`**

最基础的方式：

```
import java.io.IOException;

import jakarta.servlet.*;
import org.springframework.stereotype.Component;

@Component
public class SimpleFilter implements Filter {

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {

        System.out.println("Before request");

        chain.doFilter(request, response);

        System.out.println("After request");
    }
}
```

`ServletRequest` 是通用请求类型。如果需要 HTTP 方法、请求头等信息，需要转换：

```
HttpServletRequest httpRequest = (HttpServletRequest) request;
String method = httpRequest.getMethod();
```

**2. 继承 `HttpFilter`**

如果只处理 HTTP，使用它可以省去类型转换：

```
import java.io.IOException;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;

@Component
public class SimpleHttpFilter extends HttpFilter {

    @Override
    protected void doFilter(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {

        System.out.println(request.getMethod()
                + " " + request.getRequestURI());

        chain.doFilter(request, response);
    }
}
```

**3. 继承 `GenericFilterBean`**

它提供 Spring 集成支持，但没有 `OncePerRequestFilter` 的重复执行控制：

```
import java.io.IOException;

import jakarta.servlet.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.GenericFilterBean;

@Component
public class SpringFilter extends GenericFilterBean {

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {

        chain.doFilter(request, response);
    }
}
```

它们之间的继承关系是：

```
Filter（接口）
├── GenericFilter
│   └── HttpFilter
└── GenericFilterBean
    └── OncePerRequestFilter
```

Spring 还提供一些已有功能的过滤器，例如 `CorsFilter` 处理 CORS，`CharacterEncodingFilter` 处理字符编码，`ForwardedHeaderFilter` 处理代理转发头。

**学习时建议：先用 `Filter` 理解过滤器链，日常编写 Spring HTTP 请求过滤器时再使用 `OncePerRequestFilter`。** 注意，“Once”并非无条件保证整个请求生命周期只执行一次；异步和错误分派是否执行，还取决于过滤器配置及其覆盖方法。