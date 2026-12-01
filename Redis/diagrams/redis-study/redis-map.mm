<?xml version='1.0' encoding='utf-8'?>
<map version="1.0.1">
  <node TEXT="Redis 学习地图" ID="r">
    <richcontent TYPE="NOTE">
      <html>
        <body>
          <p>从数据结构到银行应用：按主题建立概念、命令、边界与实验之间的联系。基于目录内 19 份 Markdown 笔记整理，重复内容合并，原文保留。</p>
          <p>原文：Redis.md</p>
          <p>自测：先选数据模型，再想并发、数据丢失、故障恢复与业务一致性。</p>
        </body>
      </html>
    </richcontent>
    <node TEXT="01 数据模型与命令" ID="r-1" POSITION="left">
      <richcontent TYPE="NOTE">
        <html>
          <body>
            <p>先回答“数据长什么样、用什么命令操作”。</p>
            <p>原文：1. 字符串（String）.md；2. 列表List.md；3. 集合Set.md；4. 有序集合SortedSet.md；5. 哈希Hash.md；Redis.md</p>
          </body>
        </html>
      </richcontent>
      <node TEXT="String · 字节与计数" ID="r-1-1" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>一个 key 对应一段字节序列，可保存文本、数字和序列化 JSON。</p>
              <p>原文：1. 字符串（String）.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="读写与条件设置" ID="r-1-1-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>NX：不存在才写；XX：存在才写。MGET 按请求顺序返回。</p>
                <p>SET k v EX 60</p>
                <p>SET k v NX PX 3000</p>
                <p>SET k v XX</p>
                <p>GET k</p>
                <p>MSET k1 v1 k2 v2</p>
                <p>MGET k1 k2</p>
                <p>原文：1. 字符串（String）.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="计数与字符串处理" ID="r-1-1-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>单条 INCR 原子；GET 后在 Java 中加一再 SET 不是原子操作。数字格式错误会报错。</p>
                <p>INCR count</p>
                <p>INCRBY count 10</p>
                <p>DECR count</p>
                <p>DECRBY count 10</p>
                <p>INCRBYFLOAT value 0.5</p>
                <p>APPEND k text</p>
                <p>STRLEN k</p>
                <p>GETRANGE k 0 2</p>
                <p>SETRANGE k 0 abc</p>
                <p>原文：1. 字符串（String）.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="读取并改变状态" ID="r-1-1-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>GETDEL 会删除，GETEX 会改变过期时间，都属于需要访问主节点的操作。</p>
                <p>GETDEL k</p>
                <p>GETEX k EX 60</p>
                <p>原文：1. 字符串（String）.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="中文与二进制安全" ID="r-1-1-4" FOLDED="true">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>客户端统一 UTF-8 编解码；Redis 保存字节，不需要配置中文字符集。STRLEN、GETRANGE、SETRANGE 按字节处理，截断汉字可能产生乱码。</p>
                <p>SET greeting "你好"</p>
                <p>STRLEN greeting</p>
                <p>redis-cli --raw GET greeting</p>
                <p>原文：1. 字符串（String）.md</p>
              </body>
            </html>
          </richcontent>
          <node TEXT="字节数不等于字符数" ID="r-1-1-4-1">
            <richcontent TYPE="NOTE">
              <html>
                <body>
                  <p>UTF-8 下“你好”为 6 字节；部分扩展汉字为 4 字节，不能一律把每个汉字算作 3 字节。</p>
                  <p>原文：1. 字符串（String）.md</p>
                </body>
              </html>
            </richcontent>
          </node>
        </node>
      </node>
      <node TEXT="List · 队列与栈" ID="r-1-2" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>有序、可重复；顺序由左右端插入位置决定。</p>
              <p>原文：2. 列表List.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="两端插入与弹出" ID="r-1-2-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>LPUSH k a b c 最终为 c b a；RPUSH 最终为 a b c。</p>
                <p>LPUSH tasks a b c</p>
                <p>RPUSH tasks a b c</p>
                <p>LPOP tasks</p>
                <p>RPOP tasks</p>
                <p>BLPOP tasks 10</p>
                <p>BRPOP tasks 10</p>
                <p>原文：2. 列表List.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="范围、索引与裁剪" ID="r-1-2-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>下标从 0 开始；-1 表示最后一个；LRANGE 包含结束下标。LREM 的 count：正数从左删、负数从右删、0 删除全部匹配项。</p>
                <p>LRANGE tasks 0 9</p>
                <p>LLEN tasks</p>
                <p>LINDEX tasks 0</p>
                <p>LSET tasks 0 new</p>
                <p>LPOS tasks a</p>
                <p>LINSERT tasks BEFORE b x</p>
                <p>LREM tasks 2 a</p>
                <p>LTRIM tasks 0 99</p>
                <p>原文：2. 列表List.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="FIFO / LIFO / 最近记录" ID="r-1-2-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>队列：RPUSH + LPOP；栈：LPUSH + LPOP；最近记录：LPUSH + LTRIM。需要整体原子性时使用事务或 Lua。</p>
                <p>原文：2. 列表List.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="任务可靠性边界" ID="r-1-2-4">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>弹出后崩溃可能丢任务。LMOVE 可原子移到处理中列表，但确认、超时重试仍需设计；更完整的消费流程可用 Stream。</p>
                <p>LMOVE source processing RIGHT LEFT</p>
                <p>原文：2. 列表List.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Set · 去重与集合运算" ID="r-1-3" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>无序、成员唯一，按字节区分元素；适合标签、去重和共同好友。</p>
              <p>原文：3. 集合Set.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="增删、判断与随机抽取" ID="r-1-3-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>SADD 返回新增成员数；SRANDMEMBER 不删除，SPOP 会删除。随机读取的负 count 允许返回重复成员。</p>
                <p>SADD users u1 u2</p>
                <p>SREM users u1</p>
                <p>SISMEMBER users u1</p>
                <p>SMISMEMBER users u1 u2</p>
                <p>SCARD users</p>
                <p>SMEMBERS users</p>
                <p>SRANDMEMBER users 3</p>
                <p>SPOP users 3</p>
                <p>SMOVE source target u1</p>
                <p>原文：3. 集合Set.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="交集 / 并集 / 差集" ID="r-1-3-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>SDIFF 有方向：第一个集合减去其余集合。带 STORE 的命令覆盖目标 key；Cluster 中输入和目标 key 需满足同槽约束。</p>
                <p>SINTER a b</p>
                <p>SUNION a b</p>
                <p>SDIFF a b</p>
                <p>SINTERSTORE common a b</p>
                <p>SUNIONSTORE all a b</p>
                <p>SDIFFSTORE only_a a b</p>
                <p>原文：3. 集合Set.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="大集合分批读取" ID="r-1-3-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>不要依赖返回顺序；大集合使用 SSCAN，完整游标规则见“通用规则与扫描”。</p>
                <p>SSCAN users 0 COUNT 100</p>
                <p>原文：3. 集合Set.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Sorted Set · 分数排序" ID="r-1-4" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>member 唯一，score 可重复；默认按 score 升序，相同分数按成员字节字典序。</p>
              <p>原文：4. 有序集合SortedSet.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="分数与排名" ID="r-1-4-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>再次 ZADD 同一成员是更新分数。排名从 0 开始，用户界面展示名次通常需要加一。</p>
                <p>ZADD ranking 100 u1 200 u2</p>
                <p>ZSCORE ranking u1</p>
                <p>ZINCRBY ranking 50 u1</p>
                <p>ZRANK ranking u1</p>
                <p>ZREVRANK ranking u1</p>
                <p>ZCARD ranking</p>
                <p>ZREM ranking u1</p>
                <p>原文：4. 有序集合SortedSet.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="按排名 / 分数查询" ID="r-1-4-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>索引范围含两端；分数边界加 ( 表示不含。REV + BYSCORE 时先写高边界。这里的统一 ZRANGE 语法要求 Redis 6.2+。</p>
                <p>ZRANGE ranking 0 9 REV WITHSCORES</p>
                <p>ZRANGE ranking "(100" 200 BYSCORE</p>
                <p>ZRANGE ranking 200 100 BYSCORE REV WITHSCORES</p>
                <p>ZCOUNT ranking 100 200</p>
                <p>原文：4. 有序集合SortedSet.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="弹出与删除范围" ID="r-1-4-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>按排名或分数裁剪；延时任务通常用执行时间戳作为 score，查询与领取不能随意拆开。</p>
                <p>ZPOPMIN ranking</p>
                <p>ZPOPMAX ranking</p>
                <p>ZREMRANGEBYRANK ranking 0 9</p>
                <p>ZREMRANGEBYSCORE ranking 0 100</p>
                <p>原文：4. 有序集合SortedSet.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="边界与选型" ID="r-1-4-4">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>适合排行、热度、时间索引和优先级；不按同分加入时间排序。score 为双精度浮点数，不宜直接承担精确小数金额运算。</p>
                <p>原文：4. 有序集合SortedSet.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Hash · 扁平对象" ID="r-1-5" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>一个 key 对应多个 field/value；字段唯一、无固定顺序，原生不能直接嵌套其他 Redis 结构。</p>
              <p>原文：5. 哈希Hash.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="字段读写与统计" ID="r-1-5-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>HSET 返回新增字段数，返回 0 也可能更新成功。JSON String 适合整体存取；Hash 适合独立字段更新。</p>
                <p>HSET user:1001 name 张三 age 25</p>
                <p>HGET user:1001 name</p>
                <p>HMGET user:1001 name age</p>
                <p>HGETALL user:1001</p>
                <p>HDEL user:1001 city</p>
                <p>HEXISTS user:1001 name</p>
                <p>HLEN user:1001</p>
                <p>HKEYS user:1001</p>
                <p>HVALS user:1001</p>
                <p>原文：5. 哈希Hash.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="条件设置与数值字段" ID="r-1-5-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>单条字段自增原子；HSTRLEN 返回字段值字节长度。</p>
                <p>HSETNX user:1001 name 李四</p>
                <p>HINCRBY user:1001 age 1</p>
                <p>HINCRBYFLOAT product:1 weight 0.5</p>
                <p>HSTRLEN user:1001 name</p>
                <p>原文：5. 哈希Hash.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="字段过期的版本边界" ID="r-1-5-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>EXPIRE 作用于整个 key；Redis 7.4+ 支持 HEXPIRE。HSET 覆盖字段会清除该字段自身的过期时间，但不刷新整个 key 的 TTL。</p>
                <p>EXPIRE user:1001 3600</p>
                <p>HEXPIRE user:1001 60 FIELDS 1 code</p>
                <p>原文：5. 哈希Hash.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="通用规则与扫描" ID="r-1-6" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>把字节、元素、字段、游标和过期时间区分开。</p>
              <p>原文：1. 字符串（String）.md；2. 列表List.md；3. 集合Set.md；5. 哈希Hash.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="key 生命周期" ID="r-1-6-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>SET 覆盖默认清除 TTL，可用 KEEPTTL 保留。List、Set、Hash 删除最后一个元素或字段后，key 自动删除。</p>
                <p>EXISTS key</p>
                <p>EXPIRE key 60</p>
                <p>TTL key</p>
                <p>DEL key</p>
                <p>SET key value KEEPTTL</p>
                <p>原文：1. 字符串（String）.md；2. 列表List.md；3. 集合Set.md；5. 哈希Hash.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="HSCAN / SSCAN 游标" ID="r-1-6-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>首次传 0；把返回的游标原样用于下一次；返回 0 才结束。游标不是页码或下标。COUNT 是工作量提示，可返回空批次，也可能重复。扫描不是数据快照。</p>
                <p>HSCAN user:1001 0 COUNT 100</p>
                <p>HSCAN user:1001 &lt;返回游标&gt; COUNT 100</p>
                <p>原文：1. 字符串（String）.md；2. 列表List.md；3. 集合Set.md；5. 哈希Hash.md</p>
                <p>自测：一批没有返回字段，但游标不是 0，能结束吗？为什么不能自己把游标加 100？</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="长度与成本" ID="r-1-6-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>STRLEN/HSTRLEN 按字节；LLEN/SCARD/ZCARD/HLEN 按元素或字段。两端操作、成员查找、范围读取的成本不同，大集合避免一次全量返回。</p>
                <p>原文：1. 字符串（String）.md；2. 列表List.md；3. 集合Set.md；5. 哈希Hash.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
    </node>
    <node TEXT="02 消息与原子执行" ID="r-2" POSITION="left">
      <richcontent TYPE="NOTE">
        <html>
          <body>
            <p>区分广播、可靠消费、命令批量与原子执行。</p>
            <p>原文：6. 订阅发布与Stream.md；7. 事务.md</p>
          </body>
        </html>
      </richcontent>
      <node TEXT="Pub/Sub · 在线广播" ID="r-2-1" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>频道不是数据 key；只向当前订阅者广播，消息不保存，无确认与重试。</p>
              <p>原文：6. 订阅发布与Stream.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="频道与模式订阅" ID="r-2-1-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>先订阅，再发布；PUBLISH 返回接收客户端数量，不代表业务成功。</p>
                <p>SUBSCRIBE news</p>
                <p>PUBLISH news "hello"</p>
                <p>UNSUBSCRIBE news</p>
                <p>PSUBSCRIBE news:*</p>
                <p>PUNSUBSCRIBE news:*</p>
                <p>原文：6. 订阅发布与Stream.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="适用边界" ID="r-2-1-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>适合临时通知、刷新提示。离线错过不能补读；缓存失效通知还需要 TTL、版本校验等兜底。</p>
                <p>原文：6. 订阅发布与Stream.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Stream · 可保留的消息日志" ID="r-2-2" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>消息 ID 对应一组 field/value；自动 ID 通常为“毫秒时间戳-序号”。</p>
              <p>原文：6. 订阅发布与Stream.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="追加、历史与裁剪" ID="r-2-2-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>消息保留仍取决于裁剪、删除和持久化配置，不能无限增长。</p>
                <p>XADD orders * orderId 1001 amount 99</p>
                <p>XLEN orders</p>
                <p>XRANGE orders - + COUNT 10</p>
                <p>XREVRANGE orders + - COUNT 10</p>
                <p>XDEL orders &lt;id&gt;</p>
                <p>XTRIM orders MAXLEN ~ 10000</p>
                <p>原文：6. 订阅发布与Stream.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="普通读取与进度" ID="r-2-2-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>XREAD 传入上次收到的最后 ID。$ 适合首次只等新消息，每次用 $ 可能跳过请求间产生的数据。BLOCK 单位是毫秒。</p>
                <p>XREAD COUNT 10 STREAMS orders 0-0</p>
                <p>XREAD BLOCK 5000 STREAMS orders $</p>
                <p>原文：6. 订阅发布与Stream.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="消费组与分工" ID="r-2-2-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>不同组独立消费；同组消费者分工。建组用 0 可读历史，$ 从建组时末尾开始。&gt; 读取未分配给该组的新消息。</p>
                <p>XGROUP CREATE orders stock-group 0 MKSTREAM</p>
                <p>XREADGROUP GROUP stock-group worker-1 COUNT 10 BLOCK 5000 STREAMS orders &gt;</p>
                <p>原文：6. 订阅发布与Stream.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="确认、接管与幂等" ID="r-2-2-4" FOLDED="true">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>处理成功再 XACK；ACK 只移除组内待确认记录，不删除原消息。未确认消息不会仅凭再次读取 &gt; 自动重试，需要恢复流程。</p>
                <p>XACK orders stock-group &lt;id&gt;</p>
                <p>XPENDING orders stock-group</p>
                <p>XAUTOCLAIM orders stock-group worker-2 60000 0-0 COUNT 10</p>
                <p>原文：6. 订阅发布与Stream.md</p>
              </body>
            </html>
          </richcontent>
          <node TEXT="崩溃窗口" ID="r-2-2-4-1">
            <richcontent TYPE="NOTE">
              <html>
                <body>
                  <p>业务成功、ACK 前崩溃可能重复处理；需要业务幂等。XAUTOCLAIM 要求 Redis 6.2+；超时接管阈值需覆盖正常处理时间。</p>
                  <p>原文：6. 订阅发布与Stream.md</p>
                </body>
              </html>
            </richcontent>
          </node>
        </node>
      </node>
      <node TEXT="MULTI / EXEC · 命令队列" ID="r-2-3" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>执行队列期间不会插入其他客户端命令；不提供出错回滚。</p>
              <p>原文：7. 事务.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="开始、提交与取消" ID="r-2-3-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>QUEUED 仅表示入队；GET 也会排队，不能立即取结果做分支。DISCARD 丢弃未执行队列，不是撤销操作。</p>
                <p>MULTI</p>
                <p>SET name 张三</p>
                <p>INCR visits</p>
                <p>EXEC</p>
                <p>DISCARD</p>
                <p>原文：7. 事务.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="两种错误" ID="r-2-3-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>入队阶段命令或参数错误会使 EXEC 放弃整组；执行时某条命令报错，其他命令仍可成功，不回滚。</p>
                <p>原文：7. 事务.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="WATCH · 乐观并发控制" ID="r-2-4" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>先监视、再读取和判断、最后尝试提交。监视不阻止别人写入。</p>
              <p>原文：7. 事务.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="CAS 流程" ID="r-2-4-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>WATCH → GET → 应用判断 → MULTI → 修改 → EXEC。监视值变化会使 EXEC 返回空结果，应用重新读并重试。全程使用同一连接。</p>
                <p>WATCH stock</p>
                <p>GET stock</p>
                <p>MULTI</p>
                <p>DECR stock</p>
                <p>EXEC</p>
                <p>UNWATCH</p>
                <p>原文：7. 事务.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="结束与清理" ID="r-2-4-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>EXEC、DISCARD 会清除监视；放弃操作可用 UNWATCH，避免连接池中的状态污染。</p>
                <p>原文：7. 事务.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="单命令 / Pipeline / Lua 选型" ID="r-2-5" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>先找单条原子命令，无法表达条件逻辑时再考虑事务或 Lua。</p>
              <p>原文：7. 事务.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="Pipeline 减少往返" ID="r-2-5-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>批量发送以减少网络开销，本身不保证整组执行期间不被插入其他命令。</p>
                <p>原文：7. 事务.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="Lua 服务端判断并修改" ID="r-2-5-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>可将检查库存、扣减，或校验持有者、删除锁放在同次原子执行中；脚本出错也不会自动撤销此前写入。</p>
                <p>原文：7. 事务.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="跨 key 与跨系统边界" ID="r-2-5-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>Cluster 中相关 key 需满足同槽要求。Redis 事务或 Lua 不会让 MySQL 和 Redis 一起提交。</p>
                <p>原文：7. 事务.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
    </node>
    <node TEXT="03 持久化与恢复" ID="r-3" POSITION="left">
      <richcontent TYPE="NOTE">
        <html>
          <body>
            <p>回答“进程重启后，怎样从磁盘恢复数据”。</p>
            <p>原文：8. 持久化.md</p>
          </body>
        </html>
      </richcontent>
      <node TEXT="RDB · 时点快照" ID="r-3-1" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>保存某一时刻的数据状态；最后一次成功快照之后的修改可能丢失。</p>
              <p>原文：8. 持久化.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="触发与配置" ID="r-3-1-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>SAVE 阻塞命令处理；BGSAVE 后台生成但 fork、写时复制、磁盘仍有开销。多个 save 规则满足任意一条即可触发。</p>
                <p>SAVE</p>
                <p>BGSAVE</p>
                <p>save 900 1</p>
                <p>save 300 10</p>
                <p>save 60 10000</p>
                <p>dbfilename dump.rdb</p>
                <p>dir /data</p>
                <p>原文：8. 持久化.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="适用与成本" ID="r-3-1-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>文件通常紧凑、加载较快，便于时点备份；需评估生成频率、内存余量和可接受丢失窗口。</p>
                <p>原文：8. 持久化.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="AOF · 写入日志" ID="r-3-2" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>记录恢复状态所需的写操作；操作系统缓存与落盘不是一回事。</p>
              <p>原文：8. 持久化.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="磁盘同步策略" ID="r-3-2-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>always：同步频繁、开销高；everysec：通常每秒 fsync，故障可能丢约 1 秒写入，但不是所有异常下的绝对上限；no：由 OS 决定。</p>
                <p>appendonly yes</p>
                <p>appendfsync everysec</p>
                <p>原文：8. 持久化.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="重写与多文件" ID="r-3-2-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>根据当前数据生成精简基础文件，不是永久保留全部历史。Redis 7+ 使用基础文件、增量文件和 manifest。</p>
                <p>BGREWRITEAOF</p>
                <p>auto-aof-rewrite-percentage 100</p>
                <p>auto-aof-rewrite-min-size 64mb</p>
                <p>原文：8. 持久化.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="组合开启与混合持久化" ID="r-3-3" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>同时开启 RDB/AOF，与 AOF 内使用 RDB 格式基础数据是两个概念。</p>
              <p>原文：8. 持久化.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="独立 RDB + AOF" ID="r-3-3-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>正常重启通常使用 AOF 恢复，不是先载入独立 dump.rdb 再从头重放完整 AOF。</p>
                <p>原文：8. 持久化.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="混合 AOF 恢复边界" ID="r-3-3-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>开启 RDB preamble 后，基础部分采用 RDB 格式，再接后续增量。7+ 的 manifest 管理配套文件与顺序；不用人工按时间戳找起点。</p>
                <p>aof-use-rdb-preamble yes</p>
                <p>原文：8. 持久化.md</p>
                <p>自测：为什么载入 AOF 不会把 RDB 中已有的 INCR 再重复计算一次？</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="备份与恢复验证" ID="r-3-4" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>持久化落盘、主从复制、自动切换和独立备份分别解决不同问题。</p>
              <p>原文：8. 持久化.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="状态检查" ID="r-3-4-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>检查最近保存状态、AOF 写入和重写是否成功；定期演练隔离恢复，而不是只看开关已启用。</p>
                <p>INFO persistence</p>
                <p>LASTSAVE</p>
                <p>原文：8. 持久化.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="备份完整性" ID="r-3-4-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>7+ AOF 备份必须保持清单、基础文件和增量文件一致。误删可能复制并落盘，因此副本与持久化都不能代替独立历史备份。</p>
                <p>原文：8. 持久化.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
    </node>
    <node TEXT="04 复制、高可用与分片" ID="r-4" POSITION="left">
      <richcontent TYPE="NOTE">
        <html>
          <body>
            <p>复制增加副本；Sentinel 自动切换；Cluster 进一步分散数据。</p>
            <p>原文：9. 主从复制.md；10. 主从安装.md；11. 哨兵模式.md；3. 集合Set.md</p>
          </body>
        </html>
      </richcontent>
      <node TEXT="主从复制 · 相同数据副本" ID="r-4-1" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>主节点处理写入，从节点默认只读；主从本身不自动组织故障切换。</p>
              <p>原文：9. 主从复制.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="全量与部分同步" ID="r-4-1-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>首次通常通过 RDB 快照与后续写流同步；断线后 PSYNC 利用复制 ID、offset 和 backlog 补齐，历史不匹配或缺失被覆盖则全量。</p>
                <p>原文：9. 主从复制.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="配置与状态" ID="r-4-1-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>从节点旧数据可能被覆盖。复制使用快照不代表必须开启定期 RDB；也支持无盘复制。</p>
                <p>REPLICAOF 192.168.1.10 6379</p>
                <p>replica-read-only yes</p>
                <p>masterauth &lt;secret&gt;</p>
                <p>masteruser &lt;user&gt;</p>
                <p>INFO replication</p>
                <p>ROLE</p>
                <p>REPLICAOF NO ONE</p>
                <p>原文：9. 主从复制.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="异步、延迟与 WAIT" ID="r-4-1-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>写成功不代表从节点已追上；故障切换可丢最近写入。同一连接 WAIT 等复制确认，超时不回滚，不等于 fsync 或强一致。</p>
                <p>SET order:1001 paid</p>
                <p>WAIT 1 1000</p>
                <p>原文：9. 主从复制.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="backlog 估算" ID="r-4-1-4">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>按峰值复制字节速率 × 希望覆盖的断线时间 × 余量估算，再用压测验证。更大缓冲区减少部分全量同步，但占用内存。</p>
                <p>repl-backlog-size 64mb</p>
                <p>原文：9. 主从复制.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="读写分离 · 请求路由" ID="r-4-2" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>主从只同步数据，不会自动把请求路由到合适节点。</p>
              <p>原文：9. 主从复制.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="三种实现" ID="r-4-2-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>应用显式主从连接、支持读策略的客户端、或具备读写分离能力的代理。</p>
                <p>原文：9. 主从复制.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="按一致性选读取节点" ID="r-4-2-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>允许延迟的查询可读从节点；写后立即读、关键判断优先访问当前主节点。事务使用同一主连接；GETDEL/GETEX 有写副作用。</p>
                <p>原文：9. 主从复制.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Sentinel · 自动切换" ID="r-4-3" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>哨兵监控、通知、组织切换并提供主节点地址发现；不是业务代理，不存业务数据。</p>
              <p>原文：11. 哨兵模式.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="判定与授权" ID="r-4-3-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>SDOWN：一个哨兵认为下线；ODOWN：达到 quorum。真正切换还需多数哨兵授权，quorum 与多数票不是同一条件。</p>
                <p>原文：11. 哨兵模式.md</p>
                <p>自测：5 个哨兵、quorum=2，只有 2 个能互通时能完成自动切换吗？</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="切换流程" ID="r-4-3-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>检测故障 → 选出执行切换的哨兵 → 提升合适副本 → 其他副本改复制新主 → 客户端重连；旧主恢复后通常降为从。</p>
                <p>原文：11. 哨兵模式.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="配置与检查" ID="r-4-3-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>通常至少 3 个哨兵跨故障域；故障判定阈值不是切换耗时保证。客户端必须支持发现和重连。</p>
                <p>sentinel monitor mymaster 192.168.1.10 6379 2</p>
                <p>sentinel down-after-milliseconds mymaster 5000</p>
                <p>sentinel failover-timeout mymaster 60000</p>
                <p>sentinel parallel-syncs mymaster 1</p>
                <p>SENTINEL get-master-addr-by-name mymaster</p>
                <p>SENTINEL ckquorum mymaster</p>
                <p>原文：11. 哨兵模式.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Cluster · 不同数据分片" ID="r-4-4" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>按 key 分片；不同主节点保存不同数据，每片再配自己的从节点。单个 key 不会自动拆散。</p>
              <p>原文：11. 哨兵模式.md；3. 集合Set.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="key → 槽 → 主节点" ID="r-4-4-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>固定 16384 个槽，通常 CRC16(key) % 16384。一个主节点负责多个槽；增加从节点不增加有效数据容量。</p>
                <p>原文：11. 哨兵模式.md；3. 集合Set.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="同槽与 hash tag" ID="r-4-4-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>相同非空 {标签} 用于计算同一槽。多 key 运算与事务受同槽约束；同节点不等于同槽，全部使用一个标签会集中负载。</p>
                <p>friends:{team1}:alice</p>
                <p>friends:{team1}:bob</p>
                <p>原文：11. 哨兵模式.md；3. 集合Set.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="客户端与扩容" ID="r-4-4-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>客户端维护槽映射，处理 MOVED；迁移时可能出现 ASK。新增主节点后还需分配或迁移槽，槽总数不变。</p>
                <p>redis-cli -c -h &lt;host&gt; -p 6379</p>
                <p>原文：11. 哨兵模式.md；3. 集合Set.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="分片内故障切换" ID="r-4-4-4">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>B 主节点故障，由 B 的副本接管原槽，不是把数据临时拆给其他分片。切换要求合适副本、多数派等条件，默认全槽覆盖要求下缺片可能影响全局。</p>
                <p>原文：11. 哨兵模式.md；3. 集合Set.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="本地多实例实验" ID="r-4-5" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>同一 WSL 可模拟多进程，但不是跨机器高可用。</p>
              <p>原文：10. 主从安装.md；11. 哨兵模式.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="实例隔离" ID="r-4-5-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>主 6379、从 6380；端口、dir、pidfile、logfile 分开，避免持久化文件冲突。手工进程与系统服务要避免重复占用端口。</p>
                <p>原文：10. 主从安装.md；11. 哨兵模式.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="启动与停止" ID="r-4-5-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>redis-sentinel 不存在时可用 redis-server 加 --sentinel；Sentinel 配置文件需要可写。</p>
                <p>redis-server /etc/redis/redis-6380.conf</p>
                <p>redis-server /etc/redis/sentinel.conf --sentinel</p>
                <p>redis-cli -p 26379 PING</p>
                <p>redis-cli -p 6379 SHUTDOWN</p>
                <p>sudo systemctl stop redis-server</p>
                <p>原文：10. 主从安装.md；11. 哨兵模式.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
    </node>
    <node TEXT="05 Java 客户端与分布式锁" ID="r-5" POSITION="right">
      <richcontent TYPE="NOTE">
        <html>
          <body>
            <p>区分本地互斥、共享锁状态、数据库事务和最终业务规则。</p>
            <p>原文：13. 支持哨兵模式的Java客户端.md；15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
          </body>
        </html>
      </richcontent>
      <node TEXT="客户端与 Spring 集成" ID="r-5-1" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>支持 Sentinel 是客户端能力，不是 JDK 原生功能。</p>
              <p>原文：13. 支持哨兵模式的Java客户端.md；15. Redisson 分布式锁.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="Lettuce / Jedis / Redisson" ID="r-5-1-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>Lettuce 支持同步、异步、响应式；Jedis 可用 JedisSentinelPool；Redisson 提供锁等高级对象。具体版本需要匹配 JDK、Spring Boot、Spring Data。</p>
                <p>原文：13. 支持哨兵模式的Java客户端.md；15. Redisson 分布式锁.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="配置与生命周期" ID="r-5-1-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>Spring Boot 3.x 教学配置使用 spring.data.redis.sentinel.master/nodes；填写哨兵端口，业务直连 Redis。RedissonClient 作为共享单例，不要每次请求新建。</p>
                <p>原文：13. 支持哨兵模式的Java客户端.md；15. Redisson 分布式锁.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="锁的原理与所有权" ID="r-5-2" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>synchronized 只协调一个 JVM；多个实例竞争 Redis 中同名锁。锁是约定，无法阻止绕过锁直接修改数据的程序。</p>
              <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="原子获取" ID="r-5-2-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>同资源同锁名，不同资源细粒度区分。NX 与 TTL 一次设置；随机的是持有者 token，而不是每次请求的锁名。</p>
                <p>SET lock:stock:1001 &lt;unique-token&gt; NX PX 30000</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="安全释放" ID="r-5-2-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>直接 DEL 会误删新持有者的锁；GET 再 DEL 有竞争窗口。使用原子比较 token 后删除；手写 String 锁脚本不能用于删除 Redisson RLock。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="RLock 持有者与可重入" ID="r-5-2-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>getLock 仅取得操作对象，lock/tryLock 才获取。通常绑定客户端与线程，获取几次对应释放几次，不可随意跨线程解锁。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="等待、租期与看门狗" ID="r-5-3" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>waitTime 限制竞争等待；leaseTime 限制获取后的固定有效期。</p>
              <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="API 对比" ID="r-5-3-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>不指定固定租期可使用看门狗；显式指定正数租期使用固定到期时间。具体参数与默认值以项目版本为准。</p>
                <p>lock.lock()</p>
                <p>lock.tryLock()</p>
                <p>lock.tryLock(2, TimeUnit.SECONDS)</p>
                <p>lock.tryLock(2, 30, TimeUnit.SECONDS)</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="看门狗边界" ID="r-5-3-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>笔记中默认超时 30 秒，可由 lockWatchdogTimeout 设置。客户端崩溃后续期停止，但 JVM 停顿、网络故障仍可能导致续期失败。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="到期不停止业务" ID="r-5-3-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>租期结束不会中断 Java 线程；旧持有者可能恢复执行。看门狗也不是数据库或远程调用的超时控制。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="锁包住事务提交" ID="r-5-4" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>获取锁 → 事务开始 → 条件更新 → 提交/回滚完成 → finally 解锁。</p>
              <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="Spring 代理边界" ID="r-5-4-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>同一 @Transactional 方法的 finally 解锁可能早于代理提交。笔记用外层加锁服务 + 独立事务 Bean，并明确事务在返回前完成；同类自调用可能绕过代理。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="失败处理" ID="r-5-4-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>未拿到锁不能继续业务；处理中断保留线程中断信号；finally 释放且记录解锁异常，不能用 isLocked 代替持有者校验。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="锁的变体" ID="r-5-4-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>可重入锁、公平锁、读写锁按需求选择。多锁按固定顺序获取，缩小临界区，避免慢外部调用长期占锁。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="可靠性与数据库兜底" ID="r-5-5" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>加锁不等于幂等，不等于数据库事务，更不能自动回滚外部系统。</p>
              <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md；12. Redis在银行场景下的使用注意事项.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="最终规则" ID="r-5-5-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>条件 UPDATE、唯一业务键、版本校验和交易状态机守住业务结果。主从异步切换可能丢失锁，不能将其视为绝对互斥。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md；12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="Fencing token" ID="r-5-5-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>递增隔离令牌用于拒绝旧持有者写入；必须由被保护的存储端校验，不能只生成令牌。可用性与 API 需核对版本。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md；12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="演练与监控" ID="r-5-5-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>两个应用实例竞争同一商品；检查库存不负、重复请求、获取失败、持锁时长、锁丢失和解锁异常。示例固定版本不代表当前最新，也不等于已在本地验证。</p>
                <p>原文：15. Redisson 分布式锁.md；16. Redisson 分布式锁Diagram表示.md；12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
    </node>
    <node TEXT="06 缓存设计与 Bloom Filter" ID="r-6" POSITION="right">
      <richcontent TYPE="NOTE">
        <html>
          <body>
            <p>先明确一致性目标，再组合穿透、击穿、雪崩与失效恢复措施。</p>
            <p>原文：14. 设计热点查询缓存方案.md；17. Bloom Filter.md；12. Redis在银行场景下的使用注意事项.md；HOT_CACHE_LAB_REFERENCE.md</p>
          </body>
        </html>
      </richcontent>
      <node TEXT="Cache Aside 与一致性" ID="r-6-1" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>读：查缓存 → 未命中查库 → 回填。写：数据库事务提交后失效缓存，并记录可靠补偿。</p>
              <p>原文：14. 设计热点查询缓存方案.md；HOT_CACHE_LAB_REFERENCE.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="权威源与陈旧窗口" ID="r-6-1-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>方案是最终一致性；数据库提交到缓存失效完成之间可能读旧值。关键余额、额度等不能只依赖缓存结果。</p>
                <p>原文：14. 设计热点查询缓存方案.md；HOT_CACHE_LAB_REFERENCE.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="三种缓存状态" ID="r-6-1-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>无缓存、有效数据、已确认不存在。数据库超时或异常不能缓存成“不存在”。空值 TTL 通常比正常值短。</p>
                <p>原文：14. 设计热点查询缓存方案.md；HOT_CACHE_LAB_REFERENCE.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="三类缓存故障" ID="r-6-2" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>三种名称对应不同原因，解决手段不能混用。</p>
              <p>原文：12. Redis在银行场景下的使用注意事项.md；14. 设计热点查询缓存方案.md；HOT_CACHE_LAB_REFERENCE.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="穿透：数据不存在" ID="r-6-2-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>短期空值缓存、输入校验、完整且同步的 Bloom Filter，减少无效回源。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md；14. 设计热点查询缓存方案.md；HOT_CACHE_LAB_REFERENCE.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="击穿：一个热点失效" ID="r-6-2-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>按 key 合并回源，拿到令牌后再查一次缓存；其他请求有限等待并重查。锁到期时可能仍出现重叠查库。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md；14. 设计热点查询缓存方案.md；HOT_CACHE_LAB_REFERENCE.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="雪崩：大量 key 失效" ID="r-6-2-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>每次写缓存都随机 TTL；加上跨 key 的回源并发限制和明确的降级策略。随机 TTL 本身不能处理 Redis 整体不可用。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md；14. 设计热点查询缓存方案.md；HOT_CACHE_LAB_REFERENCE.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Bloom 原理与判断" ID="r-6-3" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>位数组 + 多个哈希函数，以较少内存提前排除不可能存在的数据。</p>
              <p>原文：17. Bloom Filter.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="false / true 的含义" ID="r-6-3-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>任一位为 0：没有加入当前过滤器；所有位为 1：可能加入过，可能误判。只有完整同步的前提下，才能推断数据库中的不存在。</p>
                <p>原文：17. Bloom Filter.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="不能单独承担精确决策" ID="r-6-3-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>标准 Bloom 不支持安全删除单个元素；不能用于严格幂等、最终唯一性或仅凭命中直接处罚。最终由精确查询或约束确认。</p>
                <p>原文：17. Bloom Filter.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Redisson RBloomFilter" ID="r-6-4" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>所有应用统一 ID 格式与 Codec；普通 RBloomFilter 容量在初始化时确定。</p>
              <p>原文：17. Bloom Filter.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="API 与参数" ID="r-6-4-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>tryInit 的 false 表示已初始化，不是覆盖旧配置。count 为估算，getFalseProbability 是配置值，add 返回 false 不是严格重复证据。</p>
                <p>getBloomFilter(name, StringCodec.INSTANCE)</p>
                <p>tryInit(1_000_000L, 0.001)</p>
                <p>add("1001")</p>
                <p>contains("1001")</p>
                <p>count()</p>
                <p>getExpectedInsertions()</p>
                <p>getFalseProbability()</p>
                <p>原文：17. Bloom Filter.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="容量与误判率" ID="r-6-4-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>按未来不同元素总量规划；误判率越低，位数组越大。超出普通 RBloomFilter 预计容量不会自动扩容，只会恶化误判率。Redis 服务端 BF.* 是另一种实现，不能混用能力假设。</p>
                <p>原文：17. Bloom Filter.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Bloom 数据生命周期" ID="r-6-5" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>初始化成功只创建结构，不代表数据加载完成。</p>
              <p>原文：17. Bloom Filter.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="首次构建与新增同步" ID="r-6-5-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>全量分页导入 → 补齐增量 → 确认 ready 才启用否定拦截。新增提交到同步完成之间必须防止有效数据被误挡。</p>
                <p>原文：17. Bloom Filter.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="重建切换" ID="r-6-5-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>旧 v1 继续服务 → 建 v2 → 全量与增量补齐 → 确认后切换 → 观察后清理 v1；不能先删旧过滤器。</p>
                <p>原文：17. Bloom Filter.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="故障降级" ID="r-6-5-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>Redis 报错表示无法判断，不能当成不存在。可按业务绕过并限流保护数据库，或返回不可用；过滤器短 TTL 也需配套重建与 ready 状态。</p>
                <p>原文：17. Bloom Filter.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
    </node>
    <node TEXT="07 热点缓存实验闭环" ID="r-7" POSITION="right">
      <richcontent TYPE="NOTE">
        <html>
          <body>
            <p>把前面的缓存、Lua、同槽、数据库事务和幂等串成一条可验证链路。</p>
            <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
          </body>
        </html>
      </richcontent>
      <node TEXT="环境与读链路" ID="r-7-1" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>笔记记录：SpringDemo / Java 17 / Spring Boot / MyBatis / MySQL，Redis 6389。GET 和 PUT 使用 /cache-lab/products/{id}。参数与代码状态是实验记录，不代表生产或当前代码。</p>
              <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="三个状态与二次检查" ID="r-7-1-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>先查 data；未命中获取令牌；成功后再次查缓存；仍未命中才争取 DB permit 并查询。空标记 ~NOT_FOUND~ 与真正 miss 必须区分。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="有限等待与背压" ID="r-7-1-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>每次等待约 25ms，重试预算 2s；无 DB permit 返回 503。Semaphore(2) 是每应用实例的并发限制，不是全局 QPS。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="参数是实验值" ID="r-7-1-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>产品 TTL 48–72s，空值 12–18s；令牌 3s。每次写入重新随机；预算不等于请求总超时，单次 Redis/DB 调用另有超时。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="令牌与原子发布" ID="r-7-2" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>UUID 是本次回源权限标识，不是可排序的数据版本。</p>
              <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="相关 key 同槽" ID="r-7-2-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>data 与 load 使用相同 {product:1}；便于 Lua 或多 key 删除原子处理。</p>
                <p>hotcachelab:{product:1}:data</p>
                <p>hotcachelab:{product:1}:load</p>
                <p>SET hotcachelab:{product:1}:load &lt;uuid&gt; NX PX 3000</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="回填与释放验身份" ID="r-7-2-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>Lua：比较 token → 写数据与 TTL → 删除 token。失去权限则丢弃结果并重试；finally 也仅删除自己拥有的令牌。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="Outbox · 可靠失效任务" ID="r-7-3" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>数据库中的任务表保存“还没做完的缓存失效工作”。</p>
              <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="生产端同事务" ID="r-7-3-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>更新 product 与插入 PENDING 任务在同一 MySQL 事务中提交。使用相同数据源和事务管理，避免提交成功但任务未记录。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="Worker 顺序与重试" ID="r-7-3-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>找 due PENDING → Redis 删除 data 和 load → 标记 DONE。失败保留任务并退避重试：5、10、20、40、60 秒封顶；不要跨 Redis 调用长期持有数据库事务。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="至少一次与重复删除" ID="r-7-3-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>删除成功、DONE 前崩溃会再删；DEL 返回 0 也算成功。任务存 product ID 而不是旧 payload；多个 worker 可重复领取，实验未实现排他抢占。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="旧查询为什么不能回填" ID="r-7-4" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>仅删 data，会有“旧查询读旧数据 → 删除缓存 → 旧值回填”的竞争。</p>
              <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="撤销旧发布权限" ID="r-7-4-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>失效时用一条 DEL 同时删除 data 和 load；旧读者发布时发现 token 不匹配，不能重新写入旧值。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="仍然存在的边界" ID="r-7-4-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>提交到 Worker 失效之间仍可能读旧缓存；读取新鲜主库数据是实验前提，旧事务快照或延迟副本需额外设计。令牌机制不保证所有情况下只查库一次。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="演练、日志与历史问题" ID="r-7-5" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>用数据库查询次数和业务状态验证，不只看 HTTP 成功率。</p>
              <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="回归实验" ID="r-7-5-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>不存在 ID 重查；同 key 并发；不同 key 的并发限制；回滚；更新失效；Redis 停机 + 应用重启后的任务恢复；旧回填恢复。404 和背压 503 可能是正确结果。</p>
                <p>NULL_CACHE_HIT</p>
                <p>DB_QUERY</p>
                <p>DB_REBUILD_REJECTED</p>
                <p>CACHE_WRITE</p>
                <p>CACHE_INVALIDATED</p>
                <p>OUTBOX_DONE</p>
                <p>REBUILD_DISCARDED</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="历史排错记录" ID="r-7-5-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>检查 mapper 扫描与 XML namespace、produts 路由拼写；测试代码放正确终端。历史审查提醒：去掉人工 pause，核对 fixedRate/fixedDelay，错误信息空值与列长，拼错的方法名需三处一致修改。应用前需重新核对当前源码。</p>
                <p>原文：HOT_CACHE_LAB_REFERENCE.md；14. 设计热点查询缓存方案.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
    </node>
    <node TEXT="08 银行应用与运维取舍" ID="r-8" POSITION="right">
      <richcontent TYPE="NOTE">
        <html>
          <body>
            <p>Redis 加速和协调业务；核心资金事实通常由数据库、账务规则与可靠流程保证。</p>
            <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
          </body>
        </html>
      </richcontent>
      <node TEXT="业务场景与边界" ID="r-8-1" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>先明确是否可重建、可延迟、可重复，以及 Redis 故障时怎么处理。</p>
              <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="查询与短期状态" ID="r-8-1-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>产品、网点、字典、客户非敏感摘要缓存；登录状态和验证码要 TTL 与原子消费。下单时重新校验权威价格、额度、适当性和可售状态。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="限流与交易幂等" ID="r-8-1-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>限流计数和过期原子执行；Redis NX 标记仅快速拦截。资金请求由数据库唯一请求号、状态机与账务约束保证，超时先查询原结果再决定重试。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="异步任务与通知" ID="r-8-1-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>Pub/Sub 适合可丢实时通知；Stream 需 ACK、恢复和幂等。简单 List 不单独承担关键交易任务；跨库事件可使用可靠任务或 Outbox。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="用途隔离与内存策略" ID="r-8-2" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>可淘汰缓存与重要状态/消息避免混在同一实例统一淘汰；逻辑 database 不提供独立资源策略。</p>
              <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="可重建缓存" ID="r-8-2-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>评估 allkeys-lfu 或 allkeys-lru；过期打散、空值短存、热 key 与大 key 治理。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="重要状态与容量" ID="r-8-2-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>评估 noeviction 并明确 OOM 写入失败处理。maxmemory 外还需为复制、AOF、fork/COW、操作系统预留内存。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="高可用与持久化目标" ID="r-8-3" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>先定允许丢失量 RPO、允许恢复时间 RTO，再选拓扑、复制与持久化。</p>
              <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="拓扑与客户端" ID="r-8-3-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>容量足够可先主从 + Sentinel；容量/吞吐超出单主再评估 Cluster。节点跨故障域，客户端能发现切换并控制重连。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="写入保护的代价" ID="r-8-3-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>min-replicas-to-write/min-replicas-max-lag 限制副本健康不足时写入，但不是逐条同步确认，也不保证零丢失；会以可用性换取部分保护。</p>
                <p>min-replicas-to-write 1</p>
                <p>min-replicas-max-lag 5</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
      <node TEXT="安全、监控与故障预案" ID="r-8-4" FOLDED="true">
        <richcontent TYPE="NOTE">
          <html>
            <body>
              <p>配置按实际负载和业务目标验证，不能直接照抄学习参数。</p>
              <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
            </body>
          </html>
        </richcontent>
        <node TEXT="访问与连接" ID="r-8-4-1">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>私网隔离、ACL 最小权限、TLS、凭据管理；连接池上限、连接与命令超时、有限重试和退避。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="关键指标" ID="r-8-4-2">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>延迟分位数、内存/淘汰、命中率、复制延迟、持久化失败、连接、Stream 待确认、Outbox 积压与最老任务年龄。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
        <node TEXT="故障演练" ID="r-8-4-3">
          <richcontent TYPE="NOTE">
            <html>
              <body>
                <p>缓存失效/不可用、数据库回源风暴、主节点切换、消息重复、锁过期、恢复备份。明确哪些请求可降级，哪些必须失败，不能获取锁失败还继续关键业务。</p>
                <p>原文：12. Redis在银行场景下的使用注意事项.md</p>
              </body>
            </html>
          </richcontent>
        </node>
      </node>
    </node>
  </node>
</map>