https://github.com/lzysbl/redis-notes
**Redis Cluster 中，多 key 集合运算要求相关 key 位于同一个哈希槽，可使用相同的 `{标签}` 实现。**
**Redis Cluster 中，一个事务访问的相关 key 通常需要位于同一个哈希槽，可以沿用之前说的相同 `{标签}`：**

### 1. 字符串（String）###
Redis 的 String 本质上是**字节序列**，可以保存文本、数字、JSON 和二进制数据。理解中文支持的关键是：**客户端负责字符编码，Redis 负责保存字节。**[官方说明](https://redis.io/docs/latest/develop/data-types/strings/)

**一、字符串常用操作**

|操作|命令示例|说明|
|---|---|---|
|写入|`SET name "Alice"`|不存在则创建，存在则覆盖|
|读取|`GET name`|key 不存在时返回 nil|
|批量写入|`MSET k1 v1 k2 v2`|一次设置多个键值|
|批量读取|`MGET k1 k2`|按传入顺序返回结果|
|仅不存在时写入|`SET name "Alice" NX`|常用于避免覆盖|
|仅存在时写入|`SET name "Bob" XX`|只更新已有 key|
|写入并设置过期时间|`SET token "abc" EX 60`|60 秒后过期；`PX` 使用毫秒|
|追加|`APPEND name " Smith"`|在末尾追加，返回追加后的字节长度|
|长度|`STRLEN name`|返回字节数|
|截取|`GETRANGE name 0 2`|从 0 开始，包含结束位置|
|局部覆盖|`SETRANGE name 0 "Bob"`|从指定字节位置覆盖|
|整数自增|`INCR count`|加 1|
|指定增量|`INCRBY count 10`|加 10|
|整数自减|`DECR count` / `DECRBY count 10`|减 1 / 减 10|
|小数增加|`INCRBYFLOAT price 0.5`|按浮点数计算|
|读取并删除|`GETDEL name`|返回旧值并删除 key|
|读取并调整过期时间|`GETEX name EX 60`|返回值，并设置 60 秒过期|

这些命令可在 [Redis 字符串命令文档](https://redis.io/docs/latest/commands/?group=string) 中查阅。

另外几个经常一起使用的通用命令：

```
EXISTS name       # 判断 key 是否存在
EXPIRE name 60    # 设置过期时间，单位秒
TTL name          # 查看剩余过期时间
DEL name          # 删除 key
```

注意：

- 普通 `SET` 覆盖已有值时，会清除原过期时间；需要保留时使用 `SET key value KEEPTTL`。
- `INCR` 等单条计数命令是原子的；客户端执行 `GET → 加一 → SET` 这一组操作并不原子。
- 计数 key 不存在时按初始值 0 处理；已有值不是合法数字时会报错。
- `MSET` 不支持为每个 key 直接指定过期时间。

### 2. 列表List ###
Redis 的 **List 是有序的字符串列表，允许重复元素**，支持从左右两端插入和删除，常用于队列、栈和最近记录。

**一、常用命令**

以下命令中的 `tasks` 是列表的 key。

|操作|命令示例|说明|
|---|---|---|
|左侧插入|`LPUSH tasks a b c`|最终顺序为 `c b a`|
|右侧插入|`RPUSH tasks a b c`|最终顺序为 `a b c`|
|左侧弹出|`LPOP tasks`|删除并返回最左侧元素|
|右侧弹出|`RPOP tasks`|删除并返回最右侧元素|
|查看范围|`LRANGE tasks 0 -1`|获取全部元素，不删除|
|获取长度|`LLEN tasks`|返回元素个数|
|按下标获取|`LINDEX tasks 0`|获取第一个元素|
|按下标修改|`LSET tasks 0 "new"`|修改第一个元素，越界报错|
|查找位置|`LPOS tasks "a"`|返回第一个匹配元素的下标|
|相对位置插入|`LINSERT tasks BEFORE "b" "x"`|在第一个 `b` 前插入 `x`；也支持 `AFTER`|
|删除匹配元素|`LREM tasks 2 "a"`|从左到右删除最多 2 个 `a`|
|保留指定范围|`LTRIM tasks 0 99`|只保留前 100 个元素，其余删除|
|阻塞左侧弹出|`BLPOP tasks 10`|无元素时最多等待 10 秒|
|阻塞右侧弹出|`BRPOP tasks 10`|无元素时最多等待 10 秒|
|在列表之间移动|`LMOVE source target RIGHT LEFT`|原子地将源列表右端元素移动到目标列表左端|

**二、下标和删除规则**

List 下标从 `0` 开始，也支持负数：

```
元素： a   b   c   d
下标： 0   1   2   3
负数：-4  -3  -2  -1
```

- `LRANGE tasks 0 2`：获取前三个元素，**包含结束下标**。
- `LRANGE tasks -2 -1`：获取最后两个元素。
- `LRANGE tasks 0 -1`：获取全部元素，大列表应避免一次读取全部。

`LREM key count value` 中：

|count|删除规则|
|---|---|
|大于 0|从左向右删除，最多 count 个|
|小于 0|从右向左删除，最多 `abs(count)` 个|
|等于 0|删除全部匹配元素|

**三、典型用法**

**1. 队列：先进先出**

从右边放入，从左边取出：

```
RPUSH queue "任务1" "任务2"
LPOP queue
# 返回“任务1”
```

消费者需要等待新任务时，可以使用：

```
BLPOP queue 0
# 0 表示一直等待，直到有元素可弹出
```

**2. 栈：后进先出**

从同一端放入和取出：

```
LPUSH stack "页面A"
LPUSH stack "页面B"
LPOP stack
# 返回“页面B”
```

**3. 最近记录：保留最新 100 条**

```
LPUSH history "最新记录"
LTRIM history 0 99
LRANGE history 0 9
# 查看最新 10 条
```

如果要求“插入并裁剪”整体原子执行，需要将这两条命令放进事务或 Lua 脚本。

**四、使用注意点**

- **中文可以直接存储**：与 String 一样，客户端统一使用 UTF-8 编解码即可。
- **长度按元素数计算**：`["你好", "Redis"]` 的 `LLEN` 是 `2`，不是字节数。
- **两端操作快**：单个元素的两端插入、弹出通常是 O(1)；中间查找、修改和删除可能需要 O(N)。
- **列表清空后，key 自动删除**。
- **过期时间作用于整个列表**，不能单独给某个元素设置 TTL。
- **简单弹出队列没有确认机制**：任务弹出后消费者崩溃，任务可能丢失。需要可靠消费时，可通过 `LMOVE` 配合处理中列表和重试机制，或使用 Redis Streams。


### 3. 集合Set ###
Redis 的 **Set（集合）是无序、不重复的字符串集合**，常用于去重、标签、共同好友等场景。

**一、常用命令**

以下命令中的 `users` 是集合的 key。

| 操作       | 命令示例                         | 说明               |
| -------- | ---------------------------- | ---------------- |
| 添加元素     | `SADD users "张三" "李四"`       | 自动去重，返回新增元素数量    |
| 删除元素     | `SREM users "张三"`            | 返回实际删除的元素数量      |
| 查看全部元素   | `SMEMBERS users`             | 返回全部元素，顺序不保证     |
| 获取元素数量   | `SCARD users`                | 返回集合大小           |
| 判断元素是否存在 | `SISMEMBER users "李四"`       | 存在返回 1，否则返回 0    |
| 批量判断     | `SMISMEMBER users "张三" "李四"` | 按参数顺序返回判断结果      |
| 随机读取     | `SRANDMEMBER users`          | 随机返回一个元素，不删除     |
| 随机弹出     | `SPOP users`                 | 随机返回并删除一个元素      |
| 移动元素     | `SMOVE source target "张三"`   | 原子地将元素从源集合移到目标集合 |
| 分批遍历     | `SSCAN users 0 COUNT 100`    | 根据返回的游标继续扫描      |

例如，重复添加不会产生重复元素：

```
SADD users "张三" "李四" "张三"
# 返回 2：只新增了两个元素

SCARD users
# 返回 2

SISMEMBER users "张三"
# 返回 1
```

**二、集合运算**

假设：

```
SADD group:a "张三" "李四" "王五"
SADD group:b "李四" "王五" "赵六"
```

|运算|命令|结果，顺序不固定|
|---|---|---|
|交集|`SINTER group:a group:b`|李四、王五|
|并集|`SUNION group:a group:b`|张三、李四、王五、赵六|
|差集|`SDIFF group:a group:b`|张三|
|反向差集|`SDIFF group:b group:a`|赵六|

**差集有方向：第一个集合减去后面所有集合。**

如果希望把运算结果保存到另一个集合，可以使用：

```
SINTERSTORE common group:a group:b
SUNIONSTORE all_users group:a group:b
SDIFFSTORE only_a group:a group:b
```

这些命令会覆盖目标 key，返回结果集合的元素数量。

**三、典型场景**

**1. 去重统计：当天访问过的用户**

```
SADD visitors:20261120 "user:1001"
SADD visitors:20261120 "user:1001"
SADD visitors:20261120 "user:1002"

SCARD visitors:20261120
# 返回 2
```

这里统计的是不同用户数，重复访问不会重复计数。

**2. 共同好友**

```
SADD friends:alice "张三" "李四"
SADD friends:bob "李四" "王五"

SINTER friends:alice friends:bob
# 返回“李四”
```

**3. 标签筛选**

```
SADD tag:java "user:1" "user:2"
SADD tag:redis "user:2" "user:3"

SINTER tag:java tag:redis
# 返回同时拥有 Java 和 Redis 标签的 user:2
```

**4. 随机抽取**

```
SRANDMEMBER candidates 3
# 随机读取 3 个不同元素，元素不足时返回全部

SPOP candidates 3
# 随机取出并删除最多 3 个元素
```

`SRANDMEMBER` 的数量参数为负数时，返回结果允许重复，例如 `SRANDMEMBER candidates -3`。

**四、使用注意点**

- **无序**：不能通过下标访问，也不能保证插入顺序；需要排序、排名时使用 Sorted Set。
- **按字节去重**：`"Alice"` 和 `"alice"` 是不同元素；中文可以存储，客户端统一编码即可。
- **大集合分批读取**：避免直接使用 `SMEMBERS` 返回大量数据，优先考虑 `SSCAN`。
- **扫描不是固定分页**：`COUNT` 是提示值；`SSCAN` 可能返回重复元素，直到返回游标 `0` 才算完成。
- **过期时间作用于整个 Set**，不能单独给某个成员设置 TTL。
- **删除最后一个元素后，集合 key 自动删除**。
- **Redis Cluster 中，多 key 集合运算要求相关 key 位于同一个哈希槽，可使用相同的 `{标签}` 实现。**

与 List 对比：

| 特性   | List      | Set           |
| ---- | --------- | ------------- |
| 顺序   | 有序        | 无序            |
| 重复元素 | 允许        | 不允许           |
| 下标访问 | 支持        | 不支持           |
| 主要用途 | 队列、栈、最近记录 | 去重、成员判断、交并差运算 |
|      |           |               |

------------------------------------------------------------------------------------------------
**Redis Cluster 中，多 key 集合运算要求相关 key 位于同一个哈希槽，可使用相同的 `{标签}` 实现。的解释**
意思是：**Redis Cluster 会把 key 分散存放。要对多个 Set 做交集、并集等运算，这些 key 必须被分到同一个“哈希槽”。**

你可以把哈希槽理解成存储数据的“编号桶”。Redis Cluster 一共有 **16384 个槽**，每个槽由某个节点负责。

**1. 普通 key 可能落到不同槽**

例如两个用户的好友集合：

```
SADD friends:alice "张三" "李四"
SADD friends:bob "李四" "王五"
```

Redis 默认根据**整个 key** 计算槽号。这两个 key 可能属于不同槽，此时执行：

```
SINTER friends:alice friends:bob
```

就会报 `CROSSSLOT` 错误，表示参与运算的 key 不在同一个槽。

**2. 相同的 `{标签}` 可以让 key 落到同一个槽**

改成下面的 key：

```
SADD friends:{team1}:alice "张三" "李四"
SADD friends:{team1}:bob "李四" "王五"
```

当 key 包含这种非空的 `{标签}` 时，Redis 只用**花括号里面的内容**计算槽号：

|key|用于计算槽号的内容|
|---|---|
|`friends:{team1}:alice`|`team1`|
|`friends:{team1}:bob`|`team1`|

因为计算用的内容相同，所以一定落到同一个槽，现在可以执行：

```
SINTER friends:{team1}:alice friends:{team1}:bob
# 返回“李四”
```

**这两个 key 依然是不同的集合**，只是被安排到了同一个槽。

`{team1}` 是 key 名字的一部分，你需要在命令中实际写出来；它不是需要另外配置的 Redis 参数。

另外，**同一个节点不等于同一个槽**：一个节点可以负责很多槽，多 key 运算要求的是槽号相同。也不要给所有 key 都加同一个标签，否则数据会集中到一个槽，失去集群分散负载的效果。

--------------------------------------------------------------------------

### 4. 有序集合SortedSet ###
Redis 的 **Sorted Set（有序集合，也叫 ZSet）是给每个成员关联一个分数 `score`，并按分数排序的集合**，常用于排行榜、优先级队列等场景。

它有三个核心特点：

- **成员唯一**：同一个成员只能出现一次。
- **分数可以重复**：多个成员可以拥有相同分数。
- **默认按分数从小到大排序**：分数相同时，按成员的字节字典序排序，中文不会按拼音排序。

**一、常用命令**

以下用 `ranking` 保存用户积分排行榜。

|操作|命令示例|说明|
|---|---|---|
|添加或更新|`ZADD ranking 100 "张三" 200 "李四"`|成员不存在则添加，存在则更新分数|
|查询分数|`ZSCORE ranking "张三"`|返回成员分数|
|增加分数|`ZINCRBY ranking 50 "张三"`|加 50，返回更新后的分数；负数表示减分|
|获取成员数量|`ZCARD ranking`|返回集合大小|
|删除成员|`ZREM ranking "张三"`|删除指定成员|
|查询升序排名|`ZRANK ranking "张三"`|分数越低越靠前，排名从 0 开始|
|查询降序排名|`ZREVRANK ranking "张三"`|分数越高越靠前，排名从 0 开始|
|按排名升序查询|`ZRANGE ranking 0 9 WITHSCORES`|获取分数最低的前 10 名及分数|
|按排名降序查询|`ZRANGE ranking 0 9 REV WITHSCORES`|获取分数最高的前 10 名及分数|
|按分数范围查询|`ZRANGE ranking 100 200 BYSCORE`|查询分数在 `[100,200]` 的成员|
|按分数范围计数|`ZCOUNT ranking 100 200`|统计分数在 `[100,200]` 的成员数|
|弹出最低分成员|`ZPOPMIN ranking`|返回并删除最低分成员|
|弹出最高分成员|`ZPOPMAX ranking`|返回并删除最高分成员|
|按排名范围删除|`ZREMRANGEBYRANK ranking 0 9`|删除升序排名的前 10 个成员|
|按分数范围删除|`ZREMRANGEBYSCORE ranking 0 100`|删除分数在 `[0,100]` 的成员|

这里的 `ZRANGE ... REV`、`ZRANGE ... BYSCORE` 语法要求 Redis **6.2 及以上**；旧版本常用 `ZREVRANGE`、`ZRANGEBYSCORE`。

**二、完整示例：积分排行榜**

```
ZADD ranking 100 "张三" 200 "李四" 150 "王五"
```

此时默认顺序为：

```
张三：100
王五：150
李四：200
```

查询分数最高的前两名：

```
ZRANGE ranking 0 1 REV WITHSCORES
# 李四：200
# 王五：150
```

给张三增加 80 分：

```
ZINCRBY ranking 80 "张三"
# 返回 180
```

查询张三的降序排名：

```
ZREVRANK ranking "张三"
# 返回 1，表示第 2 名
```

再次添加同一个成员，会更新分数，不会生成重复成员：

```
ZADD ranking 300 "张三"
# 张三的分数更新为 300
```

**三、范围查询的规则**

**按排名查询**：下标从 `0` 开始，包含结束下标，`-1` 表示最后一个成员。

```
ZRANGE ranking 0 -1 WITHSCORES
# 查看全部成员及分数，按分数升序
```

**按分数查询**：默认包含边界，在数字前加 `(` 表示不包含该边界。

```
ZRANGE ranking 100 200 BYSCORE
# 100 ≤ score ≤ 200

ZRANGE ranking "(100" 200 BYSCORE
# 100 < score ≤ 200

ZRANGE ranking 200 +inf BYSCORE
# score ≥ 200
```

按分数降序查询时，边界也要从大到小写：

```
ZRANGE ranking 200 100 BYSCORE REV WITHSCORES
# 从高到低查询 100～200 分的成员
```

**四、典型场景**

|场景|member 保存什么|score 保存什么|
|---|---|---|
|积分排行榜|用户 ID|积分|
|热门文章|文章 ID|热度值|
|延时任务|任务 ID|预计执行时间戳|
|优先级队列|任务 ID|优先级数值|

延时任务中，消费者可以查询 `score ≤ 当前时间` 的任务。**查询和删除如果分两步执行，多个消费者可能重复拿到任务**，需要用 Lua 等方式实现原子领取。

**五、与 Set、List 的区别**

|特性|List|Set|Sorted Set|
|---|---|---|---|
|顺序|按插入位置排列|无序|按分数排序|
|成员能否重复|可以|不可以|不可以|
|是否有分数|无|无|有|
|典型用途|队列、栈|去重、成员判断|排行榜、范围查询|

注意：Sorted Set 的分数是双精度浮点数，不适合直接承担要求精确的小数金额运算；相同分数的成员也**不会自动按加入时间排序**。

### 5. 哈希Hash ###
Redis 的 **Hash（哈希）是一个 key 对应多个 `field → value` 的数据结构**，适合存储用户、商品等对象。

例如，`user:1001` 是 Redis key，里面有三个字段：

```
user:1001
 ├── name → 张三
 ├── age  → 25
 └── city → 上海
```

**一、常用命令**

|操作|命令示例|说明|
|---|---|---|
|添加或修改字段|`HSET user:1001 name "张三" age 25`|字段不存在则添加，存在则覆盖|
|获取一个字段|`HGET user:1001 name`|返回“张三”，不存在返回 nil|
|获取多个字段|`HMGET user:1001 name age`|按指定字段顺序返回值|
|获取全部字段和值|`HGETALL user:1001`|返回整个 Hash 的内容|
|删除字段|`HDEL user:1001 city`|返回实际删除的字段数|
|判断字段是否存在|`HEXISTS user:1001 name`|存在返回 1，否则返回 0|
|获取字段数量|`HLEN user:1001`|返回字段个数|
|获取全部字段名|`HKEYS user:1001`|例如 name、age、city|
|获取全部字段值|`HVALS user:1001`|返回所有 value，顺序不保证|
|仅字段不存在时设置|`HSETNX user:1001 name "李四"`|已存在则不修改|
|整数字段增加|`HINCRBY user:1001 age 1`|age 加 1，负数表示减少|
|浮点数字段增加|`HINCRBYFLOAT product:1 weight 0.5`|按浮点数增加|
|获取字段值字节长度|`HSTRLEN user:1001 name`|返回 value 的字节数|
|分批遍历|`HSCAN user:1001 0 COUNT 100`|根据返回游标继续扫描|

**二、完整示例**

创建用户：

```
HSET user:1001 name "张三" age 25 city "上海"
# 返回 3，表示新增了 3 个字段
```

读取部分信息：

```
HMGET user:1001 name age
# 按顺序返回：“张三”、“25”
```

修改城市、增加年龄：

```
HSET user:1001 city "北京"
# 返回 0：没有新增字段，但已有字段已更新

HINCRBY user:1001 age 1
# 返回 26
```

删除城市字段：

```
HDEL user:1001 city
```

注意：**`HSET` 返回的是新增字段数，不是修改成功的字段数。** 返回 `0` 不代表更新失败。

**三、Hash 与 String 保存 JSON 的区别**

同一个用户，可以使用两种方式保存。

String 保存完整 JSON：

```
SET user:1001 '{"name":"张三","age":25}'
```

Hash 分字段保存：

```
HSET user:1001 name "张三" age 25
```

|对比|String 保存 JSON|Hash|
|---|---|---|
|读取一个属性|通常需要取回并解析整个 JSON|直接 `HGET`|
|修改一个属性|通常需要读取、修改后写回整个 JSON|直接 `HSET`|
|数字属性自增|通常在应用中处理并发更新|直接 `HINCRBY`，单条命令原子执行|
|嵌套对象、数组|可以用 JSON 表达|原生只支持一层 field/value|

如果对象是**扁平结构，而且经常单独修改字段**，Hash 通常比较合适。

**四、使用注意点**

- **field 唯一**：同一个 Hash 中重复设置相同字段，会覆盖旧值。
- **value 是字节序列**：数字也以字符串形式表示；不能直接嵌套 List、Set 或另一个 Hash，需要自行序列化。
- **支持中文**：客户端统一使用 UTF-8 编解码即可。UTF-8 下，`HSTRLEN` 对“张三”返回 `6`，不是 `2`。
- **字段没有固定顺序**：不要依赖 `HGETALL` 的返回顺序。
- **数字自增是原子的**：字段不存在时按初始值 `0` 处理，已有值不是合法数字时会报错。
- **大 Hash 避免一次读完**：`HGETALL` 会返回全部内容，可以改用 `HSCAN`；`COUNT` 是提示值，扫描可能返回重复项。
- **删除最后一个字段后，整个 key 自动删除**。

整个 Hash 可以设置过期时间：

```
EXPIRE user:1001 3600
# 整个用户 Hash 在 1 小时后过期
```

**Redis 7.4 起还支持单独设置字段过期时间**，例如：

```
HEXPIRE user:1001 60 FIELDS 1 code
# code 字段在 60 秒后过期，其他字段不受影响
```

普通 `HSET` 更新字段不会刷新整个 key 的 TTL；但如果被覆盖的字段自身设置了过期时间，该字段的过期时间会被清除。

### 6. 订阅发布与Stream###
Redis 中，**Pub/Sub 适合实时广播，Stream 适合需要保留消息、记录消费进度和失败重试的场景。**

可以先这样理解：

- **Pub/Sub：广播。** 在线的人能收到，错过就没有了。
- **Stream：消息日志。** 消息先保存，消费者可以按进度读取。

**一、发布订阅 Pub/Sub**

发布者向某个频道发送消息，订阅这个频道的客户端都会收到。

```
发布者 → channel:news → 订阅者 A
                     → 订阅者 B
                     → 订阅者 C
```

常用命令：

|操作|命令示例|说明|
|---|---|---|
|订阅频道|`SUBSCRIBE news`|等待接收 news 频道的消息|
|发布消息|`PUBLISH news "你好"`|向 news 频道发布消息|
|取消订阅|`UNSUBSCRIBE news`|取消指定频道订阅|
|按模式订阅|`PSUBSCRIBE news:*`|订阅匹配的频道，如 news:sports|
|取消模式订阅|`PUNSUBSCRIBE news:*`|取消模式订阅|

打开两个 Redis 客户端即可体验。

客户端 A 先订阅：

```
SUBSCRIBE news
```

客户端 B 发布：

```
PUBLISH news "今天学习 Redis"
```

客户端 A 会收到频道名和消息内容。

注意：

- **消息不保留**：发布后再订阅，收不到之前的消息。
- **没有消费确认和重试机制**：客户端断线期间的消息会错过。
- **广播给订阅者**：多个客户端订阅同一频道，都会收到消息。
- `PUBLISH` 返回接收客户端数量，**不代表业务处理成功**。
- 频道不是普通 Redis key，不能用 `GET news` 查询历史消息。

Pub/Sub 是“至多一次”投递语义，适合允许丢失的实时通知。[官方文档](https://redis.io/docs/latest/manual/pubsub/)

**二、Stream：保存消息的有序日志**

Stream 是 Redis 的一种数据类型。每条消息包含：

```
消息 ID → 多个 field/value
```

例如订单消息：

```
1790000000000-0 → orderId: 1001，amount: 99
1790000000001-0 → orderId: 1002，amount: 199
```

常用命令：

|操作|命令示例|说明|
|---|---|---|
|添加消息|`XADD orders * orderId 1001 amount 99`|`*` 表示自动生成消息 ID|
|获取消息数量|`XLEN orders`|返回当前消息条数|
|正向查看消息|`XRANGE orders - + COUNT 10`|从最早开始，最多读取 10 条|
|反向查看消息|`XREVRANGE orders + - COUNT 10`|查看最近 10 条|
|普通读取|`XREAD COUNT 10 STREAMS orders 0-0`|读取 ID 大于 `0-0` 的消息|
|阻塞读取|`XREAD BLOCK 5000 STREAMS orders $`|等待此时之后的新消息，最多 5 秒|
|删除消息|`XDEL orders 消息ID`|删除指定消息|
|裁剪长度|`XTRIM orders MAXLEN ~ 10000`|近似保留最新 10000 条|

自动生成的 ID 通常是：

```
毫秒时间戳-序号
```

同一毫秒可以有多条消息，通过后面的序号区分。

普通 `XREAD` 的消费进度由客户端维护：**下一次读取时，传入上次收到的最后一条消息 ID。** `$` 适合第一次只等待新消息；如果每次都使用 `$`，可能跳过两次请求之间产生的消息。[Stream 官方文档](https://redis.io/docs/latest/develop/data-types/streams/)

**三、消费组：多个消费者分工处理**

假设订单需要完成库存处理和短信通知，可以建立两个消费组：

```
orders
 ├── 库存组 stock-group
 │    ├── worker-1
 │    └── worker-2
 └── 通知组 notify-group
      └── worker-3
```

规则是：

- **不同组独立消费**：库存组、通知组都可以处理同一条订单消息。
- **同组内分工消费**：一条新消息通常分配给组内一个消费者，失败后可以被接管并再次处理。

下面是完整流程。

**1. 创建消费组**

```
XGROUP CREATE orders stock-group 0 MKSTREAM
```

含义：

- `orders`：Stream 的 key。
- `stock-group`：消费组名。
- `0`：从已有历史消息开始消费。
- `MKSTREAM`：Stream 不存在时自动创建。

如果只想消费建组之后的新消息，把 `0` 换成 `$`。同一个组只需创建一次。

**2. 消费者读取新消息**

```
XREADGROUP GROUP stock-group worker-1 COUNT 10 BLOCK 5000 STREAMS orders >
```

其中：

- `worker-1`：消费者名称。
- `COUNT 10`：最多读取 10 条。
- `BLOCK 5000`：没有消息时最多等待 5000 毫秒。
- `>`：读取**尚未分配给该组任何消费者的新消息**。

另一个消费者使用不同名字：

```
XREADGROUP GROUP stock-group worker-2 COUNT 10 BLOCK 5000 STREAMS orders >
```

两者共同分担这个组的消息。

**3. 处理成功后确认**

假设收到的消息 ID 是 `1790000000000-0`：

```
XACK orders stock-group 1790000000000-0
```

消息从该组的“待确认列表”中移除。

**`XACK` 只是确认处理成功，不会删除 Stream 中的原始消息。**[XACK 文档](https://redis.io/docs/latest/commands/xack/)

**4. 检查并接管未确认消息**

查看已投递但尚未确认的消息：

```
XPENDING orders stock-group
```

如果 `worker-1` 崩溃，其他消费者可以接管长时间未确认的消息：

```
XAUTOCLAIM orders stock-group worker-2 60000 0-0 COUNT 10
```

表示由 `worker-2` 接管空闲至少 60 秒的待确认消息，从 `0-0` 开始扫描，最多接管 10 条。接管后仍需处理业务并执行 `XACK`。`XAUTOCLAIM` 要求 Redis 6.2 及以上。

**未确认消息不会仅因为再次用 `>` 读取就自动重试**，应用需要主动处理待确认消息和接管流程。[消费恢复说明](https://redis.io/docs/latest/develop/use-cases/streaming/)

**四、Pub/Sub 与 Stream 对比**

|特性|Pub/Sub|Stream|
|---|---|---|
|消息是否保存|不保存|保存为 Redis 数据|
|离线后能否补读|不能|消息仍保留时可以|
|历史消息查询|不支持|支持|
|消费确认|不支持|消费组支持 `XACK`|
|失败恢复|无内置机制|支持待确认记录、消息接管|
|多消费者关系|广播|普通读取独立；消费组内分工|
|典型场景|实时广播、临时通知|任务处理、事件日志、异步业务|

使用 Stream 时还要注意：

- **可能重复处理**：业务成功后、`XACK` 前崩溃，消息会被再次处理，因此业务应保证幂等。
- **需要控制长度**：用 `MAXLEN` 或 `XTRIM` 管理内存，避免提前裁掉尚需处理的消息。
- **保存不等于绝不丢失**：重启或故障后的数据保障，还取决于 AOF、RDB、复制等配置。

### 7. 事务 ###
Redis 的事务可以把**多条命令先放入队列，再按顺序集中执行，执行期间不会插入其他客户端的命令**。

但要记住：**Redis 事务不支持回滚，某条命令执行失败，不会撤销其他已成功的命令。**[官方文档](https://redis.io/docs/latest/develop/using-commands/transactions/)

**一、事务相关命令**

|命令|作用|
|---|---|
|`MULTI`|开启事务，后续普通命令进入队列|
|`EXEC`|执行队列中的命令|
|`DISCARD`|取消事务，丢弃尚未执行的命令|
|`WATCH key [key ...]`|监视 key；提交前发生修改则放弃事务|
|`UNWATCH`|取消当前连接的所有监视|

**二、基本使用**

```
MULTI
SET name "张三"
INCR visits
GET name
EXEC
```

执行过程：

```
MULTI          → OK
SET name "张三" → QUEUED
INCR visits    → QUEUED
GET name       → QUEUED
EXEC           → 按顺序执行，返回每条命令的结果
```

注意：

- `QUEUED` 只是表示命令成功入队，**还没有执行**。
- `EXEC` 返回的结果顺序与命令入队顺序一致。
- `MULTI` 后的 `GET` 也会排队，不能立即获得结果并据此判断。

取消事务：

```
MULTI
SET name "李四"
DISCARD
```

由于没有执行 `EXEC`，这次修改不会生效。`DISCARD` 是**丢弃命令队列**，不是撤销已执行的操作。

**三、事务出错时会怎样？**

要区分两种情况。

**1. 入队时出错：整个事务不执行**

例如命令参数数量错误：

```
MULTI
SET a 1
SET b
EXEC
```

`SET b` 缺少 value，入队时报错，最终 `EXEC` 返回 `EXECABORT`，`SET a 1` 也不会执行。

**2. 执行时出错：其他命令仍然执行**

```
SET age "hello"

MULTI
SET name "张三"
INCR age
SET city "上海"
EXEC
```

结果：

|命令|执行结果|
|---|---|
|`SET name "张三"`|成功|
|`INCR age`|失败，`hello` 不是整数|
|`SET city "上海"`|成功|

**已经成功的修改不会回滚，错误后面的命令也会继续执行。**[错误处理说明](https://redis.io/docs/latest/manual/transactions/)

**四、WATCH：处理“先查询，再修改”的并发问题**

假设库存 `stock` 是 `10`，两个客户端同时读取后都写入 `9`，就会少扣一次库存。

`WATCH` 可以检测读取之后，数据是否被其他操作改过。

客户端 A：

```
WATCH stock
GET stock
# 返回 10
```

此时由**应用程序**判断库存是否大于 0，满足条件再提交：

```
MULTI
DECR stock
EXEC
```

有两种结果：

- **监视期间 stock 没有变化**：执行扣减。
- **监视期间 stock 被修改**：`EXEC` 返回空结果，整组命令都不执行，应用需要重新读取并重试。

例如：

```
客户端 A                         客户端 B
WATCH stock
GET stock → 10
                                 DECR stock → 9
MULTI
DECR stock
EXEC → 空结果，取消执行
```

注意：

- `WATCH` 必须放在 `MULTI` 前面。
- 它是**乐观锁**，不会阻止其他客户端修改数据。
- 冲突后 Redis 不会自动重试，需要应用处理。
- `EXEC`、`DISCARD` 会清除当前连接的监视；不继续事务时可执行 `UNWATCH`。
- `WATCH → GET → MULTI → EXEC` 必须使用同一个连接。

**五、事务、Pipeline、Lua 怎么选？**

| 方式                     | 主要作用               | 能否根据读取结果进行判断 |
| ---------------------- | ------------------ | ------------ |
| 单条命令，如 `INCR`          | 完成一个原子操作           | 由命令本身决定      |
| Pipeline               | 减少网络往返             | 本身不提供服务端条件判断 |
| `MULTI / EXEC`         | 多条命令连续执行，不被其他客户端插入 | 事务队列中不能交互判断  |
| `WATCH + MULTI / EXEC` | 根据读取值尝试更新，冲突则取消    | 应用判断，冲突后重试   |
| Lua 脚本                 | 在服务端完成读取、判断和修改     | 支持           |

例如，“**库存大于 0 才扣减**”通常可以用 Lua 一次完成；简单计数直接使用 `INCR`，无需额外开启事务。Lua 同样不会在运行出错时自动撤销此前的写入。

**Redis Cluster 中，一个事务访问的相关 key 通常需要位于同一个哈希槽，可以沿用之前说的相同 `{标签}`：**

```
MULTI
SET order:{1001}:status "paid"
SET order:{1001}:notify "pending"
EXEC
```

这里两个 key 都使用 `1001` 计算槽号，因此位于同一个槽。


--------------------------------------------------------------------------
Lua 脚本就是用 **Lua 语言写的一段程序**。Lua 是一种轻量、运行快、容易嵌入其他程序的脚本语言，常用于游戏、应用配置和服务器端逻辑。

结合你前面问的 Redis，Lua 脚本也常用来让 Redis **一次执行一组命令**。Redis 执行脚本时，脚本中的命令会作为一个整体运行，中间不会被其他客户端的命令插进来。

例如，先检查库存，再扣减库存：

```
local stock = tonumber(redis.call("GET", KEYS[1]))

if stock and stock > 0 then
    redis.call("DECR", KEYS[1])
    return 1
else
    return 0
end
```

这段脚本的意思是：

1. 读取库存；
2. 如果库存大于 0，就减 1 并返回 `1`；
3. 否则不扣减，返回 `0`。
-------------------------------------------------------------------------

### 8. 持久化 ###
Redis 的数据主要保存在内存中，**持久化就是把数据写到磁盘，让 Redis 重启后能够恢复数据。**

主要有两种方式：

- **RDB：保存某一时刻的数据快照。**
- **AOF：记录数据的写入操作。**

也可以同时启用。[官方文档](https://redis.io/docs/latest/operate/oss_and_stack/management/persistence/)

**一、RDB：定期保存快照**

可以把 RDB 理解成给数据库“拍照”。

```
10:00 保存快照：count = 10
10:01 修改数据：count = 20
10:02 突然宕机
重启恢复快照：count = 10
```

**最后一次成功快照之后的修改可能丢失。**

手动触发：

|命令|说明|
|---|---|
|`SAVE`|主进程直接生成快照，期间阻塞其他命令|
|`BGSAVE`|创建子进程，在后台生成快照，通常使用这个|

自动触发配置示例，写在 `redis.conf` 中：

```
save 900 1
save 300 10
save 60 10000

dbfilename dump.rdb
dir /data
```

这些规则满足任意一条即可触发，例如：

- `save 900 1`：900 秒内至少发生 1 次数据修改。
- `save 300 10`：300 秒内至少发生 10 次数据修改。

注意：`BGSAVE` 并非完全没有性能影响。创建子进程时可能短暂阻塞，后台保存期间也会消耗磁盘和额外内存。

**二、AOF：记录写操作**

可以把 AOF 理解成记录数据库变化的“操作日志”。

```
SET count 10
INCR count
SET name "张三"
```

重启后，Redis 加载 AOF 中记录的数据和操作，恢复数据库状态。

启用配置：

```
appendonly yes
appendfsync everysec
```

**AOF 的关键是：多久把日志同步到磁盘？**

|配置|同步策略|性能与数据风险|
|---|---|---|
|`appendfsync always`|每次写入都要求同步磁盘|开销最大，数据保护最强|
|`appendfsync everysec`|通常每秒同步一次|性能和安全性的折中|
|`appendfsync no`|由操作系统决定何时同步|丢失窗口更不确定|

`everysec` 在故障时通常可能丢失约 1 秒的写入，**不是所有异常条件下都严格保证最多 1 秒**。

这里要区分：

```
写入操作系统缓存 ≠ 已经同步到磁盘
```

`appendfsync` 控制的是磁盘同步策略。

**三、AOF 重写：压缩冗余操作**

如果一直记录写操作，日志会越来越大。例如：

```
SET count 1
SET count 2
SET count 3
```

恢复当前状态只需要：

```
SET count 3
```

**AOF 重写会根据当前数据生成更精简的恢复文件，不是简单地合并旧日志。**

手动触发：

```
BGREWRITEAOF
```

自动触发配置示例：

```
auto-aof-rewrite-percentage 100
auto-aof-rewrite-min-size 64mb
```

表示达到最小大小，并且相对上次重写后的基准大小增长约 100% 时，可以触发重写。

Redis 7.0 起，AOF 使用**多文件结构**：

```
基础文件 + 增量文件 + manifest 清单
```

备份时需要保持这一组文件的一致性，不能只复制其中一个文件。[AOF 文件结构说明](https://redis.io/docs/latest/management/persistence/)

**四、RDB 和 AOF 的区别**

|对比|RDB|AOF|
|---|---|---|
|保存内容|某一时刻的数据快照|恢复数据所需的写操作等内容|
|数据丢失窗口|最后一次快照之后|取决于同步策略|
|文件大小|通常较紧凑|通常更大，重写后会缩小|
|恢复速度|通常较快|取决于文件格式和需要重放的操作量|
|主要开销|生成快照时的资源消耗|持续写日志、同步和重写|
|典型用途|定期备份、恢复|减小故障时的数据丢失窗口|

**五、同时开启与混合持久化**

这两个概念需要区分。

**同时开启 RDB 和 AOF：**

```
save 900 1
save 300 10
save 60 10000

appendonly yes
appendfsync everysec
```

Redis 既生成独立 RDB 快照，也维护 AOF。两者都启用时，正常启动恢复会优先使用 AOF，因为其通常包含更新的数据。

**混合持久化：**

```
aof-use-rdb-preamble yes
```

AOF 重写生成的基础部分采用 RDB 格式，再配合后续增量 AOF：

```
RDB 格式的基础数据 + 后续写操作
```

这能兼顾基础数据加载效率和增量记录。**它不等于把独立的 `dump.rdb` 和 AOF 简单拼起来。**

**六、常用检查命令**

```
INFO persistence
```

可以查看：

- 最近一次 RDB 保存是否成功。
- 是否正在生成 RDB 或重写 AOF。
- AOF 写入状态是否正常。

```
LASTSAVE
```

返回最近一次成功保存 RDB 的 Unix 时间戳。

实际选择时，纯缓存且可以重建的数据可以关闭持久化；需要恢复数据时，根据允许丢失的数据量选择 RDB、AOF 或组合使用。**持久化负责落盘，主从复制负责数据副本，两者都不能替代独立备份——误删除也可能同步到副本并写入持久化文件。**