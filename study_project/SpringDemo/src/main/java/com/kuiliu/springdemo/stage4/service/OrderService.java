package com.kuiliu.springdemo.stage4.service;

import com.kuiliu.springdemo.stage4.entity.Product;
import com.kuiliu.springdemo.stage4.entity.PurchaseOrder;
import com.kuiliu.springdemo.stage4.exception.InsufficientStockException;
import com.kuiliu.springdemo.stage4.mapper.ProductMapper;
import com.kuiliu.springdemo.stage4.mapper.PurchaseOrderMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class OrderService {

    private final ProductMapper productMapper;
    private final PurchaseOrderMapper purchaseOrderMapper;

    public OrderService(ProductMapper productMapper, PurchaseOrderMapper purchaseOrderMapper) {
        this.productMapper = productMapper;
        this.purchaseOrderMapper = purchaseOrderMapper;
    }

    @Transactional(rollbackFor = Exception.class,
            propagation = Propagation.REQUIRED)
    public Long placeOrder(Long productId, Integer quantity) throws InsufficientStockException {
        if (productId == null || quantity <= 0){
            throw new IllegalArgumentException("The Product ID or quantity is not correct!");
        }

        //test if product is available
        Product product = productMapper.findById(productId);
        if (product == null){
            throw new IllegalArgumentException("Product not found!");
        }
        //deduct product stock
        int affected = productMapper.deduckStock(productId, quantity);
        if (affected == 0){
            throw new InsufficientStockException("Insufficient stock!");
        }
        //put order
        PurchaseOrder purchaseOrder = new PurchaseOrder();
        purchaseOrder.setProductId(productId);
        purchaseOrder.setQuantity(quantity);
        purchaseOrder.setUnitPrice(product.getPrice());
        purchaseOrder.setTotalAmount(product.getPrice().multiply(BigDecimal.valueOf(quantity)));
        purchaseOrder.setStatus("Created");

        int inserted = purchaseOrderMapper.insertOrder(purchaseOrder);
        if (inserted != 1){
            throw new IllegalStateException("Failed to insert order!");
        }

        return purchaseOrder.getId();
    }
}
