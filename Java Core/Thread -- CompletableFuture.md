`CompletableFuture` 是 Java 中用于**异步执行任务、处理任务结果、组合多个任务**的工具。可以把它理解为：“任务现在开始执行，结果以后再拿；任务完成后还能接着做下一步。”

下面以 Java 8 的常用方法为例。

### 1. 创建异步任务

```
CompletableFuture<String> future =
    CompletableFuture.supplyAsync(() -> {
        // 模拟耗时操作
        return "查询结果";
    });
```

- `supplyAsync()`：异步执行有返回值的任务。
- `runAsync()`：异步执行无返回值的任务。

```
CompletableFuture<Void> future =
    CompletableFuture.runAsync(() -> sendEmail());
```

默认使用公共线程池。实际服务中，通常建议传入自己管理的线程池：

```
CompletableFuture<String> future =
    CompletableFuture.supplyAsync(() -> queryDatabase(), myExecutor);
```

### 2. 任务完成后处理结果

```
CompletableFuture.supplyAsync(() -> "hello")
    .thenApply(String::toUpperCase)
    .thenAccept(System.out::println);
```

常用方法：

|方法|用途|
|---|---|
|`thenApply()`|使用上一步结果计算出新结果|
|`thenAccept()`|使用结果，但不再返回结果|
|`thenRun()`|上一步完成后执行动作，不使用上一步的结果|

例如：

```
CompletableFuture<Integer> length =
    CompletableFuture.supplyAsync(() -> "Java")
        .thenApply(String::length); // 返回 4
```

### 3. 等待并获取结果

```
String result = future.join();
```

`join()` 会等待任务完成；如果任务失败，会抛出未检查异常 `CompletionException`。

也可以设置等待超时时间：

```
String result = future.get(2, TimeUnit.SECONDS);
```

`get()` 会抛出受检查异常，超时则抛出 `TimeoutException`。不要在异步任务中随意调用 `join()` 或 `get()`，否则可能把异步流程变成阻塞等待。

### 4. 串联异步任务

如果下一步也要调用异步方法，使用 `thenCompose()`：

```
CompletableFuture<User> future =
    findUserId("alice")
        .thenCompose(userId -> findUser(userId));
```

简单区分：

- `thenApply()`：把结果变成另一个普通值。
- `thenCompose()`：把结果交给另一个 `CompletableFuture`，并把两层异步结果合并。

### 5. 并行执行多个任务

```
CompletableFuture<String> user =
    CompletableFuture.supplyAsync(() -> queryUser());

CompletableFuture<String> orders =
    CompletableFuture.supplyAsync(() -> queryOrders());

CompletableFuture<String> summary =
    user.thenCombine(orders, (u, o) -> u + "，" + o);
```

`thenCombine()` 等两个任务都完成后，合并它们的结果。

如果只想等多个任务全部结束：

```
CompletableFuture.allOf(user, orders).join();
```

如果想等任意一个先完成：

```
CompletableFuture<Object> first =
    user.applyToEither(orders, result -> result);
```

### 6. 处理异常

```
CompletableFuture<String> future =
    CompletableFuture.supplyAsync(() -> queryService())
        .exceptionally(ex -> "默认结果");
```

- `exceptionally()`：发生异常时提供替代结果。
- `handle()`：无论成功还是失败都会执行，可统一转换结果。
- `whenComplete()`：无论成功还是失败都会执行，常用于记录日志，不适合把失败“吃掉”。

### 7. 一个简单完整示例

```
CompletableFuture<String> future =
    CompletableFuture.supplyAsync(() -> queryUser(), myExecutor)
        .thenApply(user -> "用户：" + user)
        .exceptionally(ex -> {
            // 记录异常日志
            return "暂时无法获取用户";
        });

String result = future.join();
```

### 关键记忆

- `supplyAsync`：异步执行并返回结果。
- `thenApply`：处理结果并返回新值。
- `thenCompose`：串联另一个异步任务。
- `thenCombine`：合并两个独立任务的结果。
- `allOf`：等待多个任务都完成。
- `exceptionally`：发生异常时提供备用结果。
- 生产代码通常使用**自定义线程池**，并设置超时、异常处理和并发限制。