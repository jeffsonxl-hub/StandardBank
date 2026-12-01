package com.kuiliu.study.grpc;
import com.kuiliu.study.grpc.generated.GreeterGrpc;
import com.kuiliu.study.grpc.generated.HelloReply;
import com.kuiliu.study.grpc.generated.HelloRequest;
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