# 003 — Longest Substring Without Repeating Characters

## Original question

Given a string `s`, find the length of the **longest substring** without duplicate characters.

## Java solution

```java
public int lengthOfLongestSubstring(String s) {
    int maxLength = 0;

    for (int i = 0; i < s.length(); i++) {
        String current = "";

        for (int j = i; j < s.length(); j++) {
            char c = s.charAt(j);
            if (current.indexOf(c) != -1) {
                break;
            }

            current += c;
            maxLength = Math.max(maxLength, current.length());
        }
    }

    return maxLength;
}
```

## 解题思路

核心：**从每个位置开始，向后逐个添加字符，遇到重复就停止。**

1. 外层循环选择起点 `i`。
2. 内层循环从 `i` 开始向后看，用 `current` 保存当前子串。
3. `current.indexOf(c) != -1` 表示字符已经出现过，停止这次查找。
4. 没有重复就添加字符，并更新最大长度。

例如 `"abba"`：

- 从第一个 `a` 开始：`"a"` → `"ab"`，再遇到 `b`，停止，长度为 2。
- 从第一个 `b` 开始：`"b"`，再遇到 `b`，停止，长度为 1。
- 从第二个 `b` 开始：`"b"` → `"ba"`，长度为 2。
- 从最后一个 `a` 开始：`"a"`，长度为 1。

最大长度为 **2**。

## 要点

- 子串必须连续，因此遇到重复就停止，不能跳过该字符继续拼接。
- `indexOf` 找不到字符时返回 `-1`。
- 先用最直接的循环实现；题目明确要求效率时再考虑优化。

## 复杂度与验证

保守上界：时间 **O(n³)**，额外空间 **O(n)**。除了双循环，查找字符和拼接字符串也需要时间。`n` 是字符串长度。

手动推演：`"abba" → 2`、`"abcabcbb" → 3`、`"bbbbb" → 1`、`"" → 0`。未编译或运行。

