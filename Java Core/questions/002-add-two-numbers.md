# 002 — Add Two Numbers

## Original question

You are given two **non-empty** linked lists representing two non-negative integers. The digits are stored in **reverse order**, and each of their nodes contains a single digit. Add the two numbers and return the sum as a linked list.

You may assume the two numbers do not contain any leading zero, except the number 0 itself.

```java
public ListNode addTwoNumbers(ListNode l1, ListNode l2) {

}
```

## Java solution

Assume the exam provides `ListNode` with `int val`, `ListNode next`, and a `ListNode(int val)` constructor.

```java
public ListNode addTwoNumbers(ListNode l1, ListNode l2) {
    ListNode dummy = new ListNode(0);
    ListNode current = dummy;
    int carry = 0;

    while (l1 != null || l2 != null || carry != 0) {
        int sum = carry;

        if (l1 != null) {
            sum += l1.val;
            l1 = l1.next;
        }
        if (l2 != null) {
            sum += l2.val;
            l2 = l2.next;
        }

        current.next = new ListNode(sum % 10);
        current = current.next;
        carry = sum / 10;
    }

    return dummy.next;
}
```

## 解题思路

核心：**像手算加法一样，从个位开始逐位相加，并保存进位。** 链表已经倒序存储，因此从头开始处理即可。

1. 用 `carry` 保存上一位的进位，初始为 `0`。
2. 每轮把两个链表当前位的数字和 `carry` 相加。某个链表结束后，该位按 `0` 处理。
3. `sum % 10` 是当前位的结果，创建节点接到结果链表后面。
4. `sum / 10` 是下一位的进位。
5. 只要还有节点或进位，就继续处理。

`dummy` 是辅助头节点，让每次添加节点的写法保持一致。真正的结果从 `dummy.next` 开始。

## 示例

`l1 = [2, 4, 3]`，`l2 = [5, 6, 4]`，表示 `342 + 465 = 807`。

| 当前位相加 | 结果数字 `sum % 10` | 进位 `sum / 10` |
| --- | --- | --- |
| 2 + 5 = 7 | 7 | 0 |
| 4 + 6 = 10 | 0 | 1 |
| 3 + 4 + 1 = 8 | 8 | 0 |

返回 `[7, 0, 8]`。

## 要点与复杂度

- 用 `||`：两个链表长度可能不同，较短的结束后仍要继续。
- 循环条件包含 `carry != 0`：例如 `[9] + [1]`，需要额外创建一个节点，返回 `[0, 1]`。
- 不必把链表转换成整数，逐位处理即可，也不受整数长度限制。
- 时间：**O(max(m, n))**，`m`、`n` 是两个链表的长度。
- 额外工作空间：**O(1)**；结果链表占 **O(max(m, n))** 空间。

验证：手动推演上述示例、`[0] + [0] → [0]`、`[9] + [1] → [0, 1]` 和不同长度的 `[9, 9] + [1] → [0, 0, 1]`；未编译或运行。
