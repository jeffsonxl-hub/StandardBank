# Hot Cache Lab Reference

Updated: 2026-11-24

This reference summarizes the cache lab built in SpringDemo using Spring Boot, plain MyBatis, MySQL, and Redis. MySQL holds the authoritative product data, Redis speeds up reads, and a MySQL Outbox remembers cache-invalidation work across failures and application restarts.

## Quick recall

> Cache missing answers briefly. Share rebuilds. Spread expirations. Limit database load. Record invalidation work. Check ownership before publishing.
>
> 空结果短存；同 key 合并；过期打散；回源限量；失效记账；回填验身份。

| Case                   | What goes wrong?                                                 | Our solution                                                                           | Memory cue                      |
| ---------------------- | ---------------------------------------------------------------- | -------------------------------------------------------------------------------------- | ------------------------------- |
| Cache penetration 缓存穿透 | Requests repeatedly query a product that does not exist          | Cache a not-found marker with a short TTL  Or Use Bloom filter                         | Remember that it does not exist |
| Hot-key breakdown 缓存击穿 | Many requests hit the same expired hot key                       | Acquire one Redis rebuild token per key; other requests wait and recheck               | One key, one rebuild owner      |
| Cache avalanche 缓存雪崩   | Many keys expire together                                        | Randomize the TTL on every cache write                                                 | Spread out the expiry times     |
| Database overload      | Many different keys miss simultaneously                          | Share a semaphore limiting concurrent rebuild queries                                  | Two seats for database rebuilds |
| Failed invalidation    | MySQL commits, but Redis deletion fails or the application stops | Save an Outbox task with the product update, then retry processing                     | Write down unfinished work      |
| Stale rebuild          | An old database read tries to refill Redis after invalidation    | Delete the old token during invalidation; check ownership atomically before publishing | An expired badge cannot publish |

## Environment and module

| Item | Lab configuration |
|---|---|
| Application | SpringDemo, Java 17 |
| Persistence | Plain MyBatis; no MyBatis-Plus APIs in this lab |
| HTTP endpoint | `http://localhost:8080/cache-lab/products/{id}` |
| MySQL | `localhost:3306` |
| Redis | `localhost:6389`, Redis database 0 |
| Redis container | `redis-study-redis-1` |
| Dedicated schema | `redis_cache_lab` |
| Product table | `redis_cache_lab.product` |
| Durable task table | `redis_cache_lab.cache_outbox` |

The lab has its own business classes and tables under:

```text
C:\Workspace\渣打银行\study_project\SpringDemo\src\main\java\com\kuiliu\springdemo\hotcachelab
```

It shares the application's existing infrastructure and database connection configuration. Its SQL uses fully qualified table names such as `redis_cache_lab.product`.

## Read workflow

The endpoint is `GET /cache-lab/products/{id}`.

```mermaid
flowchart TD
    A["Read Redis"] --> B{"Cached answer?"}
    B -- Product --> C["Return HTTP 200"]
    B -- Not-found marker --> D["Return HTTP 404"]
    B -- No --> E{"Acquire per-key rebuild token"}

    E -- Unavailable --> F["Wait 25 ms, then retry<br/>Stop when the retry budget is exhausted"]
    F --> A
    E -- Acquired --> G{"Check Redis again"}

    G -- Answer exists --> H["Use cached answer"]
    G -- Still missing --> I{"Database rebuild permit available?"}
    I -- No --> J["Return HTTP 503"]
    I -- Yes --> K["Query MySQL<br/>Release database permit afterward"]

    K --> L{"Still own the Redis token?"}
    L -- Yes --> M["Atomically cache the answer<br/>and remove the token"]
    L -- No --> N["Discard result and retry"]
    N --> A
    M --> O["Return product or HTTP 404"]
```

Every exit from the token-owner section also runs `releaseIfOwner()` in `finally`, including a return, retry, or exception.

The second cache check matters: another request might have filled Redis between the first check and successful token acquisition.

### Three cache states

| Cache state | Meaning | Action |
|---|---|---|
| No entry | No cached answer | Consider rebuilding |
| Product JSON | Product exists | Return the product |
| `~NOT_FOUND~` | MySQL previously confirmed absence | Return HTTP 404 without querying MySQL again |

In the Java `Lookup` record, `hit=false, product=null` means a cache miss. `hit=true, product=null` means a cached not-found answer.

Only confirmed absence is cached. A database exception is not evidence that a product does not exist.

Future create or delete operations must also enqueue invalidation for the affected product; otherwise a cached absence can temporarily hide a newly created product.

## Rebuild tokens

For product 1, Redis holds two separate keys:

```text
hotcachelab:{product:1}:data
hotcachelab:{product:1}:load
```

| Key | Value |
|---|---|
| `:data` | Product JSON or the not-found marker |
| `:load` | A UUID identifying the current rebuild owner |

The request also keeps its UUID in a local Java variable. The token is an ownership badge, not a product version. Compare UUIDs for equality; do not compare which UUID is greater.

Acquisition is equivalent to:

```redis
SET hotcachelab:{product:1}:load <uuid> NX PX 3000
```

- `NX`: acquire only when no token currently exists.
- `PX 3000`: permission expires after three seconds.
- The matching `{product:1}` hash tags put related keys in the same Redis Cluster slot.

### Publishing and releasing

The publishing Lua script performs the following atomically:

```text
Check token equality -> write cached answer with TTL -> remove token
```

If ownership has expired or been revoked, publication is rejected and the service retries instead of returning the discarded result.

Cleanup also checks token equality before deletion. An old request must not delete a newer request's token.

Lease expiry can allow a second database query while an old one is still running. Ownership checking protects publication; it does not guarantee exactly one database query under every failure or timing condition.

## Random TTL and database protection

The cache selects a fresh TTL for every write, using a variation of plus or minus 20 percent:

| Cached value | Base TTL | Actual TTL range |
|---|---:|---:|
| Product | 60 seconds | 48-72 seconds |
| Not found | 15 seconds | 12-18 seconds |

We observed TTLs of 65 and 57 seconds in the lab logs. Random choices can occasionally be equal. Redis `TTL` reports remaining time, which decreases after the write.

Randomizing once at application startup would give every write the same TTL again. Randomize inside the cache-write path.

The semaphore is a shared service field:

```java
private final Semaphore rebuildSlots = new Semaphore(2);
```

Each database rebuild calls `tryAcquire()`. If both permits are occupied, it returns HTTP 503 without querying MySQL. A successful acquisition is paired with `release()` in `finally`.

The semaphore is per application instance and covers only queries through the guarded method. Two instances could collectively allow four concurrent rebuilds. It limits concurrency, not the number of queries per second or the total number of queries in a test.

## Product update and Outbox workflow

The endpoint is `PUT /cache-lab/products/{id}`.

```mermaid
flowchart TD
    A["Update request"] --> B["Begin MySQL transaction"]
    B --> C["Update product"]
    C --> D["Insert PENDING Outbox task"]
    D --> E{"Transaction succeeds?"}
    E -- No --> F["Roll back both writes"]
    E -- Yes --> G["Commit both writes"]

    G --> H["Worker reads due PENDING tasks"]
    H --> I["One Redis DEL command:<br/>delete data AND rebuild token"]
    I --> J{"Deletion succeeded?"}
    J -- Yes --> K["Mark task DONE"]
    J -- No --> L["Keep PENDING<br/>record error and next retry time"]
    L --> H
```

### Producer transaction

`LabProductUpdateService.update()` uses Spring's `@Transactional(rollbackFor = Exception.class)`:

```text
Update product -> insert Outbox task -> commit both
```

The task is inserted before the transaction commits. This avoids a gap where the product commits, the application stops, and no invalidation task was saved.

Both tables must use InnoDB. MyBatis and the transaction manager must share the same data source. The rollback exercise checks that both writes roll back together.

### Worker processing

The worker follows this order:

```text
Find due tasks -> delete Redis keys -> mark DONE
```

It does not hold a database transaction across Redis calls. A database transaction cannot make MySQL and Redis commit atomically together.

The Outbox task stores the product ID rather than an old product payload. The worker invalidates the cache; a later reader loads the current product from MySQL.

| Outbox field | Purpose |
|---|---|
| `id` | Identifies one invalidation task |
| `product_id` | Product whose cache must be cleared |
| `status` | `PENDING` until acknowledged, then `DONE` |
| `attempts` | Failed attempts recorded so far |
| `next_retry_at` | Earliest time to try again |
| `last_error` | Latest recorded processing failure |
| `created_at` | Task creation time |
| `processed_at` | Successful acknowledgment time |

### Recovery and repeated deletion

| Failure point | Recovery |
|---|---|
| Before the product transaction commits | Both database writes roll back |
| After commit, before Redis deletion | The PENDING task remains in MySQL |
| Redis unavailable | Keep PENDING and schedule another attempt |
| After Redis deletion, before marking DONE | Repeat deletion on a later attempt |
| MySQL unavailable during polling | A later poll reads pending work when MySQL returns |
| Recording a retry fails | Later polls recover any remaining PENDING work from MySQL |

Delete first, acknowledge afterward. A Redis deletion count of zero is success: the keys were already absent. This makes repeated processing safe.

The worker can process a task more than once; it does not promise exactly-once delivery. Multiple worker instances may also select the same task. Repeated deletion remains safe, although this lab does not add exclusive task claiming for efficient scaling.

## Preventing stale refill

Deleting only the data key leaves this race:

```text
Old request reads old MySQL data
-> product changes
-> cached data is deleted
-> old request writes its old result back
```

We also delete the rebuild token in the same Redis command:

```mermaid
sequenceDiagram
    participant R as Old read request
    participant DB as MySQL
    participant W as Outbox worker
    participant Redis

    R->>Redis: Acquire token A
    R->>DB: Read old product
    Note over DB: Product update and Outbox task commit
    W->>Redis: DEL data key AND token key
    R->>Redis: Publish only if token still equals A
    Redis-->>R: Rejected because token A is absent
    Note over R: Discard old result and retry
```

Our read path queries the primary MySQL database afresh. Reusing old transaction snapshots or reading lagging replicas would require additional consistency design.

## Lab settings and consistency boundaries

| Setting | Lab value |
|---|---:|
| Product TTL | Random 48-72 seconds |
| Not-found TTL | Random 12-18 seconds |
| Rebuild-token lease | 3 seconds |
| Delay between cache rechecks | 25 milliseconds |
| Rebuild retry budget | 2 seconds |
| Concurrent database rebuilds | 2 per application instance |
| Outbox batch size | 10 tasks |
| Intended delay after a completed worker batch | 2 seconds |
| Outbox retry delays | 5, 10, 20, 40, then 60 seconds, capped at 60 |
| Redis connection and command timeouts in the reviewed configuration | 3 seconds each |

These are learning settings, not universal production values.

- The two-second retry budget limits the retry loop. Individual Redis and MySQL calls have separate timeouts.
- This is eventual consistency. An update can commit before the worker invalidates Redis, so stale reads are possible in that interval.
- The current read path propagates Redis failures. It does not automatically fall back to MySQL during a Redis outage.
- The database-only update path can commit with Redis unavailable; the Outbox retains invalidation work.
- TTL jitter reduces synchronized expiration. The semaphore limits concurrent rebuilds through the guarded method; neither eliminates every source of database load.

## Code map

| File | Responsibility |
|---|---|
| [LabProductController.java](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/controller/LabProductController.java) | GET endpoint; delegates to the breakdown service |
| [LabProductCacheBreakdownService.java](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/service/LabProductCacheBreakdownService.java) | Main read workflow, retrying, database semaphore |
| [LabProductCache.java](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/cache/LabProductCache.java) | Redis keys, null marker, TTL jitter, token scripts, invalidation |
| [LabProductMapper.xml](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/mapper/LabProductMapper.xml) | Product SELECT and UPDATE SQL |
| [LabProductUpdateController.java](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/controller/LabProductUpdateController.java) | PUT endpoint |
| [LabProductUpdateService.java](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/service/LabProductUpdateService.java) | Transactional product update and task insertion |
| [CacheInvalidationTask.java](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/outbox/CacheInvalidationTask.java) | Task data loaded by the worker |
| [CacheInvalidationWorker.java](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/outbox/CacheInvalidationWorker.java) | Poll, invalidate, acknowledge, retry |
| [LabCacheOutboxMapper.xml](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/mapper/LabCacheOutboxMapper.xml) | Insert tasks, find due tasks, mark DONE, schedule retries |
| [CacheLabMyBatisConfig.java](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/config/CacheLabMyBatisConfig.java) | Lab mapper scan and scheduling enablement in the reviewed code |
| [01-setup.sql](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/sql/01-setup.sql) | Dedicated schema, product table, sample products |
| [02-outbox.sql](C:/Workspace/渣打银行/study_project/SpringDemo/src/main/java/com/kuiliu/springdemo/hotcachelab/sql/02-outbox.sql) | Durable task table and engine check |

`LabProductCachePenetrationService` remains an earlier learning implementation. The reviewed GET controller uses `LabProductCacheBreakdownService`, which combines the protections.

The mapper insertion method is currently spelled `insertInvalidateionTask`. Its Java declaration, XML statement ID, and caller must match. If renaming it, change all three together.

## Regression exercises and log clues

| Exercise | Expected evidence |
|---|---|
| Repeat a request for a missing product | First query reaches MySQL; later requests show NULL_CACHE_HIT |
| Send concurrent requests for one uncached key | Normally one DB_QUERY; other requests use its cached answer |
| Rebuild several keys | CACHE_WRITE logs show TTL variation |
| Send concurrent requests for different uncached keys | Some requests show DB_REBUILD_REJECTED and HTTP 503 |
| Force an exception after Outbox insertion | Product values and task count remain unchanged |
| Update a cached product | CACHE_INVALIDATED, then OUTBOX_DONE; the next read returns fresh data |
| Stop Redis, create a task, stop the application, restore Redis, restart the application | Task survives as PENDING and later becomes DONE |
| Resume an old rebuild after invalidation | REBUILD_DISCARDED |

For same-key concurrency tests, clear only the relevant practice cache before running the requests:

```redis
DEL "hotcachelab:{product:1}:data"
```

For the semaphore test, use different uncached IDs. Twenty requests for one ID mainly test token coordination, not the cross-key database limit.

HTTP 404 can be the correct result for a nonexistent product. HTTP 503 can be an intentional overload response. Successful HTTP responses alone do not prove requests were combined; check DB_QUERY logs too.

Useful Redis checks:

```redis
GET "hotcachelab:{product:1}:data"
GET "hotcachelab:{product:1}:load"
TTL "hotcachelab:{product:1}:data"
EXISTS "hotcachelab:{product:1}:data" "hotcachelab:{product:1}:load"
```

Useful MySQL checks:

```sql
SELECT id, name, description, updated_at
FROM redis_cache_lab.product
WHERE id = 1;

SELECT id, product_id, status, attempts, next_retry_at, last_error, processed_at
FROM redis_cache_lab.cache_outbox
ORDER BY id DESC
LIMIT 10;
```

In PowerShell, paste the entire concurrent-test block into a PowerShell prompt, not the Redis CLI. Start all asynchronous requests before waiting for any response, and store tasks in a typed list.

## Cleanup reminders from the code review

These reminders describe details observed while preparing the summary. Check the current code before applying them.

### Remove the artificial database delay

Remove `pause(1000)` from `queryDatabase()` after concurrency experiments. It was included only to make concurrent requests visibly overlap.

### Match worker scheduling to the intended behavior

The reviewed worker uses `fixedRate`, while its comment describes fixed delay. To wait two seconds after the previous batch completes, use:

```java
@Scheduled(fixedDelay = 2000, initialDelay = 2000)
```

Fixed delay is measured after completion. Fixed rate is measured between scheduled starts. Scheduling is enabled with `@EnableScheduling` in the reviewed lab configuration.

### Keep retry error messages safe and within the column limit

The reviewed code reads `exception.getMessage()` directly and appends three dots after taking 1,000 characters. A null message can throw a NullPointerException, and the truncated result can exceed the VARCHAR(1000) column limit.

Use:

```java
String message = exception.getClass().getSimpleName()
        + ": " + String.valueOf(exception.getMessage());

if (message.length() > 1000) {
    message = message.substring(0, 1000);
}
```

## Setup mistakes we resolved

- Mapper packages must match the mapper scan and XML namespace exactly. The earlier `maper` versus `mapper` spelling mismatch prevented mapper injection.
- The route is `/cache-lab/products/{id}`. An earlier `produts` typo caused routing failures. A valid route can still return 404 when the product is absent, including from negative caching.
- Keep Redis CLI commands in the Redis prompt and PowerShell test code in a PowerShell prompt.

## Recall questions

Try answering these without looking at the earlier sections:

1. What distinguishes a cache miss from a cached not-found answer?
2. Why do we check Redis again after obtaining the rebuild token?
3. Why must token checking and cache publication be atomic?
4. Why do different missing keys still need a shared database limit?
5. Why must the Outbox task be inserted in the product transaction?
6. Why do we delete Redis keys before marking a task DONE?
7. Why does invalidation delete both the data key and the load key?
8. What happens if the application stops after deletion but before acknowledgment?

Recall answers: three cache states; another request may have filled Redis; permission can change between separate commands; one owner per key does not bound the number of keys; the task must not be lost after commit; unfinished deletion must stay retryable; old rebuild permission must be revoked; deletion is repeated safely.

## Official references

- [MyBatis and Spring transactions](https://mybatis.org/spring/transactions.html)
- [Spring declarative transactions](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html)
- [Spring task scheduling](https://docs.spring.io/spring-framework/reference/integration/scheduling.html)
- [Spring Data Redis scripting](https://docs.spring.io/spring-data/redis/reference/redis/scripting.html)
- [Redis DEL](https://redis.io/docs/latest/commands/del/)
- [Redis Lua script execution](https://redis.io/docs/latest/develop/programmability/eval-intro/)
- [Java 17 Semaphore](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/Semaphore.html)
