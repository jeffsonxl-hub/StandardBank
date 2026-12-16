# Palindrome Number（回文数）— LeetCode 9

## 题目

给定整数 `x`，判断它是否为回文数，返回 `true` 或 `false`。回文数正着读和倒着读相同，负数不是回文数。

示例：`121 → true`，`-121 → false`，`10 → false`。

## 用户的尝试

```java
public static boolean isPalindrome(int x) {
    String s = String.valueOf(Math.abs(x));
    int left = 0, right = s.length() - 1;
    while (left < right) {
        if (s.charAt(left) != s.charAt(right)) {
            return false;
        }
    }
    return true;
}
```

需要修正两点：

- 比较相同后没有移动下标，例如 `121` 会一直比较首尾，陷入死循环。
- 不能用 `Math.abs` 忽略负号，否则 `-121` 会被当成 `121`。负数直接返回 `false`。

## 修正后的代码

```java
public static boolean isPalindrome(int x) {
    if (x < 0) {
        return false;
    }

    String s = String.valueOf(x);
    int left = 0, right = s.length() - 1;

    while (left < right) {
        if (s.charAt(left) != s.charAt(right)) {
            return false;
        }
        left++;
        right--;
    }

    return true;
}
```

## 解题思路

把数字转为字符串，从首尾向中间比较。发现不同就返回 `false`；相同就移动两个下标。全部比较通过后返回 `true`。奇数位中间的字符不用比较，偶数位也使用同一套逻辑。

时间 **O(d)**，空间 **O(d)**，`d` 为十进制位数。

验证：手动推演 `121`、`1221`、`-121`、`10` 和 `0`，未编译或运行。
