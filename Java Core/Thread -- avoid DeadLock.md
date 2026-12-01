避免线程死锁，最重要的是：**多个线程需要拿多把锁时，必须按相同顺序获取。**

先看死锁怎么发生：

```
线程1：拿到锁 A → 等待锁 B
线程2：拿到锁 B → 等待锁 A
```

双方都不释放已有的锁，也拿不到下一把锁，就一直等下去。

**1. 统一获取锁的顺序**

下面两个方法虽然执行不同的业务，但都先锁 A，再锁 B：

```
private final Object lockA = new Object();
private final Object lockB = new Object();

public void taskOne() {
    synchronized (lockA) {
        synchronized (lockB) {
            // 执行业务一
        }
    }
}

public void taskTwo() {
    synchronized (lockA) {
        synchronized (lockB) {
            // 执行业务二
        }
    }
}
```

这样，一个线程拿到 A 后，另一个线程只能等 A，不会出现双方各拿一把锁互相等待。

银行转账也一样：**不管转账方向如何，都先锁账户编号较小的账户，再锁较大的账户**。账户编号需要唯一且稳定。

**2. 尽量避免同时持有多把锁**

如果一把锁就能保护相关操作，代码通常更容易保证正确：

```
synchronized (transferLock) {
    // 检查余额
    // 扣款
    // 入账
}
```

代价是并发能力可能下降。不能为了减少锁，就把必须一起保护的操作拆开，否则可能产生数据错误。

**3. 使用限时获取，失败后释放已拿到的锁**

`ReentrantLock.tryLock()` 可以限制等待时间：

```
public boolean tryTransfer() throws InterruptedException {
    if (!lockA.tryLock(100, TimeUnit.MILLISECONDS)) {
        return false;
    }

    try {
        if (!lockB.tryLock(100, TimeUnit.MILLISECONDS)) {
            return false;
        }

        try {
            // 执行转账
            return true;
        } finally {
            lockB.unlock();
        }
    } finally {
        lockA.unlock();
    }
}
```

拿不到 B，就释放 A，让其他线程有机会继续。

注意：**超时后必须释放已有的锁**。如果不断立即重试，也可能出现双方一直忙着重试、却没有进展的“活锁”，可以限制重试次数并加入随机退避。

**4. 持锁期间，避免等待外部操作**

例如，不要轻易在锁里做网络请求：

```
synchronized (lockA) {
    callRemoteService(); // 可能等待很久
}
```

也要避免持锁调用不清楚内部行为的回调，或者等待另一个可能需要这把锁的线程：

```
线程1：持有 A，调用 worker.join()
worker：等待 A，才能完成
```

这同样会死锁。

**5. 确保锁能够释放**

- `synchronized`：退出代码块时自动释放锁。
- `ReentrantLock`：成功获取后，在 `finally` 中释放。

但要注意：**`finally` 只能保证执行到退出路径时释放锁；如果线程已经卡在死锁中，它不会自动解救线程。**

面试时可以这样回答：

> 我会优先统一锁的获取顺序，减少嵌套锁，避免持锁进行外部调用或等待其他任务。需要时使用限时 `tryLock()`，失败后释放已持有的锁，并限制重试。