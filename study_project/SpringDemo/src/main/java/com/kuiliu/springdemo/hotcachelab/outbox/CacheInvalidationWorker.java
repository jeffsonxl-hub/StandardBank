package com.kuiliu.springdemo.hotcachelab.outbox;

import com.kuiliu.springdemo.hotcachelab.cache.LabProductCache;
import com.kuiliu.springdemo.hotcachelab.mapper.LabCacheOutboxMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CacheInvalidationWorker {

    private final Logger logger = LoggerFactory.getLogger(CacheInvalidationWorker.class);
    private static final int BATCH_SIZE = 10;

    private final LabCacheOutboxMapper outboxMapper;
    private final LabProductCache productCache;

    public CacheInvalidationWorker(LabCacheOutboxMapper outboxMapper, LabProductCache productCache) {
        this.outboxMapper = outboxMapper;
        this.productCache = productCache;
    }

    // Runs again two seconds after the previous batch finishes.
    // Intentionally no @Transactional: never hold a DB transaction across Redis calls.
    @Scheduled(fixedRate = 2000,initialDelay = 2000)
    public void poll(){
        try{
            for (CacheInvalidationTask task : outboxMapper.findDueTasks(BATCH_SIZE)){
                process(task);
            }
        }catch(RuntimeException ex){
            // If MySQL is unavailable, the persisted tasks remain and the next poll retries.
            logger.warn("[OUTBOX_POLL_FAILED] will poll again", ex);
        }
    }

    private void process(CacheInvalidationTask task){
        try {
            // 1. Delete cached data AND revoke the old rebuild token in one Redis command.
            productCache.invalidate(task.productId());

            // 2. Acknowledge only after Redis deletion succeeded.
            if (outboxMapper.markDone(task.id()) == 1) {
                logger.info("[OUTBOX_DONE] taskId={}, productId={}", task.id(), task.productId());
            }
        } catch (RuntimeException ex) {
            // 3. Redis failure OR acknowledgment failure: keep the task for another attempt.
            retryLater(task, ex);
        }
    }

    private void retryLater(CacheInvalidationTask task, RuntimeException exception){
        long delaySeconds = Math.min(60,5L << Math.min(task.attempts(),4));
        String message = exception.getMessage();
        if (message.length() > 1000)
            message = message.substring(0, 1000) + "...";
        try{
            int impacted = outboxMapper.scheduleRetry(task.id(), task.attempts(), delaySeconds, message);
            if (impacted == 1)
                logger.warn("[OUTBOX_RETRY] taskId={},productId={},delay={},error={}",task.id(),task.productId(),delaySeconds,message);
        }catch(RuntimeException ex){
            //Task state is in database, so later polls can recover any remaining PENDING work
            logger.warn("[OUTBOX-RETRY_NOT_RECORDED] taskId={}; later polls recover pending work",task.id(),ex);
        }
    }
}
