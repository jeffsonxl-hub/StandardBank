package com.kuiliu.springdemo.stage4.mapper;

import com.kuiliu.springdemo.stage4.entity.OrderView;
import com.kuiliu.springdemo.stage4.entity.PurchaseOrder;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;

import java.util.List;

@Mapper
public interface OrderViewMapper {

    List<OrderView> findOrderViewLazy();

    List<OrderView> findOrderViewsJoin();

}
