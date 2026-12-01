`record` 是 Java 用来定义**数据载体类**的语法，Java 16 正式引入。你的项目使用 Java 17，可以直接使用。

例如前面的代码：

```
public record Product(Long id, String name) {
}
```

表示：定义一个 `Product` 类型，它包含 `id` 和 `name` 两项数据。

**1. 它帮你自动生成什么？**

如果使用普通类，你通常需要写字段、构造器、访问方法，以及 `equals()`、`hashCode()`、`toString()`。

使用 `record`：

```
public record Product(Long id, String name) {
}
```

编译器会自动提供：

```
// 构造器
new Product(1L, "Book");

// 访问方法：注意没有 get 前缀
product.id();
product.name();

// 根据各个组件生成的方法
product.equals(other);
product.hashCode();
product.toString();
```

使用示例：

```
Product product = new Product(1L, "Book");

System.out.println(product.id());    // 1
System.out.println(product.name());  // Book
System.out.println(product);         // Product[id=1, name=Book]
```

**2. 默认按照数据比较是否相等**

```
Product first = new Product(1L, "Book");
Product second = new Product(1L, "Book");

System.out.println(first == second);      // false：不同对象
System.out.println(first.equals(second)); // true：同类型且数据相等
```

普通类如果没有重写 `equals()`，默认比较对象身份；record 会生成基于组件的相等性判断。

**3. 数据创建后不能重新赋值**

record 的组件对应 `private final` 字段，没有自动生成的 setter：

```
Product product = new Product(1L, "Book");

// 不存在这个方法
// product.setName("Java Book");
```

要表示修改后的数据，通常创建新对象：

```
Product updated = new Product(product.id(), "Java Book");
```

但需要注意：**record 只保证字段引用不能重新赋值，不保证引用对象内部不能变化。**

```
public record Order(List<String> items) {
}

List<String> items = new ArrayList<>();
items.add("Book");

Order order = new Order(items);

items.add("Pen");

System.out.println(order.items()); // [Book, Pen]
```

如果希望列表也不能被外部修改，可以做防御性复制：

```
public record Order(List<String> items) {

    public Order {
        items = List.copyOf(items);
    }
}
```

这里复制的是列表结构；如果元素本身是可变对象，仍需进一步考虑。

**4. 可以在构造时检查数据**

record 支持一种简洁的构造器，叫**紧凑构造器**：

```
public record Product(Long id, String name) {

    public Product {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("id 必须大于 0");
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name 不能为空");
        }

        name = name.trim();
    }
}
```

使用：

```
Product product = new Product(1L, " Book ");

System.out.println(product.name()); // Book

new Product(-1L, "Book"); // 抛出异常
```

紧凑构造器中不需要自己写：

```
this.id = id;
this.name = name;
```

编译器会在构造器代码执行完成后自动赋值。因此可以先校验或调整参数。

**5. 可以添加业务辅助方法**

```
public record Product(Long id, String name) {

    public String displayName() {
        return id + " - " + name;
    }
}
```

```
Product product = new Product(1L, "Book");

System.out.println(product.displayName()); // 1 - Book
```

record 也可以实现接口，但不能继承其他类，也不能被其他类继承。

**6. 在 Spring Boot 中适合用在哪里？**

非常适合用作请求和响应 DTO：

```
public record CreateProductRequest(
    String name,
    BigDecimal price
) {
}
```

```
public record ProductResponse(
    Long id,
    String name,
    BigDecimal price
) {
}
```

Controller 中：

```
@PostMapping("/products")
public ProductResponse create(
    @RequestBody CreateProductRequest request
) {
    return new ProductResponse(
        1L,
        request.name(),
        request.price()
    );
}
```

对应请求：

```
{
  "name": "Book",
  "price": 99.00
}
```

对应响应：

```
{
  "id": 1,
  "name": "Book",
  "price": 99.00
}
```

选型时可以这样判断：

|场景|是否适合 record|
|---|---|
|API 请求、响应 DTO|适合|
|查询结果、方法返回的组合数据|适合|
|配置数据对象|适合|
|需要不断修改字段的对象|普通类更合适|
|常规 JPA 实体|使用普通实体类|

**你当前可以先把 record 理解为：一个自动生成构造器、访问方法和数据比较方法，并且字段不可重新赋值的数据类。**

18:33