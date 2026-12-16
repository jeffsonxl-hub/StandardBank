# First Unique Character in a String（第一个唯一字符）— LeetCode 387

## 题目

给定只包含小写英文字母的字符串 `s`，返回第一个只出现一次的字符的下标；如果不存在，返回 `-1`。

示例：`"leetcode" → 0`，`"loveleetcode" → 2`，`"aabb" → -1`。

## 用户的答案（正确）

```java
public static int firstUniqChar(String s) {
    char[] chars = s.toCharArray();
    for (int i = 0; i < chars.length; i++) {
        if (s.indexOf(chars[i]) == s.lastIndexOf(chars[i]))
            return i;
    }
    return -1;
}
```

## 解题思路

从左到右检查每个字符。如果它第一次出现的位置和最后一次出现的位置相同，就说明它只出现了一次，直接返回当前下标。遍历完仍未找到则返回 `-1`。

例如 `"loveleetcode"`：`l`、`o` 都出现多次；`v` 的第一次和最后一次出现位置都是 2，因此返回 2。

## 复杂度与验证

按每次查找最多扫描整个字符串计算，时间保守上界 **O(n²)**；`toCharArray()` 使用 **O(n)** 额外空间，`n` 为字符串长度。

验证：手动推演题目三个示例及 `"a" → 0`；未编译或运行。
