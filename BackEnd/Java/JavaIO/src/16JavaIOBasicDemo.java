package BackEnd.Java.JavaIO.src;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.io.Serializable;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Java IO 字节流、字符流、缓冲流和随机访问示例。
 */
class JavaIOBasicDemo {

    public static void main(String[] args) throws IOException, ClassNotFoundException {
        Path directory = Files.createTempDirectory("java-io-basic-");
        Path input = directory.resolve("input.txt");
        Path output = directory.resolve("output.txt");
        Path binary = directory.resolve("data.bin");
        Path object = directory.resolve("person.data");
        Path random = directory.resolve("random.txt");
        try {
            demonstrateByteStreams(input, output);
            demonstrateDataStreams(binary);
            demonstrateObjectStreams(object);
            demonstrateCharacterStreams(input, output);
            demonstrateBufferedCopies(input, output);
            demonstrateRandomAccess(random);
        } finally {
            Files.deleteIfExists(input);
            Files.deleteIfExists(output);
            Files.deleteIfExists(binary);
            Files.deleteIfExists(object);
            Files.deleteIfExists(random);
            Files.deleteIfExists(directory);
        }
    }

    // 演示字节流的基本操作，包括读取、写入、跳过和传输字节
    private static void demonstrateByteStreams(Path input, Path output) throws IOException {
        System.out.println("=== 字节流 ===");
        try (OutputStream out = new FileOutputStream(input.toFile())) {
            out.write("xxStudyBlog".getBytes(StandardCharsets.UTF_8));
        }
        try (InputStream in = new FileInputStream(input.toFile())) {
            System.out.println("可直接读取的字节数：" + in.available());
            System.out.println("跳过的字节数：" + in.skip(2));
            System.out.println("剩余内容：" + new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        try (InputStream in = new FileInputStream(input.toFile());
             OutputStream out = new FileOutputStream(output.toFile())) {
            System.out.println("transferTo 字节数：" + in.transferTo(out));
        }
        System.out.println("文件内容：" + Files.readString(output, StandardCharsets.UTF_8));
    }

    // 演示 DataInputStream 和 DataOutputStream 的基本操作，包括写入和读取不同类型的数据
    private static void demonstrateDataStreams(Path file) throws IOException {
        System.out.println("\n=== DataInputStream / DataOutputStream ===");
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(file.toFile())))) {
            out.writeBoolean(true);
            out.writeByte(1);
            out.writeInt(100);
            out.writeUTF("StudyBlog");
        }
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new FileInputStream(file.toFile())))) {
            System.out.println("boolean：" + in.readBoolean());
            System.out.println("byte：" + in.readByte());
            System.out.println("int：" + in.readInt());
            System.out.println("UTF：" + in.readUTF());
        }
    }

    // 演示对象流的基本操作，包括对象的序列化和反序列化
    private static void demonstrateObjectStreams(Path file)
            throws IOException, ClassNotFoundException {
        System.out.println("\n=== 对象序列化 ===");
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file.toFile()))) {
            out.writeObject(new Person("StudyBlog", "not serialized"));
        }
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(file.toFile()))) {
            Person restored = (Person) in.readObject();
            System.out.println("name：" + restored.name);
            System.out.println("transient note：" + restored.note);
        }
    }

    // 演示字符流的基本操作，包括按字符和按行读写
    private static void demonstrateCharacterStreams(Path input, Path output) throws IOException {
        System.out.println("\n=== 字符流和按行读写 ===");
        try (FileWriter writer = new FileWriter(input.toFile(), StandardCharsets.UTF_8)) {
            writer.write("你好，我是Guide。");
        }
        try (FileReader reader = new FileReader(input.toFile(), StandardCharsets.UTF_8)) {
            System.out.println("跳过的字符数：" + reader.skip(3));
            StringBuilder result = new StringBuilder();
            int character;
            while ((character = reader.read()) != -1) {
                result.append((char) character);
            }
            System.out.println("剩余内容：" + result);
        }
        try (BufferedReader reader = Files.newBufferedReader(input, StandardCharsets.UTF_8);
             BufferedWriter writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                writer.write(line);
                writer.newLine();
            }
        }
        System.out.println("缓冲字符流复制：" + Files.readString(output, StandardCharsets.UTF_8).trim());
    }

    // 演示带缓冲的字节流复制，包括不同缓冲和按数组读取的组合情况
    private static void demonstrateBufferedCopies(Path input, Path output) throws IOException {
        System.out.println("\n=== 字节流复制 ===");
        byte[] expected = Files.readAllBytes(input);
        for (boolean buffered : new boolean[]{false, true}) {
            for (boolean byArray : new boolean[]{false, true}) {
                copy(input, output, buffered, byArray);
                if (!Arrays.equals(expected, Files.readAllBytes(output))) {
                    throw new IOException("复制内容不一致");
                }
                System.out.println("buffered=" + buffered + ", array=" + byArray + "：内容一致");
            }
        }

        try (BufferedInputStream in = new BufferedInputStream(
                new ByteArrayInputStream("ABC".getBytes(StandardCharsets.US_ASCII)));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            in.mark(3);
            System.out.println("首次读取：" + (char) in.read());
            in.reset();
            in.transferTo(out);
            System.out.println("reset 后：" + out.toString(StandardCharsets.US_ASCII));
        }
    }

    // 演示 RandomAccessFile 的基本操作，包括读取、写入和分片写入
    private static void copy(Path source, Path target, boolean buffered, boolean byArray)
            throws IOException {
        try (InputStream fileIn = new FileInputStream(source.toFile());
             OutputStream fileOut = new FileOutputStream(target.toFile());
             InputStream in = buffered ? new BufferedInputStream(fileIn) : fileIn;
             OutputStream out = buffered ? new BufferedOutputStream(fileOut) : fileOut) {
            if (byArray) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = in.read(buffer)) != -1) {
                    out.write(buffer, 0, count);
                }
            } else {
                int value;
                while ((value = in.read()) != -1) {
                    out.write(value);
                }
            }
        }
    }

    // 演示 RandomAccessFile 的分片写入操作
    private static void demonstrateRandomAccess(Path file) throws IOException {
        System.out.println("\n=== RandomAccessFile ===");
        Files.writeString(file, "ABCDEFG", StandardCharsets.US_ASCII);
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw")) {
            System.out.println("首字节：" + (char) raf.read() + "，偏移量：" + raf.getFilePointer());
            raf.seek(6);
            System.out.println("第七个字节：" + (char) raf.read() + "，偏移量：" + raf.getFilePointer());
            raf.write("HIJK".getBytes(StandardCharsets.US_ASCII));
        }
        System.out.println("追加后：" + Files.readString(file, StandardCharsets.US_ASCII));
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw")) {
            raf.write("HIJK".getBytes(StandardCharsets.US_ASCII));
        }
        System.out.println("覆盖后：" + Files.readString(file, StandardCharsets.US_ASCII));

        writeChunk(file, 1, 4, "1234".getBytes(StandardCharsets.US_ASCII));
        System.out.println("写入第 1 个分片：" + Files.readString(file, StandardCharsets.US_ASCII));
    }

    // 将数据写入指定的分片位置，chunkIndex 从 0 开始，chunkSize 为每个分片的大小
    private static void writeChunk(Path target, int chunkIndex, long chunkSize, byte[] data)
            throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(target.toFile(), "rw")) {
            raf.seek(chunkIndex * chunkSize);
            raf.write(data);
        }
    }

    // 演示内存映射文件的基本操作，包括映射、修改和释放
    // 不在 main 中调用：映射文件的释放时机由 JVM 决定，可能影响 Windows 上的临时文件清理。
    static void demonstrateMappedFile(Path file) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw");
             FileChannel channel = raf.getChannel()) {
            MappedByteBuffer buffer = channel.map(FileChannel.MapMode.READ_WRITE, 0, 1024);
            buffer.put(0, (byte) 'X');
        }
    }
    // 演示 Serializable 接口的基本使用，包括 transient 字段的处理
    private static final class Person implements Serializable {
        private static final long serialVersionUID = 1L;
        private final String name;
        private transient String note;

        private Person(String name, String note) {
            this.name = name;
            this.note = note;
        }
    }
}
