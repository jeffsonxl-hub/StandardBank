package com.kuiliu.springdemo.hotcachelab.controller;

import com.kuiliu.springdemo.hotcachelab.model.LabProduct;
import com.kuiliu.springdemo.hotcachelab.service.LabProductUpdateService;
import com.kuiliu.springdemo.hotcachelab.webModel.UpdateRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cache-lab/products")
public class LabProductUpdateController {

    private final LabProductUpdateService labProductUpdateService;

    public LabProductUpdateController(LabProductUpdateService labProductUpdateService) {
        this.labProductUpdateService = labProductUpdateService;
    }

    /**
     * | 写法 | 状态码 | 响应正文 |
     * |---|---:|---|
     * | `ResponseEntity.ok(product)` | 200 | 产品 JSON |
     * | `ResponseEntity.ok().build()` | 200 | 无 |
     * | `ResponseEntity.noContent().build()` | 204 | 无 |
     * | `ResponseEntity.notFound().build()` | 404 | 无 |
     */
    @PutMapping("/{id}")
    public ResponseEntity<Void> updateProduct(@PathVariable("id") long id,
                                              @Valid @RequestBody UpdateRequest updateRequest) {
        labProductUpdateService.update(id,updateRequest.name(),updateRequest.description());
        return ResponseEntity.noContent().build();
    }
}

