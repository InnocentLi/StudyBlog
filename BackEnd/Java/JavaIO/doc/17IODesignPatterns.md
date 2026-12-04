# Java IO 中的设计模式 面试复习

配套可运行示例：[17IODesignPatternsDemo.java](../src/17IODesignPatternsDemo.java)。

## 1. 装饰器模式（Decorator）

**一句话**：在不修改原有类的前提下，用“包一层”的组合方式动态增强对象功能，包装后的对象类型不变，可以继续被包装。

### 1.1 IO 中的角色

| 角色 | 字节输入流中的对应 | 作用 |
| --- | --- | --- |
| 抽象组件 Component | `InputStream` | 统一接口 |
| 具体组件 ConcreteComponent | `FileInputStream`、`ByteArrayInputStream` | 真正读数据源 |
| 抽象装饰器 Decorator | `FilterInputStream` | 持有一个 `InputStream`，默认把调用原样转发 |
| 具体装饰器 ConcreteDecorator | `BufferedInputStream`、`DataInputStream`、`InflaterInputStream` | 在转发前后增加功能 |

输出方向同理：`OutputStream` → `FilterOutputStream` → `BufferedOutputStream`、`DataOutputStream`、`DeflaterOutputStream`。

`FilterInputStream` 的核心结构（节选）：

```java
public class FilterInputStream extends InputStream {
    protected volatile InputStream in;          // 组合：持有被装饰对象

    protected FilterInputStream(InputStream in) {
        this.in = in;
    }

    public int read() throws IOException {
        return in.read();                       // 默认只做委托
    }
}
```

两个关键点：**继承** `InputStream` 是为了类型一致（能替代原对象、能嵌套）；**组合**一个 `InputStream` 是为了复用并增强任意实现。

### 1.2 BufferedInputStream 增强 FileInputStream

构造函数接收任意 `InputStream`：

```java
public BufferedInputStream(InputStream in) {
    this(in, DEFAULT_BUFFER_SIZE);              // 默认 8192 字节
}

//
public BufferedInputStream(InputStream in, int size) {
    super(in);
    if (size <= 0) {
        throw new IllegalArgumentException("Buffer size <= 0");
    }
    buf = new byte[size];
}
```

以上是 JDK 8 的写法。JDK 21 中，当实例类型恰好是 `BufferedInputStream`（非子类）时，缓冲区改为首次使用时才分配。

使用示例（`input.txt` 内容为 `JavaGuide`，输出 `vaGuide`）：

```java
try (InputStream in = new BufferedInputStream(new FileInputStream("input.txt"))) {
    in.skipNBytes(2);                           // JDK 12+，保证跳过 2 个字节
    int content;
    while ((content = in.read()) != -1) {
        System.out.print((char) content);
    }
} catch (IOException e) {
    e.printStackTrace();
}
```

- `skip(n)` 实际跳过的字节数可能小于 n，需要检查返回值，或改用 `skipNBytes(n)`。
- `(char) content` 把单个字节当字符，只适用于 ASCII；读中文要用字符流。

性能来源：`FileInputStream.read()` 每读 1 个字节就发起一次系统调用；缓冲流一次读一大块到内存数组，后续从数组取。

### 1.3 为什么不直接写 BufferedFileInputStream？

如果用继承，就要为每种数据源 × 每种功能组合写一个子类：`BufferedFileInputStream`、`BufferedByteArrayInputStream`、`BufferedZipFileInputStream`……M 种数据源、N 种功能会产生约 M × N 个类。装饰器只需 M + N 个类，运行时自由组合。

### 1.4 嵌套多个装饰器

```java
// 读：文件 → 缓冲 → 解析 ZIP
try (ZipInputStream zis = new ZipInputStream(
        new BufferedInputStream(new FileInputStream(fileName)))) {
    ZipEntry entry;
    while ((entry = zis.getNextEntry()) != null) {
        byte[] data = zis.readAllBytes();       // 只读当前条目
    }
}

// 写：解析方向相反
try (ZipOutputStream zos = new ZipOutputStream(
        new BufferedOutputStream(new FileOutputStream(fileName)))) {
    zos.putNextEntry(new ZipEntry("hello.txt"));
    zos.write("hi".getBytes(StandardCharsets.UTF_8));
    zos.closeEntry();
}
```

```mermaid
flowchart LR
    Z["ZipInputStream<br/>解析 ZIP"] --> B["BufferedInputStream<br/>缓冲字节"]
    B --> F["FileInputStream<br/>读取文件"]
```

继承链：`ZipInputStream` → `InflaterInputStream` → `FilterInputStream` → `InputStream`；`ZipOutputStream` → `DeflaterOutputStream` → `FilterOutputStream` → `OutputStream`。

- 只需关闭最外层流，`close()` 会逐层向内传递。
- 压缩输出流必须 `close()` 或 `finish()`，只 `flush()` 得到的是不完整的 ZIP 文件。
- 若外层构造函数可能抛异常（如 `GZIPInputStream` 构造时读文件头），应把内层流单独声明在 try-with-resources 中，避免文件句柄泄漏。

### 1.5 字符流中的装饰器

`BufferedReader` 增强任意 `Reader`，`BufferedWriter` 增强任意 `Writer`。它们直接继承 `Reader` / `Writer`，并没有经过 `FilterReader` / `FilterWriter`，但结构同样是装饰器。

```java
try (BufferedWriter bw = new BufferedWriter(
        new OutputStreamWriter(new FileOutputStream(fileName), StandardCharsets.UTF_8))) {
    bw.write("你好");
}

// 等价的简洁写法；默认覆盖已有文件
try (BufferedWriter bw = Files.newBufferedWriter(Path.of(fileName), StandardCharsets.UTF_8)) {
    bw.write("你好");
}
```

### 1.6 手写一个装饰器

```java
class UpperCaseInputStream extends FilterInputStream {
    UpperCaseInputStream(InputStream in) { super(in); }

    @Override
    public int read() throws IOException {
        int c = super.read();
        return c == -1 ? -1 : upperAscii(c);
    }

    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        int n = super.read(b, off, len);
        for (int i = off; i < off + n; i++) {   // n == -1 时循环不执行
            b[i] = (byte) upperAscii(b[i] & 0xFF);
        }
        return n;
    }

    private static int upperAscii(int c) {
        return c >= 'a' && c <= 'z' ? c - ('a' - 'A') : c;
    }
}

try (InputStream in = new UpperCaseInputStream(
        new BufferedInputStream(new FileInputStream("input.txt")))) {
    System.out.println(new String(in.readAllBytes(), StandardCharsets.US_ASCII));
}
// ASCII 输入 JavaGuide 输出 JAVAGUIDE
```

易错点：单字节 `read()` 和数组 `read(byte[], int, int)` 都要重写，因为 `FilterInputStream` 的数组版本直接委托给内层流，不会调用你的 `read()`。此实现只转换 ASCII 小写字母，其余字节原样保留；处理 Unicode 大小写应先解码为字符。

### 1.7 优缺点

| 优点 | 缺点 |
| --- | --- |
| 比继承灵活，功能可按需组合 | 小类很多，初学时难分清 |
| 符合开闭原则：扩展不改原类 | 嵌套深时调用栈长，排查不直观 |
| 单一职责：每个装饰器只做一件事 | 嵌套顺序会影响结果和性能 |

## 2. 适配器模式（Adapter）

**一句话**：把一个类的接口转换成调用方期望的另一个接口，让原本不兼容的类能协同工作，类似电源转换插头。

### 2.1 对象适配器与类适配器

- **适配者（Adaptee）**：已有的、接口不匹配的类。
- **目标接口（Target）**：调用方期望的接口。
- **适配器（Adapter）**：实现目标接口，内部调用适配者。

```java
interface TypeC { void chargeByTypeC(); }                 // Target

class UsbA { void chargeByUsbA() { System.out.println("USB-A"); } }  // Adaptee

// 对象适配器：组合（推荐）
class ObjectAdapter implements TypeC {
    private final UsbA usbA;
    ObjectAdapter(UsbA usbA) { this.usbA = usbA; }
    @Override public void chargeByTypeC() { usbA.chargeByUsbA(); }
}

// 类适配器：继承
class ClassAdapter extends UsbA implements TypeC {
    @Override public void chargeByTypeC() { chargeByUsbA(); }
}
```

| 对比 | 对象适配器 | 类适配器 |
| --- | --- | --- |
| 实现方式 | 组合 | 继承 |
| 可适配范围 | 适配者及其所有子类 | 只适配被继承的那个类 |
| 限制 | 无 | Java 单继承：目标只能是接口，适配者不能是 `final` |
| 能否重写适配者方法 | 不能直接重写 | 可以 |

### 2.2 字节流 → 字符流：InputStreamReader / OutputStreamWriter

它们是**对象适配器**，也是字节流与字符流之间的桥梁。

| 角色 | 读方向 | 写方向 |
| --- | --- | --- |
| Target（期望接口） | `Reader` | `Writer` |
| Adapter | `InputStreamReader` | `OutputStreamWriter` |
| Adaptee | `InputStream` 及其子类 | `OutputStream` 及其子类 |
| 内部转换器 | `StreamDecoder`：字节 → 字符（解码） | `StreamEncoder`：字符 → 字节（编码） |

```java
// InputStreamReader 是适配器，FileInputStream 是被适配对象
InputStreamReader isr = new InputStreamReader(
        new FileInputStream(fileName), StandardCharsets.UTF_8);
// BufferedReader 再对它做增强（装饰器）
BufferedReader reader = new BufferedReader(isr);
```

源码结构（JDK 21，节选简化）：

```java
public class InputStreamReader extends Reader {
    private final StreamDecoder sd;             // 实际做解码

    public InputStreamReader(InputStream in) {
        super(in);                              // 以 in 作为锁对象
        Charset cs = Charset.defaultCharset();
        sd = StreamDecoder.forInputStreamReader(in, lockFor(this), cs);
    }

    @Override
    public int read() throws IOException {
        return sd.read();
    }
}

public class OutputStreamWriter extends Writer {
    private final StreamEncoder se;             // 实际做编码

    @Override
    public void write(int c) throws IOException {
        se.write(c);
    }
}
```

字符集要点：JDK 18 起默认字符集统一为 UTF-8（[JEP 400](https://openjdk.org/jeps/400)）；JDK 17 及以前取决于操作系统和区域设置，同一段代码在不同机器上可能乱码。建议始终显式传 `StandardCharsets.UTF_8`，它还能避免处理 `UnsupportedEncodingException`。

`FileReader` 是 `InputStreamReader` 的子类，`FileWriter` 是 `OutputStreamWriter` 的子类，相当于“适配器 + 默认打开文件”的便捷类。

### 2.3 FutureTask：Runnable 适配成 Callable

`FutureTask` 内部只认 `Callable`，传入 `Runnable` 时先做适配：

```java
public FutureTask(Runnable runnable, V result) {
    this.callable = Executors.callable(runnable, result);
    this.state = NEW;
}

// Executors
public static <T> Callable<T> callable(Runnable task, T result) {
    if (task == null)
        throw new NullPointerException();
    return new RunnableAdapter<T>(task, result);
}

// 适配器：Target = Callable，Adaptee = Runnable
private static final class RunnableAdapter<T> implements Callable<T> {
    private final Runnable task;
    private final T result;

    RunnableAdapter(Runnable task, T result) {
        this.task = task;
        this.result = result;
    }

    public T call() {
        task.run();
        return result;          // Runnable 没有返回值，返回事先指定的结果
    }
}
```

```java
FutureTask<String> task = new FutureTask<>(() -> System.out.println("run"), "done");
task.run();                      // 打印 run
System.out.println(task.get()); // 打印 done
```

`ExecutorService.submit(Runnable)` 走的也是这条路径。

### 2.4 其他常见适配器

| 位置 | 适配关系 |
| --- | --- |
| `Arrays.asList(array)` | 数组 → `List`（固定长度，底层仍是原数组） |
| `Collections.list(e)` / `Collections.enumeration(c)` | `Enumeration` 与集合互转 |
| Spring MVC `HandlerAdapter` | 不同类型的 Handler → `DispatcherServlet` 的统一调用方式 |

## 3. 装饰器 vs 适配器 vs 代理

**一句话**：装饰器“接口不变、功能增强”，适配器“接口改变、让双方能对接”，代理“接口不变、控制访问”。

| 对比项 | 装饰器 | 适配器 | 代理 |
| --- | --- | --- | --- |
| 目的 | 动态增强功能 | 解决接口不兼容 | 控制对目标的访问，附加通用逻辑 |
| 对外接口 | 与原对象相同 | 与适配者不同 | 与目标对象相同 |
| 类型关系 | 装饰器与原始类须有共同的父类或接口 | 适配器与适配者不需要 | 代理与目标实现同一接口，或代理是目标的子类 |
| 能否嵌套 | 常见多层嵌套 | 一般只转一次 | 可以多层，但不是重点 |
| 被包装对象 | 通常由调用方传入 | 由调用方传入或继承而来 | 常由代理自己或框架管理 |
| JDK / 框架例子 | `BufferedInputStream` | `InputStreamReader`、`RunnableAdapter` | Spring AOP |

同一行代码里两种模式经常一起出现：

```java
Reader r = new BufferedReader(                          // 装饰器：Reader → Reader
        new InputStreamReader(                          // 适配器：InputStream → Reader
                new FileInputStream(fileName), StandardCharsets.UTF_8));
```

判断方法：看构造参数的类型和自身类型。`BufferedReader(Reader)` 本身还是 `Reader`，是装饰器；`InputStreamReader(InputStream)` 本身是 `Reader`，类型变了，是适配器。

**面试回答**：IO 流里两种模式都有。装饰器的代表是缓冲流，它和被包装的流继承同一个抽象类，在不改原类的情况下增加缓冲能力，并且可以层层嵌套，避免了继承导致的类爆炸。适配器的代表是 `InputStreamReader` 和 `OutputStreamWriter`，它们持有字节流、对外表现为字符流，内部用 `StreamDecoder` 和 `StreamEncoder` 做编解码。区别在于装饰器不改变接口，适配器就是为了改变接口。

## 4. 工厂模式（Factory）

**一句话**：把对象的创建封装起来，调用方只面向抽象类型，不关心具体实现类；NIO 中大量使用。

```java
InputStream is = Files.newInputStream(Paths.get(generatorLogoPath));
```

| 调用 | 类型 | 实际拿到的对象（JDK 21，Linux） |
| --- | --- | --- |
| `Files.newInputStream(path)` | 静态工厂方法 | `sun.nio.ch.ChannelInputStream` |
| `Paths.get("a.txt")` / `Path.of("a.txt")` | 静态工厂方法 | `sun.nio.fs.UnixPath` |
| `zipFs.getPath("hello.txt")` | 工厂方法：子类决定产品类型 | `jdk.nio.zipfs.ZipPath` |

### 4.1 调用链

```java
// Paths.get 委托给 Path.of（JDK 11+ 推荐直接用 Path.of）
Path.of(first, more)
    → FileSystems.getDefault().getPath(first, more)

// Files.newInputStream 委托给该路径所属的文件系统提供者
Files.newInputStream(path, options)
    → provider(path).newInputStream(path, options)
```

`FileSystem.getPath()` 是抽象方法，默认文件系统返回操作系统对应的 `Path`，ZIP 文件系统返回 `ZipPath`。调用方代码完全一样：

```java
try (FileSystem zipFs = FileSystems.newFileSystem(Path.of("a.zip"))) {  // JDK 13+
    Path p = zipFs.getPath("hello.txt");
    System.out.println(Files.readString(p));    // 像读普通文件一样读 ZIP 内条目
}
```

`ZipFileSystem` 在 JDK 9+ 位于 `jdk.zipfs` 模块的 `jdk.nio.zipfs` 包，属于内部实现，业务代码只应面向 `FileSystem`。

### 4.2 几种“工厂”的区别

| 名称 | 做法 | 是否 GoF 23 种模式 | 扩展新产品时 |
| --- | --- | --- | --- |
| 静态工厂方法 | 用静态方法代替构造器，如 `List.of()` | 否 | 修改该方法的内部实现 |
| 简单工厂 | 一个工厂类按参数决定创建哪个产品 | 否 | 修改工厂的分支判断 |
| 工厂方法 | 父类声明创建方法，子类决定产品 | 是 | 新增子类 |
| 抽象工厂 | 一个工厂创建一族相关产品 | 是 | 新增整套工厂实现 |

`FileSystem` 能创建 `Path`、`PathMatcher`、`WatchService` 等一族配套对象，新的文件系统通过实现 `FileSystemProvider` 接入，这一结构也体现了抽象工厂的思想。

## 5. 观察者模式（Observer）

**一句话**：被观察对象发生变化时通知订阅者；NIO 的文件目录监听服务 `WatchService` 就是这一思想的应用。

### 5.1 角色

| 观察者模式角色 | NIO 中的对应 | 说明 |
| --- | --- | --- |
| 被观察者 Subject | `Watchable`（实现类如 `Path`） | 通过 `register` 订阅 |
| 观察者 Observer | `WatchService` | 接收事件并排队 |
| 订阅凭证 | `WatchKey` | 代表一次注册，携带事件 |
| 事件 | `WatchEvent` | 事件类型、相对路径、次数 |

与经典观察者模式的区别：经典写法是被观察者主动回调观察者（推）；`WatchService` 把事件放进队列，由你的线程用 `take()` / `poll()` 取走（拉）。

```mermaid
flowchart LR
    A["创建 WatchService"] --> B["注册目录及事件"]
    B --> C["take / poll 获取 WatchKey"]
    C --> D["pollEvents 处理事件"]
    D --> E{"reset 是否成功"}
    E -->|"是"| C
    E -->|"否"| F["停止监听"]
```

```java
public interface Path extends Comparable<Path>, Iterable<Path>, Watchable { }

public interface Watchable {
    WatchKey register(WatchService watcher,
                      WatchEvent.Kind<?>[] events,
                      WatchEvent.Modifier... modifiers) throws IOException;

    // events 是可变参数，可同时监听多种事件
    WatchKey register(WatchService watcher,
                      WatchEvent.Kind<?>... events) throws IOException;
}
```

### 5.2 监听事件

| 事件 | 含义 | 是否需要注册 |
| --- | --- | --- |
| `ENTRY_CREATE` | 目录中新建条目（含移入、改名后的新名字） | 是 |
| `ENTRY_DELETE` | 删除条目（含移出、改名前的旧名字） | 是 |
| `ENTRY_MODIFY` | 条目被修改 | 是 |
| `OVERFLOW` | 事件可能丢失或被丢弃 | 否，自动可能出现 |

### 5.3 完整示例

```java
import java.io.IOException;
import java.nio.file.*;
import static java.nio.file.StandardWatchEventKinds.*;

public class WatchDemo {
    public static void main(String[] args) throws IOException, InterruptedException {
        Path dir = Path.of("workingDirectory");
        Files.createDirectories(dir);

        try (WatchService watcher = FileSystems.getDefault().newWatchService()) {
            dir.register(watcher, ENTRY_CREATE, ENTRY_DELETE, ENTRY_MODIFY);

            while (true) {
                WatchKey key = watcher.take();              // 阻塞等待，不会返回 null
                for (WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == OVERFLOW) {
                        System.err.println("事件可能丢失，需要重新扫描目录");
                        continue;
                    }
                    Path changed = dir.resolve((Path) event.context());
                    System.out.println(event.kind() + " " + changed);
                }
                if (!key.reset()) {                         // 目录已删除或不可访问
                    break;
                }
            }
        }
    }
}
```

程序运行后，在目录里新建、写入、删除 `a.txt`，在 Linux 上依次输出：

```text
ENTRY_CREATE workingDirectory/a.txt
ENTRY_MODIFY workingDirectory/a.txt
ENTRY_DELETE workingDirectory/a.txt
```

### 5.4 使用注意点

- **默认文件系统的实现通常只支持注册目录**，注册普通文件会抛 `NotDirectoryException`。监听单个文件可监听其父目录，再按文件名过滤；其他 Provider 的支持情况可能不同。
- **默认不递归**子目录。需要递归时用 `Files.walkFileTree` 逐个注册，新建子目录时补注册。
- **必须调用 `key.reset()`**，否则这个 key 不会再次进入队列。
- `event.context()` 是**相对路径**，要用 `dir.resolve(...)` 拼回完整路径。
- `take()` 在服务关闭时抛 `ClosedWatchServiceException`，以此结束监听线程，而不是判断 `null`。
- 一次保存文件可能产生多个事件（编辑器常用“临时文件 + 改名”），业务上要做去抖和幂等。

### 5.5 底层实现

具体实现取决于操作系统和文件系统 Provider。

| 平台（OpenJDK） | 机制 |
| --- | --- |
| Linux | inotify（`LinuxWatchService`） |
| Windows | `ReadDirectoryChangesW`（`WindowsWatchService`） |
| macOS | 定期轮询（`PollingWatchService`）；改用原生机制的提案 [JDK-8293067](https://bugs.openjdk.org/browse/JDK-8293067) 尚未合入 |

轮询实现的简化源码（基于 [JDK 21 的 PollingWatchService](https://github.com/openjdk/jdk/blob/jdk-21%2B35/src/java.base/share/classes/sun/nio/fs/PollingWatchService.java)，省略了 key 内部类的层次）：

```java
class PollingWatchService extends AbstractWatchService {
    private static final int POLLING_INTERVAL = 2;      // 秒
    private final ScheduledExecutorService scheduledExecutor;

    PollingWatchService() {
        scheduledExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);                          // 守护线程
            return t;
        });
    }

    void enable(Set<? extends WatchEvent.Kind<?>> events) {
        synchronized (this) {
            this.events = events;                       // 更新监听事件
            this.poller = scheduledExecutor.scheduleAtFixedRate(
                    this::poll, POLLING_INTERVAL, POLLING_INTERVAL, TimeUnit.SECONDS);
        }
    }
}
```

轮询通过比较条目的最后修改时间发现变化，因此有延迟，两次轮询之间发生又撤销的变化会漏掉。JDK 8 的默认间隔是 10 秒，可用 `SensitivityWatchEventModifier` 调整。

**面试回答**：NIO 用 `WatchService` 监听目录变化，`Path` 实现了 `Watchable`，把自己注册到 `WatchService` 上并声明关心的事件；变化发生后 key 进入队列，业务线程取出处理再 `reset`。它是观察者模式的拉取式变体。Linux 和 Windows 用系统原生通知，macOS 上的 OpenJDK 仍是轮询。

## 6. 补充：IO / NIO 中的其他设计模式

**一句话**：除了上面四种，IO / NIO 里还能清楚看到模板方法、迭代器和访问者模式。

### 6.1 模板方法模式

父类定好算法骨架，把某一步留给子类实现。`InputStream` 只要求子类实现 `read()`，批量读取的流程已经写好：

```java
public abstract class InputStream implements Closeable {
    public abstract int read() throws IOException;          // 留给子类

    public int read(byte[] b, int off, int len) throws IOException {
        // 骨架（简化）：参数检查 → 循环调用 read() 填充数组
    }
}

InputStream in = new InputStream() {
    int n = 0;
    @Override public int read() { return n < 3 ? 'a' + n++ : -1; }
};
byte[] buf = new byte[10];
int len = in.read(buf, 0, 10);                  // len = 3，内容 abc
```

实际的流通常会重写批量读取方法，以减少调用次数。

### 6.2 迭代器模式

不暴露内部结构，按顺序访问元素。`DirectoryStream<Path>` 用于逐个遍历目录条目：

```java
try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
    for (Path p : stream) {                     // 每个 DirectoryStream 只能迭代一次
        System.out.println(p);
    }
}
```

条目是惰性读取的，大目录下比 `File.listFiles()` 一次性返回数组更省内存。`Files.list()`、`Files.walk()`、`Files.lines()` 返回的 `Stream` 同样要用 try-with-resources 关闭。

### 6.3 访问者模式

把“遍历结构”和“对元素做什么”分开。`Files.walkFileTree` 负责遍历目录树，你通过 `FileVisitor` 提供操作：

```java
// 递归删除目录
Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
    @Override
    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs)
            throws IOException {
        Files.delete(file);
        return FileVisitResult.CONTINUE;
    }

    @Override
    public FileVisitResult postVisitDirectory(Path d, IOException exc)
            throws IOException {
        if (exc != null) throw exc;
        Files.delete(d);                        // 子项删完后再删目录
        return FileVisitResult.CONTINUE;
    }
});
```

| 回调 | 触发时机 |
| --- | --- |
| `preVisitDirectory` | 进入目录前 |
| `visitFile` | 访问文件时 |
| `visitFileFailed` | 无法访问某个文件时 |
| `postVisitDirectory` | 目录内条目处理完后 |

它与教科书版访问者模式的差别：这里没有元素的 `accept` 双重分派，由 `walkFileTree` 统一驱动回调。
