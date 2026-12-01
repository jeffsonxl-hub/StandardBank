**Bean 的生命周期，就是一个对象从被 Spring 创建、配置和使用，到最终被销毁的整个过程。**

可以先记住这条主线：

```
实例化 → 依赖注入 → 初始化 → 使用 → 销毁
```

以一个 `OrderService` 为例，过程如下：

| 阶段              | Spring 做什么           | 常见扩展点                                                                            |
| --------------- | -------------------- | -------------------------------------------------------------------------------- |
| **1. 实例化**      | 调用构造方法或工厂方法，创建对象     | 构造方法、`@Bean` 方法                                                                  |
| **2. 依赖注入**     | 提供这个对象需要的依赖，设置字段和属性  | 构造器注入、`@Autowired`、Setter                                                        |
| **3. Aware 回调** | 让 Bean 获得容器相关信息      | `BeanNameAware`、`ApplicationContextAware`                                        |
| **4. 初始化前处理**   | Bean 后置处理器执行初始化前逻辑   | `BeanPostProcessor.postProcessBeforeInitialization()`；`@PostConstruct` 通常在此阶段被调用 |
| **5. 初始化**      | 执行 Bean 自定义的初始化逻辑    | `InitializingBean.afterPropertiesSet()` → 自定义 `initMethod`                       |
| **6. 初始化后处理**   | 后置处理器执行后续处理，可能返回代理对象 | `postProcessAfterInitialization()`；常见 AOP 代理创建位置                                 |
| **7. 使用**       | Bean 为业务提供服务         | Controller、Service 等调用                                                           |
| **8. 销毁**       | 容器关闭时执行资源清理          | `@PreDestroy` → `DisposableBean.destroy()` → 自定义 `destroyMethod`                 |

**注意：构造器注入发生在实例化过程中。** 上表把“实例化”和“依赖注入”分开，是为了便于理解；字段和 Setter 注入通常发生在对象创建之后。

下面是一个简单例子：

```java
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;

@Service
public class OrderService {

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
        System.out.println("1. 构造对象，同时注入依赖");
    }

    @PostConstruct
    public void init() {
        System.out.println("2. 依赖注入完成，执行初始化");
    }

    public void createOrder() {
        System.out.println("3. 执行业务");
    }

    @PreDestroy
    public void cleanup() {
        System.out.println("4. 容器关闭，清理资源");
    }
}
```

学习时重点理解下面几个问题：

- **构造方法和 `@PostConstruct` 有什么区别？** 构造方法用于创建对象；`@PostConstruct` 执行时，字段和 Setter 等依赖注入也已经完成，适合执行依赖这些对象的初始化操作。
- **Spring 容器里拿到的一定是原对象吗？** 不一定。启用事务、切面等功能时，拿到的可能是代理对象，由代理拦截方法调用。
- **所有 Bean 都会随启动创建吗？** 不会。普通的非懒加载单例通常随容器启动创建；懒加载单例一般在首次获取时创建。
- **所有 Bean 都由 Spring 负责销毁吗？** 不会。`prototype` Bean 创建和初始化完成后，Spring 通常不再管理其后续生命周期，清理由使用方负责。
- **程序被强制终止时，销毁回调一定执行吗？** 不一定，不能将关键业务正确性完全依赖于销毁回调。

面试时可以这样回答：**Spring 创建 Bean，完成依赖注入，执行 Aware 回调、初始化前处理、初始化方法和初始化后处理，然后交给业务使用；容器正常关闭时，对受其销毁管理的 Bean 执行清理回调。后置处理器可以在这些阶段扩展行为，例如创建 AOP 代理。**



**Aware 回调的作用，是让 Bean 主动获取 Spring 容器提供的信息或能力。**

普通依赖注入主要解决“这个 Bean 需要哪些业务对象”；Aware 接口则用于表达：“这个 Bean 需要知道自己的名字，或者需要访问容器、运行环境等基础设施。”

Bean 实现对应接口后，Spring 会在生命周期的适当阶段调用接口方法，把相关对象传进去。

|接口|Spring 传入什么|典型用途|
|---|---|---|
|`BeanNameAware`|Bean 在容器中的名字|日志标识、区分多个实例|
|`BeanFactoryAware`|所属的 `BeanFactory`|按需查找其他 Bean|
|`ApplicationContextAware`|所属的应用上下文|获取 Bean、访问资源、发布事件等|
|`EnvironmentAware`|`Environment`|读取配置属性和激活的 Profile|
|`ResourceLoaderAware`|资源加载器|加载 classpath 等位置的资源|
|`ApplicationEventPublisherAware`|事件发布器|发布应用事件|

例如，让 Bean 知道自己在容器中的名字：

```
@Component("orderService")
public class OrderService implements BeanNameAware {

    private String beanName;

    @Override
    public void setBeanName(String name) {
        this.beanName = name;
    }

    @PostConstruct
    public void init() {
        System.out.println("初始化 Bean：" + beanName);
    }
}
```

这里的执行顺序是：

```
创建 OrderService
    ↓
完成依赖注入
    ↓
Spring 调用 setBeanName("orderService")
    ↓
执行 @PostConstruct
```

因此，初始化时就能使用 Spring 提供的 Bean 名称。

**实际业务代码通常优先使用构造器注入。** 例如需要 `OrderRepository`，就直接注入它，而不是通过 `ApplicationContextAware` 获得容器后，再调用 `getBean()` 查找。这样依赖更明确，也更方便测试。

Aware 更适合框架扩展、通用组件等需要感知 Spring 容器的场景。它本身通常不承载业务初始化逻辑，而是**先接收容器信息，供后续初始化或运行时使用**。

17:51