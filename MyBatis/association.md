`<association>` 用来把查询结果中的关联数据映射成 **一个 Java 对象**，适用于一对一或多对一关系。

例如：**一个用户属于一个部门**，在 `User` 中通过 `Department department` 表示。下面结合懒加载展示完整用法。

**1．假设数据库有这两张表**

`department`：

|id|name|
|---|---|
|10|Engineering|

`users`：

|id|name|age|department_id|
|---|---|---|---|
|1|Alice|25|10|
|2|Bob|28|10|

关系为：

```
User.departmentId → Department.id
多个用户可以属于同一个部门
```

**2．定义实体类**

每个类放在独立文件中，这里使用 Lombok 生成 getter/setter：

```
package com.kuiliu.springdemo.entity;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Department {
    private Long id;
    private String name;
}
```

```
package com.kuiliu.springdemo.entity;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class User {
    private Long id;
    private String name;
    private Integer age;

    // association 映射的目标：单个对象
    private Department department;
}
```

**3．定义 Mapper 方法**

沿用启动类中的 `@MapperScan`：

```
package com.kuiliu.springdemo.mapper;

import com.kuiliu.springdemo.entity.User;
import org.apache.ibatis.annotations.Param;

public interface UserMapper {
    User findWithDepartment(@Param("id") Integer id);
}
```

**4．配置 `UserMapper.xml`**

```
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper
    PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
    "https://mybatis.org/dtd/mybatis-3-mapper.dtd">

<mapper namespace="com.kuiliu.springdemo.mapper.UserMapper">

    <resultMap id="userWithDepartment"
               type="com.kuiliu.springdemo.entity.User">

        <id property="id" column="id"/>
        <result property="name" column="name"/>
        <result property="age" column="age"/>

        <association
            property="department"
            javaType="com.kuiliu.springdemo.entity.Department"
            column="department_id"
            select="findDepartmentById"
            fetchType="lazy"/>
    </resultMap>

    <!-- 查询用户，同时取得其部门 ID -->
    <select id="findWithDepartment"
            resultMap="userWithDepartment">
        SELECT id, name, age, department_id
        FROM users
        WHERE id = #{id}
    </select>

    <!-- 使用上面取得的部门 ID，查询部门 -->
    <select id="findDepartmentById"
            resultType="com.kuiliu.springdemo.entity.Department">
        SELECT id, name
        FROM department
        WHERE id = #{id}
    </select>

</mapper>
```

**`association` 的关键就是把父查询的一列，传给另一条查询：**

|配置|具体含义|
|---|---|
|`property="department"`|查询出的对象赋给 `user.department`|
|`javaType="…Department"`|关联对象的类型|
|`column="department_id"`|从用户查询结果中取出部门 ID，例如 `10`|
|`select="findDepartmentById"`|用这个 ID 执行部门查询|
|`fetchType="lazy"`|访问 `department` 时才执行部门查询|

`findDepartmentById` 在这里仅作为 XML 内的嵌套查询使用，**不要求在 Mapper 接口里再声明同名方法**。这种嵌套查询通过 `column` 将参数传给 `select` 指定的语句。[官方 association 说明](https://mybatis.org/mybatis-3/sqlmap-xml.html#association)

**5．配置并观察懒加载**

在 `application.properties` 中：

```
mybatis.mapper-locations=classpath*:mapper/**/*.xml

# 按访问的属性加载关联数据
mybatis.configuration.aggressive-lazy-loading=false

logging.level.com.kuiliu.springdemo.mapper=DEBUG
```

这里已经显式配置 `fetchType="lazy"`，它会覆盖全局懒加载开关，因此不必再依赖全局开启。

在注入了 `UserMapper` 的 Service 中：

```
@Transactional(readOnly = true)
public void demonstrate() {
    User user = userMapper.findWithDepartment(1);
    // 执行用户查询，得到 department_id = 10

    System.out.println(user.getName());
    // 输出 Alice，不需要查询部门

    Department department = user.getDepartment();
    // 此时查询：SELECT id, name FROM department WHERE id = 10

    System.out.println(department.getName());
    // 输出 Engineering
}
```

观察时避免直接打印 `user`，因为默认 `toString()` 可能触发关联加载。如果改成 `fetchType="eager"`，部门查询就会在加载用户时执行。[懒加载设置说明](https://mybatis.org/mybatis-3/configuration.html#settings)

两种映射的区别是：

```
private Department department;     // association：单个对象
private List<Role> roles;          // collection：对象集合
```