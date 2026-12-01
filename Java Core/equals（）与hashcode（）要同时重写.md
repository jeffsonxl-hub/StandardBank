**在 Java 中只要重写了 `equals()`，就应该同时重写 `hashCode()`。** 这不是语法强制，而是必须遵守的对象契约，否则在 `HashMap`、`HashSet`、`Hashtable` 等基于哈希的集合中会出现严重问题。

### 核心契约

Java 对 `equals()` 和 `hashCode()` 的约定是：

1. **如果两个对象 `equals()` 返回 true，那么它们的 `hashCode()` 必须相等。**
    
2. 如果两个对象 `hashCode()` 相等，`equals()` 不一定为 true。
    
3. 同一个对象多次调用 `hashCode()`，在参与比较的字段没变时，应返回相同值。
    

重写 `equals()` 后，如果不重写 `hashCode()`，就会违反第 1 条。

### 不重写会怎样？

`Object.hashCode()` 默认通常基于对象身份/内存地址。假设：

java

class User {
    String id;
    User(String id) { this.id = id; }
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User)) return false;
        User user = (User) o;
        return Objects.equals(id, user.id);
    }
    // 没有重写 hashCode()
}

两个对象逻辑上相等：

java

User u1 = new User("1001");
User u2 = new User("1001");
System.out.println(u1.equals(u2)); // true

但它们的 `hashCode()` 很可能不同。于是：

java

Set<User> set = new HashSet<>();
set.add(u1);
set.add(u2);
System.out.println(set.size()); // 可能是 2，而不是 1

因为 `HashSet` 先用 `hashCode()` 定位桶，再用 `equals()` 比较。两个对象散列到不同桶，`equals()` 根本没机会比较，于是被当成两个不同元素。

`HashMap` 更典型：

java

Map<User, String> map = new HashMap<>();
map.put(new User("1001"), "Alice");
System.out.println(map.get(new User("1001"))); // 可能输出 null

你放进去的 key 和查询用的 key 逻辑相等，但哈希值不同，`HashMap` 找不到对应桶，导致 `get()` 失败。

### 正确写法

java

class User {
    private String id;
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        User user = (User) o;
        return Objects.equals(id, user.id);
    }
    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

`equals()` 和 `hashCode()` 应使用**同一组参与逻辑相等的字段**。比如 `equals()` 比较 `id`，`hashCode()` 也应基于 `id`。

### 一句话总结

**重写 `equals()` 是为了定义“两个对象逻辑上是否相等”；重写 `hashCode()` 是为了让逻辑相等的对象在哈希集合中落到同一个桶里。** 只重写 `equals()` 不重写 `hashCode()`，会破坏 Java 契约，导致 `HashMap`、`HashSet` 查找、去重、删除等行为异常。

另外，如果类**不会作为哈希集合的 key，也不会放入 `HashSet`**，技术上不重写 `hashCode()` 可能暂时看不出问题，但这是坏习惯，也违反契约。实际开发中应始终成对重写。