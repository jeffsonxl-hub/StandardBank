# Java 学习笔记 040 — 网络编程（Network Programming）

- 课程：【2026版】30天学完Java全栈
- 章节：040、网络编程（41:10）
- [原视频](https://www.bilibili.com/video/BV18ErWBXEtc/?p=40)
- 说明：基于章节主题整理的扩展学习笔记，未取得视频字幕，不是逐字总结。代码为教学示例，未实际运行验证。

## 1. 网络编程基本概念

网络编程是通过网络实现不同计算机或进程之间的数据交换。

| 要素 | 作用 | 示例 |
|---|---|---|
| IP Address | 标识网络中的主机或网络接口 | 192.168.1.100 |
| Port | 标识通信端点 | 8080 |
| Protocol | 定义通信规则 | TCP、UDP、HTTP |

例如 `http://192.168.1.100:8080/products/1`：IP 定位主机，端口定位服务端点，HTTP 定义应用层通信规则。

## 2. TCP/IP 网络协议分层

```mermaid
graph TD
 A[应用层 HTTP HTTPS DNS Kafka] <--> B[传输层 TCP UDP]
 B <--> C[网络层 IP ICMP]
 C <--> D[网络接口层 Ethernet Wi-Fi]
```

发送时逐层向下封装，接收时逐层向上解封装。

## 3. TCP 与 UDP

| 特性 | TCP | UDP |
|---|---|---|
| 连接方式 | 面向连接 | 无连接 |
| 可靠性 | 可靠传输 | 不保证可靠传输 |
| 顺序 | 有序字节流 | 不保证顺序 |
| 数据形式 | Byte Stream | Datagram |
| 重传 | 支持 | 协议本身不支持 |
| 流量控制 | 支持 | 协议本身不支持 |
| 拥塞控制 | 支持 | 协议本身不支持 |
| 场景 | HTTP/1.1、HTTP/2、Kafka、MySQL | DNS、实时音视频 |

**TCP 的可靠传输不等于业务操作成功，也不等于业务 Exactly Once。** 银行转账仍需要应用层幂等控制。

## 4. TCP 连接建立与关闭

### 三次握手（Three-way Handshake）

```mermaid
sequenceDiagram
 participant C as Client
 participant S as Server
 C->>S: SYN, seq=x
 S-->>C: SYN+ACK, seq=y, ack=x+1
 C->>S: ACK, ack=y+1
 Note over C,S: Connection Established
```

三次握手同步双方初始序列号，确认双向通信能力，并避免历史连接请求造成错误连接。

### 四次挥手（典型流程）

```mermaid
sequenceDiagram
 participant C as Client
 participant S as Server
 C->>S: FIN
 S-->>C: ACK
 S->>C: FIN
 C-->>S: ACK
```

TCP 是全双工的，双方可以独立关闭发送方向。FIN 和 ACK 有时可以合并，并不一定是四个独立报文。

## 5. Java 网络编程核心 API

| Class | 功能 |
|---|---|
| `InetAddress` | 获取 IP 地址及主机信息 |
| `Socket` | TCP 通信套接字 |
| `ServerSocket` | TCP 服务端监听连接 |
| `DatagramSocket` | UDP 通信 |
| `DatagramPacket` | UDP 数据报 |
| `URI` | 资源标识符 |
| `URL` | 资源定位地址 |

```java
import java.net.InetAddress;

InetAddress address = InetAddress.getByName("localhost");
System.out.println(address.getHostName());
System.out.println(address.getHostAddress());
```

### Socket 通信流程

```mermaid
sequenceDiagram
 participant C as Client
 participant S as Server
 Note over S: new ServerSocket(port)
 Note over S: accept()
 C->>S: new Socket(host, port)
 C->>S: OutputStream → InputStream
 S-->>C: OutputStream → InputStream
 Note over C,S: close()
```

## 6. TCP 实战代码

### TcpServer.java

```java
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class TcpServer {
    public static void main(String[] args) throws IOException {
        try (ServerSocket server = new ServerSocket(8080)) {
            System.out.println("Server started");
            try (Socket socket = server.accept();
                 BufferedReader reader = new BufferedReader(
                     new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                 PrintWriter writer = new PrintWriter(
                     new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)) {
                String message = reader.readLine();
                System.out.println("Received: " + message);
                writer.println("Message received");
            }
        }
    }
}
```

### TcpClient.java

```java
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class TcpClient {
    public static void main(String[] args) throws IOException {
        try (Socket socket = new Socket("localhost", 8080);
             PrintWriter writer = new PrintWriter(
                 new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
             BufferedReader reader = new BufferedReader(
                 new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            writer.println("Hello Server");
            String response = reader.readLine();
            System.out.println(response);
        }
    }
}
```

先启动 Server，再启动 Client。预期服务端输出 `Server started` 和 `Received: Hello Server`，客户端输出 `Message received`。

如果 Spring Boot 已占用 8080，两端统一改用 9090。本示例仅处理一次连接；生产环境还需处理并发、超时和资源限制。

## 7. TCP 粘包与半包

TCP 是字节流协议，没有应用层消息边界。两次发送 `Hello`、`World`，接收方可能一次读取 `HelloWorld`，也可能分多次读取 `Hel`、`loWorld`。

| 消息边界方案 | 示例 |
|---|---|
| 固定长度 | 每条消息 128 字节 |
| 分隔符 | 换行符 `\n` |
| 长度字段 | Header + Message Length + Body |
| 应用层协议 | HTTP、Kafka Protocol |

上述代码的 `readLine()` 使用换行符识别边界。Kafka 协议通过长度字段界定请求及响应。

## 8. BIO、NIO、AIO

```mermaid
graph LR
 subgraph BIO
 C1[Client 1] --> T1[Thread 1]
 C2[Client 2] --> T2[Thread 2]
 end
 subgraph NIO
 C3[Client 1] --> S[Selector]
 C4[Client 2] --> S
 S --> T[Event Loop]
 end
 subgraph AIO
 A[Application] -->|Submit| P[I/O Provider]
 P -->|Completion| A
 end
```

| 对比 | BIO | NIO | AIO |
|---|---|---|---|
| 模式 | 同步阻塞 | 可采用同步非阻塞 | 异步 |
| 组件 | Socket、Stream | Channel、Buffer、Selector | AsynchronousSocketChannel |
| 通知 | 阻塞等待 | 就绪事件 | 完成通知 |
| 场景 | 简单通信 | 高并发网络通信 | 异步 I/O |

传统 BIO 通常每个正在处理的连接占用一个线程；NIO 可通过 Selector 监听多个 Channel 的就绪事件；AIO 提交操作后通过回调或 Future 获取结果。

**非阻塞不等于异步，就绪通知不等于完成通知。**

## 9. 企业级框架与网络编程

```mermaid
graph TD
 A[Client / Postman] -->|HTTPS| B[Kong API Gateway]
 B -->|HTTP/S| C[Spring Boot / Tomcat]
 C --> D[Service Layer]
 D -->|JDBC / TCP| E[MySQL]
 D -->|RESP / TCP| F[Redis]
 D -->|Kafka Protocol / TCP| G[Kafka]
```

| 组件 | 网络机制 |
|---|---|
| Tomcat | NIO Connector、HTTP |
| Spring MVC | HTTP 请求与响应 |
| MyBatis | 通过 JDBC Driver 与数据库通信 |
| Redis / Lettuce | 基于 Netty 的网络通信 |
| Kafka Client | Java NIO、TCP |
| Spring WebFlux / Reactor Netty | 非阻塞网络通信 |
| Kong | HTTP/HTTPS 代理与路由 |

## 10. 生产环境网络异常处理

| 问题 | 解决方案 |
|---|---|
| Connection Timeout | 连接超时设置 |
| Read Timeout | 读取超时设置 |
| Connection Reset | 异常处理、受控重连 |
| Connection Pool Exhausted | 连接池管理、监控、限流 |
| Duplicate Request | Idempotency Key |
| Service Unavailable | Circuit Breaker |
| Network Congestion | Backpressure、Rate Limiting |
| Data Security | TLS、认证、授权 |

### 银行场景：转账请求超时

Read Timeout 可能意味着请求未到达、请求尚未处理完成，或业务已经成功但响应未收到。不能直接判定交易失败，也不能使用新的交易 ID 盲目重试。

应使用唯一 Transaction ID、持久化幂等控制、交易状态查询、受控重试及最终对账。

**Network timeout does not necessarily mean transaction failure.**

## 11. 高频面试题

### Q1. What is the difference between TCP and UDP?
TCP is connection-oriented and provides reliable, ordered byte-stream delivery. UDP is connectionless and does not guarantee delivery or ordering.

### Q2. 为什么 TCP 需要三次握手？
同步双方初始序列号并确认双向通信能力，可靠建立连接。

### Q3. Socket 和 ServerSocket 有什么区别？
ServerSocket 监听并接受连接；Socket 用于主动连接及已建立连接上的数据交换。

### Q4. 什么是 TCP 粘包和半包？
一次读取可能包含多条应用层消息或一条消息的一部分，需通过应用层协议确定消息边界。

### Q5. BIO 和 NIO 有什么区别？
传统 BIO 操作阻塞线程；NIO 可借助非阻塞 Channel 和 Selector 管理多个连接，减少等待 I/O 所需线程。

### Q6. Connection Timeout 和 Read Timeout 有什么区别？
前者限制建立连接的等待时间，后者限制读取操作的等待时间。

### Q7. TCP 的可靠传输等于业务 Exactly Once 吗？
不等于。应用层需要幂等、事务管理与状态确认。

### Q8. 银行转账发生网络超时后如何处理？
根据唯一交易 ID 查询状态，结合幂等机制受控重试，通过对账确保业务一致性。

## 12. 学习任务与验收标准

- [ ] 理解 TCP/IP 分层：能解释 HTTP、TCP、IP 的关系。
- [ ] 掌握 TCP/UDP：能说明适用场景和可靠性差异。
- [ ] 理解三次握手、四次挥手：能独立画出流程。
- [ ] 完成 Socket 实验：客户端与服务端成功交换消息。
- [ ] 理解粘包与半包：能解释三种消息边界方案。
- [ ] 理解 BIO/NIO/AIO：能解释 Selector 的作用。
- [ ] 理解 Tomcat、Redis、Kafka 的网络通信机制。
- [ ] 掌握网络异常及业务一致性：能解释银行转账超时处理方案。

## 13. 英文面试总结

Java network programming enables applications to communicate over a network using protocols such as TCP and UDP.

Traditional blocking I/O is simple but may require a large number of threads. Non-blocking I/O uses channels and selectors to handle multiple connections more efficiently.

In enterprise applications, frameworks such as Tomcat, Netty and Kafka client libraries abstract most low-level networking operations.

In banking systems, reliable network communication alone is not sufficient. We must also implement timeout handling, idempotency, controlled retries, security, and transaction consistency.

## 14. Technical Lead 学习优先级

| 知识点 | 优先级 | 掌握要求 |
|---|---|---|
| TCP / UDP | P0 | 熟练解释 |
| TCP 连接机制 | P0 | 理解原理 |
| Timeout / Retry / Idempotency | P0 | 掌握企业解决方案 |
| BIO / NIO | P0 | 理解架构与性能差异 |
| Socket 编程 | P1 | 完成基础实验 |
| TCP 粘包与半包 | P1 | 理解原理 |
| TLS / HTTPS | P1 | 理解安全机制 |
| Netty 源码 | P2 | 暂不深入 |
| UDP 编程 | P2 | 了解即可 |

```mermaid
graph TD
 A[Java Network Programming] --> B[TCP / Socket]
 B --> C[BIO / NIO]
 C --> D[Tomcat / Netty]
 D --> E[HTTP / REST API]
 E --> F[Spring Boot / Microservices]
 F --> G[Resilience and Security]
```

建议完成一次 Socket 实验后，继续学习 Tomcat，不必现阶段深入手写复杂网络框架。
