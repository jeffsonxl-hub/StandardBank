# Java Exam Questions and Solutions

All generated exam-related files belong in this folder. Existing Java study notes remain in the project root.

## Question index

| Question | Approach | Complexity |
| --- | --- | --- |
| [001 — Two Sum](001-two-sum.md) | 双循环 / HashMap | 双循环：O(n²) 时间、O(1) 空间；HashMap：平均 O(n) 时间、O(n) 空间 |
| [002 — Add Two Numbers](002-add-two-numbers.md) | 链表逐位相加，保存进位 | O(max(m, n)) 时间，O(1) 工作空间（不含结果） |
| [003 — Longest Substring Without Repeating Characters](003-longest-substring.md) | 双循环逐个尝试起点，遇到重复就停止 | 时间保守上界 O(n³)，空间 O(n) |
| [004 — Reverse Integer](004-reverse-integer.md) | 循环取末位、拼接数字，计算前判断溢出 | O(d) 时间，O(1) 空间 |
| [Palindrome Number — LeetCode 9](005-palindrome-number.md) | 转字符串，首尾向中间比较 | O(d) 时间，O(d) 空间 |
| [Reverse String — LeetCode 344](006-reverse-string.md) | 首尾向中间交换字符 | O(n) 时间，O(1) 空间 |
| [Valid Palindrome — LeetCode 125](007-valid-palindrome.md) | 清理字符、转小写、首尾比较 | O(n) 时间，O(n) 空间 |
| [Longest Common Prefix — LeetCode 14](008-longest-common-prefix.md) | 逐个检查字符串，不匹配就缩短前缀 | 保守 O(nm + m²) 时间，O(m) 空间 |
| [Valid Anagram — LeetCode 242](009-valid-anagram.md) | 字符数组排序后比较内容 | 通常 O(n log n + m log m) 时间，O(n + m) 空间 |
| [First Unique Character — LeetCode 387](010-first-unique-character.md) | 比较字符首次和末次出现的位置 | 保守 O(n²) 时间，O(n) 空间 |
| [Move Zeroes — LeetCode 283](011-move-zeroes.md) | 非零数字依次前移，剩余位置补零 | O(n) 时间，O(1) 空间 |
| [Remove Duplicates — LeetCode 26](012-remove-duplicates.md) | 保留首个数字，遇到新值才写入 | O(n) 时间，O(1) 空间 |
| [Contains Duplicate — LeetCode 217](013-contains-duplicate.md) | 放入 HashSet 后比较数量 | 平均 O(n) 时间，O(n) 空间 |
| [Intersection of Two Arrays — LeetCode 349](014-intersection-of-two-arrays.md) | 两个 Set 去重，再查找共同数字 | 平均 O(n + m) 时间，O(n + m) 空间 |
| [Group Anagrams — LeetCode 49](015-group-anagrams.md) | 排序后的单词作 key，HashMap 分组 | 通常 O(n · k log k) 时间，O(nk + n) 空间 |

## Reusable problem-solving ideas

- Start with the simplest direct approach that meets the question's constraints.
- For pairs of distinct elements, use nested loops with `j = i + 1`.
- Return immediately once the required answer is found.
- **HashMap 补数查找：** 用 `target - 当前数` 找之前出现过的数，map 保存“数值 → 下标”；先查找再存入，避免重复使用同一元素。
- **链表逐位加法：** 用 `% 10` 取当前位，用 `/ 10` 取进位；循环处理到两个链表和进位都结束。用辅助头节点 `dummy` 简化结果链表的构建。
- **直接枚举子串：** 外层循环选起点，内层循环向后添加字符；用 `indexOf` 检查重复，遇到重复就停止，并记录最大长度。
- **整数逐位处理：** `% 10` 取末位，`/ 10` 去末位，`result * 10 + digit` 拼接；题目要求处理溢出时，在计算前判断边界。
- **回文判断：** 首尾比较后必须移动下标；无需区分奇偶长度，负数直接排除。
- **原地反转：** 用临时变量交换首尾元素，两个下标向中间移动，不需要另建数组。
- **字符串清理：** `replaceAll("[^a-zA-Z0-9]", "")` 只保留英文字母和数字，再统一大小写进行比较。
- **公共前缀：** 外层遍历字符串，内层缩短前缀；缩短后的前缀仍匹配之前的字符串，不必重新检查。
- **字母异位词：** 字符排序后比较；用 `Arrays.equals` 比较数组内容，不用 `==`。
- **唯一字符：** `indexOf(c) == lastIndexOf(c)` 表示当前字符只出现一次；从左到右遍历，找到就返回。
- **移动零：** 用一个下标记录写入位置，按顺序保留非零数字，再把剩余位置补零。
- **有序数组去重：** 相同数字相邻；用真实首值初始化比较值，写入下标同时表示已保留数量。
- **Set 判断重复：** 去重后数量减少就有重复；`Arrays.asList(int[])` 把整个基本类型数组当作一个元素，应使用循环逐个添加数字。
- **数组交集：** 先用 Set 去重，再用 `contains` 查找共同元素；用 `mapToInt(...).toArray()` 将整数列表转为 `int[]`。
- **异位词分组：** 排序字符生成统一 key；用 `new String(char[])` 取得字符内容，不能用数组的 `toString()`。

- [Best Time to Buy and Sell Stock — LeetCode 121](016-best-time-buy-sell-stock.md)：双循环枚举买卖日期，O(n²) 时间、O(1) 空间；最大利润从 0 开始。

- [Binary Search — LeetCode 704](017-binary-search.md)：有序数组每次排除一半，O(log n) 时间、O(1) 空间；只剩一个元素时也要检查。

- [Search Insert Position — LeetCode 35](018-search-insert-position.md)：二分查找结束时返回 left，即插入位置。O(log n) 时间，O(1) 空间。
