# 16 Java IO 流 basic
配套可运行示例：[16JavaIOBasicDemo](../src/16JavaIOBasicDemo.java)。

## 1. IO 流简介
一句话：IO 是数据在内存与外部（文件、网络、数据库）之间的输入/输出。Java IO 按方向分为输入流和输出流，按处理单位分为字节流和字符流，常用的 40 多个流类都派生自 4 个抽象基类。
数据从外部读入内存叫输入（Input），从内存写到外部存储（数据库、文件、远程主机）叫输出（Output）。数据像水流一样顺序传输，所以称为 IO 流。

| 分类 | 输入 | 输出 |
| --- | --- | --- |
| 字节流（8 bit，处理二进制） | `InputStream` | `OutputStream` |
| 字符流（16 bit char，处理文本） | `Reader` | `Writer` |

- `InputStream` / `Reader`：所有输入流的基类，前者是字节输入流，后者是字符输入流。
- `OutputStream` / `Writer`：所有输出流的基类，前者是字节输出流，后者是字符输出流。
- `RandomAccessFile` 不属于这四大体系：它直接继承 `Object`，实现 `DataInput`、`DataOutput`、`Closeable`。

![Java IO 四大抽象基类及常用流类](../img/javaio001.png)

实线框的类直接对接文件等数据源；虚线框的类必须包装另一个流使用，这就是 IO 中的装饰器模式。

## 2. 字节流
### 2.1 InputStream（字节输入流）
一句话：java.io.InputStream 是所有字节输入流的抽象父类，负责把数据源（通常是文件）中的字节读入内存。

#### 常用方法
| 方法 | 说明 |
| --- | --- |
| `int read()` | 读 1 个字节，返回 0～255；到流末尾返回 -1；暂时没有数据时阻塞 |
| `int read(byte[] b)` | 等价于 `read(b, 0, b.length)`；最多读 `b.length` 个字节，返回实际读到的数量；到流末尾返回 -1，暂时没有数据时阻塞到至少读到 1 个字节；`b.length` 为 0 时返回 0 |
| `int read(byte[] b, int off, int len)` | 从数组下标 `off` 开始存，最多读 `len` 个字节 |
| `long skip(long n)` | 跳过最多 `n` 个字节，返回实际跳过的数量（可能小于 `n`） |
| `int available()` | 不阻塞即可读到（或跳过）的字节数估计值，不能用来判断流的总长度（网络流常返回 0） |
| `void close()` | 关闭流，释放系统资源 |

#### Java 9 起新增的方法
| 方法 | 版本 | 说明 |
| --- | --- | --- |
| `byte[] readAllBytes()` | 9 | 读到流末尾，返回全部字节；适合小文件，大文件有 OOM 风险 |
| `int readNBytes(byte[] b, int off, int len)` | 9 | 尽量读满 `len` 个字节，到流末尾才提前返回；返回实际读到的字节数，到末尾时可能为 0，不返回 -1 |
| `long transferTo(OutputStream out)` | 9 | 把剩余字节全部写到 `out`，返回传输的字节数；两个流都不会被关闭 |
| `byte[] readNBytes(int len)` | 11 | 最多读 `len` 个字节并返回数组 |

#### FileInputStream
一句话：最常用的字节输入流，直接指定文件路径，可以读单个字节，也可以读入字节数组。
```java
try (InputStream fis = new FileInputStream("input.txt")) {
    System.out.println("Number of remaining bytes:" + fis.available());
    int content;
    long skip = fis.skip(2);
    System.out.println("The actual number of bytes skipped:" + skip);
    System.out.print("The content read from file:");
    while ((content = fis.read()) != -1) {
        System.out.print((char) content);
    }
} catch (IOException e) {
    e.printStackTrace();
}
```

input.txt 共 11 字节，跳过前 2 字节后剩余内容为 StudyBlog。输出：
```text
Number of remaining bytes:11
The actual number of bytes skipped:2
The content read from file:StudyBlog
```

实际项目中很少单独逐字节读取 FileInputStream：逐字节读写时配合 BufferedInputStream 使用；一次性读全部内容时直接用 readAllBytes()，并显式指定编码：
```java
try (InputStream in = new FileInputStream("input.txt")) {
    String result = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    System.out.println(result);
}

// Java 11+ 更简洁的写法，默认 UTF-8
String s = Files.readString(Path.of("input.txt"));
```

readAllBytes() 内部已按块读取，外面再套 BufferedInputStream 没有收益。JDK 18（JEP 400）起默认字符集统一为 UTF-8，JDK 17 及以前取决于操作系统（中文 Windows 常为 GBK），所以字节转字符串时应始终显式指定编码。

#### DataInputStream
一句话：装饰器流，按二进制格式读取基本类型和 readUTF 格式的字符串；不能单独使用，构造时必须传入另一个 InputStream。
```java
try (DataInputStream dis = new DataInputStream(
        new BufferedInputStream(new FileInputStream("data.bin")))) {
    boolean b = dis.readBoolean();   // 顺序和类型必须与 DataOutputStream 写入时一致
    int i     = dis.readInt();
    String s  = dis.readUTF();       // 2 字节长度 + modified UTF-8 内容
}
```

- 读取顺序、类型必须和 `DataOutputStream` 的写入一一对应。
- `readUTF` 只能读 `writeUTF` 写出的数据，不能读普通 UTF-8 文本文件；单个字符串最多 65535 字节。
- 读到末尾抛 `EOFException`，不返回 -1。

#### ObjectInputStream
一句话：ObjectInputStream 从输入流中读取 Java 对象（反序列化），ObjectOutputStream 把对象写入输出流（序列化）。
```java
try (ObjectInputStream in = new ObjectInputStream(new FileInputStream("object.data"))) {
    MyClass obj = (MyClass) in.readObject();
}
```

| 要点 | 说明 |
| --- | --- |
| 前提 | 类实现 `Serializable`，或实现 `Externalizable`（继承自 `Serializable`，自己控制读写） |
| 不参与序列化的字段 | `transient` 修饰的字段；`static` 字段（属于类而不属于对象） |
| 版本控制 | 显式声明 `serialVersionUID`，否则类结构变化后反序列化会抛 `InvalidClassException` |
| 安全 | 不要反序列化不可信的数据，存在反序列化漏洞风险 |

### 2.2 OutputStream（字节输出流）
一句话：java.io.OutputStream 是所有字节输出流的抽象父类，负责把内存中的字节写到目的地（通常是文件）。

#### 常用方法
| 方法 | 说明 |
| --- | --- |
| `write(int b)` | 写 1 个字节，只写 `b` 的低 8 位，高 24 位被忽略 |
| `write(byte[] b)` | 等价于 `write(b, 0, b.length)` |
| `write(byte[] b, int off, int len)` | 从下标 `off` 开始写 `len` 个字节 |
| `flush()` | 把 Java 层缓冲区的数据推给操作系统；不保证落盘，落盘需调用 `FileDescriptor.sync()` 或 `FileChannel.force()`；`FileOutputStream` 自身没有缓冲，对它 `flush` 是空操作 |
| `close()` | 关闭流；`FilterOutputStream`（含 `BufferedOutputStream`）关闭前会先 `flush` |

#### FileOutputStream
一句话：最常用的字节输出流，直接指定文件路径，可以写单个字节，也可以写字节数组；默认覆盖原文件。
```java
try (FileOutputStream output = new FileOutputStream("output.txt")) {   // 覆盖模式
// new FileOutputStream("output.txt", true)  → 追加模式
    byte[] array = "StudyBlog".getBytes(StandardCharsets.UTF_8);
    output.write(array);
} catch (IOException e) {
    e.printStackTrace();
}
```

运行后 output.txt 内容为 StudyBlog。和 FileInputStream 一样，FileOutputStream 通常配合 BufferedOutputStream 使用：
```java
BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream("output.txt"));
```

#### DataOutputStream
一句话：装饰器流，按二进制格式写出基本类型，与 DataInputStream 配对使用，必须包装另一个 OutputStream。
```java
try (DataOutputStream dos = new DataOutputStream(new FileOutputStream("out.bin"))) {
    dos.writeBoolean(true);
    dos.writeByte(1);
    dos.writeInt(100);
    dos.writeUTF("StudyBlog");
}
```

#### ObjectOutputStream
一句话：把实现了 Serializable 的对象序列化为二进制字节写入输出流。
```java
try (ObjectOutputStream output = new ObjectOutputStream(new FileOutputStream("person.data"))) {
    Person person = new Person("Guide哥", "StudyBlog作者");   // Person implements Serializable
    output.writeObject(person);
}
```

## 3. 字符流
一句话：字符流 = 字节流 + 编解码。它把「字节 ↔ 字符」的转换封装起来，避免手动处理多字节字符时出现乱码。

### 3.1 为什么要有字符流
文件读写和网络传输的最小单元都是字节，但一个字符可能由多个字节组成。用字节流处理文本时，开发者必须自己知道编码、自己处理字符边界，很容易乱码。字符流把编解码交给 Java 类库完成（InputStreamReader 内部的 StreamDecoder / CharsetDecoder），开发者直接操作字符。
选择原则：音频、图片等二进制文件用字节流，文本用字符流。
### 3.2 乱码复现与原理
把前文 FileInputStream 示例的 input.txt 改为中文 大家好，代码不变。UTF-8 下 3 个汉字共 9 字节，输出：
```text
Number of remaining bytes:9
The actual number of bytes skipped:2
The content read from file:§å®¶å¥½
```

逐字节分析：
```text
大 = E5 A4 A7   家 = E5 AE B6   好 = E5 A5 BD
skip(2) 跳过 E5 A4 → 剩下 A7 | E5 AE B6 | E5 A5 BD
(char) 每个字节 → 按 ISO-8859-1 映射到 U+00XX：
A7→§  E5→å  AE→®  B6→¶  E5→å  A5→¥  BD→½
```

乱码有两层原因：
1.  (char) content 把单个字节当成一个字符，相当于按 ISO-8859-1 解码；即使不调用 skip，也会乱码。
2.  skip(2) 切在了多字节字符的中间，破坏了第一个字符。
### 3.3 编码基础
Unicode 是字符集，给每个字符分配唯一的码点，不规定存储方式。UTF-8、UTF-16、UTF-32 是 Unicode 的编码方式，规定码点如何存成字节。

| 编码 | ASCII 字符 | 常用汉字（BMP 内） | 扩展区汉字 / emoji |
| --- | --- | --- | --- |
| UTF-8 | 1 字节 | 3 字节 | 4 字节 |
| UTF-16 | 2 字节 | 2 字节 | 4 字节（代理对） |
| UTF-32 | 4 字节 | 4 字节 | 4 字节 |
Java 的 char 是一个 UTF-16 码元，所以 Reader.read() 每次返回一个码元；emoji 等增补字符需要读两次（高代理 + 低代理）。
Reader 和 Writer 在字节与字符之间转换时需要 Charset；未显式指定编码时使用 JVM 默认字符集（JDK 18 起默认 UTF-8）。
### 3.4 Reader（字符输入流）
一句话：java.io.Reader 是所有字符输入流的抽象父类：Reader 读文本，InputStream 读原始字节。

| 方法 | 说明 |
| --- | --- |
| `int read()` | 读一个 char（0～65535），到末尾返回 -1 |
| `int read(char[] cbuf)` | 等价于 `read(cbuf, 0, cbuf.length)` |
| `int read(char[] cbuf, int off, int len)` | 从下标 `off` 开始存，最多读 `len` 个字符 |
| `long skip(long n)` | 跳过 `n` 个字符，返回实际跳过的数量 |
| `close()` | 关闭流，释放系统资源 |

#### InputStreamReader 与 FileReader
一句话：InputStreamReader 是字节流转字符流的桥梁，其子类 FileReader 直接读取字符文件。
```java
// 字节流转换为字符流的桥梁
public class InputStreamReader extends Reader { }
// 用于读取字符文件
public class FileReader extends InputStreamReader { }
// FileReader(String, Charset) 构造器从 Java 11 开始提供
try (FileReader fileReader = new FileReader("input.txt", StandardCharsets.UTF_8)) {
    int content;
    long skip = fileReader.skip(3);
    System.out.println("The actual number of characters skipped:" + skip);
    System.out.print("The content read from file:");
    while ((content = fileReader.read()) != -1) {
        System.out.print((char) content);
    }
} catch (IOException e) {
    e.printStackTrace();
}
```

input.txt 内容为 你好，我是Guide。，输出：
```text
The actual number of characters skipped:3
The content read from file:我是Guide。
```

skip(3) 跳过的是 3 个字符「你好，」而不是 3 个字节，所以不会乱码。

### 3.5 Writer（字符输出流）
一句话：java.io.Writer 是所有字符输出流的抽象父类，负责把字符写到目的地（通常是文件）。

| 方法 | 说明 |
| --- | --- |
| `write(int c)` | 写单个字符（取低 16 位） |
| `write(char[] cbuf)` | 等价于 `write(cbuf, 0, cbuf.length)` |
| `write(char[] cbuf, int off, int len)` | 从下标 `off` 开始写 `len` 个字符 |
| `write(String str)` | 等价于 `write(str, 0, str.length())` |
| `write(String str, int off, int len)` | 写字符串的一部分 |
| `append(CharSequence csq)` / `append(char c)` | 追加内容并返回 Writer 本身，支持链式调用 |
| `flush()` | 刷新缓冲区，强制写出缓冲的字符 |
| `close()` | 先 `flush` 再关闭，释放系统资源 |

#### OutputStreamWriter 与 FileWriter
一句话：OutputStreamWriter 是字符流转字节流的桥梁，其子类 FileWriter 直接把字符写入文件。
```java
// 字符流转换为字节流的桥梁
public class OutputStreamWriter extends Writer { }
// 用于写入字符到文件
public class FileWriter extends OutputStreamWriter { }
try (Writer output = new FileWriter("output.txt", StandardCharsets.UTF_8)) {
    output.write("你好，我是Guide。");
} catch (IOException e) {
    e.printStackTrace();
}
```

运行后 output.txt 内容为 你好，我是Guide。。OutputStreamWriter / FileWriter 内部有编码缓冲区（StreamEncoder，8192 字节），不 flush 也不 close 时内容可能没有写进文件，这一点和 FileOutputStream 不同。

### 3.6 字节流 vs 字符流
| 维度 | 字节流 | 字符流 |
| --- | --- | --- |
| 处理单位 | `byte`（8 bit） | `char`（16 bit，UTF-16 码元） |
| 抽象基类 | `InputStream` / `OutputStream` | `Reader` / `Writer` |
| 编码 | 不涉及 | 需要 `Charset`，不指定则用默认字符集 |
| 适用场景 | 图片、音视频、压缩包等二进制数据 | 文本 |
| 自身缓冲 | `FileOutputStream` 没有 | `OutputStreamWriter` 有编码缓冲 |
| 桥梁类 | — | `InputStreamReader` / `OutputStreamWriter` |

## 4. 字节缓冲流
一句话：字节缓冲流用装饰器模式给 InputStream / OutputStream 加一个内部字节数组（默认 8192 字节），把多次小 IO 合并成少量大 IO，提高传输效率。
IO 操作很消耗性能。缓冲流一次读入或写出一批字节到缓冲区，避免频繁的系统调用。例如用 BufferedInputStream 增强 FileInputStream：
```java
BufferedInputStream bis = new BufferedInputStream(new FileInputStream("input.txt"));
```

### 4.1 性能对比
复制同一个 524.9 MB 的 PDF 文件，耗时如下：

| 读写方式 | 缓冲流（ms） | 普通字节流（ms） | 结论 |
| --- | --- | --- | --- |
| `read()` / `write(int b)`，逐字节 | 15428 | 2555062（约 42.6 分钟） | 缓冲流耗时约为普通流的 1/166 |
| `read(byte[4096])` / `write(b, 0, len)`，字节数组 | 695 | 989 | 差距很小，缓冲流略快 |

原理：
- 逐字节读写时，普通流每个字节都是一次系统调用；缓冲流一次读 8192 字节到数组，之后的 `read()` 只是读内存。
- 用字节数组读写时，自定义数组本身就起到缓冲作用，只要数组大小合适，两者性能接近。
- `BufferedInputStream.read(byte[])` 请求长度大于等于内部缓冲区时，会绕过缓冲区直接读底层流；`BufferedOutputStream` 写大数组时也会先 `flush`，再直接写底层流。

逐字节复制的测试代码：
```java
@Test
void copy_pdf_to_another_pdf_buffer_stream() {
    long start = System.currentTimeMillis();
    try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream("深入理解计算机操作系统.pdf"));
         BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream("深入理解计算机操作系统-副本.pdf"))) {
        int content;
        while ((content = bis.read()) != -1) {
            bos.write(content);
        }
    } catch (IOException e) {
        e.printStackTrace();
    }
    long end = System.currentTimeMillis();
    System.out.println("使用缓冲流复制PDF文件总耗时:" + (end - start) + " 毫秒");
}

@Test
void copy_pdf_to_another_pdf_stream() {
    long start = System.currentTimeMillis();
    try (FileInputStream fis = new FileInputStream("深入理解计算机操作系统.pdf");
         FileOutputStream fos = new FileOutputStream("深入理解计算机操作系统-副本.pdf")) {
        int content;
        while ((content = fis.read()) != -1) {
            fos.write(content);
        }
    } catch (IOException e) {
        e.printStackTrace();
    }
    long end = System.currentTimeMillis();
    System.out.println("使用普通字节流复制PDF文件总耗时:" + (end - start) + " 毫秒");
}
```

字节数组复制的测试代码：
```java
@Test
void copy_pdf_to_another_pdf_with_byte_array_buffer_stream() {
    long start = System.currentTimeMillis();
    try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream("深入理解计算机操作系统.pdf"));
         BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream("深入理解计算机操作系统-副本.pdf"))) {
        int len;
        byte[] bytes = new byte[4 * 1024];
        while ((len = bis.read(bytes)) != -1) {
            bos.write(bytes, 0, len);   // 写 len 而不是 bytes.length：最后一次可能读不满
        }
    } catch (IOException e) {
        e.printStackTrace();
    }
    long end = System.currentTimeMillis();
    System.out.println("使用缓冲流复制PDF文件总耗时:" + (end - start) + " 毫秒");
}

@Test
void copy_pdf_to_another_pdf_with_byte_array_stream() {
    long start = System.currentTimeMillis();
    try (FileInputStream fis = new FileInputStream("深入理解计算机操作系统.pdf");
         FileOutputStream fos = new FileOutputStream("深入理解计算机操作系统-副本.pdf")) {
        int len;
        byte[] bytes = new byte[4 * 1024];
        while ((len = fis.read(bytes)) != -1) {
            fos.write(bytes, 0, len);
        }
    } catch (IOException e) {
        e.printStackTrace();
    }
    long end = System.currentTimeMillis();
    System.out.println("使用普通字节流复制PDF文件总耗时:" + (end - start) + " 毫秒");
}
```

### 4.2 BufferedInputStream（字节缓冲输入流）
一句话：先从底层流批量读入内部缓冲区 buf[]，再从缓冲区逐个返回字节，大幅减少 IO 次数。
内部缓冲区就是一个字节数组，见 JDK 8 源码（简化）：
```java
public class BufferedInputStream extends FilterInputStream {
    // 内部缓冲区数组
    protected volatile byte buf[];
    // 缓冲区的默认大小
    private static int DEFAULT_BUFFER_SIZE = 8192;
    // 使用默认的缓冲区大小
    public BufferedInputStream(InputStream in) {
        this(in, DEFAULT_BUFFER_SIZE);
    }
    // 自定义缓冲区大小
    public BufferedInputStream(InputStream in, int size) {
        super(in);
        if (size <= 0) {
            throw new IllegalArgumentException("Buffer size <= 0");
        }
        buf = new byte[size];
    }
}
```

- 继承 `FilterInputStream`，是典型的装饰器。
- 缓冲区默认 8192 字节，可以通过 `BufferedInputStream(InputStream in, int size)` 指定大小。
- 支持 `mark()` / `reset()`，`FileInputStream` 本身不支持。

### 4.3 BufferedOutputStream（字节缓冲输出流）
一句话：先把要写的字节存入内部缓冲区，缓冲区满了或调用 flush / close 时再批量写到底层流，大幅减少 IO 次数。
```java
try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream("output.txt"))) {
    byte[] array = "StudyBlog".getBytes(StandardCharsets.UTF_8);
    bos.write(array);
} catch (IOException e) {
    e.printStackTrace();
}
```

- 内部同样是一个字节数组，默认 8192 字节。
- `close()` 会先 `flush`；既不 `flush` 也不 `close`，缓冲区里的数据会丢失。

## 5. 字符缓冲流
一句话：BufferedReader（字符缓冲输入流）和 BufferedWriter（字符缓冲输出流）是字符版的缓冲流，内部维护的是字符缓冲区 char[]（默认 8192 字符），并提供按行读写。
```java
try (BufferedReader br = Files.newBufferedReader(Path.of("in.txt"), StandardCharsets.UTF_8);
     BufferedWriter bw = Files.newBufferedWriter(Path.of("out.txt"), StandardCharsets.UTF_8)) {
    String line;
    while ((line = br.readLine()) != null) {   // readLine 不含换行符，到末尾返回 null
        bw.write(line);
        bw.newLine();                          // 写入平台相关的换行符
    }
}
```

| 对比项 | 字节缓冲流 | 字符缓冲流 |
| --- | --- | --- |
| 类 | `BufferedInputStream` / `BufferedOutputStream` | `BufferedReader` / `BufferedWriter` |
| 内部缓冲区 | `byte[8192]` | `char[8192]` |
| 特有方法 | `mark()` / `reset()` | `readLine()`、`lines()`、`newLine()` |

## 6. 打印流
一句话：PrintStream（字节打印流）和 PrintWriter（字符打印流）提供 print / println / printf，可以直接输出各种类型的数据。
```java
System.out.print("Hello！");
System.out.println("Hello！");
```

`System.out` 是 `System` 类的静态常量字段 `public static final PrintStream out`，本身就是一个 `PrintStream` 对象。`print` 内部按字符集把内容编码成字节，最终调用 `PrintStream` 的 `write` 方法写出。
```java
public class PrintStream extends FilterOutputStream
    implements Appendable, Closeable {
}
public class PrintWriter extends Writer {
}
```

| 对比项 | `PrintStream` | `PrintWriter` |
| --- | --- | --- |
| 父类 | `FilterOutputStream`（字节流） | `Writer`（字符流） |
| 典型用途 | `System.out` / `System.err` | 文本输出、Servlet 的 `response.getWriter()` |
| 能否写原始字节 | 能 | 不能 |
| 异常处理 | 不抛 `IOException`，用 `checkError()` 检查 | 不抛 `IOException`，用 `checkError()` 检查 |

## 7. 随机访问流
一句话：RandomAccessFile 通过一个可移动的文件指针，支持跳转到文件任意位置进行读写。

### 7.1 构造方法与读写模式
```java
// openAndDelete 参数默认为 false，表示打开文件并且这个文件不会被删除
public RandomAccessFile(File file, String mode)
    throws FileNotFoundException {
    this(file, mode, false);
}
// 私有构造方法
private RandomAccessFile(File file, String mode, boolean openAndDelete)
    throws FileNotFoundException {
    // 省略大部分代码
}
```

| 模式 | 含义 |
| --- | --- |
| `r` | 只读；文件不存在抛 `FileNotFoundException`，执行写操作抛 `IOException` |
| `rw` | 读写；文件不存在时自动创建 |
| `rws` | 在 `rw` 基础上，每次修改都把「文件内容」和「元数据」同步写到存储设备 |
| `rwd` | 在 `rw` 基础上，每次修改只把「文件内容」同步写到存储设备 |

文件内容是文件中实际保存的数据；元数据是描述文件属性的信息，如文件大小、创建和修改时间。rwd 少写一次元数据，所以比 rws 快。

### 7.2 文件指针
文件指针表示下一个将要读或写的字节位置，每读或写 1 个字节自动加 1。

- `seek(long pos)`：把指针移到距文件开头 `pos` 字节处。
- `getFilePointer()`：获取指针当前位置。

```java
RandomAccessFile randomAccessFile = new RandomAccessFile(new File("input.txt"), "rw");
System.out.println("读取之前的偏移量：" + randomAccessFile.getFilePointer() + ",当前读取到的字符" + (char) randomAccessFile.read() + "，读取之后的偏移量：" + randomAccessFile.getFilePointer());
// 指针当前偏移量为 6
randomAccessFile.seek(6);
System.out.println("读取之前的偏移量：" + randomAccessFile.getFilePointer() + ",当前读取到的字符" + (char) randomAccessFile.read() + "，读取之后的偏移量：" + randomAccessFile.getFilePointer());
// 从偏移量 7 的位置开始往后写入字节数据
randomAccessFile.write(new byte[]{'H', 'I', 'J', 'K'});
// 指针当前偏移量为 0，回到起始位置
randomAccessFile.seek(0);
System.out.println("读取之前的偏移量：" + randomAccessFile.getFilePointer() + ",当前读取到的字符" + (char) randomAccessFile.read() + "，读取之后的偏移量：" + randomAccessFile.getFilePointer());
```

input.txt 原内容为 ABCDEFG，输出：
```text
读取之前的偏移量：0,当前读取到的字符A，读取之后的偏移量：1
读取之前的偏移量：6,当前读取到的字符G，读取之后的偏移量：7
读取之前的偏移量：0,当前读取到的字符A，读取之后的偏移量：1
```

运行后 input.txt 内容变为 ABCDEFGHIJK。

### 7.3 覆盖写
write 从文件指针位置写入字节，对应位置已有数据时直接覆盖：是覆盖而不是插入，也不会截断后面的内容。
```java
RandomAccessFile randomAccessFile = new RandomAccessFile(new File("input.txt"), "rw");
randomAccessFile.write(new byte[]{'H', 'I', 'J', 'K'});
```

| 运行前 | 运行后 |
| --- | --- |
| ABCD | HIJK |
| ABCDEFG | HIJKEFG（后 3 字节保留） |

需要截断文件时调用 setLength(long newLength)。

### 7.4 应用：断点续传
断点续传指上传中途暂停或失败（如网络问题）后，不必重新上传整个文件，只上传未成功的分片。分片上传（先把文件切成多个分片）是断点续传的基础。
1.  客户端把文件按固定大小切成 N 个分片，逐个上传。
2.  服务端记录已成功的分片序号。
3.  中断后恢复，只补传缺失的分片。
4.  服务端用 RandomAccessFile 定位到「分片序号 × 分片大小」的偏移量写入，合并成完整文件。
```java
/** 把一个分片写到目标文件的对应位置；分片可以乱序到达 */
public static void writeChunk(File target, int chunkIndex, long chunkSize, byte[] data)
        throws IOException {
    try (RandomAccessFile raf = new RandomAccessFile(target, "rw")) {
        raf.seek(chunkIndex * chunkSize);   // 定位到该分片的起始偏移量
        raf.write(data);
    }
}
```

### 7.5 底层实现
RandomAccessFile 内部持有一个 FileDescriptor（文件描述符），read、write、seek 都通过 native 方法直接操作该文件描述符。getChannel() 可以获取与之关联的 FileChannel，再通过 FileChannel.map() 得到 MappedByteBuffer，即内存映射文件。
```java
try (RandomAccessFile raf = new RandomAccessFile("big.dat", "rw");
     FileChannel channel = raf.getChannel()) {
    MappedByteBuffer mbb = channel.map(FileChannel.MapMode.READ_WRITE, 0, 1024);   // 内存映射
    mbb.put(0, (byte) 'X');
}
```