package com.kuiliu.springdemo.stage4.mapper;

import com.kuiliu.springdemo.stage4.entity.OrderView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

@SpringBootTest
public class OrderViewTest {

    @Autowired
    private OrderViewMapper mapper;

    @Test
    void findOrderViewLazy(){
        List<OrderView> orderviews = mapper.findOrderViewLazy();
        orderviews.forEach(System.out::println);
    }
    @Test
    void findOrderViewsJoin(){
        List<OrderView> orderviews = mapper.findOrderViewsJoin();
        orderviews.forEach(System.out::println);
    }
}
