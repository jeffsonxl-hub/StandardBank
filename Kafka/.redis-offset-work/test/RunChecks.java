package com.kuiliu.kafka.redisoffset;

public class RunChecks {
    public static void main(String[] args) throws Exception {
        int count = 0;
        for (var method : RedisOffsetConsumerDemoTest.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(org.junit.jupiter.api.Test.class)) {
                method.invoke(new RedisOffsetConsumerDemoTest());
                System.out.println("PASS " + method.getName());
                count++;
            }
        }
        System.out.println("Passed " + count + " checks");
    }
}
