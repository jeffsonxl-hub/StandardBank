package com.kuiliu.kafka.checkpoint;

public class RunChecks {
    public static void main(String[] args) throws Exception {
        int count = 0;
        for (var method : CheckpointDemoTest.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(org.junit.jupiter.api.Test.class)) {
                method.invoke(new CheckpointDemoTest());
                System.out.println("PASS " + method.getName());
                count++;
            }
        }
        System.out.println("Passed " + count + " checks");
    }
}
