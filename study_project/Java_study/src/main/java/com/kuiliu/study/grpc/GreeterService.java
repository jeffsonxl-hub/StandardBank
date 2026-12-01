package com.kuiliu.study.grpc;
import com.kuiliu.study.grpc.generated.GreeterGrpc;
import com.kuiliu.study.grpc.generated.HelloReply;
import com.kuiliu.study.grpc.generated.HelloRequest;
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