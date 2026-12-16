# Reverse String（反转字符串）— LeetCode 344

## 题目

给定字符数组 `char[] s`，直接修改原数组，将字符顺序反转，不创建另一个数组。

例如：`['h', 'e', 'l', 'l', 'o'] → ['o', 'l', 'l', 'e', 'h']`。

## 用户的答案（正确）

```java
public static void reverseString(char[] s) {
    int left = 0, right = s.length - 1;
    while (left < right) {
        char temp = s[left];
        s[left] = s[right];
        s[right] = temp;
        left++;
        right--;
    }
}
```

## 解题思路

从首尾开始交换字符，每次让 `left` 向右移动、`right` 向左移动，直到相遇或交错。

- 用 `temp` 暂存左边字符，避免交换时覆盖原值。
- 不需要单独计算中间点，也不需要区分奇偶长度。
- 直接修改原数组，因此方法返回类型为 `void`。

例如 `hello`：交换 `h` 和 `o` 得到 `oellh`，再交换 `e` 和 `l` 得到 `olleh`，中间的 `l` 不动。

时间：**O(n)**；额外空间：**O(1)**，`n` 为数组长度。

验证：手动推演 `hello → olleh`、`ab → ba`、单字符保持不变；未编译或运行。
