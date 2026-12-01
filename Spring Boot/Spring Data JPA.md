JPA 的核心是：**把 Java 对象映射到数据库表，通过操作对象完成数据读写。** 下面以 Spring Boot 中的常见用法为例。

**1. 先区分三个概念**

|名称|作用|
|---|---|
|JPA|持久化规范，定义实体映射、查询、生命周期等规则|
|Hibernate|JPA 的一种实现|
|Spring Data JPA|在 JPA 之上封装 Repository，简化数据库操作|

通常调用关系是：`Service → Repository → Hibernate → 数据库`。

**2. 定义实体：类对应表，属性对应列**

```java
import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    private Integer age;

    @Version
    private Long version;

    protected User() {}

    public User(String name, Integer age) {
        this.name = name;
        this.age = age;
    }

    public void setName(String name) {
        this.name = name;
    }

    // 省略其他 getter/setter
}
```

常用注解：

|注解|用途|
|---|---|
|`@Entity`|声明实体|
|`@Table`|指定表名|
|`@Id`|声明主键|
|`@GeneratedValue`|配置主键生成策略，需要匹配数据库|
|`@Column`|配置列名、长度、是否允许为空|
|`@Transient`|属性不参与数据库映射|
|`@Enumerated(EnumType.STRING)`|按枚举名称保存|
|`@Version`|乐观锁版本字段，检测并发修改|

实体需要 `public` 或 `protected` 的无参构造器。详见 [JPA 实体文档](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/Entity.html)。

**3. 定义 Repository：获得基础 CRUD**

```java
public interface UserRepository extends JpaRepository<User, Long> {
}
```

`User` 是实体类型，`Long` 是主键类型。

```java
// 新增
User saved = repository.save(new User("张三", 20));

// 按主键查询
User user = repository.findById(1L)
        .orElseThrow(() -> new IllegalArgumentException("用户不存在"));

// 查询全部
List<User> users = repository.findAll();

// 判断是否存在
boolean exists = repository.existsById(1L);

// 删除
repository.deleteById(1L);
```

注意：`save()` 可能调用 `persist()` 或 `merge()`，**不代表立即执行 SQL，也不代表事务已经提交**。详见 [实体保存机制](https://docs.spring.io/spring-data/jpa/reference/jpa/entity-persistence.html)。

**4. 查询：从方法名到自定义 SQL**

简单条件可以直接写方法名：

```java
public interface UserRepository extends JpaRepository<User, Long> {

    List<User> findByName(String name);

    List<User> findByAgeGreaterThan(Integer age);

    List<User> findByNameContainingAndAgeGreaterThan(
            String keyword, Integer age);

    boolean existsByName(String name);
}
```

复杂条件可以使用 JPQL：

```java
@Query("select u from User u where u.age >= :age")
List<User> findAdults(@Param("age") Integer age);
```

**JPQL 写实体名和属性名**，例如 `User`、`age`；原生 SQL 写数据库表名和列名：

```java
@Query(value = "select * from users where age >= :age",
       nativeQuery = true)
List<User> findAdultsNative(@Param("age") Integer age);
```

分页与排序：

```java
Pageable pageable = PageRequest.of(
        0, 10, Sort.by("age").descending());

Page<User> page = repository.findAll(pageable);

List<User> content = page.getContent();
long total = page.getTotalElements();
```

页码从 `0` 开始。查询方式参见 [Spring Data JPA 查询文档](https://docs.spring.io/spring-data/jpa/reference/jpa/query-methods.html)。

**5. 事务与更新：理解“脏检查”**

通常在 Service 层定义业务事务：

```java
@Service
public class UserService {

    private final UserRepository repository;

    public UserService(UserRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void rename(Long id, String newName) {
        User user = repository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("用户不存在"));

        user.setName(newName);
    }
}
```

在同一个事务中查询出的实体处于**受管状态**。修改属性后，JPA 会在刷新持久化上下文时检测变化并同步到数据库，这就是脏检查，因此上例不必再次调用 `save()`。

脱离持久化上下文的对象不会自动同步。批量 JPQL 更新则通常需要 `@Modifying`，并在事务中执行。参见 [Spring Data JPA 事务说明](https://docs.spring.io/spring-data/jpa/reference/jpa/transactions.html)。

**6. 表关联：用对象表示外键关系**

例如多个订单属于一个用户：

```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "user_id")
private User user;
```

用户对应多个订单：

```java
@OneToMany(mappedBy = "user")
private List<Order> orders = new ArrayList<>();
```

这里 `Order.user` 是关联维护方，负责外键；`mappedBy = "user"` 指向的是 Java 属性名。`cascade` 控制操作是否传播，`fetch` 控制关联数据如何加载，两者作用不同。参见 [关联映射文档](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/ManyToOne.html)。

学习时优先掌握这条主线：**实体映射 → Repository CRUD → 条件查询与分页 → 事务和脏检查 → 关联映射**。其中，“实体是否受管”和“事务什么时候提交”是理解 JPA 行为的关键。


**复合主键的用法**
如果实体使用**复合主键（多个字段共同组成主键）**，JPA 支持两种方式：

|方式|写法|
|---|---|
|`@EmbeddedId`|把主键字段封装到一个对象中|
|`@IdClass`|主键字段直接放在实体中，另定义主键类|

下面以 `@EmbeddedId` 为例。假设订单明细表用 **订单 ID + 商品 ID** 作为主键：

```sql
CREATE TABLE order_item (
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    PRIMARY KEY (order_id, product_id)
);
```

**1. 定义复合主键类**

用 `@Embeddable` 声明，并实现 `equals()` 和 `hashCode()`，让两个主键对象能按字段值判断相等。以下采用兼容常见 JPA 版本的普通类写法。[官方说明](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/embeddedid)

```java
import jakarta.persistence.*;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class OrderItemId implements Serializable {

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "product_id")
    private Long productId;

    public OrderItemId() {}

    public OrderItemId(Long orderId, Long productId) {
        this.orderId = orderId;
        this.productId = productId;
    }

    public Long getOrderId() {
        return orderId;
    }

    public Long getProductId() {
        return productId;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof OrderItemId)) return false;
        OrderItemId other = (OrderItemId) obj;
        return Objects.equals(orderId, other.orderId)
                && Objects.equals(productId, other.productId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderId, productId);
    }
}
```

**2. 在实体中使用 `@EmbeddedId`**

```java
@Entity
@Table(name = "order_item")
public class OrderItem {

    @EmbeddedId
    private OrderItemId id;

    @Column(nullable = false)
    private Integer quantity;

    protected OrderItem() {}

    public OrderItem(OrderItemId id, Integer quantity) {
        this.id = id;
        this.quantity = quantity;
    }

    // 省略 getter/setter
}
```

这里整个 `id` 对象代表主键，不需要再给里面的字段标 `@Id`。

**3. Repository 的主键类型改为复合主键类**

原来的：

```java
JpaRepository<User, Long>
```

现在变成：

```java
public interface OrderItemRepository
        extends JpaRepository<OrderItem, OrderItemId> {

    // 查询某个订单的所有明细
    List<OrderItem> findById_OrderId(Long orderId);
}
```

`findById_OrderId` 表示沿着 `OrderItem.id.orderId` 查询。

**4. 保存、查询和删除**

```java
OrderItemId id = new OrderItemId(1001L, 2001L);

// 保存
repository.save(new OrderItem(id, 3));

// 根据完整复合主键查询
Optional<OrderItem> item = repository.findById(id);

// 根据完整复合主键删除
repository.deleteById(id);

// 只按主键中的 orderId 查询
List<OrderItem> items = repository.findById_OrderId(1001L);
```

**关键变化就是：实体的主键从 `Long` 变成了 `OrderItemId`，Repository 的第二个泛型参数也跟着改变。** 保存前通常需要填好全部主键字段，持久化后不要修改主键值。