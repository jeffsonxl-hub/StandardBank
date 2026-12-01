Spring IoC（控制反转）的核心是：**对象由 Spring 容器创建和管理，对象之间的依赖由容器注入**

**1. 使用 XML 时--------------------------------------------------------------**，
主要通过 `<bean>` 声明对象，通过 `<property>` 或 `<constructor-arg>` 配置依赖。

下面用一个“用户服务调用用户仓库”的例子说明。

### 1. 定义 Java 类

```java
package com.example;

public class UserRepository {
    public void save() {
        System.out.println("保存用户");
    }
}
```

```java
package com.example;

public class UserService {
    private UserRepository userRepository;

    // Setter 注入需要提供 setter 方法
    public void setUserRepository(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void register() {
        userRepository.save();
    }
}
```

### 2. XML 配置 Bean 和依赖

在 `src/main/resources/applicationContext.xml` 中配置：

```xml
<?xml version="1.0" encoding="UTF-8"?>
<beans xmlns="http://www.springframework.org/schema/beans"
       xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
       xsi:schemaLocation="
           http://www.springframework.org/schema/beans
           https://www.springframework.org/schema/beans/spring-beans.xsd">

    <bean id="userRepository" class="com.example.UserRepository"/>

    <bean id="userService" class="com.example.UserService">
        <property name="userRepository" ref="userRepository"/>
    </bean>

</beans>
```

这里的含义是：

|配置|作用|
|---|---|
|`id`|Bean 的标识，可用于查找或引用|
|`class`|创建对象使用的类的全限定名|
|`property name`|指定通过哪个 setter 注入，例如 `userRepository` 对应 `setUserRepository()`|
|`ref`|引用容器中的另一个 Bean|
|`value`|注入字符串、数字等简单值，Spring 会按目标类型转换|

### 3. 加载容器并使用对象

项目需要引入 `spring-context` 依赖。

```java
try (ClassPathXmlApplicationContext context =
         new ClassPathXmlApplicationContext("applicationContext.xml")) {

    UserService service =
        context.getBean("userService", UserService.class);

    service.register();
}
```

执行过程中，容器创建 `UserRepository` 和 `UserService`，再调用 setter 完成依赖注入。

### 4. 常见 XML 配置方式

**构造器注入**：如果 `UserService` 改用构造器接收依赖：

```java
public UserService(UserRepository userRepository) {
    this.userRepository = userRepository;
}
```

对应配置改为：

```xml
<bean id="userService" class="com.example.UserService">
    <constructor-arg ref="userRepository"/>
</bean>
```

**简单值注入**：假设类中有 `setName()` 和 `setAge()`：

```xml
<bean id="user" class="com.example.User">
    <property name="name" value="张三"/>
    <property name="age" value="20"/>
</bean>
```

**集合注入**：假设类中有 `setTags()` 和 `setSettings()`：

```xml
<bean id="config" class="com.example.AppConfig">
    <property name="tags">
        <list>
            <value>Java</value>
            <value>Spring</value>
        </list>
    </property>

    <property name="settings">
        <map>
            <entry key="language" value="zh-CN"/>
            <entry key="repository" value-ref="userRepository"/>
        </map>
    </property>
</bean>
```

**作用域、延迟初始化和生命周期**：

```xml
<bean id="resourceManager"
      class="com.example.ResourceManager"
      scope="singleton"
      lazy-init="true"
      init-method="init"
      destroy-method="close"/>
```

- `singleton`：默认作用域，同一容器内，同一个 Bean 定义共享一个实例。
- `prototype`：每次向容器获取该 Bean 时创建新实例。
- `lazy-init="true"`：延迟创建；如果被需要立即创建的 Bean 依赖，仍可能提前创建。
- `init-method`：完成依赖注入后调用初始化方法。
- `destroy-method`：容器关闭时调用销毁方法；`prototype` Bean 的销毁不由容器自动管理。

**拆分配置文件**：

```
<import resource="classpath:dao.xml"/>
<import resource="classpath:service.xml"/>
```

记忆重点：**`bean` 定义对象，`ref` 连接对象，`value` 配置数据，容器负责创建、注入和管理生命周期。**


**2. Spring IoC 使用注解时 ------------------------------------------------------------**，
主要分为三步：**注册 Bean、注入依赖、启动容器**。

### 1. 用注解注册 Bean

在类上添加注解，让 Spring 扫描并创建对象：

|注解|常见用途|
|---|---|
|`@Component`|通用组件|
|`@Repository`|数据访问层|
|`@Service`|业务逻辑层|
|`@Controller`|Web 控制层|

这四种注解都能注册 Bean，后三种表达了更具体的职责。

```java
package com.example;

import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {
    public void save() {
        System.out.println("保存用户");
    }
}
```

```java
package com.example;

import org.springframework.stereotype.Service;

@Service
public class UserService {
    private final UserRepository userRepository;

    // 只有一个构造器时，可以省略 @Autowired
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void register() {
        userRepository.save();
    }
}
```

默认 Bean 名称通常是类名首字母小写，例如 `userService`；也可以用 `@Service("myUserService")` 显式指定。

### 2. 开启组件扫描

```java
package com.example;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@ComponentScan("com.example")
public class AppConfig {
}
```

- `@Configuration`：声明配置类。
- `@ComponentScan`：扫描指定包及其子包，将标注的组件注册到容器。

### 3. 启动容器

```java
try (AnnotationConfigApplicationContext context =
         new AnnotationConfigApplicationContext(AppConfig.class)) {

    UserService service = context.getBean(UserService.class);
    service.register();
}
```

### 4. 常用依赖注入注解

**`@Autowired`：按类型注入。** 支持构造器、Setter 和字段注入，通常优先使用构造器注入，让必需依赖更明确。

```
@Autowired
public UserService(UserRepository userRepository) {
    this.userRepository = userRepository;
}
```

**`@Qualifier`：同一类型有多个 Bean 时，指定候选对象。**

```
public UserService(
        @Qualifier("mysqlUserRepository") UserRepository userRepository) {
    this.userRepository = userRepository;
}
```

**`@Primary`：同一类型有多个 Bean 时，标记默认优先选择的对象。**

```
@Repository
@Primary
public class MysqlUserRepository implements UserRepository {
    // 实现接口方法
}
```

这里假设 `UserRepository` 定义为接口。

**`@Value`：注入简单值或配置属性。**

```
@Value("${app.name:Demo}")
private String appName;
```

读取 `app.name`，未配置时使用默认值 `Demo`。普通 Spring 项目需要配置属性来源及占位符解析；Spring Boot 通常会自动处理。

### 5. 用 `@Bean` 注册对象

对于第三方类，或者需要自己控制创建过程的对象，可以在配置类中使用 `@Bean`：

```
@Configuration
public class AppConfig {

    @Bean
    public UserRepository userRepository() {
        return new UserRepository();
    }

    @Bean
    public UserService userService(UserRepository userRepository) {
        return new UserService(userRepository);
    }
}
```

方法返回的对象交给 Spring 管理，默认 Bean 名称为方法名；方法参数由容器注入。这个例子可以**替代前面的组件扫描注册方式**，无需重复注册同一组件。

### 6. 与 XML 配置对照

|XML 配置|注解方式|
|---|---|
|`<bean>`|`@Component` 等，或 `@Bean`|
|`<constructor-arg ref="...">`|构造器注入，可配合 `@Autowired`|
|`<property ref="...">`|Setter 注入，配合 `@Autowired`|
|`<property value="...">`|`@Value`|
|`scope="prototype"`|`@Scope("prototype")`|
|`lazy-init="true"`|`@Lazy`|
|`init-method`|`@PostConstruct`，或 Bean(initMethod = "...")|
|`destroy-method`|`@PreDestroy`，或 Bean(destroyMethod = "...")|

记忆重点：**组件注解注册对象，构造器注入依赖，`@ComponentScan` 开启扫描，`@Configuration` 和 `@Bean` 编写配置。一个类只能构造一个bean，而XML可以构造多个bean**

**3. 基于配置类--------------------------------------------------------------------

基于配置类的 Spring IoC，就是**使用 Java 类代替 XML，通过 `@Configuration` 和 `@Bean` 定义对象及其依赖关系**。

**1. 定义普通 Java 类**

```java
public class UserRepository {
    public void save() {
        System.out.println("保存用户");
    }
}
```

```java
public class UserService {
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void register() {
        userRepository.save();
    }
}
```

这里不需要添加 `@Repository` 或 `@Service`，由配置类负责注册。

**2. 编写配置类**

```java
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {

    @Bean
    public UserRepository userRepository() {
        return new UserRepository();
    }

    @Bean
    public UserService userService(UserRepository userRepository) {
        return new UserService(userRepository);
    }
}
```

- `@Configuration`：声明这是一个 Spring 配置类。
- `@Bean`：将方法返回的对象注册为 Bean，交给容器管理。
- **方法名**：默认作为 Bean 名称，例如 `userRepository`。
- **方法参数**：由 Spring 从容器中查找并注入，默认按类型匹配。

虽然代码中使用了 `new`，但返回的对象交给了容器，因此仍然是 Spring 管理的 Bean。

也可以自定义 Bean 名称：

```java
@Bean("myRepository")
public UserRepository userRepository() {
    return new UserRepository();
}
```

**3. 启动容器**

```java
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class Main {
    public static void main(String[] args) {
        try (AnnotationConfigApplicationContext context =
                 new AnnotationConfigApplicationContext(AppConfig.class)) {

            UserService service = context.getBean(UserService.class);
            service.register();
        }
    }
}
```

容器会读取 `AppConfig`，创建 Bean，并完成依赖注入。

**4. 常见配套注解**

|注解|作用|示例|
|---|---|---|
|`@ComponentScan`|扫描组件，与 `@Component` 等搭配|`@ComponentScan("com.example")`|
|`@Import`|引入其他配置类|`@Import(DatabaseConfig.class)`|
|`@PropertySource`|加载属性文件|`@PropertySource("classpath:app.properties")`|
|`@Scope`|设置 Bean 作用域|`@Scope("prototype")`|
|`@Lazy`|延迟初始化 Bean|`@Lazy`|
|`@Primary`|多个同类型 Bean 中的默认候选|标注在 `@Bean` 方法上|

例如指定初始化和销毁方法：

```java
@Bean(initMethod = "init", destroyMethod = "close")
public ResourceManager resourceManager() {
    return new ResourceManager();
}
```

**5. 与前两种方式对照**

|方式|如何注册 Bean|如何配置依赖|
|---|---|---|
|XML|`<bean>`|`<property>`、`<constructor-arg>`|
|组件扫描|`@Component`、`@Service` 等|构造器注入、`@Autowired` 等|
|配置类|`@Configuration` + `@Bean`|`@Bean` 方法参数、创建对象时传入依赖|

**组件扫描适合注册自己编写的业务类；`@Bean` 适合注册第三方对象，或需要自定义创建过程的对象。两者可以在同一个项目中配合使用。**