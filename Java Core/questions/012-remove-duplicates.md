# Remove Duplicates from Sorted Array — LeetCode 26

## 题目

给定非空、升序排列的整数数组 `nums`，原地去重，返回不同数字的数量 `k`。数组前 `k` 个位置保存去重结果，后面内容不用管，不创建新数组。

示例：`[1, 1, 2] → k = 2`，前两位为 `[1, 2]`。

## 用户的尝试

```java
public static int removeDuplicates(int[] nums) {
    int idx = 0;
    int temp = -1
    for (int i = 0; i < nums.length; i++) {
        if (nums[i] != temp) {
            nums[idx] = nums[i];
            temp = nums[i];
            idx++;
        }
    }
    return idx + 1;
}
```

需要修正：

- `int temp = -1` 后缺少分号，无法编译。
- `-1` 也可能是输入数字，例如 `[-1, -1, 0]` 会漏掉 `-1`。不能用它代表“尚未读取”。
- 每保留一个数字都会执行 `idx++`，所以原写法的 `idx` 已经是数量，不能再加 1。

## 修正后的代码

保留第一个数字，让 `temp` 从真实的第一个值开始，之后从下标 1 遍历。

```java
public static int removeDuplicates(int[] nums) {
    int idx = 1;
    int temp = nums[0];

    for (int i = 1; i < nums.length; i++) {
        if (nums[i] != temp) {
            nums[idx] = nums[i];
            temp = nums[i];
            idx++;
        }
    }

    return idx;
}
```

## 解题思路

数组有序，相同数字一定相邻。第一个数字直接保留，后面遇到不同的数字才写入 `nums[idx]`，同时更新 `temp` 并增加 `idx`。

`idx` 既是下一个写入位置，也是已保留数字的数量。

例如 `[1, 1, 2]`：先保留第一个 `1`，`idx = 1`；跳过第二个 `1`；将 `2` 写入下标 1，`idx = 2`，最终返回 2。

时间 **O(n)**，额外空间 **O(1)**，`n` 为数组长度。

验证：手动推演 `[1, 1, 2]`、`[-1, -1, 0]`、`[1]` 和 `[1, 1]`；未编译或运行。
