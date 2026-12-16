# Move Zeroes（移动零）— LeetCode 283

## 题目

给定整数数组 `nums`，把所有 `0` 移到末尾，保持非零数字的原有顺序。直接修改原数组，不创建新数组。

示例：`[0, 1, 0, 3, 12] → [1, 3, 12, 0, 0]`；`[0] → [0]`。

## Java solution

```java
public static void moveZeroes(int[] nums) {
    int index = 0;

    for (int i = 0; i < nums.length; i++) {
        if (nums[i] != 0) {
            nums[index] = nums[i];
            index++;
        }
    }

    while (index < nums.length) {
        nums[index] = 0;
        index++;
    }
}
```

## 用户的答案（正确）

```java
public static void moveZeros(int[] nums) {
    int idx = 0;
    for (int i = 0; i < nums.length; i++) {
        if (nums[i] != 0) {
            nums[idx] = nums[i];
            idx++;
        }
    }
    for (int i = idx; i < nums.length; i++) {
        nums[i] = 0;
    }
}
```

两个 `for` 前后执行：先按原顺序写入非零数字，再从 `idx` 开始补零。逻辑正确，不需要修改；提交 LeetCode 时方法名应使用题目指定的 `moveZeroes`。

## 解题思路

1. `index` 记录下一个非零数字应放的位置，从 `0` 开始。
2. 第一个循环从左到右扫描，遇到非零数字就写到 `nums[index]`，再让 `index++`。这样保留原有顺序。
3. 第二个循环把剩余位置全部填成 `0`。

例如 `[0, 1, 0, 3, 12]`，依次把 `1`、`3`、`12` 写到前三个位置，再把后两个位置设为 `0`，得到 `[1, 3, 12, 0, 0]`。

写入位置 `index` 始终不超过当前扫描位置 `i`，因此不会覆盖尚未读取的数字。不需要交换或新建数组。

## 复杂度与验证

时间 **O(n)**；额外空间 **O(1)**，`n` 为数组长度。两个循环前后执行，不是嵌套。

验证：手动推演题目两个示例，以及全零 `[0, 0]`、无零 `[1, 2]`、末尾为零 `[1, 0]`；未编译或运行。
