package com.kuiliu.springdemo.stage3;

import com.kuiliu.springdemo.stage3.validation.CreateProductRequest;
import com.kuiliu.springdemo.stage3.validation.ProductNotFoundException;
import com.kuiliu.springdemo.stage3.validation.ProductResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequestMapping("/study/products")
public class ProductController {
    private final static Logger logger = LoggerFactory.getLogger(ProductController.class);

    @GetMapping("/{id}")
    public ProductResponse findProductById(@PathVariable("id") long id) throws ProductNotFoundException {
        logger.info("finding product by id {}", id);
        if (id == -1) throw new ProductNotFoundException("Product not found");
        return new ProductResponse(id,"Spring Book", BigDecimal.valueOf(100));
    }

    @GetMapping
    public Map<String, Object> search(@RequestParam(name="keyword",defaultValue = "") String keyword,
                                      @RequestParam(name="page",defaultValue = "1") int page) {
        return Map.of(keyword, page);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(@Valid @RequestBody CreateProductRequest createProductRequest) {
        return new ProductResponse(1L,createProductRequest.name(),createProductRequest.price());
    }
}
