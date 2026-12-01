package com.kuiliu.springdemo.stage4.mapper;

import com.kuiliu.springdemo.stage4.entity.Product;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface ProductMapper {


    Product findById(Long id);

    int addProduct(Product product);

    int updateProduct(Product product);

    int deleteById(Long id);

    List<Product> search(String name, BigDecimal minimumPrice, int limit, long offset);

    List<Product> findByIds(List<Long> ids);

    int deduckStock(Long id, int quantity);
}