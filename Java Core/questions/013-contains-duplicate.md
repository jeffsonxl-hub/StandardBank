# Contains Duplicate（存在重复元素）— LeetCode 217

## 题目

给定整数数组 `nums`，有数字出现至少两次就返回 `true`，否则返回 `false`。

示例：`[1, 2, 3, 1] → true`；`[1, 2, 3, 4] → false`。

## 用户的尝试

```java
public static boolean containsDuplicate(int[] nums) {
    int len = nums.length;
    Set<Integer> set = Set.copyOf(Arrays.asList(nums));
    return len == set.size();
}
```

问题：

- `nums` 是基本类型数组 `int[]`，`Arrays.asList(nums)` 把整个数组作为一个元素，得到 `List<int[]>`，并不会得到 `List<Integer>`。因此上述赋值无法编译。
- 去重后数量小于原数量才表示存在重复，应使用 `nums.length != set.size()`。

## 修正后的代码

```java
import java.util.HashSet;
import java.util.Set;

public static boolean containsDuplicate(int[] nums) {
    Set<Integer> set = new HashSet<>();
    for (int num : nums) {
        set.add(num);
    }
    return nums.length != set.size();
}
```

## 解题思路

把每个数字放入不保存重复元素的 `HashSet`。如果集合大小小于数组长度，说明有重复数字；相等则没有重复。

例如 `[1, 2, 3, 1]`：数组长度为 4，集合为 `{1, 2, 3}`，大小为 3，因此返回 `true`。

时间平均 **O(n)**，额外空间 **O(n)**，`n` 为数组长度。

验证：手动推演两个示例及 `[1] → false`、`[1, 1] → true`；未编译或运行。
