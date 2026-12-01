package com.kuiliu.springdemo.hotcachelab.controller;

import com.kuiliu.springdemo.hotcachelab.model.LabProduct;
import com.kuiliu.springdemo.hotcachelab.service.LabProductCacheBreakdownService;
import com.kuiliu.springdemo.hotcachelab.service.LabProductCachePenetrationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/cache-lab/products")
public class LabProductController {
    @Autowired
    //private LabProductCachePenetrationService productService;
    private LabProductCacheBreakdownService productService;

    @GetMapping("/{id}")
    public LabProduct findById(@PathVariable("id") long id) {
        return productService.findById(id);
    }
}
