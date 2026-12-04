package BackEnd.Java.JavaIO.src;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Java IO 中的装饰器、适配器、工厂和观察者等设计模式示例。
 */
class IODesignPatternsDemo {

    public static void main(String[] args)
            throws IOException, InterruptedException, ExecutionException {
        Path directory = Files.createTempDirectory("java-io-patterns-");
        Path archive = directory.resolve("example.zip");
        Path watchedFile = directory.resolve("watched.txt");
        try {
            demonstrateDecorator();
            demonstrateAdapters();
            demonstrateZipAndFactory(archive);
            demonstrateWatchService(directory, watchedFile);
            demonstrateTemplateMethod();
            demonstrateDirectoryTraversal(directory);
        } finally {
            Files.deleteIfExists(watchedFile);
            Files.deleteIfExists(archive);
            Files.deleteIfExists(directory);
        }
    }

    // 演示装饰器模式的基本使用，包括对输入流的增强
    private static void demonstrateDecorator() throws IOException {
        System.out.println("=== 装饰器 ===");
        byte[] source = {'a', 'Z', (byte) 0xff};
        /*
         * 使用装饰器模式，将输入流转换为大写字母输入流
         * 创建大写字母输入流，装饰原始输入流
         * 装饰器模式通过包装原始输入流，实现对其功能的增强
         * 这里使用了多层装饰，先是字节数组输入流，再是缓冲输入流，最后是大写字母输入流
         * 开始使用装饰器模式读取数据
         */
        try (InputStream in = new UpperCaseInputStream(
                new BufferedInputStream(new ByteArrayInputStream(source)))) {
            int first = in.read();
            System.out.println("单字节读取：" + (char) first);
            byte[] remaining = in.readAllBytes();
            System.out.println("数组读取：" + Arrays.toString(remaining));
            if (first != 'A' || !Arrays.equals(remaining, new byte[]{'Z', (byte) 0xff})) {
                throw new IOException("装饰器读取结果不正确");
            }
        }
        
        try (InputStream in = new UpperCaseInputStream(new ByteArrayInputStream(source))) {
            byte[] buffer = {'?', '?', '?', '?', '?'};
            int count = in.read(buffer, 1, 3);
            if (count != 3 || !Arrays.equals(buffer, new byte[]{'?', 'A', 'Z', (byte) 0xff, '?'})
                    || in.read() != -1) {
                throw new IOException("装饰器数组读取结果不正确");
            }
        }
        try (InputStream in = new UpperCaseInputStream(
                new ByteArrayInputStream(new byte[]{(byte) 0xff}))) {
            if (in.read() != 255 || in.read() != -1) {
                throw new IOException("装饰器单字节读取结果不正确");
            }
        }
        try (InputStream in = new BufferedInputStream(new ByteArrayInputStream(
                "JavaGuide".getBytes(StandardCharsets.US_ASCII)))) {
            in.skipNBytes(2);
            System.out.println("缓冲流跳过两字节："
                    + new String(in.readAllBytes(), StandardCharsets.US_ASCII));
        }
    }

    // 演示适配器模式的基本使用，包括将 USB-A 接口适配为 USB-C 接口
    private static void demonstrateAdapters() throws IOException, ExecutionException, InterruptedException {
        System.out.println("\n=== 适配器 ===");
        UsbA usbA = new UsbA();
        TypeC objectAdapter = new ObjectAdapter(usbA);
        TypeC classAdapter = new ClassAdapter();
        objectAdapter.chargeByTypeC();
        classAdapter.chargeByTypeC();

        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(bytes, StandardCharsets.UTF_8))) {
            writer.write("你好 Java");
        }
        try (Reader reader = new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(bytes.toByteArray()), StandardCharsets.UTF_8))) {
            char[] chars = new char[32];
            int count = reader.read(chars);
            System.out.println("字节流转字符流：" + new String(chars, 0, count));
        }

        FutureTask<String> task = new FutureTask<>(() -> System.out.println("Runnable: run"), "done");
        task.run();
        System.out.println("FutureTask 结果：" + task.get());
        System.out.println("Enumeration 转 List："
                + Collections.list(Collections.enumeration(Arrays.asList("a", "b"))));
    }

    // 演示嵌套装饰器模式与文件系统工厂的基本使用，包括 ZIP 文件的读写
    private static void demonstrateZipAndFactory(Path archive) throws IOException {
        System.out.println("\n=== 嵌套装饰器与文件系统工厂 ===");
        try (OutputStream file = Files.newOutputStream(archive);
             ZipOutputStream out = new ZipOutputStream(new BufferedOutputStream(file))) {
            out.putNextEntry(new ZipEntry("hello.txt"));
            out.write("hi".getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }
        try (InputStream file = Files.newInputStream(archive);
             ZipInputStream in = new ZipInputStream(new BufferedInputStream(file))) {
            ZipEntry entry;
            while ((entry = in.getNextEntry()) != null) {
                System.out.println("ZIP 条目：" + entry.getName() + " = "
                        + new String(in.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        try (FileSystem zipFs = FileSystems.newFileSystem(archive)) {
            System.out.println("ZIP 文件系统：" + Files.readString(zipFs.getPath("hello.txt")));
        }
    }

    // 演示 WatchService 的基本使用，包括对文件创建、修改和删除事件的观察
    private static void demonstrateWatchService(Path directory, Path file)
            throws IOException, InterruptedException {
        System.out.println("\n=== WatchService 观察者 ===");
        try (WatchService watcher = FileSystems.getDefault().newWatchService()) {
            directory.register(watcher, StandardWatchEventKinds.ENTRY_CREATE,
                    StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_DELETE);
            Files.writeString(file, "watch", StandardCharsets.UTF_8);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            boolean observed = false;
            while (!observed) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    throw new IOException("等待文件创建事件超时");
                }
                WatchKey key = watcher.poll(remaining, TimeUnit.NANOSECONDS);
                if (key == null) {
                    throw new IOException("等待文件创建事件超时");
                }
                for (WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
                        throw new IOException("监听事件溢出，需要重新扫描目录");
                    }
                    System.out.println(event.kind() + " " + event.context());
                    if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE
                            && file.getFileName().equals(event.context())) {
                        observed = true;
                    }
                }
                if (!key.reset()) {
                    throw new IOException("监听目录已失效");
                }
            }
        }
    }

    // 演示模板方法模式的基本使用，包括对输入流的批量读取
    private static void demonstrateTemplateMethod() throws IOException {
        System.out.println("\n=== 模板方法 ===");
        try (InputStream in = new InputStream() {
            private int index;

            @Override
            public int read() {
                return index < 3 ? 'a' + index++ : -1;
            }
        }) {
            byte[] buffer = new byte[10];
            int count = in.read(buffer, 0, buffer.length);
            System.out.println("批量读取：" + new String(buffer, 0, count, StandardCharsets.US_ASCII));
        }
    }

    private static void demonstrateDirectoryTraversal(Path directory) throws IOException {
        System.out.println("\n=== 迭代器与访问者 ===");
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(directory)) {
            for (Path entry : entries) {
                System.out.println("DirectoryStream：" + entry.getFileName());
            }
        }
        Files.walkFileTree(directory, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                System.out.println("FileVisitor：" + file.getFileName());
                return FileVisitResult.CONTINUE;
            }
        });
    }

    // 演示装饰器模式的基本使用，包括对输入流的增强，使其输出大写字母
    private static final class UpperCaseInputStream extends FilterInputStream {
        private UpperCaseInputStream(InputStream in) {
            super(in);
        }

        @Override
        public int read() throws IOException {
            int value = super.read();
            return value == -1 ? -1 : upperAscii(value);
        }

        @Override
        public int read(byte[] bytes, int offset, int length) throws IOException {
            int count = super.read(bytes, offset, length);
            for (int i = offset; i < offset + count; i++) {
                bytes[i] = (byte) upperAscii(bytes[i] & 0xff);
            }
            return count;
        }

        private static int upperAscii(int value) {
            return value >= 'a' && value <= 'z' ? value - ('a' - 'A') : value;
        }
    }

    // 演示适配器模式中的目标接口，提供 USB-C 接口的充电功能
    private interface TypeC {
        void chargeByTypeC();
    }

    // 演示适配器模式中的被适配类，提供 USB-A 接口的充电功能
    private static class UsbA {
        void chargeByUsbA() {
            System.out.println("USB-A");
        }
    }
    // 演示对象适配器模式，将 USB-A 对象适配为 USB-C 接口
    private static final class ObjectAdapter implements TypeC {
        private final UsbA usbA;

        // 构造方法，接收被适配的 USB-A 对象
        private ObjectAdapter(UsbA usbA) {
            this.usbA = usbA;
        }

        @Override
        public void chargeByTypeC() {
            usbA.chargeByUsbA();
        }
    }

    // 演示类适配器模式，将 USB-A 类适配为 USB-C 接口
    private static final class ClassAdapter extends UsbA implements TypeC {
        @Override
        public void chargeByTypeC() {
            chargeByUsbA();
        }
    }
}
