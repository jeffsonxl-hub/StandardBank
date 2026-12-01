package com.kuiliu.springdemo.hotcachelab.service;

import com.kuiliu.springdemo.hotcachelab.mapper.LabCacheOutboxMapper;
import com.kuiliu.springdemo.hotcachelab.mapper.LabProductMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LabProductUpdateService {

    private final LabProductMapper labProductMapper;
    private final LabCacheOutboxMapper labCacheOutboxMapper;

    public LabProductUpdateService(LabProductMapper labProductMapper, LabCacheOutboxMapper labCacheOutboxMapper) {
        this.labProductMapper = labProductMapper;
        this.labCacheOutboxMapper = labCacheOutboxMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(long id, String name, String description) {
        if (id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product ID must be greater than 0");
        }
        //1. change the product.
        int updated = labProductMapper.updateProduct(id, name, description);
        if (updated != 1) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Product update failed");
        }

        //2. save the durable invalidation task in the same transcation
        int inserted = labCacheOutboxMapper.insertInvalidateionTask(id);
        if (inserted != 1) {
            throw new IllegalStateException("Could not save cache invalidation task");
        }

        //
    }

}
