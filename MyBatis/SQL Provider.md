
```java
@Mapper
public interface ProductMapper {

    @SelectProvider(type = ProductSqlProvider.class, method = "buildSql")
    List<Product> findByIds(@Param("ids") List<Long> ids);
}
```

在 Java 中生成 SQL：

```java
public class ProductSqlProvider {

    public static String buildSql(
            Map<String, Object> params) {

        List<Long> ids = (List<Long>) params.get("ids");

        if (ids == null || ids.isEmpty()) {
            return "SELECT id, name, price, stock FROM products WHERE 1 = 0";
        }

        String placeholders = IntStream.range(0, ids.size())
                .mapToObj(i -> "#{ids[" + i + "]}")
                .collect(Collectors.joining(", "));

        return "SELECT id, name, price, stock " +
               "FROM products WHERE id IN (" +
               placeholders + ")";
    }
}
```

假设传入：

```
List.of(1L, 3L, 5L)
```

Java 会生成：

```
SELECT id, name, price, stock
FROM products
WHERE id IN (#{ids[0]}, #{ids[1]}, #{ids[2]})
```

随后 MyBatis 会把这些参数转换成 JDBC 的 `?` 占位符，并绑定实际的 ID 值。

**这里有一个关键区别：**

- `@SelectProvider`：Java 负责生成 SQL，MyBatis 负责解析参数并执行。
    
- `${sql}`：直接插入 SQL 文本，通常存在 SQL 注入风险。
    

所以，**我更推荐你使用** `@SelectProvider`**，并在 Java 中生成包含** `#{}` **参数占位符的 SQL，而不是把实际数据值拼接进去。**