# Group Anagrams（字母异位词分组）— LeetCode 49

## 题目

给定字符串数组 `strs`，把字母种类和数量相同、排列顺序可以不同的字符串分到同一组。各组及组内顺序不限。

例如 `["eat", "tea", "tan", "ate", "nat", "bat"]`，返回 `[["eat", "tea", "ate"], ["tan", "nat"], ["bat"]]`。

## 用户的尝试与修正

用户使用 HashMap，以排序后的字符作为 key、原单词列表作为 value，整体逻辑正确。唯一需要修改的是：

```java
String key = chars.toString(); // 不能得到字符内容
```

数组的 `toString()` 返回类似 `[C@...` 的对象标识字符串，并不会得到 `"aet"`，因此不能可靠地把异位词分在一起。应改为：

```java
String key = new String(chars);
```

## 修正后的代码

```java
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public static List<List<String>> groupAnagrams(String[] strs) {
    Map<String, List<String>> map = new HashMap<>();
    for (String s : strs) {
        char[] chars = s.toCharArray();
        Arrays.sort(chars);
        String key = new String(chars);
        if (!map.containsKey(key)) {
            map.put(key, new ArrayList<>());
        }
        List<String> list = map.get(key);
        list.add(s);
    }
    return new ArrayList<>(map.values());
}
```

## 解题思路

1. 每个单词转成字符数组并排序，再用 `new String(chars)` 得到 key。
2. 如果 map 中还没有这个 key，创建一个空列表。
3. 将原单词加入对应列表。`map.get(key)` 取得的就是 map 中保存的列表，添加后不需要重新 `put`。
4. 最后返回所有分组，即 `new ArrayList<>(map.values())`。

例如 `eat`、`tea`、`ate` 排序后都是 `aet`，所以进入同一个列表。排序只用于生成 key，列表里保存原单词。

## 复杂度与验证

设单词数为 `n`，最大单词长度为 `k`。通常按排序分析，时间为 **O(n · k log k)**；额外空间上界 **O(nk + n)**，包含分组列表和保存的 key。

验证：手动推演题目示例、`[""] → [[""]]` 和 `["a", "a"] → [["a", "a"]]`；未编译或运行。
