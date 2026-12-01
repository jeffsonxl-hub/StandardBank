# Java 学习笔记 036 — IO 流（I/O Streams）

- 课程：【2026版】30天学完Java全栈
- 章节：036、IO流 | 47:01
- [原视频](https://www.bilibili.com/video/BV18ErWBXEtc/?p=36)
- 来源说明：页面无可读取字幕或课程总结；以下为依据章节主题编写的扩展学习笔记，而非视频逐字总结。代码为独立教学示例，未运行验证。

## 1. I/O 基本概念

I/O（Input/Output）是程序与外部数据源之间交换数据的过程。输入和输出以当前程序为参照：Input 将数据读入程序，Output 将数据写出程序。数据源可以是文件、网络 Socket、内存或控制台。

```mermaid
flowchart LR
    A[文件 / 网络 / 内存] -->|Input| B[Java Application]
    B -->|Output| C[文件 / 网络 / 内存]
```

## 2. 四大抽象基类

| 类型 | 输入 | 输出 | 处理单位 |
|---|---|---|---|
| 字节流 | InputStream | OutputStream | byte |
| 字符流 | Reader | Writer | UTF-16 char |

字节流适用于任意二进制数据（图片、PDF、ZIP 等），也可处理文本的原始字节。字符流适用于文本，需要通过字符编码完成字节与字符转换。一个 Unicode 字符不一定只占一个 Java char。

```mermaid
flowchart TD
    IO[Java I/O] --> B[Byte Streams]
    IO --> C[Character Streams]
    B --> I[InputStream]
    B --> O[OutputStream]
    I --> FI[FileInputStream]
    I --> BI[BufferedInputStream]
    O --> FO[FileOutputStream]
    O --> BO[BufferedOutputStream]
    C --> R[Reader]
    C --> W[Writer]
    R --> IR[InputStreamReader]
    R --> BR[BufferedReader]
    W --> OW[OutputStreamWriter]
    W --> BW[BufferedWriter]
```

## 3. 常用类与 API

| 类 | 作用 |
|---|---|
| FileInputStream / FileOutputStream | 文件字节读写 |
| BufferedInputStream / BufferedOutputStream | 缓冲字节读写 |
| FileReader / FileWriter | 文件字符读写 |
| BufferedReader / BufferedWriter | 缓冲字符读写 |
| InputStreamReader / OutputStreamWriter | 字节与字符转换 |
| ByteArrayInputStream / ByteArrayOutputStream | 内存字节读写 |
| DataInputStream / DataOutputStream | 按约定格式读写 Java 基本类型 |
| PrintWriter | 方便输出格式化文本 |
| Path / Files | 现代文件路径及文件操作 API（java.nio.file） |

| 方法 | 含义 |
|---|---|
| read() | 读取一个字节或字符，EOF 返回 -1 |
| read(buffer) | 返回实际读取数量；EOF 返回 -1 |
| write(buffer, offset, length) | 写出指定范围的数据 |
| readLine() | 读取一行文本，不含换行符；EOF 返回 null |
| flush() | 将流的缓冲数据推送到底层目标，不保证物理磁盘持久化 |
| close() | 释放资源，常见输出包装流关闭时会刷新缓冲 |
| available() | 估计不阻塞即可读取的字节数，不代表总长度 |

## 4. 字节流：复制文件

```java
import java.io.*;
import java.nio.file.*;

public class FileCopyDemo {
    public static void main(String[] args) throws IOException {
        Path source = Path.of("source.pdf");
        Path target = Path.of("target.pdf");
        try (InputStream in = new BufferedInputStream(
                     Files.newInputStream(source));
             OutputStream out = new BufferedOutputStream(
                     Files.newOutputStream(target))) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
            }
        }
    }
}
```

关键点：`read(buffer)` 不保证填满缓冲区，因此必须使用实际返回的 n；不能每次直接写整个 buffer。目标文件默认会被创建或截断；示例假定源文件与目标文件不同。现代 Java 也可以使用 `Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING)`。

## 5. 字符流、编码与乱码

```java
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public class TextDemo {
    public static void main(String[] args) throws IOException {
        Path path = Path.of("products.txt");
        try (BufferedWriter writer = Files.newBufferedWriter(
                path, StandardCharsets.UTF_8)) {
            writer.write("商品：Laptop");
            writer.newLine();
            writer.write("价格：5000");
        }
        try (BufferedReader reader = Files.newBufferedReader(
                path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println(line);
            }
        }
    }
}
```

```mermaid
flowchart LR
    A[UTF-8 bytes] -->|InputStreamReader 解码| B[Java chars]
    B -->|OutputStreamWriter 编码| C[UTF-8 bytes]
```

乱码通常源于编码、解码方式不一致。不要把二进制文件当作文本读写，也不要将每一段任意切分的 UTF-8 字节独立解码（可能切断多字节字符）。字符流解码器会处理跨缓冲区的字符。

## 6. 缓冲流与装饰器模式

缓冲流通过批量读取或写入，减少底层 I/O 调用次数，并不改变底层数据来源。包装器可以叠加功能。

```java
try (BufferedReader reader = new BufferedReader(
        new InputStreamReader(
            new FileInputStream("products.txt"),
            java.nio.charset.StandardCharsets.UTF_8))) {
    System.out.println(reader.readLine());
}
```

```mermaid
flowchart LR
    F[FileInputStream] --> D[InputStreamReader]
    D --> B[BufferedReader]
    B --> A[Application]
```

FileInputStream 读取字节；InputStreamReader 解码；BufferedReader 缓冲并支持按行读取。包装流体现 Decorator Pattern。缓冲大小并非越大越好，需要结合负载和基准测试选择。

## 7. 资源管理与异常处理

使用 try-with-resources（Java 7+）管理实现 AutoCloseable 的资源。即使发生异常，也会尝试按声明的逆序关闭资源。关闭时产生的次要异常可通过 `getSuppressed()` 获取。

```java
try (InputStream in = Files.newInputStream(Path.of("data.bin"))) {
    int firstByte = in.read();
    System.out.println(firstByte);
} catch (IOException e) {
    // 示例：生产环境应记录上下文并按业务要求传播或处理异常
    throw new UncheckedIOException("Failed to read data.bin", e);
}
```

`flush()` 不等于 `close()`，也不等于 `fsync`。如需文件持久化，可根据要求使用 `FileChannel.force(true)`，并考虑文件系统和存储设备保证；数据库事务持久性仍由数据库自身机制提供。

## 8. 现代文件操作：Path 与 Files（Java NIO.2）

```java
Path path = Path.of("data", "products.txt");
Files.createDirectories(path.getParent());
Files.writeString(path, "Laptop\n", StandardCharsets.UTF_8);
String text = Files.readString(path, StandardCharsets.UTF_8);
System.out.println(text);
```

上述示例使用 Java 11+。`readString`、`readAllBytes` 适用于可控大小的文件；大文件宜流式读取。

```java
try (var lines = Files.lines(path, StandardCharsets.UTF_8)) {
    lines.filter(line -> !line.isBlank())
         .forEach(System.out::println);
}
```

Files.lines 返回惰性 Stream，必须关闭。这里的 Stream API 是集合式数据处理抽象，与 I/O Stream 并非同一个概念。

## 9. BIO、NIO、AIO 的关系（扩展）

| 模型 | 核心组件 | 工作方式 |
|---|---|---|
| BIO | InputStream、OutputStream、Socket | 传统同步阻塞 I/O |
| NIO | Channel、Buffer、Selector | 可进行非阻塞网络 I/O 与就绪事件多路复用 |
| AIO | AsynchronousSocketChannel 等 | 提交异步操作，获取完成通知 |

NIO 不等于所有操作都非阻塞，例如 FileChannel 通常为阻塞文件 I/O。Selector 主要用于可选择的网络 Channel。

Buffer 基本操作：write/put 后 `flip()` 切换到读取状态；读取后 `clear()` 准备复用，或用 `compact()` 保留未消费的数据。

## 10. Spring Boot、MyBatis、Redis、Kafka 中的 I/O

| 技术 | I/O 应用 |
|---|---|
| Spring MVC / Tomcat | 接收 HTTP 请求、写 HTTP 响应 |
| MultipartFile | 上传文件的输入流 |
| Jackson | JSON 编码、解码 |
| MyBatis / JDBC | 通过 JDBC 驱动与数据库交换数据 |
| Redis / Lettuce | 通过 Netty 实现网络通信 |
| Kafka Client | 网络 I/O、批量消息传输 |
| 日志框架 | 写日志文件或远端日志系统 |

### 大文件下载示例（Spring MVC，扩展）

```java
@GetMapping("/reports/download")
public ResponseEntity<StreamingResponseBody> download() {
    // 固定路径，仅示范；真实系统需认证与授权
    Path report = Path.of("reports", "report.pdf");
    StreamingResponseBody body = output -> {
        try (InputStream input = Files.newInputStream(report)) {
            input.transferTo(output);
        }
    };
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=report.pdf")
        .contentType(MediaType.APPLICATION_PDF)
        .body(body);
}
```

示例依赖 Spring MVC，需导入对应 Spring 类型及 Java I/O、Path、Files 类。实际项目还需检查文件存在性、访问权限、异步执行器容量、超时和错误处理。响应输出流由容器管理。不要通过 readAllBytes 一次性把大型文件加载到 JVM 堆中。

## 11. 银行生产系统的 I/O 设计（扩展）

| 风险 | 应对方式 |
|---|---|
| 大文件导致 OOM | 分块读取、限制大小、流式传输 |
| 文件句柄泄漏 | try-with-resources，监控文件描述符 |
| 敏感信息泄漏 | 权限控制、加密、日志脱敏 |
| 路径穿越 | 白名单、固定存储目录、校验真实路径及符号链接风险 |
| 文件部分写入 | 临时文件写入、校验完成后原子移动（文件系统支持时） |
| 重复处理批量文件 | 文件 ID、校验和、持久化幂等记录 |
| I/O 阻塞拖慢请求 | 超时、隔离执行器、限流、背压 |

银行批量对账场景：读取交易文件 → 校验格式与完整性 → 分批处理 → 持久化处理进度 → 输出对账报告。失败重试必须配合业务幂等，不能将文件读取成功等同于交易处理成功。

## 12. 高频面试题与答案

### Q1. What is the difference between byte streams and character streams?
Byte streams process raw bytes, while character streams process text by decoding or encoding bytes using a character set.

### Q2. 为什么使用 BufferedInputStream？
通过缓冲进行批量读取，减少底层 I/O 调用；具体收益取决于访问方式和底层实现。

### Q3. read(buffer) 为什么不能假定返回 buffer.length？
一次读取可能只得到部分数据，必须根据返回的实际数量处理，-1 表示 EOF。

### Q4. flush 和 close 有什么区别？
flush 将缓冲数据推送给底层流；close 释放资源，常见缓冲输出流关闭时会刷新。flush 不保证磁盘持久化。

### Q5. 如何避免读取大文件时发生 OOM？
避免一次性读取全部内容，使用固定大小缓冲区、流式处理和资源限制。

### Q6. 如何解决乱码？
明确文件或协议的字符编码，使用匹配的 Charset 进行编码和解码。

### Q7. BIO 与 NIO 的区别是什么？
传统 BIO 读写可能阻塞线程；NIO 网络通道可以采用非阻塞模式，由 Selector 监听多个通道的就绪事件。

### Q8. 如何保证银行批量交易文件不会被重复处理？
用稳定的文件或业务标识，配合数据库唯一约束、持久化处理状态和事务设计实现幂等；校验和可辅助确认内容完整性，不能单独代替业务幂等。

## 13. 实战任务与验收标准

- [ ] 使用字节流复制 PDF，比较原文件和目标文件的 SHA-256。
- [ ] 使用 UTF-8 写入并读取包含中文、英文的文件，确认没有乱码。
- [ ] 使用不同大小的缓冲区复制文件，记录耗时（重复测试，考虑缓存影响）。
- [ ] 模拟文件不存在、无权限等异常，确认资源释放和错误处理。
- [ ] 使用 Files.lines 逐行读取交易 CSV（真实 CSV 解析需支持引号、转义和多行字段）。
- [ ] 在 Spring Boot 项目中实现受授权保护的报告流式下载接口。
- [ ] 用英语解释 byte stream、character stream、buffering 和 resource management。

## 14. 英文面试总结

Java I/O provides abstractions for reading and writing data from files, network connections, and other sources. Byte streams handle raw binary data, while character streams handle text through character encoding and decoding. Buffered streams reduce the number of underlying I/O operations. In enterprise applications, we should manage resources using try-with-resources, process large files incrementally, and handle I/O failures carefully. In banking systems, security, integrity, idempotency, and recoverability are particularly important.

## 15. 学习优先级

| 知识点 | 优先级 | 掌握要求 |
|---|---|---|
| 字节流 / 字符流 | P0 | 熟练解释及使用 |
| 缓冲、编码、资源释放 | P0 | 理解原理并实践 |
| 大文件流式处理、异常处理 | P0 | 结合企业场景设计 |
| Path / Files | P0 | 掌握常用操作 |
| BIO / NIO / AIO | P1 | 理解区别及应用 |
| Channel / Buffer / Selector | P1 | 理解基本工作机制 |
| 底层 I/O 源码与 OS 优化 | P2 | 暂不深入 |

```mermaid
flowchart TD
    A[Java I/O Streams] --> B[Buffering / Encoding / Resource Management]
    B --> C[File I/O]
    B --> D[Socket I/O]
    D --> E[NIO / Netty / Tomcat]
    C --> F[Batch Processing / Reports]
    E --> G[Spring Boot / Microservices]
    F --> H[Security / Reliability / Idempotency]
    G --> H
```

建议先完成文件复制和 UTF-8 文本读写实验，再学习下一章 037 序列化和反序列化。对于银行 Technical Lead，重点是理解 I/O 如何影响系统的性能、稳定性和数据安全，而不是记忆所有流类。
