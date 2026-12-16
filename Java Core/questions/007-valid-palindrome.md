# Valid Palindrome（验证回文串）— LeetCode 125

## 题目

给定字符串 `s`，忽略大小写以及非英文字母、非数字字符后，判断是否为回文串。空字符串视为回文。

示例：`"A man, a plan, a canal: Panama" → true`，`"race a car" → false`，`" " → true`。

## 用户的尝试

```java
public static <len> boolean isPalindrome(String s) {
    String compareS = s.toLowerCase().replall("[^a-zA-Z0-9]", "");
    int len = compareS.length();
    int left = 0, right = len - 1;
    while (left < right) {
        if (compareS.charAt(left) != compareS.charAt(right)) {
            return false;
        }
        left++;
        right--;
    }
    return true;
}
```

比较逻辑正确。`replall` 应改为 `replaceAll`，否则无法编译。`<len>` 是一个合法但没有用途的泛型类型参数，不是声明长度变量的方式，直接去掉即可。

## 修正后的代码

```java
public static boolean isPalindrome(String s) {
    String compareS = s.replaceAll("[^a-zA-Z0-9]", "")
                       .toLowerCase(java.util.Locale.ROOT);
    int left = 0, right = compareS.length() - 1;

    while (left < right) {
        if (compareS.charAt(left) != compareS.charAt(right)) {
            return false;
        }
        left++;
        right--;
    }
    return true;
}
```

`Locale.ROOT` 使转小写不受电脑语言设置影响。

## 解题思路

1. `replaceAll("[^a-zA-Z0-9]", "")` 去掉标点、空格等，只保留英文字母和数字。
2. 转成小写，忽略大小写差异。
3. 从首尾向中间比较，不同就返回 `false`，全部通过就返回 `true`。

清理后为空字符串时，循环不执行，直接返回 `true`，不需要额外判断。

时间 **O(n)**，额外空间 **O(n)**，`n` 为原字符串长度。

验证：手动推演题目中的三个示例，未编译或运行。
