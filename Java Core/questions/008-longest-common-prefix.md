# Longest Common Prefix（最长公共前缀）— LeetCode 14

## 题目

给定字符串数组 `strs`，返回所有字符串的最长公共前缀。没有公共前缀则返回 `""`。按题目保证，数组至少有一个字符串。

示例：`["flower", "flow", "flight"] → "fl"`；`["dog", "racecar", "car"] → ""`。

## 用户的尝试

```java
public static String longestCommonPrefix(String[] strs) {
    String prefix = strs[0];
    while (!prefix.isEmpty()) {
        for (int i = 1; i < strs.length; i++) {
            if (!strs[i].startsWith(prefix)) {
                prefix = prefix.substring(0, prefix.length() - 1);
                break;
            }
        }
    }
    return prefix;
}
```

问题：当所有字符串都匹配当前非空前缀时，`for` 结束，但 `prefix` 不变，外层 `while` 再次执行，陷入死循环。例如前缀缩短到 `"fl"` 后就无法退出。`break` 只退出它所在的内层 `for`。

## 修正后的代码

把 `for` 放在外面，逐个检查字符串；把 `while` 放在里面，只在当前字符串不匹配时缩短前缀。

```java
public static String longestCommonPrefix(String[] strs) {
    String prefix = strs[0];

    for (int i = 1; i < strs.length; i++) {
        while (!strs[i].startsWith(prefix)) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
    }

    return prefix;
}
```

## 解题思路

1. 先把第一个字符串作为候选前缀。
2. 依次检查后面的字符串，不匹配就从前缀末尾删掉一个字符，直到匹配。
3. 全部检查完后，返回剩下的前缀。

`"flower"` 对比 `"flow"`，缩短为 `"flow"`；再对比 `"flight"`，缩短为 `"fl"`。

前缀缩短后仍然匹配之前检查过的字符串，因此不用重新检查。任何字符串都以空字符串开头，所以前缀变成 `""` 时，内层循环会自然停止，不需要额外判断。

## 复杂度与验证

设字符串数量为 `n`，第一个字符串长度为 `m`。时间保守上界 **O(nm + m²)**：每次前缀比较需要扫描字符，缩短前缀总共最多 `m` 次，`substring` 也需要复制字符。额外空间 **O(m)**。

手动推演题目两个示例、`["abc"] → "abc"`、`["", "a"] → ""`；未编译或运行。
