# Intersection of Two Arrays（两个数组的交集）— LeetCode 349

## 题目

给定两个整数数组 `nums1` 和 `nums2`，返回共同拥有的数字。结果不能重复，顺序不限。

示例：`[1, 2, 2, 1]` 与 `[2, 2]` 返回 `[2]`；`[4, 9, 5]` 与 `[9, 4, 9, 8, 4]` 返回 `[4, 9]`（顺序可不同）。

## 用户的答案（正确）

```java
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public static int[] intersection(int[] nums1, int[] nums2) {
    List<Integer> rt = new ArrayList<>();
    Set<Integer> set_1 = new HashSet<>();
    for (int num : nums1) {
        set_1.add(num);
    }
    Set<Integer> set_2 = new HashSet<>();
    for (int num : nums2) {
        set_2.add(num);
    }
    for (int num : set_1) {
        if (set_2.contains(num)) {
            rt.add(num);
        }
    }
    return rt.stream().mapToInt(x -> x).toArray();
}
```

## 解题思路

1. 两个数组分别放入 `HashSet`，去掉重复数字。
2. 遍历第一个集合，判断数字是否也在第二个集合中。
3. 两边都有就加入结果列表。因为遍历的是去重后的集合，每个数字只会加入一次。
4. `stream().mapToInt(x -> x).toArray()` 将 `List<Integer>` 转成 `int[]`，需要 Java 8 或以上。

`HashSet` 不保证顺序，但题目允许任意顺序，所以没有问题。

时间平均 **O(n + m)**，额外空间 **O(n + m)**，`n`、`m` 是两个数组的长度。

验证：手动推演题目两个示例及没有交集时返回空数组的情况；未编译或运行。
