package com.kuiliu.springdemo.hotcachelab.mapper;

import com.kuiliu.springdemo.hotcachelab.outbox.CacheInvalidationTask;
import org.apache.ibatis.annotations.Param;

import javax.sql.rowset.CachedRowSet;
import java.util.List;

public interface LabCacheOutboxMapper {

    int insertInvalidateionTask(@Param("productId") long productId);

    List<CacheInvalidationTask> findDueTasks(@Param("limit") int limit);

    int markDone(@Param("id") long id);

    int scheduleRetry(@Param("id") long id,
                      @Param("expectedAttempts") int expectedAttempts,
                      @Param("delaySeconds") long delaySeconds,
                      @Param("error") String error);
}
