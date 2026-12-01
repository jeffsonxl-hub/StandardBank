| 方法名（含返回值类型）                                                                | 方法的使用描述                                                                                        |
| -------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| `void sort(List<T> list)`                                                  | 按自然顺序排序，例如数字从小到大。修改原列表。                                                                        |
| `void sort(List<T> list, Comparator<? super T> c)`                         | 按指定比较器排序。修改原列表。                                                                                |
| `void reverse(List<?> list)`                                               | 反转当前元素顺序，例如 `[3, 1, 2]` 变成 `[2, 1, 3]`。                                                        |
| `void shuffle(List<?> list)`                                               | 随机打乱列表中的元素顺序。                                                                                  |
| `void swap(List<?> list, int i, int j)`                                    | 交换下标为 `i` 和 `j` 的元素。                                                                           |
| `void rotate(List<?> list, int distance)`                                  | 循环移动元素：正数向右，负数向左。修改原列表。                                                                        |
| `T max(Collection<? extends T> coll)`                                      | 返回最大元素；集合为空时抛出异常。                                                                              |
| `T max(Collection<? extends T> coll, Comparator<? super T> c)`             | 按指定比较器返回最大元素。                                                                                  |
| `T min(Collection<? extends T> coll)`                                      | 返回最小元素；集合为空时抛出异常。                                                                              |
| `T min(Collection<? extends T> coll, Comparator<? super T> c)`             | 按指定比较器返回最小元素。                                                                                  |
| `int binarySearch(List<? extends Comparable<? super T>> list, T key)`      | 二分查找，列表必须按自然顺序排好序。找到返回下标；没找到返回 `-(插入位置) - 1`。                                                  |
| `int binarySearch(List<? extends T> list, T key, Comparator<? super T> c)` | 按指定比较器进行二分查找，列表必须事先按该规则排序。返回规则同上。                                                              |
| `int frequency(Collection<?> coll, Object obj)`                            | 返回指定元素出现的次数。                                                                                   |
| `boolean disjoint(Collection<?> c1, Collection<?> c2)`                     | 两个集合没有共同元素返回 `true`，否则返回 `false`。                                                              |
| `boolean addAll(Collection<? super T> c, T... elements)`                   | 一次添加多个元素；目标集合发生变化时返回 `true`。                                                                   |
| `boolean replaceAll(List<T> list, T oldVal, T newVal)`                     | 替换所有匹配的元素；只要找到至少一个匹配项，就返回 `true`，即使新旧值相同。                                                      |
| `void fill(List<? super T> list, T obj)`                                   | 将所有已有位置替换为指定对象，不增加列表长度。                                                                        |
| `void copy(List<? super T> dest, List<? extends T> src)`                   | 将源列表元素复制到目标列表对应位置。目标列表的 `size()` 必须不小于源列表。                                                     |
| `int indexOfSubList(List<?> source, List<?> target)`                       | 返回子列表第一次连续出现的起始下标；找不到返回 `-1`。                                                                  |
| `int lastIndexOfSubList(List<?> source, List<?> target)`                   | 返回子列表最后一次连续出现的起始下标；找不到返回 `-1`。                                                                 |
| `List<T> emptyList()`                                                      | 返回不可修改的空 List。                                                                                 |
| `Set<T> emptySet()`                                                        | 返回不可修改的空 Set。                                                                                  |
| `Map<K, V> emptyMap()`                                                     | 返回不可修改的空 Map。                                                                                  |
| `Set<T> singleton(T obj)`                                                  | 返回只包含一个元素的不可修改 Set。                                                                            |
| `List<T> singletonList(T obj)`                                             | 返回只包含一个元素的不可修改 List。                                                                           |
| `Map<K, V> singletonMap(K key, V value)`                                   | 返回只包含一个键值对的不可修改 Map。                                                                           |
| `List<T> nCopies(int n, T obj)`                                            | 返回包含 `n` 个相同对象引用的不可修改列表。                                                                       |
| `List<T> unmodifiableList(List<? extends T> list)`                         | 返回原列表的只读视图；原列表变化时，视图也会变化。                                                                      |
| `Set<T> unmodifiableSet(Set<? extends T> set)`                             | 返回原 Set 的只读视图。                                                                                 |
| `Map<K, V> unmodifiableMap(Map<? extends K, ? extends V> map)`             | 返回原 Map 的只读视图。                                                                                 |
| `List<T> synchronizedList(List<T> list)`                                   | 返回同步包装的 List；遍历和复合操作仍需按要求同步。(简单记：**单次 `add`、`get` 等操作包装类会加锁；遍历或“先判断再操作”这类多步操作，要对 `list` 加锁。**) |
| `Set<T> synchronizedSet(Set<T> set)`                                       | 返回同步包装的 Set；遍历时通常需要手动同步。                                                                       |
| `Map<K, V> synchronizedMap(Map<K, V> map)`                                 | 返回同步包装的 Map；遍历其集合视图时通常需要对返回的 Map 手动同步。                                                         |
| `Comparator<T> reverseOrder()`                                             | 返回与自然顺序相反的比较器。                                                                                 |
| `Comparator<T> reverseOrder(Comparator<T> c)`                              | 返回与指定比较器顺序相反的比较器。                                                                              |
- 以上省略了方法声明中的泛型前缀；按自然顺序执行的 `sort()`、`max()`、`min()` 要求元素支持 `Comparable`。
- 注意：`sort()`、`reverse()`、`fill()` 等方法会修改原列表，对不可修改的列表执行这些操作可能抛出 `UnsupportedOperationException`。