# Best Time to Buy and Sell Stock — LeetCode 121

## 题目

数组 `prices` 表示每天的股票价格。只能买入一次、卖出一次，必须先买后卖。返回最大利润，无法获利时返回 `0`。

示例：`[7, 1, 5, 3, 6, 4] → 5`；`[7, 6, 4, 3, 1] → 0`。

## 用户的尝试与修正

用户用双循环枚举买入日和卖出日，逻辑正确。但 `rt = -1` 应改为 `rt = 0`：无法获利时可以不交易，返回 0。例如 `[2, 1]` 原代码返回 -1；只有一天时也返回 -1。

原变量名 `profile` 不影响运行，改成表示利润的 `profit` 更准确。

```java
public static int maxProfit(int[] prices) {
    int rt = 0;
    for (int i = 0; i < prices.length; i++) {
        for (int j = i + 1; j < prices.length; j++) {
            int profit = prices[j] - prices[i];
            rt = Math.max(profit, rt);
        }
    }
    return rt;
}
```

## 解题思路

- 外层循环选择买入日 `i`。
- 内层循环从 `i + 1` 开始选择卖出日 `j`，保证先买后卖。
- 卖出价减买入价得到利润，保留最大值。
- 初始利润为 0，亏损的交易不会更新结果。

时间 **O(n²)**，额外空间 **O(1)**，`n` 是天数。这个写法直观，但大输入下可能超时；如题目要求更高效率，可用一次遍历记录最低价格和最大利润，实现 O(n)。

验证：手动推演两个题目示例及 `[2, 1] → 0`、`[1] → 0`；未编译或运行。

## 优化：一次遍历

按题目保证，`prices` 至少包含一天的价格。

```java
public static int maxProfit(int[] prices) {
    int minPrice = prices[0];
    int maxProfit = 0;

    for (int i = 1; i < prices.length; i++) {
        int profit = prices[i] - minPrice;
        maxProfit = Math.max(maxProfit, profit);
        minPrice = Math.min(minPrice, prices[i]);
    }

    return maxProfit;
}
```

### 解题思路

每天只考虑“今天卖出”：最佳买入价就是之前遇到的最低价格 `minPrice`。计算今天的利润后更新最大利润，再更新最低价格，供后面的日期使用。

例如 `[7, 1, 5, 3, 6, 4]`：最低价降到 1 后，在价格 5 时利润为 4，在价格 6 时利润为 5，最终返回 5。最大利润初始为 0，所以价格一直下降时返回 0。

时间 **O(n)**，额外空间 **O(1)**。

验证：手动推演上述示例、持续下降和单日价格；未编译或运行。
