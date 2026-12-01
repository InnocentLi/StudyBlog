# 10. Java 魔法类 Unsafe 详解

## 1. Unsafe 是什么

> **一句话：** `sun.misc.Unsafe` 是 JDK 的内部底层工具类，通过 native 方法绕过 Java 的类型安全和内存管理限制，直接操作堆外内存、对象字段、数组元素、CAS 和线程。


阅读 JUC 源码会发现，很多并发工具类都依赖 Unsafe：

- `AtomicInteger`、`AtomicReference` 等原子类使用 CAS。
- `AQS` 使用 CAS 修改同步状态，并通过 `LockSupport` 阻塞和唤醒线程。
- `ConcurrentHashMap` 使用 Unsafe 读写 volatile 字段。
- `DirectByteBuffer` 使用 Unsafe 分配和释放堆外内存。

```mermaid
flowchart LR
    U["Unsafe<br/>底层内存与并发原语"]

    subgraph JUC["JUC 并发工具"]
        A["Atomic 类"]
        Q["AQS"]
        C["ConcurrentHashMap"]
        L["LockSupport"]
    end

    D["DirectByteBuffer"]
    M["堆外内存"]

    U -->|"CAS"| A
    U -->|"CAS"| Q
    U -->|"字段访问 / CAS"| C
    U -->|"park / unpark"| L
    Q -->|"阻塞 / 唤醒"| L
    U -->|"allocate / free"| D
    D -->|"使用"| M

    V["VarHandle / Atomic 类"]
    S["LockSupport"]
    F["Foreign Function & Memory API"]

    U -. "字段、数组与原子访问优先使用" .-> V
    U -. "线程阻塞与唤醒优先使用" .-> S
    U -. "堆外内存优先使用" .-> F
```

Unsafe 能像 C 指针一样读写内存，因此越界、野指针、重复释放等问题不会像普通 Java 异常一样被可靠地拦截，甚至可能直接导致 JVM 崩溃。

### 1.1 所在位置

| JDK 版本 | 位置 | 说明 |
| --- | --- | --- |
| JDK 8 及以前 | `rt.jar` 中的 `sun.misc.Unsafe` | JDK 内部和第三方库共用 |
| JDK 9 至 JDK 17 | `jdk.unsupported` 模块中的 `sun.misc.Unsafe` | 保留兼容入口，内部委托给 JDK 实现 |
| JDK 9 及以后 | JDK 内部的 `jdk.internal.misc.Unsafe` | JDK 自身实现底层并发和内存操作 |
| JDK 9 及以后 | `VarHandle` | 替代字段、数组和 volatile 的常用操作 |

`sun.misc.Unsafe` 和 `jdk.internal.misc.Unsafe` 都不属于面向应用的稳定标准 API。

### 1.2 Native 方法

Unsafe 的很多方法由本地代码实现。Java 中用 `native` 修饰的方法只声明方法签名，具体实现位于 HotSpot 的本地代码中：

```java
public native long allocateMemory(long bytes);
public final native boolean compareAndSwapInt(
        Object object, long offset, int expected, int update);
```

Native 方法的作用包括：

1. 访问 Java 语言无法直接提供的操作系统或硬件能力。
2. 调用已有的 C/C++ 或平台指令实现。
3. 使用原子指令、内存屏障等对性能敏感的底层操作。

> **面试回答：** Unsafe 是 JDK 内部提供的底层工具类，通过 native 方法直接操作内存和并发原语。JUC 的原子类、AQS、LockSupport 和 DirectByteBuffer 都依赖它，但它不是稳定的应用 API，业务代码通常不直接使用。

## 2. 获取 Unsafe 实例

### 2.1 getUnsafe 的限制

`Unsafe` 的构造方法是私有的，不能直接 `new`：

```java
public final class Unsafe {
    private static final Unsafe theUnsafe;

    private Unsafe() {
    }

    public static Unsafe getUnsafe() {
        // 简化后的调用者类加载器检查
        if (!isSystemOrPlatformLoader(callerClass.getClassLoader())) {
            throw new SecurityException("Unsafe");
        }
        return theUnsafe;
    }
}
```

业务类由应用类加载器加载，不满足 `getUnsafe()` 的类加载器检查，因此直接调用会抛出：

```text
java.lang.SecurityException: Unsafe
```

### 2.2 通过反射获取

这是框架和底层工具中常见的兼容方式：

```java
import sun.misc.Unsafe;

import java.lang.reflect.Field;

public class UnsafeFactory {
    private UnsafeFactory() {
    }

    public static Unsafe getUnsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("cannot obtain Unsafe", e);
        }
    }
}
```

注意：反射访问需要当前 JDK 模块允许该私有字段可访问，未来 JDK 中可能完全移除相关方法，因此仅用于学习、兼容旧框架或受控的基础设施代码。

### 2.3 标准替代方案

| 需求 | 推荐方案 |
| --- | --- |
| 普通原子操作 | `AtomicInteger`、`AtomicReference`、`LongAdder` |
| 字段和数组的原子读写 | `VarHandle` |
| 线程阻塞唤醒 | `LockSupport` |
| 堆外内存 | Java 22 起正式提供的 Foreign Function & Memory API |
| 动态定义隐藏类 | `MethodHandles.Lookup.defineHiddenClass` |

> **面试回答：** Unsafe 的构造方法是私有的，`getUnsafe()` 只允许 JDK 平台或受信任的调用者使用。业务代码通常通过反射读取 `theUnsafe` 静态字段；更推荐使用 `Atomic*`、`VarHandle`、`LockSupport` 等标准 API。

## 3. 堆外内存操作

> **一句话：** Unsafe 可以分配、扩容、读写、拷贝和释放堆外内存；堆外内存不由 GC 回收，必须手动释放。

### 3.1 常用方法

```java
long allocateMemory(long bytes);
long reallocateMemory(long address, long bytes);
void setMemory(long address, long bytes, byte value);
void copyMemory(
        Object sourceBase, long sourceOffset,
        Object destinationBase, long destinationOffset,
        long bytes);
void freeMemory(long address);
```

堆外内存示例：

```java
Unsafe unsafe = UnsafeFactory.getUnsafe();

long address = 0L;
try {
    address = unsafe.allocateMemory(8);
    unsafe.setMemory(address, 8, (byte) 0);
    unsafe.putInt(address, 0x01010101);
    unsafe.putInt(address + 4, 0x02020202);

    System.out.println(unsafe.getInt(address));       // 16843009
    System.out.println(unsafe.getInt(address + 4));  // 33686018
} finally {
    if (address != 0L) {
        unsafe.freeMemory(address);
    }
}
```

`reallocateMemory()` 可能原地扩容，也可能在异地分配并拷贝数据：

- 原地扩容时，返回值可能等于旧地址。
- 异地扩容时，旧地址已经失效。
- 无论哪种情况，都只释放最终有效地址，不能再次释放旧地址。

重复释放、释放后继续访问或越界写入都可能破坏 JVM 内存。

### 3.2 DirectByteBuffer

`DirectByteBuffer` 使用堆外内存存放数据。JDK 8 的实现流程可以简化为：

1. 调用 `allocateMemory()` 分配堆外内存。
2. 调用 `setMemory()` 初始化内存。
3. 创建基于 `PhantomReference` 的 `Cleaner`。
4. `DirectByteBuffer` 被 GC 回收后，`Cleaner` 调用 `freeMemory()`。

堆外内存的主要用途：

- 减少 GC 需要管理的大对象和缓冲区。
- 做高频文件、Socket I/O 时减少堆内和堆外之间的拷贝。
- 在自定义内存池中精确控制缓冲区生命周期。

> **面试回答：** 堆外内存使用 `allocateMemory` 分配，使用 `freeMemory` 释放，不由 GC 管理。`DirectByteBuffer` 通过 Cleaner 在对象不可达后释放堆外内存。旧地址不能在重新分配后再次释放，否则可能 double free。

## 4. 对象字段操作

> **一句话：** Unsafe 可以通过 `对象引用 + 字段偏移量`绕过访问控制直接读写对象字段，还能绕过构造方法分配对象。

### 4.1 字段偏移量

```java
class User {
    private int age;
}

Unsafe unsafe = UnsafeFactory.getUnsafe();
Field field = User.class.getDeclaredField("age");
long offset = unsafe.objectFieldOffset(field);

User user = new User();
unsafe.putInt(user, offset, 18);
System.out.println(unsafe.getInt(user, offset)); // 18
```

`objectFieldOffset(Field)` 获取的是字段相对于对象起始地址的偏移量，而不是字段在栈上的地址。

### 4.2 普通、volatile 和有序写入

以 `int` 字段为例：

```java
int getInt(Object object, long offset);
void putInt(Object object, long offset, int value);

int getIntVolatile(Object object, long offset);
void putIntVolatile(Object object, long offset, int value);
void putOrderedInt(Object object, long offset, int value);
```

| 写入方式 | 内存语义 | 典型用途 |
| --- | --- | --- |
| `putInt` | 普通写入，无内存屏障 | 本地操作，不保证跨线程可见性 |
| `putOrderedInt` | release / 有序写入 | `AtomicInteger.lazySet` 类似语义 |
| `putIntVolatile` | volatile 写入 | 可见性、有序性和原子性 |

有序写入比 volatile 写入少了一些屏障和可见性约束，适合写入频率高、允许短暂延迟观察到最新值的场景。

### 4.3 绕过构造方法创建对象

```java
public class A {
    private int value = 1;

    public A() {
        value = 42;
    }
}

A a = (A) unsafe.allocateInstance(A.class);
System.out.println(a.value); // 0
```

`allocateInstance()` 只分配对象内存并把字段置为默认值，不执行构造方法，也不会执行字段初始化表达式。Objenesis、部分序列化框架和 mock 框架会用类似能力。

## 5. 数组操作

> **一句话：** 数组第 `i` 个元素的偏移量为 `arrayBaseOffset + i * arrayIndexScale`。

```java
long base = unsafe.arrayBaseOffset(int[].class);
int scale = unsafe.arrayIndexScale(int[].class);
int[] values = {10, 20, 30};

System.out.println(unsafe.getInt(values, base + 2L * scale)); // 30
```

在 64 位 HotSpot 下：

| 数组类型 | 首元素偏移量 | 元素大小 |
| --- | ---: | ---: |
| `int[]` | 16 | 4 字节 |
| `long[]` | 16 | 8 字节 |
| `Object[]` | 16 | 压缩指针时通常为 4 字节 |

数组偏移量由对象头和数组长度占用的空间决定，不同 JVM 或配置可能有所变化。

JDK 8 的 `AtomicIntegerArray` 使用：

1. `arrayBaseOffset(int[].class)` 获取首元素偏移量。
2. `arrayIndexScale(int[].class)` 获取元素间距。
3. 检查下标越界。
4. 使用偏移量调用 CAS 或原子加法。

JDK 9 起，JDK 内部转向 `VarHandle` 等更受支持的实现。

## 6. CAS 操作

> **一句话：** CAS 有三个操作数：对象和偏移量、预期值、新值；只有当前值等于预期值时才原子地更新。

```java
boolean compareAndSwapObject(Object object, long offset,
                             Object expected, Object update);
boolean compareAndSwapInt(Object object, long offset,
                          int expected, int update);
boolean compareAndSwapLong(Object object, long offset,
                           long expected, long update);
```

CAS 成功返回 `true`，失败返回 `false`。失败后调用方通常需要循环读取最新值并重试：

```java
while (true) {
    int current = unsafe.getIntVolatile(counter, offset);
    int next = current + 1;

    if (unsafe.compareAndSwapInt(counter, offset, current, next)) {
        break;
    }
}
```

### 6.1 AtomicInteger 的实现

简化后的 JDK 8 实现：

```java
public final int getAndAddInt(Object object, long offset, int delta) {
    int current;
    do {
        current = unsafe.getIntVolatile(object, offset);
    } while (!unsafe.compareAndSwapInt(
            object, offset, current, current + delta));
    return current;
}
```

CAS 的常见问题：

| 问题 | 说明 | 解决思路 |
| --- | --- | --- |
| 需要自旋 | CAS 失败后需要重试 | 优先使用 `Atomic*` |
| ABA | 值由 A→B→A，但 CAS 只看最终值 | 使用 `AtomicStampedReference` |
| CPU 消耗 | 高竞争下可能长时间重试 | 退避、分段计数或使用锁 |
| 只能更新一个变量 | 一次只能原子修改一个字段或引用 | 使用 `AtomicReference` 包装多个变量 |

> **面试回答：** CAS 是比较并交换，只有内存中的值等于预期值才更新。Unsafe 的 CAS 方法执行一次并立即返回，失败时需要自旋重试。`AtomicInteger` 内部通过 volatile 读加 CAS 自旋实现原子更新。

## 7. 内存屏障

> **一句话：** 内存屏障约束指令重排序；它不能替代 `volatile` 或锁来建立正确的可见性和 happens-before 关系。

```java
void loadFence();
void storeFence();
void fullFence();
```

| 方法 | 作用 |
| --- | --- |
| `loadFence()` | 限制屏障前后的读操作重排序，类似 acquire |
| `storeFence()` | 限制写操作和屏障后的操作重排序，类似 release |
| `fullFence()` | 同时约束读写重排序，语义最完整 |

标准替代：

- `VarHandle.acquireFence()`
- `VarHandle.releaseFence()`
- `VarHandle.fullFence()`

共享变量应使用 `volatile`、锁、原子类或读写模式匹配的 `VarHandle`。普通字段加一个 `loadFence()` 不会把普通读写变成受正确同步保护的数据。

### 7.1 StampedLock 的乐观读

`StampedLock` 的乐观读会先把共享变量读到局部变量，再调用 `validate()` 检查写锁是否已介入：

```java
public boolean validate(long stamp) {
    U.loadFence();
    return (stamp & SBITS) == (state & SBITS);
}
```

屏障用于限制读取共享变量和读取同步状态的重排序，JDK 9 起相应实现可使用 `VarHandle.acquireFence()`。

## 8. 线程调度

> **一句话：** `park()` 挂起当前线程，`unpark(thread)` 唤醒指定线程；它们使用每个线程最多一个的许可。

```java
void unpark(Object thread);
void park(boolean isAbsolute, long time);
```

- `park(false, 0L)`：一直阻塞，直到被 unpark、中断或虚假唤醒。
- `park(false, nanos)`：相对超时时间。
- `park(true, deadline)`：绝对截止时间，单位由具体 JDK 实现约定。
- 同一个线程最多持有一个许可；连续两次 `unpark()` 不会累加许可。
- 可以先 `unpark()` 再 `park()`，不会丢失唤醒。

### 8.1 与 wait/notify 的区别

| 特性 | `LockSupport.park/unpark` | `Object.wait/notify` |
| --- | --- | --- |
| 是否需要持有对象监视器 | 不需要 | 需要 |
| 唤醒目标 | 指定线程 | `notify` 随机，一个线程；`notifyAll` 全部唤醒 |
| 调用顺序 | 可以先唤醒后等待 | 先通知后等待可能丢失通知 |
| 中断 | 直接返回，不抛 `InterruptedException` | 抛出 `InterruptedException` |

`LockSupport` 封装了 Unsafe 的 `park/unpark`，AQS 再使用 `LockSupport` 阻塞和唤醒排队线程。

> **面试回答：** Unsafe 提供 park 和 unpark，许可机制最多只有一个，不会累加；先 unpark 后 park 仍然能唤醒。LockSupport 是受支持的封装，AQS 用它实现线程排队。依赖条件的 park 逻辑必须在循环中重新检查条件，因为它可能返回虚假唤醒。

## 9. 类和静态字段操作

### 9.1 静态字段

实例字段使用 `objectFieldOffset()`，静态字段使用 `staticFieldOffset()`：

```java
long offset = unsafe.staticFieldOffset(field);
Object base = unsafe.staticFieldBase(field);
Object value = unsafe.getObject(base, offset);
```

静态字段存放在类的元数据相关结构中，而不是某个对象中。读取静态字段前，相关类应已经完成初始化，否则可能读到未初始化状态。

从 JDK 9 开始，推荐使用 `MethodHandles.Lookup.findStaticVarHandle()` 或 `VarHandle`。

### 9.2 动态定义类

历史上的 `Unsafe.defineClass()` 和 `defineAnonymousClass()` 已被移除：

| 历史方法 | 当前替代 |
| --- | --- |
| `defineClass` | `MethodHandles.Lookup.defineClass` |
| `defineAnonymousClass` | `MethodHandles.Lookup.defineHiddenClass` |

JDK 8 至 JDK 14 的 Lambda 实现曾使用类似匿名类机制；JDK 15 起改为隐藏类。

## 10. 系统信息

```java
int addressSize();
int pageSize();
```

- `addressSize()` 返回本地指针大小：32 位是 4 字节，64 位是 8 字节。
- `pageSize()` 返回内存页大小，常见为 4096 字节。
- 64 位 JVM 即使开启压缩引用，对象引用也是压缩的，本地指针大小仍然是 8 字节。

NIO 会使用这些信息进行页对齐和页数计算，但业务代码一般不需要直接调用。

## 11. Unsafe 的演进

| JDK 版本 | 变化 |
| --- | --- |
| JDK 9 | 引入模块化；`sun.misc.Unsafe` 移入兼容模块；引入 `VarHandle` |
| JDK 11 | 移除 `defineClass` |
| JDK 15 | 提供隐藏类和 `Lookup.defineHiddenClass` |
| JDK 17 | 移除 `defineAnonymousClass` |
| JDK 22 | `Foreign Function & Memory API` 正式提供，移除部分旧 Class 初始化方法 |
| JDK 23 | 标记剩余内存访问方法为待移除，并提供关闭警告的启动选项 |
| JDK 24 | 首次调用部分内存访问方法时发出运行时警告 |

具体废弃、移除和警告行为会随着 JDK 发布变化，应以正在使用的 JDK 文档为准。

## 12. 总结

| Unsafe 能力 | 现代替代方案 |
| --- | --- |
| 字段读写、volatile 和 CAS | `VarHandle`、`Atomic*` |
| 数组元素原子操作 | `VarHandle` 或 `AtomicIntegerArray` |
| 堆外内存 | Arena 和 MemorySegment |
| 内存屏障 | `VarHandle.acquireFence/releaseFence/fullFence` |
| park/unpark | `LockSupport` |
| 动态定义类 | `Lookup.defineClass/defineHiddenClass` |

Unsafe 适合阅读 JDK 和中间件源码、理解底层原理。除非维护框架或底层基础设施，不要在普通业务代码中直接使用。
