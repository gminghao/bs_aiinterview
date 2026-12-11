# Java 并发编程

## 一、线程与进程

进程是操作系统进行资源分配和管理的基本单位，线程是 CPU 调度和执行的基本单位。

一个进程可以包含多个线程，同一进程中的线程共享堆内存、方法区等进程级资源，但每个线程拥有独立的程序计数器、虚拟机栈和本地方法栈。

Java 并发编程主要解决三个问题：

1. 多个线程如何安全地访问共享数据。
2. 多个线程如何正确地协作。
3. 如何提高 CPU 和系统资源的利用率。

## 二、线程生命周期

Java Thread.State 定义六种线程状态：

| 状态 | 含义 |
|---|---|
| NEW | 线程对象已创建，尚未启动 |
| RUNNABLE | 正在运行或等待 CPU 调度 |
| BLOCKED | 等待获取监视器锁 |
| WAITING | 无限期等待其他线程执行特定操作 |
| TIMED_WAITING | 在指定时间内等待 |
| TERMINATED | 线程执行结束 |

示例：

```java
Thread thread = new Thread(() -> {
    System.out.println("执行任务");
});

System.out.println(thread.getState()); // NEW

thread.start();
```

常见状态转换：

- NEW 调用 start() 后进入 RUNNABLE。
- synchronized 获取锁失败时进入 BLOCKED。
- Object.wait()、Thread.join() 等操作可能导致 WAITING。
- Thread.sleep()、带超时的 wait() 等操作可能导致 TIMED_WAITING。
- run() 执行结束后进入 TERMINATED。

注意：RUNNABLE 同时包含操作系统层面的就绪和运行状态。Java 并没有单独定义 READY 和 RUNNING 两种线程状态。

### start() 与 run() 的区别

start() 会启动一个新的执行线程，由 JVM 调度执行 run()。

直接调用 run() 只是普通方法调用，不会创建新的线程。

线程终止后不能再次调用 start()，否则会抛出 IllegalThreadStateException。

## 三、并发三大特性

### 1. 原子性

原子性表示一个操作不可被其他线程观察到中间状态，或者从业务角度看，一个操作要么完整执行，要么不执行。

例如：

```java
count++;
```

该操作通常包含读取、计算和写入三个步骤，并不是原子操作。

多个线程同时执行时，可能出现更新丢失。

可以使用 synchronized、Lock 或 AtomicInteger 解决。

### 2. 可见性

可见性表示一个线程对共享变量的修改，能够按照规定的内存模型被其他线程观察到。

现代 CPU 和编译器可能进行缓存、指令优化等操作，导致线程之间不能简单依赖普通变量实现通信。

volatile、synchronized 和 Lock 都可以建立相应的内存可见性保证。

### 3. 有序性

有序性表示程序执行顺序受到 Java 内存模型约束。

编译器和处理器可能重排序指令，但不能破坏单线程程序的语义，也不能违反线程之间已经建立的 happens-before 关系。

happens-before 规则包括：

- 程序次序规则。
- 监视器锁规则。
- volatile 变量规则。
- 线程启动规则。
- 线程终止规则。
- 传递性规则。

面试重点：happens-before 不等于代码实际执行时间顺序，而是保证内存可见性和顺序约束的一种规则。

## 四、volatile 关键字

volatile 是轻量级同步机制，主要保证共享变量的可见性和一定的有序性，不保证复合操作的原子性。

```java
class Task {
    private volatile boolean running = true;

    public void stop() {
        running = false;
    }

    public void execute() {
        while (running) {
            // 执行业务逻辑
        }
    }
}
```

running 被声明为 volatile 后，一个线程修改该变量，其他线程能够按照 Java 内存模型的规则观察到修改。

### volatile 的底层原理

volatile 依赖内存屏障和处理器提供的内存顺序保障。

主要作用：

1. 保证 volatile 写操作之前的操作不会被重排序到写操作之后。
2. 保证 volatile 读操作之后的操作不会被重排序到读操作之前。
3. 建立 volatile 写与后续读之间的 happens-before 关系。

常见面试题：

**volatile 能否保证 count++ 原子性？**

不能。volatile 只能保证变量读写的可见性和有序性，不能将读取、计算、写入组合为原子操作。

如果需要原子递增，可以使用 AtomicInteger：

```java
private final AtomicInteger count =
        new AtomicInteger(0);

public void increment() {
    count.incrementAndGet();
}
```

## 五、synchronized 与 ReentrantLock

### 1. synchronized

synchronized 是 Java 内置监视器锁机制，可以修饰实例方法、静态方法和代码块。

```java
public class Counter {
    private int count;

    public synchronized void increment() {
        count++;
    }

    public static synchronized void execute() {
        // 静态同步方法
    }
}
```

实例同步方法锁定当前对象，即 this。

静态同步方法锁定当前类对应的 Class 对象。

同步代码块可以指定锁对象：

```java
synchronized (lock) {
    count++;
}
```

主要特点：

- 自动获取和释放锁。
- 支持可重入。
- 具有互斥和可见性保证。
- 锁释放时能够建立相应的 happens-before 关系。

可重入意味着同一线程已经获得锁后，可以再次获得同一把锁，而不会因为重复获取自身持有的锁而永久阻塞。

### 2. ReentrantLock

ReentrantLock 是显式锁，位于 java.util.concurrent.locks 包中。

```java
private final ReentrantLock lock =
        new ReentrantLock();

public void update() {
    lock.lock();
    try {
        // 临界区
    } finally {
        lock.unlock();
    }
}
```

与 synchronized 相比，ReentrantLock 提供更多控制能力：

- 支持公平锁和非公平锁。
- 支持可中断获取锁。
- 支持 tryLock()。
- 支持多个 Condition 条件队列。
- 需要手动释放锁。

公平锁按照等待顺序提供获取锁的机会，但不意味着所有场景下严格按照线程启动时间执行。

### 3. 两种锁的区别

| 对比 | synchronized | ReentrantLock |
|---|---|---|
| 实现方式 | JVM 内置监视器 | 显式锁 |
| 释放方式 | 自动释放 | 手动 unlock |
| 可重入 | 支持 | 支持 |
| 公平策略 | 不提供公平选择 | 支持公平配置 |
| 条件变量 | wait/notify | Condition |
| 中断获取锁 | 不支持直接中断获取 | 支持 lockInterruptibly |
| 超时尝试 | 不直接提供 | 支持 tryLock 超时 |

选择原则：简单互斥优先考虑 synchronized；需要公平性、超时、中断或多个条件队列时考虑 ReentrantLock。

## 六、线程池

线程池通过复用工作线程，减少线程创建和销毁开销，并控制并发数量和任务排队规模。

核心实现是 ThreadPoolExecutor。

### 1. 七个核心参数

```java
ThreadPoolExecutor executor =
        new ThreadPoolExecutor(
                4,
                8,
                60,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(100),
                Executors.defaultThreadFactory(),
                new ThreadPoolExecutor.AbortPolicy()
        );
```

| 参数 | 含义 |
|---|---|
| corePoolSize | 核心线程数 |
| maximumPoolSize | 最大线程数 |
| keepAliveTime | 非核心线程空闲存活时间 |
| unit | 存活时间单位 |
| workQueue | 任务等待队列 |
| threadFactory | 线程创建工厂 |
| handler | 拒绝策略 |

### 2. 线程池任务执行流程

1. 工作线程数量小于核心线程数时，优先创建核心线程。
2. 核心线程达到上限后，将任务放入工作队列。
3. 队列已满且线程数小于最大线程数时，创建非核心线程。
4. 队列和线程数均达到上限时，执行拒绝策略。

注意：核心线程默认可能在创建时就启动，也可以通过 prestartAllCoreThreads() 提前启动。

### 3. 四种常见拒绝策略

- AbortPolicy：抛出 RejectedExecutionException。
- CallerRunsPolicy：由提交任务的线程执行任务。
- DiscardPolicy：直接丢弃新任务。
- DiscardOldestPolicy：丢弃队列中最早等待的任务，再尝试提交新任务。

生产环境需要根据业务重要性选择策略。订单、支付等关键任务不能随意丢弃，应考虑持久化、消息队列、重试或降级方案。

### 4. 线程池参数如何设置

CPU 密集型任务主要消耗 CPU，线程数量通常接近 CPU 核心数。

IO 密集型任务经常等待网络、磁盘或数据库响应，可以适当增加线程数量，但仍需要考虑数据库连接数、下游服务承载能力和内存限制。

线程池还需要监控：

- 活跃线程数。
- 任务队列长度。
- 任务等待时间。
- 任务执行耗时。
- 拒绝任务数量。
- 异常任务数量。

不建议直接使用无界队列，否则高峰期任务不断积压，可能导致内存溢出。

## 七、死锁及排查

死锁指多个线程互相持有对方需要的锁，形成永久等待。

死锁产生通常需要四个条件：

1. 互斥条件：资源一次只能被一个线程持有。
2. 请求并保持：持有资源的线程继续申请其他资源。
3. 不可剥夺：资源不能被强制抢占。
4. 循环等待：线程之间形成环形等待关系。

示例：

```java
Object lockA = new Object();
Object lockB = new Object();

Thread t1 = new Thread(() -> {
    synchronized (lockA) {
        synchronized (lockB) {
            System.out.println("线程1");
        }
    }
});

Thread t2 = new Thread(() -> {
    synchronized (lockB) {
        synchronized (lockA) {
            System.out.println("线程2");
        }
    }
});
```

两个线程可能分别持有 lockA 和 lockB，然后互相等待。

### 排查方式

生产环境出现线程阻塞时，可以使用 jstack 获取线程栈信息。

重点观察：

- BLOCKED 状态线程。
- waiting to lock 信息。
- locked 信息。
- 是否存在循环等待。
- 是否有线程池任务全部阻塞。

也可以结合 JVM 线程转储、监控指标和应用日志定位问题。

预防方法：

- 统一锁获取顺序。
- 减少嵌套锁。
- 控制锁持有时间。
- 使用 tryLock 设置超时。
- 避免在持锁期间执行远程调用。

## 八、ThreadLocal

ThreadLocal 用于保存线程独立的数据副本。不同线程通过同一个 ThreadLocal 对象访问时，通常得到各自独立的值。

```java
private static final ThreadLocal<Long> USER_ID =
        new ThreadLocal<>();

public void process(Long userId) {
    try {
        USER_ID.set(userId);
        // 处理当前用户业务
    } finally {
        USER_ID.remove();
    }
}
```

常见应用：

- 用户上下文传递。
- 请求级别数据保存。
- 数据库连接或事务上下文。
- 日期格式化等线程隔离场景。

### ThreadLocal 底层原理

每个线程内部维护 ThreadLocalMap。ThreadLocal 对象作为 Key，对应的 Value 存放在线程自己的 Map 中。

ThreadLocalMap 的 Key 使用弱引用，而 Value 使用强引用。

如果 ThreadLocal 对象失去外部强引用，Key 可能被 GC 回收，但 Value 不一定立即清除。

在线程池中，线程会长期复用，如果不调用 remove()，可能导致 Value 长期滞留，产生内存泄漏风险或错误的数据复用。

因此，ThreadLocal 使用完毕后，特别是在请求处理结束时，应在 finally 中调用 remove()。

### 面试追问

1. volatile 和 synchronized 的区别？

   volatile 主要解决可见性和有序性，synchronized 同时提供互斥、可见性和有序性保证。

2. synchronized 为什么可重入？

   JVM 监视器锁支持持有线程重复进入，并维护相应的重入状态。

3. 线程池为什么不建议使用 Executors 创建？

   部分快捷工厂方法使用无界队列或较大的线程上限，容易造成任务堆积或资源耗尽。显式配置 ThreadPoolExecutor 更可控。

4. sleep 和 wait 有什么区别？

   sleep 不释放已经持有的锁；wait 会释放当前对象监视器锁，并等待通知或超时。

5. 如何避免死锁？

   统一锁顺序、减少嵌套锁、控制锁持有时间，并合理使用超时机制。

6. AtomicInteger 如何实现原子操作？

   主要依靠 CAS 和底层原子操作实现并发更新。

---
