# Search Insert Position（搜索插入位置）— LeetCode 35

## 题目

给定非空、升序、无重复数字的数组 `nums` 和目标值 `target`。找到则返回下标，找不到则返回保持有序时应插入的位置。不需要实际插入，要求 O(log n) 时间。

示例：`[1, 3, 5, 6]`，目标 5、2、7 分别返回 2、1、4。

## 用户尝试中的问题

- `els if` 应为 `else if`，否则无法编译。
- 使用 `right = mid - 1`、`left = mid + 1` 排除中点时，循环应使用 `left <= right`，确保最后一个候选位置也被检查。例如 `[1]`、目标 1，原循环不执行，最终错误返回 -1。
- `if (right == left + 1) return right;` 不能确定目标位置。例如 `[1, 3, 5, 6, 8]`、目标 6，第一次比较后 `left = 3, right = 4`，会错误返回 4，正确下标为 3。
- 找不到时应该返回 `left`，而不是 -1。开头的两个范围判断可以省去。

## 修正后的代码

```java
public static int searchInsert(int[] nums, int target) {
    int left = 0, right = nums.length - 1;

    while (left <= right) {
        int mid = left + (right - left) / 2;
        if (nums[mid] == target) return mid;

        if (nums[mid] < target) {
            left = mid + 1;
        } else {
            right = mid - 1;
        }
    }

    return left;
}
```

## 解题思路

沿用普通二分查找，找到目标就返回。找不到时，`left` 左边的数都小于目标，`left` 及其右边的数都大于目标，因此 `left` 正好是插入位置。

例如 `[1, 3, 5, 6]`、目标 2：先比较下标 1 的 3，令 `right = 0`；再比较下标 0 的 1，令 `left = 1`。循环结束，返回 1。

目标比所有数字小，最终 `left = 0`；比所有数字大，最终 `left = nums.length`。不需要额外判断。

时间 **O(log n)**，额外空间 **O(1)**，`n` 为数组长度。

验证：手动推演题目示例及上述两个反例，未编译或运行。
