# 001 — Two Sum

## Original question

You are given an array of integers `nums` and an integer `target`, return indices of the two numbers such that they add up to `target`.

You may assume that each input would have exactly one solution, and you may not use the same element twice. You can return the answer in any order.

## User's answer

```java
public static int[] twoSum(int[] nums, int target) {
    int[] rt = new int[2];
    int len = nums.length;
    for (int i = 0; i < len; i++) {
        for (int j = i + 1; j < len; j++) {
            if (nums[i] + nums[j] == target) {
                rt[0] = i;
                rt[1] = j;
            }
        }
    }
    return rt;
}
```

This straightforward approach checks every pair. It can stop immediately when it finds the answer.

## Simplified solution

```java
public static int[] twoSum(int[] nums, int target) {
    for (int i = 0; i < nums.length; i++) {
        for (int j = i + 1; j < nums.length; j++) {
            if ((long) nums[i] + nums[j] == target) {
                return new int[] {i, j};
            }
        }
    }
    return new int[0];
}
```

The final return is required by Java but is not reached when the input has the guaranteed solution. The `(long)` cast keeps addition correct even for large integers.

## Problem-solving ideas

- Use two loops to try each pair of numbers.
- Start `j` at `i + 1` to avoid using the same element twice or checking a pair twice.
- Return the two indices immediately when their values add up to the target.

Example: `[2, 7, 11, 15]`, target `9` → indices `[0, 1]` because `2 + 7 = 9`.

Time: **O(n²)**. Extra space: **O(1)**, where `n` is the array length.

Verification: manually traced the standard example and duplicate values `[3, 3]` with target `6`; not compiled or executed.

## 方法二：HashMap（用户提供）

```java
import java.util.HashMap;

public static int[] twoSum_new(int[] nums, int target) {
    HashMap<Integer, Integer> map = new HashMap<>();
    for (int i = 0; i < nums.length; i++) {
        int complement = target - nums[i];
        if (map.get(complement) != null) {
            return new int[]{map.get(complement), i};
        }
        map.put(nums[i], i);
    }
    return new int[]{};
}
```

### 解题思路

核心：**遍历一个数时，查找之前是否出现过它需要的另一个数。**

1. 用 `HashMap` 保存已经遍历的数：key 是数值，value 是下标。
2. 对当前数 `nums[i]`，计算需要的另一个数 `complement = target - nums[i]`。
3. 如果 map 中存在 `complement`，直接返回它的下标和当前下标 `i`。
4. 否则，把当前数及其下标存入 map，继续遍历。

例如：`nums = [2, 7, 11, 15]`，`target = 9`。

- 遇到 `2`：需要 `7`，map 中没有，存入 `2 → 0`。
- 遇到 `7`：需要 `2`，map 中有，返回 `[0, 1]`。

**为什么先查找，再存入？** 避免把当前元素当成两个元素使用。对于 `[3, 3]`、目标 `6`，第一个 `3` 先存入，第二个 `3` 才找到它，返回两个不同下标。

时间复杂度：平均 **O(n)**；额外空间：**O(n)**。相比双循环，用空间换取更快的查找。

注意：这份原代码假设 `target - nums[i]` 不会超出 `int` 范围；如果题目允许极大整数，需要用 `long` 计算并检查范围。

验证：已手动推演上述示例和 `[3, 3]` 的情况，未编译或运行。
