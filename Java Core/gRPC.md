## gRPC 是什么？

**gRPC 是一种让程序调用远程服务的方法**。调用方像调用本地方法一样调用另一个服务，但实际请求会通过网络发送给对方。

它通常用 **Protocol Buffers（Protobuf）** 定义请求、响应和服务接口；编译 `.proto` 文件后，工具会生成 Java 消息类、客户端 Stub 和服务端基类。gRPC 基于 HTTP/2，支持 Java 等多种语言。[gRPC Java 入门文档](https://grpc.io/docs/languages/java/quickstart/) [Java 基础教程](https://grpc.io/docs/languages/java/basics/)

可以这样理解：

```
定义接口 (.proto)
       ↓ 编译生成代码
Java 客户端 Stub → gRPC/HTTP/2 → Java 服务端实现
```

它常用于**内部微服务之间**的高效调用。REST API 通常更容易被浏览器、第三方系统直接调用；gRPC 则更依赖生成的客户端代码。

## Java 中的基本用法

### 1. 定义接口

创建 `src/main/proto/greeter.proto`：

```java
syntax = "proto3";

option java_multiple_files = true;
option java_package = "com.example.grpc";
option java_outer_classname = "GreeterProto";

service Greeter {
  rpc SayHello (HelloRequest) returns (HelloReply);
}

message HelloRequest {
  string name = 1;
}

message HelloReply {
  string message = 1;
}
```

这里定义了一个 `SayHello` 方法：客户端发送 `HelloRequest`，服务端返回 `HelloReply`。

### 2. 配置 Maven 依赖和代码生成

下面是示例配置。版本号按当前 gRPC Java 仓库示例中的版本填写；项目中应保持 gRPC 相关依赖版本一致。[grpc-java 官方仓库](https://github.com/grpc/grpc-java)

```xml
<properties>
    <grpc.version>1.86.0</grpc.version>
    <protobuf.version>3.25.9</protobuf.version>
</properties>

<dependencies>
    <dependency>
        <groupId>io.grpc</groupId>
        <artifactId>grpc-netty-shaded</artifactId>
        <version>${grpc.version}</version>
    </dependency>
    <dependency>
        <groupId>io.grpc</groupId>
        <artifactId>grpc-protobuf</artifactId>
        <version>${grpc.version}</version>
    </dependency>
    <dependency>
        <groupId>io.grpc</groupId>
        <artifactId>grpc-stub</artifactId>
        <version>${grpc.version}</version>
    </dependency>
</dependencies>

<build>
    <extensions>
        <extension>
            <groupId>kr.motd.maven</groupId>
            <artifactId>os-maven-plugin</artifactId>
            <version>1.7.1</version>
        </extension>
    </extensions>

    <plugins>
        <plugin>
            <groupId>org.xolstice.maven.plugins</groupId>
            <artifactId>protobuf-maven-plugin</artifactId>
            <version>0.6.1</version>
            <configuration>
                <protocArtifact>
                    com.google.protobuf:protoc:${protobuf.version}:exe:${os.detected.classifier}
                </protocArtifact>
                <pluginId>grpc-java</pluginId>
                <pluginArtifact>
                    io.grpc:protoc-gen-grpc-java:${grpc.version}:exe:${os.detected.classifier}
                </pluginArtifact>
            </configuration>
            <executions>
                <execution>
                    <goals>
                        <goal>compile</goal>
                        <goal>compile-custom</goal>
                    </goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

执行 `mvn compile` 后，Maven 插件会从 `.proto` 文件生成 Java 代码。通常把 `.proto` 放在 `src/main/proto` 目录下。

### 3. 实现服务端

```java
import com.example.grpc.GreeterGrpc;
import com.example.grpc.HelloReply;
import com.example.grpc.HelloRequest;
import io.grpc.stub.StreamObserver;

public class GreeterService extends GreeterGrpc.GreeterImplBase {

    @Override
    public void sayHello(
            HelloRequest request,
            StreamObserver<HelloReply> responseObserver) {

        HelloReply reply = HelloReply.newBuilder()
                .setMessage("Hello, " + request.getName())
                .build();

        responseObserver.onNext(reply);      // 返回响应
        responseObserver.onCompleted();      // 表示本次调用结束
    }
}
```

启动服务端：

```
import io.grpc.Server;
import io.grpc.ServerBuilder;

public class GrpcServer {
    public static void main(String[] args) throws Exception {
        Server server = ServerBuilder.forPort(50051)
                .addService(new GreeterService())
                .build()
                .start();

        System.out.println("gRPC server started on port 50051");
        server.awaitTermination();
    }
}
```

### 4. Java 客户端调用

```java
import com.example.grpc.GreeterGrpc;
import com.example.grpc.HelloReply;
import com.example.grpc.HelloRequest;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

public class GrpcClient {
    public static void main(String[] args) {
        ManagedChannel channel = ManagedChannelBuilder
                .forAddress("localhost", 50051)
                .usePlaintext() // 仅适合本地演示；生产环境应配置 TLS
                .build();

        try {
            GreeterGrpc.GreeterBlockingStub stub =
                    GreeterGrpc.newBlockingStub(channel);

            HelloRequest request = HelloRequest.newBuilder()
                    .setName("Alice")
                    .build();

            HelloReply reply = stub.sayHello(request);
            System.out.println(reply.getMessage());
        } finally {
            channel.shutdown();
        }
    }
}
```

运行客户端会输出：

```
Hello, Alice
```

`BlockingStub` 会阻塞当前线程，直到收到响应。gRPC 还提供异步 Stub，适合不希望调用线程等待的场景。

## 常见调用类型

|类型|交互方式|例子|
|---|---|---|
|Unary|一次请求，一次响应|查询账户信息|
|Server streaming|一次请求，多个响应|服务端持续推送进度|
|Client streaming|多个请求，一次响应|客户端批量上传数据|
|Bidirectional streaming|双方持续发送消息|实时双向通信|

刚开始学，先掌握 **Unary** 就够了。

## 实际项目里要注意

- **设置超时 Deadline**，避免调用方一直等着。
- **复用 `ManagedChannel`**，一般不要每次请求都新建连接。
- 生产环境配置 **TLS**；示例中的 `usePlaintext()` 适合本地演示。
- 处理 gRPC 状态码和网络错误；若要重试，必须确认操作具备幂等保护。
- gRPC 更适合服务间调用；对外开放给浏览器或普通第三方时，REST API 往往更方便。