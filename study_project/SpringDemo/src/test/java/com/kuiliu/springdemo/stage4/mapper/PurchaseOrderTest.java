package com.kuiliu.springdemo.stage4.mapper;

import com.kuiliu.springdemo.stage4.entity.PurchaseOrder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

@SpringBootTest
public class PurchaseOrderTest {

    @Autowired
    PurchaseOrderMapper purchaseOrderMapper;
    @Test
    public void insertOrder() {
        PurchaseOrder purchaseOrder = new PurchaseOrder();
        purchaseOrder.setProductId(2L);
        purchaseOrder.setQuantity(3);
        purchaseOrder.setUnitPrice(BigDecimal.valueOf(20.80));
        purchaseOrder.setTotalAmount(BigDecimal.valueOf(30.80));
        purchaseOrder.setStatus("In Progress");
        purchaseOrderMapper.insertOrder(purchaseOrder);
        System.out.println(purchaseOrder);
    }

}
