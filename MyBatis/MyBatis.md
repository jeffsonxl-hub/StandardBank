**MyBatis 的核心：你编写 SQL，它负责绑定参数、执行 SQL，并把查询结果转换为 Java 对象。** Mapper 接口通常由 MyBatis **创建代理实现**，不需要手写实现类。
你当前项目的 [pom.xml](C:/Workspace/渣打银行/study_project/SpringDemo/pom.xml) 已声明 MyBatis Starter 和 MySQL 驱动；[application.properties](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/resources/application.properties) 目前还没有数据库和 MyBatis 配置。下面以 Spring Boot + MySQL 为例总结。

**1．配置：连接数据库、加载 XML、扫描 Mapper**

在 `application.properties` 中配置：

```txt
# 数据库连接
spring.datasource.url=jdbc:mysql://localhost:3306/demo?characterEncoding=UTF-8
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}

# Mapper XML 所在位置，对应 resources/mapper/
mybatis.mapper-locations=classpath*:mapper/**/*.xml

# 实体类别名包，XML 中可用 User 代替完整类名
mybatis.type-aliases-package=com.kuiliu.springdemo.entity

# 数据库 user_name → Java userName
mybatis.configuration.map-underscore-to-camel-case=true

# 开发时查看 Mapper 执行日志
logging.level.com.kuiliu.springdemo.mapper=DEBUG
```

在启动类上统一扫描 Mapper：

```java
@SpringBootApplication
@MapperScan("com.kuiliu.springdemo.mapper")
public class SpringDemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(SpringDemoApplication.class, args);
    }
}
```

也可以在每个 Mapper 接口上加 `@Mapper`，两种方式通常选一种。

Starter 会根据数据源自动配置 `SqlSessionFactory`、`SqlSessionTemplate`，并把扫描到的 Mapper 注册到 Spring 容器，供业务类注入。[官方配置说明](https://mybatis.org/spring-boot-starter/mybatis-spring-boot-autoconfigure/)

**2．基本用法：实体类 → Mapper 接口 → SQL**

假设存在表：

```sql
CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_name VARCHAR(100),
    age INT
);
```

实体类：

```java
package com.kuiliu.springdemo.entity;

import lombok.Data;

@Data
public class User {
    private Long id;
    private String userName;
    private Integer age;
}
```

Mapper 接口：

```java
package com.kuiliu.springdemo.mapper;

import com.kuiliu.springdemo.entity.User;
import org.apache.ibatis.annotations.Param;
import java.util.List;

public interface UserMapper {
    User findById(@Param("id") Long id);

    List<User> findByName(@Param("name") String name);

    int insert(User user);

    int update(User user);

    int deleteById(@Param("id") Long id);
}
```

在 `src/main/resources/mapper/UserMapper.xml` 中编写 SQL：

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper
    PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
    "https://mybatis.org/dtd/mybatis-3-mapper.dtd">

<mapper namespace="com.kuiliu.springdemo.mapper.UserMapper">

    <select id="findById" resultType="User">
        SELECT id, user_name, age
        FROM users
        WHERE id = #{id}
    </select>

    <select id="findByName" resultType="User">
        SELECT id, user_name, age
        FROM users
        WHERE user_name LIKE CONCAT('%', #{name}, '%')
    </select>

    <insert id="insert" useGeneratedKeys="true" keyProperty="id">
        INSERT INTO users (user_name, age)
        VALUES (#{userName}, #{age})
    </insert>

    <update id="update">
        UPDATE users
        SET user_name = #{userName}, age = #{age}
        WHERE id = #{id}
    </update>

    <delete id="deleteById">
        DELETE FROM users WHERE id = #{id}
    </delete>

</mapper>
```

这里最重要的是：

|配置|对应关系|
|---|---|
|`namespace`|Mapper 接口的完整类名|
|SQL 的 `id`|接口的方法名|
|`#{...}`|方法参数名或对象属性名|
|`resultType`|查询结果中**每一行**对应的类型|
|`useGeneratedKeys` + `keyProperty`|将数据库生成的主键回填到对象属性|

因此，`insert(user)` 返回的是影响行数；生成的主键通过 `user.getId()` 获取。[XML 映射说明](https://mybatis.org/mybatis-3/sqlmap-xml.html)

**3．注解方式：简单 SQL 可以直接写在接口中**

```java
@Select("""
    SELECT id, user_name, age
    FROM users
    WHERE id = #{id}
    """)
User findById(@Param("id") Long id);
```

简单查询可以用注解；SQL 较长、动态条件较多时，XML 通常更容易维护。同一个 Mapper 方法选择一种 SQL 定义方式即可。

**4．参数与结果映射：最需要掌握的两个地方**

参数传递：

```java
// 多个参数：用 @Param 明确 SQL 中的名称
List<User> search(@Param("name") String name,
                  @Param("minAge") Integer minAge);

// 单个对象：SQL 中直接使用 #{userName}、#{age}
int insert(User user);
```

`#{}` 与 `${}` 的区别：

|写法|行为|典型用途|
|---|---|---|
|`#{id}`|转换为预编译参数占位符 `?`|ID、名称等数据值|
|`${column}`|直接拼接进 SQL 文本|动态列名、排序字段等|

**业务数据优先使用 `#{}`。** 如果必须通过 `${}` 拼接列名或排序字段，应由程序做白名单映射，不能直接使用用户输入。[参数处理说明](https://mybatis.org/mybatis-3/sqlmap-xml.html)

结果映射：

- 字段名可以直接对应，或通过驼峰配置对应：使用 `resultType`。
- 字段名不一致、需要嵌套对象或集合：使用 `resultMap`。

```xml
<resultMap id="userMap" type="User">
    <id column="id" property="id"/>
    <result column="user_name" property="userName"/>
    <result column="age" property="age"/>
</resultMap>

<select id="findById" resultMap="userMap">
    SELECT id, user_name, age FROM users WHERE id = #{id}
</select>
```

同一个查询通常在 `resultType` 和 **`resultMap`** 中选择一个；一对一关系可用 `<association>`[[association]]，一对多关系可用 `<collection>`[[collection]]。[结果映射说明](https://mybatis.org/mybatis-3/sqlmap-xml.html)

**5．动态 SQL：根据参数决定 SQL 内容**

```xml
<select id="search" resultType="User">
    SELECT id, user_name, age
    FROM users
    <where>
        <if test="name != null and name != ''">
            AND user_name LIKE CONCAT('%', #{name}, '%')
        </if>
        <if test="minAge != null">
            AND age >= #{minAge}
        </if>
    </where>
</select>
```

常用标签：

|标签|作用|
|---|---|
|`<if>`|满足条件才拼接|
|`<where>`|有条件时生成 `WHERE`，移除开头多余的 `AND/OR`|
|`<set>`|生成更新字段，移除末尾多余的逗号|
|`<foreach>`|遍历集合，常用于 `IN` 或多行插入|
|`<choose>`|类似 `if / else if / else`|
|`<sql>`、`<include>`|定义并复用 SQL 片段|

例如：

```xml
WHERE id IN
<foreach collection="ids" item="id"
         open="(" separator="," close=")">
    #{id}
</foreach>
```

对应接口参数可写为 `@Param("ids") List<Long> ids`。调用前应明确处理空集合；动态更新也要保证至少有一个待更新字段。[动态 SQL 文档](https://mybatis.org/mybatis-3/dynamic-sql.html)

**6．在 Service 中调用，并用 Spring 管理事务**

```java
@Service
public class UserService {
    private final UserMapper userMapper;

    public UserService(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(User user) {
        userMapper.insert(user);
        return user.getId();
    }
}
```

多个写操作需要一起成功或失败时，把它们放在同一个事务方法中。使用 Spring 管理的 Mapper 时，提交、回滚和会话关闭由框架处理。[事务说明](https://mybatis.org/spring/transactions.html)

**7．常见问题速查**

|问题|优先检查|
|---|---|
|Mapper 无法注入|`@MapperScan` 包名或 `@Mapper` 是否正确|
|`Invalid bound statement`|XML 是否加载、`namespace` 和方法 `id` 是否匹配|
|`Parameter not found`|`@Param` 名称与 `#{...}` 是否一致|
|查询字段为 `null`|列名、属性名、驼峰配置或 `resultMap`|
|单条查询返回多行时报错|查询条件是否唯一，返回类型是否应为 `List<User>`|
|新增后拿不到 ID|主键是否自增，是否配置主键回填，实体是否可写入 `id`|

整个调用流程可以记为：

```
Controller → Service（业务、事务）
           → Mapper 代理 → SQL → 数据库
                         ← 结果映射为 Java 对象
```

**缓存** [[缓存]]
结合前面的内容，这里总结 **MyBatis 缓存**。它缓存的是查询结果，用来减少重复访问数据库。
**一级缓存与二级缓存**

|对比项|一级缓存|二级缓存|
|---|---|---|
|作用范围|同一个 `SqlSession`|同一个 Mapper `namespace`|
|不同会话能否共享|不能|可以|
|默认状态|默认使用|需要在 Mapper 中显式启用|
|默认存储|当前会话内存|当前应用实例内存|
|典型用途|会话内重复查询|多个会话重复查询|
