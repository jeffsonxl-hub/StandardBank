**MyBatis-Plus reverse engineering generates Java code from existing database tables.** Spring Boot then loads those generated classes to provide database access.

The workflow is:

**Create tables → Generate code once → Configure Spring Boot → Write business endpoints.**

Here is an example using **Spring Boot 3, Java 17, Maven, and MySQL**.

**1. Add dependencies**

In an existing Spring Boot 3 Maven project, add:

```xml 
<dependencies>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>

    <!-- Spring Boot integration -->
    <dependency>
        <groupId>com.baomidou</groupId>
        <artifactId>mybatis-plus-spring-boot3-starter</artifactId>
        <version>3.5.18</version>
    </dependency>

    <dependency>
        <groupId>com.mysql</groupId>
        <artifactId>mysql-connector-j</artifactId>
        <scope>runtime</scope>
    </dependency>

    <!-- Development-time code generation -->
    <dependency>
        <groupId>com.baomidou</groupId>
        <artifactId>mybatis-plus-generator</artifactId>
        <version>3.5.18</version>
        <scope>test</scope>
    </dependency>

    <dependency>
        <groupId>org.freemarker</groupId>
        <artifactId>freemarker</artifactId>
        <version>2.3.34</version>
        <scope>test</scope>
    </dependency>
</dependencies>
```

Spring Boot manages the versions omitted above. Use the starter matching your Spring Boot major version, and avoid adding a separate `mybatis-spring-boot-starter`. [Official installation guide](https://baomidou.com/en/getting-started/install/)

**2. Create a table**

Run this SQL in MySQL:

```
CREATE DATABASE IF NOT EXISTS demo;
USE demo;

CREATE TABLE t_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_name VARCHAR(50) NOT NULL,
    age INT
);

INSERT INTO t_user (user_name, age)
VALUES ('Alice', 25), ('Bob', 30);
```

**3. Create and run the code generator**

Create `CodeGenerator.java` under `src/test/java/com/example/demo/`:

```java
package com.example.demo;

import com.baomidou.mybatisplus.generator.AutoGenerator;
import com.baomidou.mybatisplus.generator.config.DataSourceConfig;
import com.baomidou.mybatisplus.generator.config.GlobalConfig;
import com.baomidou.mybatisplus.generator.config.OutputFile;
import com.baomidou.mybatisplus.generator.config.PackageConfig;
import com.baomidou.mybatisplus.generator.config.StrategyConfig;
import com.baomidou.mybatisplus.generator.config.rules.NamingStrategy;
import com.baomidou.mybatisplus.generator.engine.FreemarkerTemplateEngine;

import java.util.Collections;

public class CodeGenerator {

    public static void main(String[] args) {
        String projectDir = System.getProperty("user.dir");

        // 1. Database connection
        DataSourceConfig dataSourceConfig =
                new DataSourceConfig.Builder(
                        "jdbc:mysql://localhost:3306/demo"
                                + "?serverTimezone=Asia/Shanghai",
                        "root",
                        System.getenv("DB_PASSWORD")
                ).build();

        // 2. Global configuration
        GlobalConfig globalConfig = new GlobalConfig.Builder()
                .author("Your Name")
                .outputDir(projectDir + "/src/main/java")
                .build();

        // 3. Packages and XML output directory
        PackageConfig packageConfig = new PackageConfig.Builder()
                .parent("com.example.demo")
                .entity("entity")
                .mapper("mapper")
                .service("service")
                .serviceImpl("service.impl")
                .controller("controller")
                .pathInfo(Collections.singletonMap(
                        OutputFile.mapperXml,
                        projectDir + "/src/main/resources/mapper"
                ))
                .build();

        // 4. Tables, naming rules, and Controller style
        StrategyConfig.Builder strategyBuilder =
                new StrategyConfig.Builder();

        strategyBuilder
                .addInclude("t_user")
                .addTablePrefix("t_");

        strategyBuilder.entityBuilder()
                .naming(NamingStrategy.underline_to_camel)
                .columnNaming(NamingStrategy.underline_to_camel);

        strategyBuilder.controllerBuilder()
                .enableRestStyle();

        StrategyConfig strategyConfig = strategyBuilder.build();

        // 5. Assemble configurations and generate files
        AutoGenerator generator = new AutoGenerator(dataSourceConfig);

        generator.global(globalConfig);
        generator.packageInfo(packageConfig);
        generator.strategy(strategyConfig);

        generator.execute(new FreemarkerTemplateEngine());
    }
}
```

Each configuration has one responsibility:

|Configuration|Purpose|Example|
|---|---|---|
|`DataSourceConfig`|Connect to the database|MySQL `demo` database|
|`GlobalConfig`|Set author and Java output directory|`src/main/java`|
|`PackageConfig`|Set package names and XML location|`com.example.demo.entity`|
|`StrategyConfig`|Select tables and naming rules|`t_user` → `User`|

These builders are documented in the [official configuration reference](https://baomidou.com/reference/new-code-generator-configuration/).
In your IDE’s run configuration:

- Set `DB_PASSWORD` to your MySQL password.
- Set the working directory to the project/module root.
- Run `CodeGenerator.main()`.

**You do not need to start Spring Boot to generate code.** This is a standalone Java program using the database connection supplied above. [Generator documentation](https://baomidou.com/guides/new-code-generator/)

The generated files will look like:

```
src/main/java/com/example/demo/
├── entity/User.java
├── mapper/UserMapper.java
├── service/IUserService.java
├── service/impl/UserServiceImpl.java
└── controller/UserController.java

src/main/resources/mapper/
└── UserMapper.xml
```

The configuration removes `t_` from class names, so `t_user` becomes `User`. The field `user_name` becomes `userName`.

**4. Configure Spring Boot**

In `src/main/resources/application.yml`:

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/demo?serverTimezone=Asia/Shanghai
    username: root
    password: ${DB_PASSWORD}
    driver-class-name: com.mysql.cj.jdbc.Driver

mybatis-plus:
  mapper-locations: classpath*:/mapper/**/*.xml
```

Set `DB_PASSWORD` in the Spring Boot run configuration too. **The application and generator have separate connection configurations.**

Add Mapper scanning to your application class:

```java
package com.example.demo;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@MapperScan("com.example.demo.mapper")
@SpringBootApplication
public class DemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}
```

Mapper scanning lets Spring discover and inject the generated Mapper interfaces. [Official quick start](https://baomidou.com/en/getting-started/)

**5. Add an endpoint using the generated service**

Replace the generated `UserController` with:

```java
package com.example.demo.controller;

import com.example.demo.entity.User;
import com.example.demo.service.IUserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/users")
public class UserController {

    private final IUserService userService;

    public UserController(IUserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<User> list() {
        return userService.list();
    }
}
```

Start `DemoApplication`, then call:

```
GET http://localhost:8080/users
```

Expected response:

```
[
  {"id": 1, "userName": "Alice", "age": 25},
  {"id": 2, "userName": "Bob", "age": 30}
]
```

The request flows through:

```
Controller → Generated Service → Generated Mapper → MySQL
```

**For many-to-many tables**

Generate all three tables together:

```
.addInclude("sys_user", "sys_role", "sys_user_role")
.addTablePrefix("sys_")
```

This generates each table’s basic code. You still write the **join queries, role assignment logic, and transaction handling** yourself. Likewise, generated Controllers are skeletons—you add the actual API methods.

Treat generation as a development step: review generated files before regenerating code you have already customized.
