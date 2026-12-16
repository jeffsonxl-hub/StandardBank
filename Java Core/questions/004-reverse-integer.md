# 004 — Reverse Integer

## Original question

Given a signed 32-bit integer `x`, return `x` with its digits reversed. If reversing `x` causes the value to go outside the signed 32-bit integer range `[-2^31, 2^31 - 1]`, then return `0`.

Assume the environment does not allow you to store 64-bit integers (signed or unsigned).

## Java solution

```java
public int reverse(int x) {
    int result = 0;

    while (x != 0) {
        int digit = x % 10;
        x /= 10;

        if (result > 214748364 || (result == 214748364 && digit > 7)) {
            return 0;
        }
        if (result < -214748364 || (result == -214748364 && digit < -8)) {
            return 0;
        }

        result = result * 10 + digit;
    }

    return result;
}
```

## 解题思路

核心：**不断取出原数字的最后一位，接到结果的末尾。**

1. `x % 10`：取出最后一位。
2. `x / 10`：去掉最后一位。
3. `result * 10 + digit`：把取出的数字接到结果末尾。
4. 重复直到 `x == 0`。

例如 `123`：

| 取出的数字 | 剩余的 x | result |
| --- | --- | --- |
| 3 | 12 | 3 |
| 2 | 1 | 32 |
| 1 | 0 | 321 |

负数不需要单独处理：Java 中 `-123 % 10` 是 `-3`，`-123 / 10` 是 `-12`，同样的步骤会得到 `-321`。

## 为什么要在计算前判断溢出？

题目要求溢出返回 `0`，而且不能用 `long`。如果先计算再判断，`int` 可能已经溢出。

- 最大值是 `2147483647`：当 `result > 214748364`，或等于它且下一位大于 `7`，不能再接这一位。
- 最小值是 `-2147483648`：当 `result < -214748364`，或等于它且下一位小于 `-8`，不能再接这一位。

这两个判断是题目要求的必要逻辑。

## 示例与复杂度

| 输入 | 返回值 |
| --- | --- |
| 123 | 321 |
| -123 | -321 |
| 120 | 21 |
| 0 | 0 |
| 1534236469 | 0（反转后超出范围） |
| -2147483648 | 0（反转后超出范围） |

时间：**O(d)**，`d` 是十进制位数；空间：**O(1)**。

验证：手动推演上述示例，并检查正负溢出边界；未编译或运行。
