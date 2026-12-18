# Binary Search（二分查找）— LeetCode 704

## 题目

给定升序、无重复数字的整数数组 `nums` 和目标值 `target`，返回目标下标，不存在则返回 `-1`。要求时间 O(log n)。

示例：`[-1, 0, 3, 5, 9, 12]`，目标 `9` 返回 `4`，目标 `2` 返回 `-1`。

## Java solution

```java
public static int search(int[] nums, int target) {
    int left = 0, right = nums.length - 1;

    while (left <= right) {
        int mid = left + (right - left) / 2;

        if (nums[mid] == target) {
            return mid;
        } else if (nums[mid] < target) {
            left = mid + 1;
        } else {
            right = mid - 1;
        }
    }

    return -1;
}
```

## 解题思路

每次检查中间数字，利用数组有序的特点排除一半：

- 相等：直接返回下标。
- 中间数字小于目标：目标只能在右边，更新 `left = mid + 1`。
- 中间数字大于目标：目标只能在左边，更新 `right = mid - 1`。

`left <= right` 保证只剩一个数字时也会检查。循环结束说明搜索范围已空，返回 `-1`。

`left + (right - left) / 2` 计算中点，同时避免直接相加可能溢出。

时间 **O(log n)**，额外空间 **O(1)**，`n` 为数组长度。

验证：手动推演题目示例、单元素命中及未命中；未编译或运行。

## 用户练习中的两个问题

1. 中点写成了 `left + (left + right) / 2`，应改为 `left + (right - left) / 2`。前者可能超出搜索范围，例如 `left = 3, right = 5` 时得到 7，正确中点是 4。
2. 方法末尾缺少 `return -1;`，搜索结束没有找到目标时必须返回，否则编译失败。

其他部分（`left <= right`、`left = mid + 1`、`right = mid - 1`）正确。相等时已经返回，因此最后的 `else if (nums[mid] > target)` 可以直接写成 `else`。

以上为代码审阅和手动推演，未运行用户代码。
