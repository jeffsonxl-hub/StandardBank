# Valid Anagram（有效的字母异位词）— LeetCode 242

## 题目

给定两个只包含小写英文字母的字符串 `s` 和 `t`，判断它们的字母种类和每种字母的数量是否完全相同，顺序可以不同。

## Java solution

```java
import java.util.Arrays;

public static boolean isAnagram(String s, String t) {
    char[] a = s.toCharArray();
    char[] b = t.toCharArray();

    Arrays.sort(a);
    Arrays.sort(b);

    return Arrays.equals(a, b);
}
```

## 解题思路

把两个字符串转成字符数组，分别排序，再比较数组内容。字母及数量完全相同时，排序后的数组一定相同。

- `toCharArray()`：字符串转字符数组。
- `Arrays.sort()`：排序。
- `Arrays.equals()`：比较数组长度和每个位置的字符，不要用 `a == b` 比较数组内容。

例如 `"anagram"` 和 `"nagaram"` 排序后都是 `"aaagmnr"`，返回 `true`。

## 复杂度与验证

时间按通常的排序分析为 **O(n log n + m log m)**；额外空间 **O(n + m)**，`n`、`m` 分别为两个字符串的长度。

手动推演：`"anagram", "nagaram" → true`；`"rat", "car" → false`；`"aab", "abb" → false`；`"a", "aa" → false`。未编译或运行。
