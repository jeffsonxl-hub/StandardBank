package com.kuiliu.study.core.utilTools;

import java.math.BigDecimal;
import java.util.Random;

public class ToolsTest {
    public static void main(String[] args) {
        //calling Enum
        System.out.println(WeekEnum.FRIDAY.getCode());
        System.out.println(WeekEnum.FRIDAY.getValue());

        //calling Math
        System.out.println(Math.PI);
        System.out.println(Math.sqrt(9)); //平方根
        System.out.println(Math.cbrt(8)); //立方根
        System.out.println(Math.pow(2, 3)); //2的3次方
        System.out.println(Math.max(2, 10));
        System.out.println(Math.min(2, 10));
        System.out.println(Math.abs(-10));
        System.out.println(Math.ceil(10.0001));
        System.out.println(Math.floor(10.0001));
        System.out.println(Math.random());
        System.out.println(Math.round(5.6)); //四舍五入

        //calling Random
        Random random = new Random();
        System.out.println(random.nextInt());
        System.out.println(random.nextInt(1, 11)); //1-10
        System.out.println(random.nextInt(8)); //0-7
        System.out.println(random.nextDouble()); // [0.0, 1.0)

        System.out.println("-------------BidDecimal");
        //BigDecimal
        BigDecimal a = new BigDecimal("2.33");
        BigDecimal b = BigDecimal.valueOf(4.32);
        System.out.println(a.add(b)); //6.65
        System.out.println(b.subtract(a)); //1.99
        System.out.println(a.multiply(b)); //10.0656
        System.out.println(b.divide(a, 2, BigDecimal.ROUND_HALF_UP)); //1.85
        System.out.println(a.compareTo(b)); //-1
    }
}
