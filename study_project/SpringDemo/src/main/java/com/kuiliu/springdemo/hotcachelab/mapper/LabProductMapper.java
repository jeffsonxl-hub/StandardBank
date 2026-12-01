package com.kuiliu.springdemo.hotcachelab.mapper;

import com.kuiliu.springdemo.hotcachelab.model.LabProduct;
import org.apache.ibatis.annotations.Param;

public interface LabProductMapper {
    LabProduct findById(@Param("id") long id);

    int updateProduct(@Param("id") long id, @Param("name") String name, @Param("description") String description);
}
