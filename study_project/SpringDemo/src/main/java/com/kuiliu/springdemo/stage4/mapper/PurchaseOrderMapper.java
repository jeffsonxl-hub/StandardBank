package com.kuiliu.springdemo.stage4.mapper;

import com.kuiliu.springdemo.stage4.entity.PurchaseOrder;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;

public interface PurchaseOrderMapper {

    @Insert("""
        INSERT INTO purchase_orders
            (product_id, quantity, unit_price, total_amount, status)
        VALUES
            (#{productId}, #{quantity}, #{unitPrice},
             #{totalAmount}, #{status})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertOrder(PurchaseOrder purchaseOrder);
}
