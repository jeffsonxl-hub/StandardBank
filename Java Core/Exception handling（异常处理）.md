
An exception signals that an operation could not finish normally.

For example:

> “Withdraw 100 units” cannot succeed if the balance is only 20.

Java creates an exception object and passes it up through method calls until suitable handling is found.

### Throwing an exception

`throw` means **“raise this exception now.”**

```
public void withdraw(long amountInCents) {
    if (amountInCents <= 0) {
        throw new IllegalArgumentException("Amount must be positive");
    }

    if (amountInCents > balanceInCents) {
        throw new IllegalStateException("Insufficient balance");
    }

    balanceInCents -= amountInCents;
}
```

Add this method inside `BankAccount`.

### Handling an exception

```
try {
    account.withdraw(10000);
} catch (IllegalStateException exception) {
    System.out.println("Withdrawal failed: " + exception.getMessage());
}
```

- `try`: attempt the operation.
- `catch`: handle a matching exception.

If an exception occurs, the remaining statements in that `try` block are skipped.

### Checked versus unchecked exceptions

|Type|Compiler rule|Example|
|---|---|---|
|Checked exception|You must catch it or declare that your method can pass it onward|`IOException`|
|Unchecked exception|No requirement to catch or declare it|`IllegalArgumentException`|

Unchecked exceptions include `RuntimeException` and its subclasses.

For a checked exception, a method can declare:

```
public String readReport(Path path) throws IOException {
    return Files.readString(path);
}
```

`throws IOException` means:

> “This method may fail with an `IOException`; its caller must handle it or pass it onward.”

**Remember:** `throw` raises an exception; `throws` declares a possible exception.

### Cleaning up resources

Files and database connections may need closing even if something fails.

Use **try-with-resources** for resources that support it:

```
try (BufferedReader reader = Files.newBufferedReader(path)) {
    System.out.println(reader.readLine());
} catch (IOException exception) {
    System.out.println("Could not read the report: " + exception.getMessage());
}
```

Java automatically closes the reader.

A regular `finally` block normally runs whether the operation succeeds or throws, but “always runs” is too strong—for example, the process could terminate.

### Common mistakes

- Catching an exception and doing nothing.
- Catching every exception when you can only handle a specific one.
- Showing a failure message but then continuing as though the operation succeeded.
- Assuming that throwing an exception automatically reverses earlier changes.

**Checkpoint:** If a withdrawal throws an exception before changing the balance, does the balance change?

No. Execution leaves the method at the `throw`.


|分类|包含哪些|编译器是否要求捕获或声明|Spring 事务默认回滚|
|---|---|---|---|
|**受检异常（Checked）**|`Exception` 及其子类，排除 `RuntimeException` 分支|是|否|
|**运行时异常（Unchecked）**|`RuntimeException` 及其子类|否|是|
|**错误（Unchecked）**|`Error` 及其子类|否|是|

例如，自定义库存不足异常：

```java
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException() {
        super("库存不足");
    }
}
```

它属于运行时异常：

```java
@Transactional
public void placeOrder() {
    // 扣减库存等操作

    throw new InsufficientStockException();
    // 异常传播出事务方法，默认触发回滚
}
```

如果自定义异常继承 `Exception`，它就是受检异常，需要捕获或通过 `throws` 声明；若希望它触发事务回滚，可以明确配置：

```java
@Transactional(rollbackFor = Exception.class)
public void placeOrder() throws Exception {
    throw new Exception("订单创建失败");
}
```

这里的默认回滚规则以未自定义 Spring 事务配置为前提，且调用需要经过 Spring 事务代理。