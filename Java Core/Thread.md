1. Thread extends Runnable,
2. call thread.start() to trigger a thread, not call run() directly which wouldn't start a thread.
3. 更好的解耦合，把任务定义在一个实现runnable接口的类里并传入thread.
		Runnable r1 = () -> System.out.println("Task1");
		Thread myThread = new Thread(r1);
		myThread.start(); //start 将调用runnable r1定义的任务.
## 线程调度

	1.sleep(long millionseconds)
		线程处于阻塞状态一定时间后恢复ready状态继续执行
		不是谁调用谁就休眠，**而是看在哪个线程中调用sleep方法**，和调用者无关(sleep 是静态方法，所以不管通过谁调用都是静态方法调用，只对当前线程生效)
	2.join
		两个线程合并到一个线程 调用线程停止当前任务，直到被join的线程完全执行完成后恢复执行
## 线程同步
	synchronized可以修饰实例方法，也可以修饰静态方法，但两者使用上有区别，*看锁定的资源在内存中有几份*
	修饰在实例的方法，只针对该实例调用同步
	修饰在静态方法，则全局同步
	另外，如果同步的实例方法中调用static 变量，则还是能形成全局同步
	synchronized 还可以修饰代码块，为代码块加上锁实现同步
		//object是锁定对象可以是实例，也可以是class， 比如this与Test.class， this是当前对象实例，Test.class则锁定全局Test class类
		//怎么理解呢？就是谁拥有这个对象谁就拥有锁，使用完释放这个对象其他线程取得这个对象的拥有权，就是说拥有这个对象就独占程序块的运行权
		synchronized(object){ 
			...
		}
## 线程安全单例模式
	构造方法私有化
	public class Account{
		private static Account account;
		//构造方法私有化
		private Account(){
		}
		//这里注意有synchronized
		public synchronized static Account getInstance(){
			if (account == null)
				account = new Account();
			return account;
		}
	}
## 避免死锁
 [[Thread -- avoid DeadLock]]

## 重入锁
- ReenrantLock是对synchronized的升级, synchroized 是通过JVM实现的，ReentrantLock是通过JDK实现的（通过方法调用来使用）
- 重入锁的特点是可以重复上锁，
- synchronized是自动上锁自动解锁，而ReentrantLock是手动上锁跟解锁
- ReentrantLock还具备限时性特点，判断某个线程在一定时间内是否获得锁
	**boolean tryLock(long timeout, TieUnit unit)**
	```
	public class TimeLock implements Runnable {  
    private ReentrantLock lock = new ReentrantLock();  
    private static int num = 0;  
  
    @Override  
    public void run() {  
        try {  
            if (lock.tryLock(1000,TimeUnit.MILLISECONDS)) {  
                num++;  
                Thread.sleep(3000);  
                System.out.println(Thread.currentThread().getName() + " is No " + num + " guest!");  
            }else{  
                System.out.println(Thread.currentThread().getName() + " failed to get lock!");  
            }  
        } catch (InterruptedException e) {  
            throw new RuntimeException(e);  
        }finally {  
            //if the lock is held by current thread then unlock  
            if(lock.isHeldByCurrentThread()){  
                lock.unlock();  
            }  
  
        }  
    }  
}

	```

## 生产者消费者模式
注意使用synchronized 与 this.wait() 跟this.notify

## sleep 与 wait的区别
- 来自于不同的类， sleep是Thread类提供的方法，wait是Object类提供的方法
-  **sleep直接作用于线程本身的，wait作用于线程正在访问的资源(对象）**
		- 调用A对象的wait：让当前正在访问A对象的线程休眠，同时有个前提，当前线程必须拥有A对象，**所以wait方法只能在同步方法或代码块中调用**,否则抛异常
- wait释放锁，sleep不会释放锁
- 怎么解除阻塞？
	- 1.制定wait的时间，wait(long millis), 类似sleep(long)
	- 2.通过调用notify()唤醒放入waiting**等待队列**的线程(曾经拥有相同资源)
	- 3. 无论wait 还是 notify方法都要**放到同步方法或同步方法块中**才能正常调用，否则抛异常.

## Synchronized 锁定的是谁
- 如果修饰的是非静态方法，则锁定的是该方法所对应类的实例对象，
- **如果相同实例的两个不同的同步方法同时被调用，只有第一个方法执行完释放锁第二个方法才能拿到锁执行**，注意锁定不是代码块，锁的是对象。
- 如果修饰的是静态方法，则锁定的是类，无论有多少个对象，都会同步
- 如果synchronized 静态方法跟实例方法同时存在，则静态方法锁定的是类，实例方法锁定的是对象
- 如果修饰的是代码块，则锁定的是传入的对象，相同实例对象那就锁定
	public void method(Integer num){
		synchronized(mum){    //锁定的是传入的num对象
			...
		}
	}
## ConcurrentModificationException
- ArrayList 是线程不安全的集合，当多个线程同时操作集合是会出现数据不准确情况
- 如何解决？
	- 替换成Vector
	- 使用工具类 **Collections.synchronizedList(new ArrayList<>());**
	- **JUC 工具类 
		- java.util.concurrent JDK的一个包，存放关于并发的工具
		- **CopyOnWriteArrayList**, 写的时候先抓取 snapshot 生成新的 list，然后再写，写完后把集合引用指向新的list，同时有读的情况，可以在原list中读取

## JUC 并发编程工具包
- **CountDownLatch**
	- 减法计数器, 可以用来倒计时，当两个线程同时执行时，如果我们要确保一个线程优先执行, 设置一个计数器，当计数器清零的时候，再执行另一个线程
	- 可以把它理解为一扇门：
```
计数 > 0：门关闭，调用 await() 的线程等待
计数 = 0：门打开，所有等待线程可以继续
```

**1. 三个核心操作**
```java
CountDownLatch latch = new CountDownLatch(3);
```
初始计数为 `3`。

|方法|作用|
|---|---|
|`countDown()`|计数减 1，不会等待其他线程|
|`await()`|等待计数变为 0；已经为 0 则立即返回|
|`await(timeout, unit)`|限时等待，归零返回 `true`，超时返回 `false`|

执行过程：

```
初始计数：3
线程 A：countDown() → 2
线程 B：countDown() → 1
线程 C：countDown() → 0 → 唤醒所有等待线程
```

计数为 0 后，再调用 `countDown()` 不会变为负数。**同一个 CountDownLatch 不能重置，只能使用一轮。**


	- 使用相关方法
		- CountDownLatch countDownLatch = new CountDownLatch(100); //设置100个数的计数器
		- countDownLatch.countDown(); //计数器减一
		- countDownLatch.await(); //等待直到计数器归零再执行
```java
		public static void main(String[] args) throws InterruptedException {  
		    CountDownLatch countDownLatch = new CountDownLatch(100);  
		    new Thread(()->{  
		        for (int i = 0; i < 100; i++) {  
		            System.out.println("----------------thread");  
		            countDownLatch.countDown();  
		        }  
		    }).start();  
		    countDownLatch.await();  
		    for  (int i = 0; i < 100; i++) {  
		        System.out.println("----------------main");  
		    }  
}
```

- **CyclicBarrier**  
	- 加法计数器
	- 通过await()方法加一，直到满足等于跟定的值才执行，这里注意相同计数器的await方法被其他线程调用，也就当前线程不会马上执行，直到其他线程调用足够次数的await方法使得计数器等于预定的值才能执行
	- 计数器执行后，内部计数清零
	- 创建CyclicBarrier时同时可以传入一个runnable，也就是说本身就管理了一个线程任务,只要条件满足就会执行一遍管理的任务
		```
		CyclicBarrier cyclicBarrier = new CyclicBarrier(10, () -> {  
		    System.out.println("---------------allowed to go!");  
		});
		```
	- 完整代码
	```java
	public class CyclicBarrierTest {  
	    public static void main(String[] args) throws InterruptedException, BrokenBarrierException {  
        CyclicBarrier cyclicBarrier = new CyclicBarrier(10, () -> {  
            System.out.println("---------------allowed to go!");  
        });  
        for (int i = 0; i < 31; i++) {  
            final int index = i;  
            new Thread(() -> {  
                System.out.println("-----------" + index);  
                try {  
                    cyclicBarrier.await();  
                } catch (InterruptedException | BrokenBarrierException e) {  
                    throw new RuntimeException(e);  
                }  
            }).start();  
  
        }  
    }  
}
	```

**Semaphore**
- 计数信号量，主要用来完成限流操作，即限制可以访问某些资源的线程数量
- Methods
	- **Semaphore semaphore = new Semaphore(permits: 5);** //create a Semahpore and only allow 5 threads at the maximum to access.
	- **semaphore.acquire();** //请求获取访问权
	- **semaphore.release();** //释放访问权
```java
public static void main(String[] args) {  
    Semaphore semaphore = new Semaphore(5);  
    for (int i = 0; i < 10; i++) {  
        new Thread(() -> {  
            try {  
                semaphore.acquire();  
                System.out.println("--------------" + Thread.currentThread().getName() + " checked in");  
                TimeUnit.SECONDS.sleep(2);  
                System.out.println("--------------" + Thread.currentThread().getName() + " checked out");  
            } catch (InterruptedException e) {  
                e.printStackTrace();  
            }finally {  
                semaphore.release();  
            }  
        },""+ i).start();  
    }  
}
```

**读写锁**
- 接口是 **ReadWriteLock**, 实现类是**ReentrantReadWriteLock**, 可以多线程同时读，但同一时间只能有一个线程进行写操作
- 实现线程同步，粒度更细，可以分别给读和写操作设置不同的锁机制, 调度机制JDK自动完成，程序只需指定读写锁
- 定义在同时有读写操作实例方法中
```java
public class ReadWriteLockTest {  
    public static void main(String[] args) {  
        Cache   cache = new Cache();  
        for (int i = 0; i < 10; i++) {  
            final int temp = i;  
            new Thread(() -> {  
                cache.write(""+temp,temp);  
            }).start();  
        }  
        for (int i = 0; i < 10; i++) {  
            final int temp = i;  
            new Thread(() -> {  
                cache.read(""+temp);  
            }).start();  
        }  
    }  
}  
  
class Cache{  
    private Map<String,Integer> map = new HashMap<>();  
    ReadWriteLock lock = new ReentrantReadWriteLock();  
    public void write(String key,int value){  
        lock.writeLock().lock(); //set write lock  
        System.out.println("-----Strat to write!");  
        map.put(key,value);  
        System.out.println("-------Write finished!");  
        lock.writeLock().unlock(); //unlock write lock  
    }  
    public void read(String key){  
        lock.readLock().lock(); //set read lock  
        System.out.println("-----Strat to read!");  
        Integer value = map.get(key);  
        System.out.println("-------Read finished!");  
        lock.readLock().unlock(); //unlock read lock  
    }  
}
```

## 线程池##
预先创建好一定数量的线程对象存入缓冲池中，需要用线程直接从池中取出以线程使用，使用后不要销毁，直接还回到池中供其他任务调用
- 默认提供的实现的3种方式， 但实习项目中用的少
- ExecutorService executorService = Executors.newSingleThreadExecutor();
- ExecutorService executorService = Executors.newFixedThreadPool(5);
- ExecutorService executorService = Executors.newCachedThreadPool(); 
```java
public class ThreadPoolTest {  
    public static void main(String[] args) {  
        //create a pool with only one single thread  
	    // ExecutorService executorService = Executors.newSingleThreadExecutor();          //create a pool of 5 threads       
		// ExecutorService executorService = Executors.newFixedThreadPool(5);              //create a cache pool, the amount of thead depends on host capability.             ExecutorService executorService = Executors.newCachedThreadPool();  
  
        for (int i = 0; i < 10; i++) {  
            final int num = i;  
            executorService.execute(() ->{  
                System.out.println(Thread.currentThread().getName() + ":" + num);  
            });  
        }  
        executorService.shutdown();  
    }  
}
```
**ThreadPoolExecutor** 线程池原生类
	核心参数:
	- corePoolSize : 核心池大小
	- maximumPoolSize: 线程池最大线程数
	- keepAliveTime: 空闲线程存活时间
	- unit：时间单位
	- workQueue：阻塞队列
	- threadFactory：线程工厂  //有默认值
	- handler：拒绝策略  //有默认值
```java
public class ThreadPoolTest {  
    public static void main(String[] args) {  
        /**  
        * by default, there are 2 threads available in the pool,         
        * and the queue can hold at the most 3 awaiting jobs,         
        * if 2 threads are running and queue has already held 3 jobs waiting there,  * then create additional thread for new incoming jobs.         
	    * the maximum threads are allowed in pool is 5,         
        * if there are 5 thread running and queue are full of 3 as well, then reject new incoming jobs.         
        * with that, the maximum threads in the same time by the pool is 5+3=8        **/        
           ExecutorService executorService = new ThreadPoolExecutor(  
                2,  
                5,  
                1L,  
                TimeUnit.MILLISECONDS,  
                new ArrayBlockingQueue<>(3),  
                Executors.defaultThreadFactory(),  
                new ThreadPoolExecutor.AbortPolicy());  
        for (int i = 0; i < 8; i++) {  
            executorService.execute(() -> {  
                try {  
                    TimeUnit.MICROSECONDS.sleep(100);  
                } catch (InterruptedException e) {  
                    e.printStackTrace();  
                }  
                System.out.println(Thread.currentThread().getName() + " working on business!");  
            });  
        }  
        executorService.shutdown();  
    }  
}
```

## ForkJoin框架 （递归执行架构）

**就是把一个大任务拆成多个小任务，让多个线程一起做，最后把结果合起来。**

比如计算 **1 到 100 万的总和**：

```
                计算 1～100万
                  /       \
          计算前50万      计算后50万
            /   \           /   \
          继续拆分         继续拆分
                  ↓
          各自计算，再合并结果
```

其中：

- **Fork（拆分）**：把任务拆开，交给线程池调度。
- **Join（汇合）**：等待子任务完成，取得结果。
- **ForkJoinPool**：负责安排线程执行任务的线程池。

**一个简单例子**

下面计算 `1～100` 的总和。每份任务最多处理 10 个数字，超过就继续拆分：

```
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;

public class ForkJoinDemo {

    // RecursiveTask：有返回结果的任务
    static class SumTask extends RecursiveTask<Long> {
        private final int start;
        private final int end;

        SumTask(int start, int end) {
            this.start = start;
            this.end = end;
        }

        @Override
        //就是递归逻辑
        protected Long compute() {
            // 任务足够小，直接计算
            if (end - start < 10) {
                long sum = 0;
                for (int i = start; i <= end; i++) {
                    sum += i;
                }
                return sum;
            }

            // 任务较大，拆成两份
            int middle = start + (end - start) / 2;

            SumTask left = new SumTask(start, middle);
            SumTask right = new SumTask(middle + 1, end);

            left.fork();                     // 左边交给线程池调度
            long rightResult = right.compute(); // 当前线程计算右边
            long leftResult = left.join();   // 取得左边的结果

            return leftResult + rightResult;
        }
    }

    public static void main(String[] args) {
        ForkJoinPool pool = new ForkJoinPool();

        try {
            long result = pool.invoke(new SumTask(1, 100));
            System.out.println(result); // 5050
        } finally {
            pool.shutdown();
        }
    }
}
```

注意：**每次拆分创建的是任务，不是新线程。** 线程池中的线程会重复执行这些任务。

**它为什么能让线程尽量不闲着？**

ForkJoin 使用一种叫 **“工作窃取”** 的机制。

可以理解成几个人分工搬货：一个人提前搬完了，就去其他人那里拿一些还没开始搬的货，继续帮忙。这样能减少“有的人忙，有的人闲”的情况。

**什么时候适合用？**

适合**计算量大、容易拆分、子任务之间相对独立**的工作，例如大型数组计算、并行排序、图像处理。

通常不适合直接处理大量数据库查询、HTTP 请求或文件下载，因为这些操作经常等待外部响应，会占住计算线程。你之前提到的 baseline 下载，一般更适合使用普通线程池或虚拟线程。

最后记住三点：
- **任务要能拆，也要能合并结果。**
- **拆到一定大小就直接计算，拆得太细反而增加开销。**
- **并行不一定更快。** 上面的小规模求和只是演示，实际直接循环通常更划算。

## volatile 关键字
- **volatile 关键字的作用是可以是内存中过的数据对线程可见**
	-Java内存模型 JMM(Java Memory Model)与线程工作方式是-- 线程在访问主内存数据时，其实不是拿到主内存中的数据本身，而是将数据复制保存到对应线程的工作内存中读取（读取副本数据）, 修改是先修改工作内存的值然后在从工作内存写回到主内存中，所以**主内存对线程不可见,中间有一个工作内存, volatile的作用就是让线程绕过工作内存直接工作到主内存,从而达到主内存对线程可见的目的**
	![[Pasted image 20261103205749.png|333]]
- 典型例子：Singleton 模式
```java
public class SingletonDemo {  
    //volatile 的使用使得线程直接从主内存读取数据本身，绕过中间的线程工作内存对副本的读取  
    private static volatile SingletonDemo instance = new SingletonDemo();instance;  
  
    private SingletonDemo() {  
  
    }  
    public static SingletonDemo getInstance() {  
        if (instance == null) {  
            synchronized (SingletonDemo.class) {  
                if (instance == null) {  
                    instance = new SingletonDemo();  
                }  
            }  
  
        }  
        return instance;  
    }  
}
```
**有序性（禁止重排序，Java5 之后修复）**
- **volatile 写：前面代码不能重排到写之后** (避免CPU创建对象时错误的创建步骤)
	-创建对象分三步，不加 volatile 时 CPU 可能重排，先把引用赋值、后初始化对象，别的线程拿到半初始化的对象。 JDK5 之后 volatile 加入内存屏障，volatile 写会禁止它前面的初始化逻辑重排到引用赋值之后，保证对象初始化完成，引用才可见，解决 DCL 的重排问题。
- **volatile 读：后面代码不能重排到读之前**
- 
**重要短板：**不保证原子性**
`i++` = 读 → +1 → 写，三步分开；volatile 只能保证读到最新值，没法阻止多线程穿插执行，并发计数会丢数据。