# Java 学习笔记 038 — 反射机制（Reflection）

- 课程：【2026版】30天学完Java全栈
- 章节：038、反射机制（43:59）
- [原视频](https://www.bilibili.com/video/BV18ErWBXEtc/?p=38)
- 说明：根据视频主题整理的扩展笔记，非视频字幕逐字总结。

## 1. 什么是反射？

Java Reflection 是程序在运行时动态获取类的信息，并操作类的属性、构造方法和普通方法的机制。核心价值是降低框架与具体业务类之间的耦合。

| 普通 Java 编程 | 反射机制 |
|---|---|
| 编译时确定类型和成员 | 运行时动态确定类型和成员 |
| `new Product()` | `constructor.newInstance()` |
| `product.getName()` | `method.invoke(product)` |
| 直接访问属性 | `field.get(object)` |

## 2. 核心流程

```mermaid
flowchart TD
    A[Product.java] -->|编译| B[Product.class 文件]
    B -->|ClassLoader| C[Class 对象]
    C --> D[Constructor]
    C --> E[Field]
    C --> F[Method]
    D --> G[newInstance]
    E --> H[get / set]
    F --> I[invoke]
```

Class 对象是反射机制的入口。

## 3. 获取 Class 对象的三种方式

```java
Class<?> clazz1 = Product.class;
Product product = new Product();
Class<?> clazz2 = product.getClass();
Class<?> clazz3 = Class.forName("com.example.entity.Product");
```

| 方式 | 适用场景 |
|---|---|
| `类名.class` | 已知具体类 |
| `object.getClass()` | 已有对象实例 |
| `Class.forName()` | 根据完整类名动态加载类 |

对于同一个类加载器加载的同一个类，上述三种方式获得同一个 Class 对象（假设对象的实际类型就是 Product）。

## 4. 核心 API

| API | 作用 |
|---|---|
| `getConstructor()` | 获取指定 public 构造方法 |
| `getDeclaredConstructor()` | 获取本类指定的构造方法 |
| `getFields()` | 获取 public 属性，包括继承的 |
| `getDeclaredFields()` | 获取本类声明的所有属性 |
| `getMethods()` | 获取 public 方法，包括继承的 |
| `getDeclaredMethods()` | 获取本类声明的所有方法 |
| `getAnnotations()` | 获取运行时可见的相关注解 |
| `Constructor.newInstance()` | 创建对象 |
| `Method.invoke()` | 动态调用方法 |
| `setAccessible(true)` | 尝试取消语言访问检查，受模块权限限制 |

## 5. 实战代码

### 5.1 定义实体类 Product.java

```java
public class Product {
    private String name;

    public Product() {}

    public Product(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
```

### 5.2–5.4 创建对象、操作属性、调用方法

```java
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class ReflectionDemo {
    public static void main(String[] args)
            throws ReflectiveOperationException {
        Class<?> clazz = Product.class;

        // 创建对象
        Constructor<?> constructor =
            clazz.getDeclaredConstructor(String.class);
        Object product = constructor.newInstance("Laptop");

        // 读取和修改 private 属性
        Field field = clazz.getDeclaredField("name");
        field.setAccessible(true);
        System.out.println(field.get(product));
        field.set(product, "Mobile Phone");
        System.out.println(field.get(product));

        // 动态调用方法
        Method setter = clazz.getMethod("setName", String.class);
        setter.invoke(product, "Tablet");
        Method getter = clazz.getMethod("getName");
        System.out.println(getter.invoke(product));
    }
}
```

预期输出：

```text
Laptop
Mobile Phone
Tablet
```

## 6. Spring Boot 和 MyBatis 中的应用

| 框架 | 应用 |
|---|---|
| Spring IoC / DI | 识别 Bean 类型、构造方法和注入点，创建和管理对象 |
| Spring AOP | 配合动态代理实现事务、权限控制、日志等横切功能 |
| MyBatis | 动态代理实现 Mapper 接口，利用反射等机制进行对象映射 |
| Jackson | 获取属性及类型信息，支持 JSON 序列化和反序列化 |

### MyBatis 工作流程

```mermaid
flowchart TD
    A[ProductMapper.findById] --> B[Mapper Dynamic Proxy]
    B --> C[SQL Execution / ResultSet]
    C --> D[Object Mapping]
    D --> E[Product Object]
```

因此，只需定义 Mapper 接口与 SQL 映射，不需要自己实现每个 Mapper 方法。

## 7. 优缺点与生产环境注意事项

| 优点 | 缺点 |
|---|---|
| 提高灵活性 | 可能产生额外性能开销 |
| 降低耦合 | 降低编译期类型检查能力 |
| 支持动态加载和调用 | 增加调试和维护难度 |
| 支持通用框架 | 可能破坏封装性 |

银行系统注意事项：

- 不允许外部请求任意指定要加载的类或执行的方法。
- 避免在高频交易路径反复查找反射元数据，可适当缓存。
- 不应通过反射绕过业务校验和权限控制。
- 明确处理反射异常并记录日志。

## 8. 高频面试题

### Q1. What is reflection in Java?

Reflection allows a Java program to inspect classes, fields, constructors and methods at runtime, and dynamically create objects or invoke methods.

### Q2. getMethod 和 getDeclaredMethod 有什么区别？

`getMethod` 获取 public 方法，包括继承的方法；`getDeclaredMethod` 获取当前类声明的方法，包括 private 方法，但不包含继承的方法。

### Q3. 反射能访问 private 属性吗？

可以尝试通过 `setAccessible(true)` 放宽访问检查，但现代 Java 模块系统可能限制此操作。

### Q4. 为什么反射可能比直接调用慢？

涉及动态查找、访问检查、间接调用等额外操作，并可能限制部分 JIT 优化。可以缓存反射元数据，减少重复查找。

### Q5. Spring 为什么需要反射？

Spring 需要在运行时识别 Bean、构造方法、依赖关系和注解，而不必提前知道所有业务类的具体实现。

### Q6. 反射和动态代理有什么区别？

反射用于动态检查和操作类及对象；动态代理用于运行时生成代理对象，从而拦截和增强方法调用。两者经常配合，但不是同一概念。

### Q7. Class.forName 和 ClassLoader.loadClass 有什么区别？

`Class.forName(String)` 默认触发类初始化；`ClassLoader.loadClass()` 通常只加载类，不主动触发初始化。

### Q8. 如何安全地使用反射？

限制可访问的类和方法，缓存元数据，避免不可信输入控制反射目标，处理异常，并优先使用成熟框架提供的机制。

## 9. 实战学习任务

- [ ] 掌握三种获取 Class 对象的方式。
- [ ] 通过反射创建 Product 对象。
- [ ] 读取和修改 private 属性。
- [ ] 通过 Method.invoke() 调用方法。
- [ ] 读取运行时保留的自定义注解（RetentionPolicy.RUNTIME）。
- [ ] 理解 MyBatis 对象映射机制。
- [ ] 理解 Spring IoC 与反射的关系。
- [ ] 用英语解释 Java Reflection。

## 10. 英文面试总结

> Java reflection is a mechanism that allows applications to inspect and manipulate classes, methods, fields, and constructors at runtime.
>
> It is widely used in enterprise frameworks such as Spring and MyBatis to support dependency injection, dynamic proxies, and object mapping.
>
> However, reflection should be used carefully because it may introduce performance overhead, security risks, and maintenance complexity.

## 11. 后续学习路线

Reflection → Dynamic Proxy → Spring IoC → Spring AOP → Transaction

重点理解技术之间的关系，以及它们在企业级 Java 应用中的实际用途，而非单纯记忆 API。
