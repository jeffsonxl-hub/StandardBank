package com.kuiliu.springdemo.stage4.mapper;

import com.kuiliu.springdemo.stage4.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;

@SpringBootTest
public class ProductTest {

    @Autowired
    private ProductMapper mapper;
    @Autowired
    private ProductMapper productMapper;

    @Test
    void findProductById(){
        Product product = mapper.findById(1L);
        assert product != null;
        System.out.println(product.getName());
    }

    @Test
    void addProduct(){
        long id = insertProduct();
        System.out.println(id);
    }

    @Test
    void updateProduct(){
        Product product = mapper.findById(2L);
        if (product != null){
            product.setPrice(BigDecimal.valueOf(30.90));
            productMapper.updateProduct(product);
            System.out.println("Updated on Product 2");
        }
    }

    @Test
    void deleteProduct(){
        long id = insertProduct();
        productMapper.deleteById(id);
        System.out.printf("Deleted on Product %d",id);
    }

    @Test
    void searchProduct(){
        List<Product> products = productMapper.search("Mouse",BigDecimal.valueOf(20),10,1);
        products.forEach(System.out::println);
    }

    @Test
    void findByIds(){
        List<Product> products = productMapper.findByIds(List.of(1L,2L,3L));
        products.forEach(System.out::println);
    }


    long insertProduct(){
        Product product = new Product();
        product.setName("Mouse");
        product.setPrice(BigDecimal.valueOf(20.90));
        product.setStock(10);
        product.setVersion(1);
        productMapper.addProduct(product);
        return product.getId();
    }
}
