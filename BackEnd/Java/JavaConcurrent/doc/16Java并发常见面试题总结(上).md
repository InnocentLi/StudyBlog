# 16 Java 并发：线程基础复习总结

## 1. 线程与进程
一句话：进程是程序的一次执行过程，是系统运行程序（分配资源）的基本单位；线程是比进程更小的执行单位，是 CPU 调度的基本单位。一个进程可以有多个线程，它们共享进程的堆和方法区。

### 1.1 何为进程
- 进程是程序的一次执行过程，是动态的：系统运行一个程序，就是一个进程从创建、运行到消亡的过程。
- 在 Java 中，启动 main 函数就是启动了一个 JVM 进程；main 函数所在的线程是该进程中的一个线程，称为主线程。
- 在 Windows 任务管理器中看到的每个运行中的 .exe，就是一个进程。

### 1.2 何为线程
- 一个进程在执行过程中可以产生多个线程。
- 同一进程的多个线程共享堆和方法区；每个线程私有程序计数器、虚拟机栈和本地方法栈。
- 因此创建线程、在线程间切换的开销比进程小得多，线程也被称为轻量级进程。

Java 程序天生就是多线程程序，用 JMX 查看一个普通 Java 程序里有哪些线程：

```java
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;

public class MultiThread {
    public static void main(String[] args) {
        // 获取 Java 线程管理 MXBean
        ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();
        // 不需要获取同步的 monitor 和 synchronizer 信息，仅获取线程和线程堆栈信息
        ThreadInfo[] threadInfos = threadMXBean.dumpAllThreads(false, false);
        // 遍历线程信息，仅打印线程 ID 和线程名称
        for (ThreadInfo threadInfo : threadInfos) {
            System.out.println("[" + threadInfo.getThreadId() + "] " + threadInfo.getThreadName());
        }
    }
}
```

输出（JDK 8 下的典型结果；JDK 版本不同，线程数量和名称会不同，例如新版本还会有 Common-Cleaner、Notification Thread 等）：

```text
[5] Attach Listener     // 添加事件
[4] Signal Dispatcher   // 分发处理给 JVM 信号的线程
[3] Finalizer           // 调用对象 finalize 方法的线程
[2] Reference Handler   // 清除 reference 的线程
[1] main                // main 线程，程序入口
```

结论：一个 Java 程序的运行，是 main 线程和多个其他线程同时运行。

### 1.3 Java 线程和操作系统线程的区别
一句话：平台线程通常 1:1 映射到操作系统线程，由 OS 调度；虚拟线程由 JVM 调度，挂载到平台线程上执行。所以不能把所有 Java 线程都等同于 OS 线程。

| 线程类型 | 出现时期 | 由谁调度 | 与 OS 线程的映射 | 特点 |
| --- | --- | --- | --- | --- |
| 绿色线程（Green Threads） | 早期 JDK | JVM（用户态） | 多对一 | 用户级线程，不能利用多核，已被淘汰 |
| 平台线程（Platform Thread） | HotSpot 中 `new Thread()` 创建的传统线程 | 操作系统 | 通常一对一 | 可利用多核；创建、切换成本较高，数量受限 |
| 虚拟线程（Virtual Thread） | Java 21 正式引入 | JVM | 多对多（大量虚拟线程复用少量平台线程作为载体） | 极轻量，适合大量阻塞型 IO 任务 |

用户线程 vs 内核线程：

| 对比项 | 用户线程 | 内核线程 |
| --- | --- | --- |
| 管理和调度 | 用户空间的程序（运行时）管理和调度 | 操作系统内核管理和调度 |
| 运行空间 | 用户空间（专门给应用程序使用） | 内核空间（只有内核程序可以访问） |
| 创建和切换成本 | 较低 | 通常更高 |
| 能否利用多核 | 取决于映射模型：多对一不能并行利用多核，多对多可以 | 可以直接利用多核 |

### 1.4 三种线程模型
线程模型 = 用户线程和内核线程之间的关联方式。

| 模型 | 映射关系 | Java 中的对应 |
| --- | --- | --- |
| 一对一 | 一个用户线程对应一个内核线程 | Windows、Linux 等主流系统上 HotSpot 的平台线程 |
| 多对一 | 多个用户线程映射到一个内核线程 | 早期的绿色线程 |
| 多对多 | 多个用户线程映射到多个内核线程 | 虚拟线程（由 JVM 调度到一组平台线程上执行） |

面试回答：Java 线程分平台线程和虚拟线程。HotSpot 的平台线程在主流系统上是一对一模型，一个 Java 线程对应一个内核线程，由操作系统调度；Java 21 的虚拟线程由 JVM 调度，大量虚拟线程挂载到少量平台线程上，属于多对多模型。

## 2. 线程与进程的关系、区别及优缺点 ⭐
一句话：线程是进程划分出的更小运行单位。各进程基本独立，同一进程内的线程却可能互相影响；线程执行开销小，但不利于资源的管理和保护，进程正好相反。

### 2.1 从 JVM 内存区域看关系（JDK 1.8 之后）
| 内存区域 | 线程私有 / 共享 | 作用 |
| --- | --- | --- |
| 程序计数器 | 私有 | 记录当前线程下一条要执行的字节码指令地址 |
| 虚拟机栈 | 私有 | 为 Java 方法（字节码）服务，存放栈帧 |
| 本地方法栈 | 私有 | 为 Native 方法服务；HotSpot 中与虚拟机栈合二为一 |
| 堆 | 共享 | 进程中最大的一块内存，几乎所有对象都在这里分配 |
| 方法区（JDK 1.8 起由元空间实现） | 共享 | 存放已加载的类信息、常量、静态变量、JIT 编译后的代码等 |

精确补充：方法区是 JVM 规范的概念，元空间是 HotSpot 在 JDK 1.8 后的实现（使用本地内存）。在 HotSpot 中，JDK 1.7 起字符串常量池和静态变量已移到堆中。

### 2.2 进程 vs 线程
| 对比项 | 进程 | 线程 |
| --- | --- | --- |
| 定位 | 系统运行程序、分配资源的基本单位 | 进程内更小的执行单位，CPU 调度的基本单位 |
| 资源 | 拥有独立的地址空间和资源 | 共享所属进程的堆和方法区 |
| 独立性 | 基本独立，互不影响 | 同一进程内的线程极可能相互影响 |
| 创建 / 切换开销 | 大 | 小 |
| 资源管理和保护 | 有利 | 不利 |

### 2.3 为什么程序计数器是私有的？
程序计数器有两个作用：

1.  字节码解释器通过改变程序计数器来依次读取指令，从而实现流程控制：顺序执行、选择、循环、异常处理。
2.  多线程下，记录当前线程执行到的位置，线程被切回来时能知道上次运行到哪儿。

注意：执行 Java 方法时，程序计数器记录下一条指令的地址；执行 native 方法时，其值为 undefined（未定义）。程序计数器也是 JVM 规范中唯一不会出现 OutOfMemoryError 的区域。

结论：程序计数器私有，是为了线程切换后能恢复到正确的执行位置。

### 2.4 为什么虚拟机栈和本地方法栈是私有的？
- 虚拟机栈：每个 Java 方法执行前会创建一个栈帧，存储局部变量表、操作数栈、动态链接（指向运行时常量池的方法引用）、方法返回地址等信息。方法从调用到执行完成，对应一个栈帧在虚拟机栈中入栈和出栈。
- 本地方法栈：作用与虚拟机栈非常相似。区别是虚拟机栈为 Java 方法（字节码）服务，本地方法栈为 Native 方法服务。HotSpot 中二者合二为一。

结论：为了保证线程中的局部变量不被别的线程访问到，虚拟机栈和本地方法栈是线程私有的。

### 2.5 一句话了解堆和方法区
堆和方法区是所有线程共享的资源：堆是进程中最大的一块内存，主要存放新创建的对象；方法区主要存放已被加载的类信息、常量、静态变量、JIT 编译后的代码等。正因为堆和方法区共享，多线程同时操作同一对象时才会出现线程安全问题。

## 3. 如何创建线程？
一句话：继承 Thread、实现 Runnable / Callable、线程池、CompletableFuture 都只是在 Java 代码中使用多线程的方式；严格来说，Java 只有一种方式创建线程，就是 new Thread().start()。

| 写法 | 本质 | 有无返回值 |
| --- | --- | --- |
| 继承 `Thread`，重写 `run()` | 直接就是一个 `Thread` | 无 |
| 实现 `Runnable` | 作为任务传给 `new Thread(runnable)` | 无 |
| 实现 `Callable` + `FutureTask` | `FutureTask` 实现了 `Runnable`，再交给 `Thread` | 有，可抛受检异常 |
| 线程池 | 池内部由 `ThreadFactory` 创建 `Thread` | 取决于提交的任务 |
| `CompletableFuture` | 任务跑在线程池（默认 `ForkJoinPool.commonPool()`）上 | 有 |

```java
// 1. Runnable
new Thread(() -> System.out.println("runnable")).start();

// 2. Callable + FutureTask：能拿到返回值
FutureTask<Integer> task = new FutureTask<>(() -> 1 + 1);
new Thread(task).start();
Integer result = task.get(); // 阻塞等待结果

// 3. 线程池
ExecutorService pool = Executors.newFixedThreadPool(2);
pool.submit(() -> System.out.println("pool"));
pool.shutdown();

// 4. Java 21 虚拟线程：同样是 Thread 对象
Thread.ofVirtual().start(() -> System.out.println("virtual"));
```

面试回答：常见的有五种写法，但它们最终都依赖 Thread.start()。Runnable、Callable 只是「任务」，线程池只是「复用线程」，真正启动系统线程的只有 start()。

## 4. 线程的生命周期和状态 ⭐
一句话：Java 线程在任一时刻只处于 Thread.State 定义的 6 种状态之一：NEW、RUNNABLE、BLOCKED、WAITING、TIMED_WAITING、TERMINATED，并随代码执行在它们之间切换。

![Java 线程六种状态及转换](../img/01JavaConcurrent.png)

读图：线程从 NEW 经 start() 进入 RUNNABLE；三种等待状态都从 RUNNABLE 进入，也必须回到 RUNNABLE；只有 RUNNABLE 能走到 TERMINATED。

### 4.1 六种状态
| 状态 | 含义 | 典型进入方式 | 离开方式 |
| --- | --- | --- | --- |
| NEW | 初始状态，线程已创建但未调用 start() | new Thread() | start() → RUNNABLE |
| RUNNABLE | 运行状态，调用 start() 后等待运行或正在运行 | start()；从其他状态返回 | 进入等待 / 阻塞，或执行完毕 |
| BLOCKED | 阻塞状态，等待 monitor 锁释放 | 进入 synchronized 方法/块时锁被占；wait() 被唤醒后重新抢锁失败 | 获得 monitor 锁 |
| WAITING | 等待状态，需等其他线程做出特定动作（通知或中断） | Object.wait()、Thread.join()、LockSupport.park() | notify() / notifyAll()、被 join 的线程结束、unpark()、interrupt() |
| TIMED_WAITING | 超时等待，到时间后自行返回 | Thread.sleep(n)、wait(n)、join(n)、LockSupport.parkNanos() | 超时，或与 WAITING 相同的唤醒方式 |
| TERMINATED | 终止状态，线程已运行完毕 | run() 执行完，或抛出未捕获异常 | 无（不能再次 start()） |

### 4.2 为什么 JVM 不区分 READY 和 RUNNING？
- 操作系统层面有 READY（可运行）和 RUNNING（运行）：READY 的线程获得 CPU 时间片后才进入 RUNNING。
- JVM 层面只能看到 RUNNABLE，所以 Java 把二者统称为 RUNNABLE。
- 原因：Thread.State 描述的是 JVM 层面的线程状态，不反映操作系统调度器的内部状态。调度策略、时间片长度、是否轮转都由操作系统及其配置决定，不能固定概括为「10～20 ms 的轮转调度」。
- 补充：线程在执行阻塞式 IO（如 socket read）时，在操作系统层面已被阻塞，但 jstack 中仍显示 RUNNABLE。

### 4.3 易错点
- BLOCKED 只对应 synchronized：ReentrantLock 等 JUC 锁基于 LockSupport.park()，等锁的线程是 WAITING / TIMED_WAITING。
- wait() 被唤醒不等于直接 RUNNABLE：wait() / wait(n) 被 notify() 或超时后，需要重新竞争 monitor 锁，失败则进入 BLOCKED。
- sleep(n) 超时后直接回到 RUNNABLE：因为 sleep() 不释放锁，也就不需要重新抢锁。
- start() 只能调用一次：对已启动或已终止的线程再次调用，会抛出 IllegalThreadStateException。

面试回答：Java 线程有 6 种状态。新建后是 NEW，调用 start() 进入 RUNNABLE；抢 synchronized 锁失败进入 BLOCKED；调用 wait()、join()、park() 进入 WAITING，带超时的版本和 sleep() 进入 TIMED_WAITING；run() 结束后是 TERMINATED。JVM 把操作系统的 READY 和 RUNNING 合并成了 RUNNABLE。

## 5. 什么是线程上下文切换？
一句话：线程让出 CPU 时，系统要保存当前线程的上下文（程序计数器、栈信息等运行条件和状态），再加载下一个线程的上下文，这就是上下文切换。

线程会在以下情况退出占用 CPU 的状态：

1.  主动让出 CPU：如调用 sleep()、wait() 等。
2.  时间片用完：操作系统要防止一个线程或进程长时间占用 CPU，导致其他线程或进程饿死。
3.  调用了阻塞类型的系统中断：如请求 IO，线程被阻塞。
4.  被终止或结束运行。

前三种会发生线程切换：保存当前线程的上下文，留待下次占用 CPU 时恢复现场，并加载下一个线程的上下文。（第 4 种情况线程已结束，不需要再保存它的上下文，但 CPU 同样会调度下一个线程。）

代价：上下文切换是现代操作系统的基本功能。每次切换都要保存和恢复信息，占用 CPU、内存等资源；频繁切换会导致整体效率低下。这也是「线程不是越多越好」的根本原因（见第 7 节）。

## 6. sleep() 与 wait()、start() 与 run()

### 6.1 Thread#sleep() 和 Object#wait() 对比
一句话：两者都能暂停线程；核心区别是 sleep() 不释放锁，wait() 释放锁。

| 对比项 | Thread.sleep() | Object.wait() |
| --- | --- | --- |
| 是否释放锁 | 不释放 | 释放当前对象的 monitor 锁（只释放这一把，线程持有的其他锁不释放） |
| 用途 | 暂停执行 | 线程间交互 / 通信 |
| 如何苏醒 | 时间到自动苏醒 | wait() 需别的线程调用同一对象的 notify() / notifyAll()；wait(long timeout) 超时后自动苏醒 |
| 调用前提 | 任意位置可调用 | 必须持有该对象的 monitor 锁（在 synchronized 中），否则抛 IllegalMonitorStateException |
| 定义位置 | Thread 类的静态方法 | Object 类的实例方法（final） |
| 对应状态 | TIMED_WAITING | WAITING（wait(n) 为 TIMED_WAITING） |
| 中断 | 被中断时抛 InterruptedException | 同左 |

精确补充：原资料说二者是「本地方法」，这在 JDK 8 中成立；较新的 JDK 为支持虚拟线程，将它们改成了 Java 方法，内部再调用 native 实现。面试说「native」时可以注明指的是 JDK 8。

wait() 的标准写法——用 while 而不是 if 判断条件，防止虚假唤醒（spurious wakeup）：

```java
synchronized (lock) {
    while (!condition) {
        lock.wait();   // 释放 lock，进入 WAITING
    }
    // 条件满足，继续执行
}

// 另一个线程
synchronized (lock) {
    condition = true;
    lock.notifyAll();  // 唤醒后，等待线程还需重新拿到 lock 才能继续
}
```

### 6.2 为什么 wait() 不定义在 Thread 中？
- wait() 的作用是让获得对象锁的线程等待，并自动释放该线程占有的对象锁。
- 每个对象（Object）都拥有对象锁；既然要释放对象锁并进入 WAITING，自然要操作对应的对象，而不是当前线程。
- 反过来，sleep() 定义在 Thread 中，是因为它只让当前线程暂停，不涉及对象，也不需要获得对象锁。

### 6.3 可以直接调用 Thread 类的 run() 方法吗？
一句话：可以调用，但不会启动新线程；只有 start() 才会启动线程并让它进入就绪状态。

| 对比项 | start() | run() |
| --- | --- | --- |
| 是否启动新线程 | 是，做好准备工作后由新线程自动执行 run() | 否，只是普通方法调用 |
| 执行所在线程 | 新线程 | 调用者所在的线程（如 main） |
| 可调用次数 | 只能一次 | 不限 |

```java
Thread t = new Thread(() ->
        System.out.println(Thread.currentThread().getName()));
t.run();    // 输出 main：在当前线程同步执行
t.start();  // 输出 Thread-0：在新线程中执行
```

面试回答：new 一个 Thread，线程进入新建状态；调用 start() 会启动线程并进入就绪状态，分配到时间片后自动执行 run()，这才是真正的多线程。直接调用 run() 只是在当前线程里执行一个普通方法，不是多线程。

## 7. 多线程

### 7.1 并发与并行、同步与异步
| 概念 | 定义 | 关键点 |
| --- | --- | --- |
| 并发 | 两个及以上的作业在同一时间段内执行 | 不一定同时，单核靠切换实现 |
| 并行 | 两个及以上的作业在同一时刻执行 | 真正同时，需要多核 |
| 同步 | 发出调用后，在没有得到结果之前，调用不返回，一直等待 | 调用方等结果 |
| 异步 | 调用发出后不等待结果，直接返回 | 结果之后通过回调、Future 等拿到 |

并发与并行最关键的区别：是否同时执行。

### 7.2 为什么要使用多线程？
一句话：线程切换和调度成本远小于进程；单核时代用它提高 CPU 和 IO 的利用率，多核时代用它利用多核并行计算。

总体上：
- 计算机底层：线程是轻量级进程、程序执行的最小单位，线程间切换和调度的成本远小于进程。多核 CPU 让多个线程可以真正同时运行，每个核心上争抢的线程更少，从而减少上下文切换。
- 互联网趋势：现在的系统动辄要求百万级甚至千万级的并发量，多线程并发编程是开发高并发系统的基础。

深入底层：

| 时代 | 多线程的目的 | 例子 |
| --- | --- | --- |
| 单核时代 | 提高单进程利用 CPU 和 IO 系统的效率 | 只有一个线程时，它被 IO 阻塞则整个进程被阻塞，CPU 和 IO 设备只有一个在工作，粗略地说效率只有 50%。多线程时，一个线程被 IO 阻塞，其他线程还能使用 CPU |
| 多核时代 | 提高进程利用多核 CPU 的能力 | 单线程计算复杂任务只能用到一个核；多线程可映射到多个核上执行，线程间没有资源竞争时，执行时间理想情况下约等于「单核执行时间 / CPU 核心数」 |

精确补充：「单核时间 / 核心数」只是理想上限。任务中必须串行的部分、锁竞争和线程协调开销都会让实际加速比低于核心数。

### 7.3 单核 CPU 支持 Java 多线程吗？
一句话：支持。操作系统通过时间片把 CPU 时间分给不同线程，单核一次只执行一个线程，但快速切换让人感觉多个任务在同时进行（并发而非并行）。

两种线程调度方式：

| 对比项 | 抢占式调度（Preemptive） | 协同式调度（Cooperative） |
| --- | --- | --- |
| 谁决定切换 | 操作系统决定何时暂停当前线程并切换 | 线程执行完后主动通知系统切换 |
| 触发方式 | 系统时钟中断（时间片）或高优先级事件（如 IO 完成） | 线程自己让出 |
| 优点 | 公平性和 CPU 利用率好，不易阻塞 | 上下文切换开销小 |
| 缺点 | 有上下文切换开销 | 公平性差，一个线程不让出就会卡住其他线程 |

Java 使用抢占式调度：JVM 本身不负责（平台）线程的调度，而是委托给操作系统。操作系统通常基于线程优先级和时间片调度，高优先级线程通常获得时间片的机会更多。

精确补充：
- Thread.setPriority()（1～10）只是给操作系统的提示，效果取决于平台（Linux 上 HotSpot 默认基本不生效），不能用它保证执行顺序。
- 虚拟线程由 JVM 调度，在阻塞点（如 IO、sleep、锁等待）主动让出载体线程，不按时间片抢占；载体线程本身仍由操作系统抢占式调度。

### 7.4 单核 CPU 上运行多个线程效率一定会高吗？ ⭐
一句话：不一定，取决于任务类型：CPU 密集型任务开很多线程会降低效率，IO 密集型任务开多线程能提高效率。

| 任务类型 | 特点 | 单核上开多线程的效果 |
| --- | --- | --- |
| CPU 密集型 | 主要做计算和逻辑处理，大量占用 CPU | 只会频繁切换，增加开销，降低效率 |
| IO 密集型 | 主要做读写文件、网络通信等，大部分时间在等 IO | 利用 CPU 等待 IO 的空闲时间，提高效率 |

「很多」也要适度，不能超过系统能承受的上限。常见的经验公式（N = CPU 核心数，仅作起点，最终以压测为准）：

$$
\text{CPU 密集型：线程数} \approx N + 1
$$

$$
\text{IO 密集型：线程数} \approx N \times \left(1 + \frac{\text{等待时间}}{\text{计算时间}}\right)
$$

## 8. 线程安全与死锁

### 8.1 使用多线程可能带来什么问题？
并发编程的目的是提高程序执行效率，但它并不总能提高运行速度，还可能带来内存泄漏、死锁、线程不安全等问题。

### 8.2 如何理解线程安全和不安全？
一句话：线程安全描述的是多线程访问同一份数据时，能否保证数据的正确性和一致性。

- 线程安全：不管多少个线程同时访问同一份数据，都能保证它的正确性和一致性。
- 线程不安全：多个线程同时访问同一份数据时，可能导致数据混乱、错误或丢失。

典型例子：count++ 不是原子操作（读取 → 加 1 → 写回），两个线程同时执行可能只加了一次；用 synchronized、AtomicInteger 等才能保证正确。

### 8.3 什么是线程死锁？ ⭐
一句话：多个线程同时被阻塞，它们中的一个或全部都在等待某个资源被释放；由于线程被无限期阻塞，程序不可能正常终止。

场景：线程 1 持有 resource1 并等待 resource2，线程 2 持有 resource2 并等待 resource1，等待链形成闭环。（原资料正文写成「线程 A 持有资源 2」，与其图和代码不一致，这里以代码为准。）

示例代码（来自《并发编程之美》）：

```java
public class DeadLockDemo {
    private static Object resource1 = new Object(); // 资源 1
    private static Object resource2 = new Object(); // 资源 2

    public static void main(String[] args) {
        new Thread(() -> {
            synchronized (resource1) {
                System.out.println(Thread.currentThread() + "get resource1");
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                System.out.println(Thread.currentThread() + "waiting get resource2");
                synchronized (resource2) {
                    System.out.println(Thread.currentThread() + "get resource2");
                }
            }
        }, "线程 1").start();

        new Thread(() -> {
            synchronized (resource2) {
                System.out.println(Thread.currentThread() + "get resource2");
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                System.out.println(Thread.currentThread() + "waiting get resource1");
                synchronized (resource1) {
                    System.out.println(Thread.currentThread() + "get resource1");
                }
            }
        }, "线程 2").start();
    }
}
```

输出（程序卡住，不会结束）：

```text
Thread[线程 1,5,main]get resource1
Thread[线程 2,5,main]get resource2
Thread[线程 1,5,main]waiting get resource2
Thread[线程 2,5,main]waiting get resource1
```

分析：线程 1 通过 synchronized (resource1) 拿到 resource1 的监视器锁，再 sleep(1000) 让线程 2 有机会拿到 resource2 的锁。两者睡醒后都去请求对方手里的资源，互相等待，产生死锁。此时两个线程都处于 BLOCKED 状态。

### 8.4 死锁的四个必要条件与预防
一句话：四个条件同时满足才会死锁；预防死锁就是破坏其中至少一个。

| 必要条件 | 含义 | 如何破坏（预防） |
| --- | --- | --- |
| 互斥 | 资源任意时刻只由一个线程占用 | 一般无法破坏，用锁本来就是为了互斥 |
| 请求与保持 | 线程因请求资源阻塞时，对已获得的资源保持不放 | 一次性申请所有资源 |
| 不剥夺 | 已获得的资源在使用完之前不能被其他线程强行剥夺 | 申请不到其他资源时，主动释放已占有的资源 |
| 循环等待 | 若干线程形成头尾相接的循环等待资源关系 | 按同一顺序申请资源，反序释放 |

「主动释放」在 Java 中用 synchronized 做不到（它会一直等），常用 ReentrantLock.tryLock() 带超时实现：

```java
if (lock1.tryLock(1, TimeUnit.SECONDS)) {
    try {
        if (lock2.tryLock(1, TimeUnit.SECONDS)) {
            try {
                // 同时持有两把锁，执行业务
            } finally {
                lock2.unlock();
            }
        }
        // 拿不到 lock2：走到这里释放 lock1，稍后重试
    } finally {
        lock1.unlock();
    }
}
```

### 8.5 如何避免死锁？
- 预防 vs 避免：预防是从设计上破坏必要条件；避免是在资源分配时借助算法（如银行家算法）评估，只在分配后系统仍处于安全状态时才分配。
- 安全状态：系统能按某种线程推进顺序（P1、P2、P3……Pn）为每个线程分配所需资源，直到满足每个线程对资源的最大需求，使每个线程都能顺利完成。`<P1, P2, P3 … Pn>` 称为安全序列。

把线程 2 改成和线程 1 同样的顺序申请资源，就不会死锁：

```java
new Thread(() -> {
    synchronized (resource1) {          // 先 resource1
        System.out.println(Thread.currentThread() + "get resource1");
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        System.out.println(Thread.currentThread() + "waiting get resource2");
        synchronized (resource2) {      // 再 resource2
            System.out.println(Thread.currentThread() + "get resource2");
        }
    }
}, "线程 2").start();
```

输出：

```text
Thread[线程 1,5,main]get resource1
Thread[线程 1,5,main]waiting get resource2
Thread[线程 1,5,main]get resource2
Thread[线程 2,5,main]get resource1
Thread[线程 2,5,main]waiting get resource2
Thread[线程 2,5,main]get resource2

Process finished with exit code 0
```

分析：线程 1 先拿到 resource1 的监视器锁，线程 2 就拿不到了；线程 1 再拿 resource2 也能拿到，然后释放两把锁，线程 2 再拿到并执行。按序申请破坏了循环等待条件，因此避免了死锁。

### 8.6 如何检测死锁？
| 方式 | 用法 | 说明 |
| --- | --- | --- |
| jstack | `jstack <pid>` | 打印线程栈；发现 Java 级别死锁时会输出 Found one Java-level deadlock，并列出相关线程及其持有、等待的锁 |
| jcmd | `jcmd <pid> Thread.print -l` | 同上，-l 额外打印并发锁（如 ReentrantLock）信息 |
| JConsole / VisualVM | 图形化工具 | JConsole：在 JDK 的 bin 目录打开 jconsole → 连接目标程序 → 线程页 →「检测死锁」 |
| 代码中检测 | `ThreadMXBean.findDeadlockedThreads()` | 返回陷入死锁的线程 ID，可用于监控告警 |

注意：jmap 用于查看堆信息或生成堆转储，不是死锁诊断工具。Mac 用户可用 /usr/libexec/java_home -V 查看 JDK 安装目录。

主要总结：死锁是多个线程互相等待对方持有的资源而永久阻塞。它有四个必要条件：互斥、请求与保持、不剥夺、循环等待。预防就是破坏后三个之一，最常用的是按固定顺序加锁，或用 tryLock 带超时。排查时用 jstack 或 JConsole 检测。