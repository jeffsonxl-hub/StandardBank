"""Build a self-contained Redis learning map from the adjacent Markdown notes.
Run with Python 3; no third-party dependencies. Existing notes are read only.
"""
from pathlib import Path
import json
import html
import hashlib
import xml.etree.ElementTree as ET
from datetime import date

OUT = Path(__file__).resolve().parent
ROOT = OUT.parent.parent

def n(title, detail='', commands=None, children=None, refs=None, quiz='', related=None):
    return dict(title=title, detail=detail, commands=commands or [], children=children or [],
                refs=refs or [], quiz=quiz, related=related or [])

data = n('Redis 学习地图', '从数据结构到银行应用：按主题建立概念、命令、边界与实验之间的联系。基于目录内 19 份 Markdown 笔记整理，重复内容合并，原文保留。', children=[
 n('01 数据模型与命令', '先回答“数据长什么样、用什么命令操作”。', refs=[1,2,3,4,5,19], children=[
  n('String · 字节与计数', '一个 key 对应一段字节序列，可保存文本、数字和序列化 JSON。', refs=[1], children=[
   n('读写与条件设置', 'NX：不存在才写；XX：存在才写。MGET 按请求顺序返回。', ['SET k v EX 60','SET k v NX PX 3000','SET k v XX','GET k','MSET k1 v1 k2 v2','MGET k1 k2']),
   n('计数与字符串处理', '单条 INCR 原子；GET 后在 Java 中加一再 SET 不是原子操作。数字格式错误会报错。', ['INCR count','INCRBY count 10','DECR count','DECRBY count 10','INCRBYFLOAT value 0.5','APPEND k text','STRLEN k','GETRANGE k 0 2','SETRANGE k 0 abc']),
   n('读取并改变状态', 'GETDEL 会删除，GETEX 会改变过期时间，都属于需要访问主节点的操作。', ['GETDEL k','GETEX k EX 60']),
   n('中文与二进制安全', '客户端统一 UTF-8 编解码；Redis 保存字节，不需要配置中文字符集。STRLEN、GETRANGE、SETRANGE 按字节处理，截断汉字可能产生乱码。', ['SET greeting "你好"','STRLEN greeting','redis-cli --raw GET greeting'], children=[n('字节数不等于字符数', 'UTF-8 下“你好”为 6 字节；部分扩展汉字为 4 字节，不能一律把每个汉字算作 3 字节。')]),
  ]),
  n('List · 队列与栈', '有序、可重复；顺序由左右端插入位置决定。', refs=[2], children=[
   n('两端插入与弹出', 'LPUSH k a b c 最终为 c b a；RPUSH 最终为 a b c。', ['LPUSH tasks a b c','RPUSH tasks a b c','LPOP tasks','RPOP tasks','BLPOP tasks 10','BRPOP tasks 10']),
   n('范围、索引与裁剪', '下标从 0 开始；-1 表示最后一个；LRANGE 包含结束下标。LREM 的 count：正数从左删、负数从右删、0 删除全部匹配项。', ['LRANGE tasks 0 9','LLEN tasks','LINDEX tasks 0','LSET tasks 0 new','LPOS tasks a','LINSERT tasks BEFORE b x','LREM tasks 2 a','LTRIM tasks 0 99']),
   n('FIFO / LIFO / 最近记录', '队列：RPUSH + LPOP；栈：LPUSH + LPOP；最近记录：LPUSH + LTRIM。需要整体原子性时使用事务或 Lua。'),
   n('任务可靠性边界', '弹出后崩溃可能丢任务。LMOVE 可原子移到处理中列表，但确认、超时重试仍需设计；更完整的消费流程可用 Stream。', ['LMOVE source processing RIGHT LEFT']),
  ]),
  n('Set · 去重与集合运算', '无序、成员唯一，按字节区分元素；适合标签、去重和共同好友。', refs=[3], children=[
   n('增删、判断与随机抽取', 'SADD 返回新增成员数；SRANDMEMBER 不删除，SPOP 会删除。随机读取的负 count 允许返回重复成员。', ['SADD users u1 u2','SREM users u1','SISMEMBER users u1','SMISMEMBER users u1 u2','SCARD users','SMEMBERS users','SRANDMEMBER users 3','SPOP users 3','SMOVE source target u1']),
   n('交集 / 并集 / 差集', 'SDIFF 有方向：第一个集合减去其余集合。带 STORE 的命令覆盖目标 key；Cluster 中输入和目标 key 需满足同槽约束。', ['SINTER a b','SUNION a b','SDIFF a b','SINTERSTORE common a b','SUNIONSTORE all a b','SDIFFSTORE only_a a b']),
   n('大集合分批读取', '不要依赖返回顺序；大集合使用 SSCAN，完整游标规则见“通用规则与扫描”。', ['SSCAN users 0 COUNT 100']),
  ]),
  n('Sorted Set · 分数排序', 'member 唯一，score 可重复；默认按 score 升序，相同分数按成员字节字典序。', refs=[4], children=[
   n('分数与排名', '再次 ZADD 同一成员是更新分数。排名从 0 开始，用户界面展示名次通常需要加一。', ['ZADD ranking 100 u1 200 u2','ZSCORE ranking u1','ZINCRBY ranking 50 u1','ZRANK ranking u1','ZREVRANK ranking u1','ZCARD ranking','ZREM ranking u1']),
   n('按排名 / 分数查询', '索引范围含两端；分数边界加 ( 表示不含。REV + BYSCORE 时先写高边界。这里的统一 ZRANGE 语法要求 Redis 6.2+。', ['ZRANGE ranking 0 9 REV WITHSCORES','ZRANGE ranking "(100" 200 BYSCORE','ZRANGE ranking 200 100 BYSCORE REV WITHSCORES','ZCOUNT ranking 100 200']),
   n('弹出与删除范围', '按排名或分数裁剪；延时任务通常用执行时间戳作为 score，查询与领取不能随意拆开。', ['ZPOPMIN ranking','ZPOPMAX ranking','ZREMRANGEBYRANK ranking 0 9','ZREMRANGEBYSCORE ranking 0 100']),
   n('边界与选型', '适合排行、热度、时间索引和优先级；不按同分加入时间排序。score 为双精度浮点数，不宜直接承担精确小数金额运算。'),
  ]),
  n('Hash · 扁平对象', '一个 key 对应多个 field/value；字段唯一、无固定顺序，原生不能直接嵌套其他 Redis 结构。', refs=[5], children=[
   n('字段读写与统计', 'HSET 返回新增字段数，返回 0 也可能更新成功。JSON String 适合整体存取；Hash 适合独立字段更新。', ['HSET user:1001 name 张三 age 25','HGET user:1001 name','HMGET user:1001 name age','HGETALL user:1001','HDEL user:1001 city','HEXISTS user:1001 name','HLEN user:1001','HKEYS user:1001','HVALS user:1001']),
   n('条件设置与数值字段', '单条字段自增原子；HSTRLEN 返回字段值字节长度。', ['HSETNX user:1001 name 李四','HINCRBY user:1001 age 1','HINCRBYFLOAT product:1 weight 0.5','HSTRLEN user:1001 name']),
   n('字段过期的版本边界', 'EXPIRE 作用于整个 key；Redis 7.4+ 支持 HEXPIRE。HSET 覆盖字段会清除该字段自身的过期时间，但不刷新整个 key 的 TTL。', ['EXPIRE user:1001 3600','HEXPIRE user:1001 60 FIELDS 1 code']),
  ]),
  n('通用规则与扫描', '把字节、元素、字段、游标和过期时间区分开。', refs=[1,2,3,5], children=[
   n('key 生命周期', 'SET 覆盖默认清除 TTL，可用 KEEPTTL 保留。List、Set、Hash 删除最后一个元素或字段后，key 自动删除。', ['EXISTS key','EXPIRE key 60','TTL key','DEL key','SET key value KEEPTTL']),
   n('HSCAN / SSCAN 游标', '首次传 0；把返回的游标原样用于下一次；返回 0 才结束。游标不是页码或下标。COUNT 是工作量提示，可返回空批次，也可能重复。扫描不是数据快照。', ['HSCAN user:1001 0 COUNT 100','HSCAN user:1001 <返回游标> COUNT 100'], quiz='一批没有返回字段，但游标不是 0，能结束吗？为什么不能自己把游标加 100？'),
   n('长度与成本', 'STRLEN/HSTRLEN 按字节；LLEN/SCARD/ZCARD/HLEN 按元素或字段。两端操作、成员查找、范围读取的成本不同，大集合避免一次全量返回。'),
  ]),
 ]),
 n('02 消息与原子执行', '区分广播、可靠消费、命令批量与原子执行。', refs=[6,7], children=[
  n('Pub/Sub · 在线广播', '频道不是数据 key；只向当前订阅者广播，消息不保存，无确认与重试。', refs=[6], children=[
   n('频道与模式订阅', '先订阅，再发布；PUBLISH 返回接收客户端数量，不代表业务成功。', ['SUBSCRIBE news','PUBLISH news "hello"','UNSUBSCRIBE news','PSUBSCRIBE news:*','PUNSUBSCRIBE news:*']),
   n('适用边界', '适合临时通知、刷新提示。离线错过不能补读；缓存失效通知还需要 TTL、版本校验等兜底。'),
  ]),
  n('Stream · 可保留的消息日志', '消息 ID 对应一组 field/value；自动 ID 通常为“毫秒时间戳-序号”。', refs=[6], children=[
   n('追加、历史与裁剪', '消息保留仍取决于裁剪、删除和持久化配置，不能无限增长。', ['XADD orders * orderId 1001 amount 99','XLEN orders','XRANGE orders - + COUNT 10','XREVRANGE orders + - COUNT 10','XDEL orders <id>','XTRIM orders MAXLEN ~ 10000']),
   n('普通读取与进度', 'XREAD 传入上次收到的最后 ID。$ 适合首次只等新消息，每次用 $ 可能跳过请求间产生的数据。BLOCK 单位是毫秒。', ['XREAD COUNT 10 STREAMS orders 0-0','XREAD BLOCK 5000 STREAMS orders $']),
   n('消费组与分工', '不同组独立消费；同组消费者分工。建组用 0 可读历史，$ 从建组时末尾开始。> 读取未分配给该组的新消息。', ['XGROUP CREATE orders stock-group 0 MKSTREAM','XREADGROUP GROUP stock-group worker-1 COUNT 10 BLOCK 5000 STREAMS orders >']),
   n('确认、接管与幂等', '处理成功再 XACK；ACK 只移除组内待确认记录，不删除原消息。未确认消息不会仅凭再次读取 > 自动重试，需要恢复流程。', ['XACK orders stock-group <id>','XPENDING orders stock-group','XAUTOCLAIM orders stock-group worker-2 60000 0-0 COUNT 10'], children=[n('崩溃窗口', '业务成功、ACK 前崩溃可能重复处理；需要业务幂等。XAUTOCLAIM 要求 Redis 6.2+；超时接管阈值需覆盖正常处理时间。')]),
  ]),
  n('MULTI / EXEC · 命令队列', '执行队列期间不会插入其他客户端命令；不提供出错回滚。', refs=[7], children=[
   n('开始、提交与取消', 'QUEUED 仅表示入队；GET 也会排队，不能立即取结果做分支。DISCARD 丢弃未执行队列，不是撤销操作。', ['MULTI','SET name 张三','INCR visits','EXEC','DISCARD']),
   n('两种错误', '入队阶段命令或参数错误会使 EXEC 放弃整组；执行时某条命令报错，其他命令仍可成功，不回滚。'),
  ]),
  n('WATCH · 乐观并发控制', '先监视、再读取和判断、最后尝试提交。监视不阻止别人写入。', refs=[7], children=[
   n('CAS 流程', 'WATCH → GET → 应用判断 → MULTI → 修改 → EXEC。监视值变化会使 EXEC 返回空结果，应用重新读并重试。全程使用同一连接。', ['WATCH stock','GET stock','MULTI','DECR stock','EXEC','UNWATCH']),
   n('结束与清理', 'EXEC、DISCARD 会清除监视；放弃操作可用 UNWATCH，避免连接池中的状态污染。'),
  ]),
  n('单命令 / Pipeline / Lua 选型', '先找单条原子命令，无法表达条件逻辑时再考虑事务或 Lua。', refs=[7], children=[
   n('Pipeline 减少往返', '批量发送以减少网络开销，本身不保证整组执行期间不被插入其他命令。'),
   n('Lua 服务端判断并修改', '可将检查库存、扣减，或校验持有者、删除锁放在同次原子执行中；脚本出错也不会自动撤销此前写入。'),
   n('跨 key 与跨系统边界', 'Cluster 中相关 key 需满足同槽要求。Redis 事务或 Lua 不会让 MySQL 和 Redis 一起提交。'),
  ]),
 ]),
 n('03 持久化与恢复', '回答“进程重启后，怎样从磁盘恢复数据”。', refs=[8], children=[
  n('RDB · 时点快照', '保存某一时刻的数据状态；最后一次成功快照之后的修改可能丢失。', children=[
   n('触发与配置', 'SAVE 阻塞命令处理；BGSAVE 后台生成但 fork、写时复制、磁盘仍有开销。多个 save 规则满足任意一条即可触发。', ['SAVE','BGSAVE','save 900 1','save 300 10','save 60 10000','dbfilename dump.rdb','dir /data']),
   n('适用与成本', '文件通常紧凑、加载较快，便于时点备份；需评估生成频率、内存余量和可接受丢失窗口。'),
  ]),
  n('AOF · 写入日志', '记录恢复状态所需的写操作；操作系统缓存与落盘不是一回事。', children=[
   n('磁盘同步策略', 'always：同步频繁、开销高；everysec：通常每秒 fsync，故障可能丢约 1 秒写入，但不是所有异常下的绝对上限；no：由 OS 决定。', ['appendonly yes','appendfsync everysec']),
   n('重写与多文件', '根据当前数据生成精简基础文件，不是永久保留全部历史。Redis 7+ 使用基础文件、增量文件和 manifest。', ['BGREWRITEAOF','auto-aof-rewrite-percentage 100','auto-aof-rewrite-min-size 64mb']),
  ]),
  n('组合开启与混合持久化', '同时开启 RDB/AOF，与 AOF 内使用 RDB 格式基础数据是两个概念。', children=[
   n('独立 RDB + AOF', '正常重启通常使用 AOF 恢复，不是先载入独立 dump.rdb 再从头重放完整 AOF。'),
   n('混合 AOF 恢复边界', '开启 RDB preamble 后，基础部分采用 RDB 格式，再接后续增量。7+ 的 manifest 管理配套文件与顺序；不用人工按时间戳找起点。', ['aof-use-rdb-preamble yes'], quiz='为什么载入 AOF 不会把 RDB 中已有的 INCR 再重复计算一次？'),
  ]),
  n('备份与恢复验证', '持久化落盘、主从复制、自动切换和独立备份分别解决不同问题。', children=[
   n('状态检查', '检查最近保存状态、AOF 写入和重写是否成功；定期演练隔离恢复，而不是只看开关已启用。', ['INFO persistence','LASTSAVE']),
   n('备份完整性', '7+ AOF 备份必须保持清单、基础文件和增量文件一致。误删可能复制并落盘，因此副本与持久化都不能代替独立历史备份。'),
  ]),
 ]),
 n('04 复制、高可用与分片', '复制增加副本；Sentinel 自动切换；Cluster 进一步分散数据。', refs=[9,10,11,3], children=[
  n('主从复制 · 相同数据副本', '主节点处理写入，从节点默认只读；主从本身不自动组织故障切换。', refs=[9], children=[
   n('全量与部分同步', '首次通常通过 RDB 快照与后续写流同步；断线后 PSYNC 利用复制 ID、offset 和 backlog 补齐，历史不匹配或缺失被覆盖则全量。'),
   n('配置与状态', '从节点旧数据可能被覆盖。复制使用快照不代表必须开启定期 RDB；也支持无盘复制。', ['REPLICAOF 192.168.1.10 6379','replica-read-only yes','masterauth <secret>','masteruser <user>','INFO replication','ROLE','REPLICAOF NO ONE']),
   n('异步、延迟与 WAIT', '写成功不代表从节点已追上；故障切换可丢最近写入。同一连接 WAIT 等复制确认，超时不回滚，不等于 fsync 或强一致。', ['SET order:1001 paid','WAIT 1 1000']),
   n('backlog 估算', '按峰值复制字节速率 × 希望覆盖的断线时间 × 余量估算，再用压测验证。更大缓冲区减少部分全量同步，但占用内存。', ['repl-backlog-size 64mb']),
  ]),
  n('读写分离 · 请求路由', '主从只同步数据，不会自动把请求路由到合适节点。', refs=[9], children=[
   n('三种实现', '应用显式主从连接、支持读策略的客户端、或具备读写分离能力的代理。'),
   n('按一致性选读取节点', '允许延迟的查询可读从节点；写后立即读、关键判断优先访问当前主节点。事务使用同一主连接；GETDEL/GETEX 有写副作用。'),
  ]),
  n('Sentinel · 自动切换', '哨兵监控、通知、组织切换并提供主节点地址发现；不是业务代理，不存业务数据。', refs=[11], children=[
   n('判定与授权', 'SDOWN：一个哨兵认为下线；ODOWN：达到 quorum。真正切换还需多数哨兵授权，quorum 与多数票不是同一条件。', quiz='5 个哨兵、quorum=2，只有 2 个能互通时能完成自动切换吗？'),
   n('切换流程', '检测故障 → 选出执行切换的哨兵 → 提升合适副本 → 其他副本改复制新主 → 客户端重连；旧主恢复后通常降为从。'),
   n('配置与检查', '通常至少 3 个哨兵跨故障域；故障判定阈值不是切换耗时保证。客户端必须支持发现和重连。', ['sentinel monitor mymaster 192.168.1.10 6379 2','sentinel down-after-milliseconds mymaster 5000','sentinel failover-timeout mymaster 60000','sentinel parallel-syncs mymaster 1','SENTINEL get-master-addr-by-name mymaster','SENTINEL ckquorum mymaster']),
  ]),
  n('Cluster · 不同数据分片', '按 key 分片；不同主节点保存不同数据，每片再配自己的从节点。单个 key 不会自动拆散。', refs=[11,3], children=[
   n('key → 槽 → 主节点', '固定 16384 个槽，通常 CRC16(key) % 16384。一个主节点负责多个槽；增加从节点不增加有效数据容量。'),
   n('同槽与 hash tag', '相同非空 {标签} 用于计算同一槽。多 key 运算与事务受同槽约束；同节点不等于同槽，全部使用一个标签会集中负载。', ['friends:{team1}:alice','friends:{team1}:bob']),
   n('客户端与扩容', '客户端维护槽映射，处理 MOVED；迁移时可能出现 ASK。新增主节点后还需分配或迁移槽，槽总数不变。', ['redis-cli -c -h <host> -p 6379']),
   n('分片内故障切换', 'B 主节点故障，由 B 的副本接管原槽，不是把数据临时拆给其他分片。切换要求合适副本、多数派等条件，默认全槽覆盖要求下缺片可能影响全局。'),
  ]),
  n('本地多实例实验', '同一 WSL 可模拟多进程，但不是跨机器高可用。', refs=[10,11], children=[
   n('实例隔离', '主 6379、从 6380；端口、dir、pidfile、logfile 分开，避免持久化文件冲突。手工进程与系统服务要避免重复占用端口。'),
   n('启动与停止', 'redis-sentinel 不存在时可用 redis-server 加 --sentinel；Sentinel 配置文件需要可写。', ['redis-server /etc/redis/redis-6380.conf','redis-server /etc/redis/sentinel.conf --sentinel','redis-cli -p 26379 PING','redis-cli -p 6379 SHUTDOWN','sudo systemctl stop redis-server']),
  ]),
 ]),
 n('05 Java 客户端与分布式锁', '区分本地互斥、共享锁状态、数据库事务和最终业务规则。', refs=[13,15,16], children=[
  n('客户端与 Spring 集成', '支持 Sentinel 是客户端能力，不是 JDK 原生功能。', refs=[13,15], children=[
   n('Lettuce / Jedis / Redisson', 'Lettuce 支持同步、异步、响应式；Jedis 可用 JedisSentinelPool；Redisson 提供锁等高级对象。具体版本需要匹配 JDK、Spring Boot、Spring Data。'),
   n('配置与生命周期', 'Spring Boot 3.x 教学配置使用 spring.data.redis.sentinel.master/nodes；填写哨兵端口，业务直连 Redis。RedissonClient 作为共享单例，不要每次请求新建。'),
  ]),
  n('锁的原理与所有权', 'synchronized 只协调一个 JVM；多个实例竞争 Redis 中同名锁。锁是约定，无法阻止绕过锁直接修改数据的程序。', refs=[15,16], children=[
   n('原子获取', '同资源同锁名，不同资源细粒度区分。NX 与 TTL 一次设置；随机的是持有者 token，而不是每次请求的锁名。', ['SET lock:stock:1001 <unique-token> NX PX 30000']),
   n('安全释放', '直接 DEL 会误删新持有者的锁；GET 再 DEL 有竞争窗口。使用原子比较 token 后删除；手写 String 锁脚本不能用于删除 Redisson RLock。'),
   n('RLock 持有者与可重入', 'getLock 仅取得操作对象，lock/tryLock 才获取。通常绑定客户端与线程，获取几次对应释放几次，不可随意跨线程解锁。'),
  ]),
  n('等待、租期与看门狗', 'waitTime 限制竞争等待；leaseTime 限制获取后的固定有效期。', refs=[15,16], children=[
   n('API 对比', '不指定固定租期可使用看门狗；显式指定正数租期使用固定到期时间。具体参数与默认值以项目版本为准。', ['lock.lock()','lock.tryLock()','lock.tryLock(2, TimeUnit.SECONDS)','lock.tryLock(2, 30, TimeUnit.SECONDS)']),
   n('看门狗边界', '笔记中默认超时 30 秒，可由 lockWatchdogTimeout 设置。客户端崩溃后续期停止，但 JVM 停顿、网络故障仍可能导致续期失败。'),
   n('到期不停止业务', '租期结束不会中断 Java 线程；旧持有者可能恢复执行。看门狗也不是数据库或远程调用的超时控制。'),
  ]),
  n('锁包住事务提交', '获取锁 → 事务开始 → 条件更新 → 提交/回滚完成 → finally 解锁。', refs=[15,16], children=[
   n('Spring 代理边界', '同一 @Transactional 方法的 finally 解锁可能早于代理提交。笔记用外层加锁服务 + 独立事务 Bean，并明确事务在返回前完成；同类自调用可能绕过代理。'),
   n('失败处理', '未拿到锁不能继续业务；处理中断保留线程中断信号；finally 释放且记录解锁异常，不能用 isLocked 代替持有者校验。'),
   n('锁的变体', '可重入锁、公平锁、读写锁按需求选择。多锁按固定顺序获取，缩小临界区，避免慢外部调用长期占锁。'),
  ]),
  n('可靠性与数据库兜底', '加锁不等于幂等，不等于数据库事务，更不能自动回滚外部系统。', refs=[15,16,12], children=[
   n('最终规则', '条件 UPDATE、唯一业务键、版本校验和交易状态机守住业务结果。主从异步切换可能丢失锁，不能将其视为绝对互斥。'),
   n('Fencing token', '递增隔离令牌用于拒绝旧持有者写入；必须由被保护的存储端校验，不能只生成令牌。可用性与 API 需核对版本。'),
   n('演练与监控', '两个应用实例竞争同一商品；检查库存不负、重复请求、获取失败、持锁时长、锁丢失和解锁异常。示例固定版本不代表当前最新，也不等于已在本地验证。'),
  ]),
 ]),
 n('06 缓存设计与 Bloom Filter', '先明确一致性目标，再组合穿透、击穿、雪崩与失效恢复措施。', refs=[14,17,12,18], children=[
  n('Cache Aside 与一致性', '读：查缓存 → 未命中查库 → 回填。写：数据库事务提交后失效缓存，并记录可靠补偿。', refs=[14,18], children=[
   n('权威源与陈旧窗口', '方案是最终一致性；数据库提交到缓存失效完成之间可能读旧值。关键余额、额度等不能只依赖缓存结果。'),
   n('三种缓存状态', '无缓存、有效数据、已确认不存在。数据库超时或异常不能缓存成“不存在”。空值 TTL 通常比正常值短。'),
  ]),
  n('三类缓存故障', '三种名称对应不同原因，解决手段不能混用。', refs=[12,14,18], children=[
   n('穿透：数据不存在', '短期空值缓存、输入校验、完整且同步的 Bloom Filter，减少无效回源。'),
   n('击穿：一个热点失效', '按 key 合并回源，拿到令牌后再查一次缓存；其他请求有限等待并重查。锁到期时可能仍出现重叠查库。'),
   n('雪崩：大量 key 失效', '每次写缓存都随机 TTL；加上跨 key 的回源并发限制和明确的降级策略。随机 TTL 本身不能处理 Redis 整体不可用。'),
  ]),
  n('Bloom 原理与判断', '位数组 + 多个哈希函数，以较少内存提前排除不可能存在的数据。', refs=[17], children=[
   n('false / true 的含义', '任一位为 0：没有加入当前过滤器；所有位为 1：可能加入过，可能误判。只有完整同步的前提下，才能推断数据库中的不存在。'),
   n('不能单独承担精确决策', '标准 Bloom 不支持安全删除单个元素；不能用于严格幂等、最终唯一性或仅凭命中直接处罚。最终由精确查询或约束确认。'),
  ]),
  n('Redisson RBloomFilter', '所有应用统一 ID 格式与 Codec；普通 RBloomFilter 容量在初始化时确定。', refs=[17], children=[
   n('API 与参数', 'tryInit 的 false 表示已初始化，不是覆盖旧配置。count 为估算，getFalseProbability 是配置值，add 返回 false 不是严格重复证据。', ['getBloomFilter(name, StringCodec.INSTANCE)','tryInit(1_000_000L, 0.001)','add("1001")','contains("1001")','count()','getExpectedInsertions()','getFalseProbability()']),
   n('容量与误判率', '按未来不同元素总量规划；误判率越低，位数组越大。超出普通 RBloomFilter 预计容量不会自动扩容，只会恶化误判率。Redis 服务端 BF.* 是另一种实现，不能混用能力假设。'),
  ]),
  n('Bloom 数据生命周期', '初始化成功只创建结构，不代表数据加载完成。', refs=[17], children=[
   n('首次构建与新增同步', '全量分页导入 → 补齐增量 → 确认 ready 才启用否定拦截。新增提交到同步完成之间必须防止有效数据被误挡。'),
   n('重建切换', '旧 v1 继续服务 → 建 v2 → 全量与增量补齐 → 确认后切换 → 观察后清理 v1；不能先删旧过滤器。'),
   n('故障降级', 'Redis 报错表示无法判断，不能当成不存在。可按业务绕过并限流保护数据库，或返回不可用；过滤器短 TTL 也需配套重建与 ready 状态。'),
  ]),
 ]),
 n('07 热点缓存实验闭环', '把前面的缓存、Lua、同槽、数据库事务和幂等串成一条可验证链路。', refs=[18,14], children=[
  n('环境与读链路', '笔记记录：SpringDemo / Java 17 / Spring Boot / MyBatis / MySQL，Redis 6389。GET 和 PUT 使用 /cache-lab/products/{id}。参数与代码状态是实验记录，不代表生产或当前代码。', children=[
   n('三个状态与二次检查', '先查 data；未命中获取令牌；成功后再次查缓存；仍未命中才争取 DB permit 并查询。空标记 ~NOT_FOUND~ 与真正 miss 必须区分。'),
   n('有限等待与背压', '每次等待约 25ms，重试预算 2s；无 DB permit 返回 503。Semaphore(2) 是每应用实例的并发限制，不是全局 QPS。'),
   n('参数是实验值', '产品 TTL 48–72s，空值 12–18s；令牌 3s。每次写入重新随机；预算不等于请求总超时，单次 Redis/DB 调用另有超时。'),
  ]),
  n('令牌与原子发布', 'UUID 是本次回源权限标识，不是可排序的数据版本。', children=[
   n('相关 key 同槽', 'data 与 load 使用相同 {product:1}；便于 Lua 或多 key 删除原子处理。', ['hotcachelab:{product:1}:data','hotcachelab:{product:1}:load','SET hotcachelab:{product:1}:load <uuid> NX PX 3000']),
   n('回填与释放验身份', 'Lua：比较 token → 写数据与 TTL → 删除 token。失去权限则丢弃结果并重试；finally 也仅删除自己拥有的令牌。'),
  ]),
  n('Outbox · 可靠失效任务', '数据库中的任务表保存“还没做完的缓存失效工作”。', children=[
   n('生产端同事务', '更新 product 与插入 PENDING 任务在同一 MySQL 事务中提交。使用相同数据源和事务管理，避免提交成功但任务未记录。'),
   n('Worker 顺序与重试', '找 due PENDING → Redis 删除 data 和 load → 标记 DONE。失败保留任务并退避重试：5、10、20、40、60 秒封顶；不要跨 Redis 调用长期持有数据库事务。'),
   n('至少一次与重复删除', '删除成功、DONE 前崩溃会再删；DEL 返回 0 也算成功。任务存 product ID 而不是旧 payload；多个 worker 可重复领取，实验未实现排他抢占。'),
  ]),
  n('旧查询为什么不能回填', '仅删 data，会有“旧查询读旧数据 → 删除缓存 → 旧值回填”的竞争。', children=[
   n('撤销旧发布权限', '失效时用一条 DEL 同时删除 data 和 load；旧读者发布时发现 token 不匹配，不能重新写入旧值。'),
   n('仍然存在的边界', '提交到 Worker 失效之间仍可能读旧缓存；读取新鲜主库数据是实验前提，旧事务快照或延迟副本需额外设计。令牌机制不保证所有情况下只查库一次。'),
  ]),
  n('演练、日志与历史问题', '用数据库查询次数和业务状态验证，不只看 HTTP 成功率。', children=[
   n('回归实验', '不存在 ID 重查；同 key 并发；不同 key 的并发限制；回滚；更新失效；Redis 停机 + 应用重启后的任务恢复；旧回填恢复。404 和背压 503 可能是正确结果。', ['NULL_CACHE_HIT','DB_QUERY','DB_REBUILD_REJECTED','CACHE_WRITE','CACHE_INVALIDATED','OUTBOX_DONE','REBUILD_DISCARDED']),
   n('历史排错记录', '检查 mapper 扫描与 XML namespace、produts 路由拼写；测试代码放正确终端。历史审查提醒：去掉人工 pause，核对 fixedRate/fixedDelay，错误信息空值与列长，拼错的方法名需三处一致修改。应用前需重新核对当前源码。'),
  ]),
 ]),
 n('08 银行应用与运维取舍', 'Redis 加速和协调业务；核心资金事实通常由数据库、账务规则与可靠流程保证。', refs=[12], children=[
  n('业务场景与边界', '先明确是否可重建、可延迟、可重复，以及 Redis 故障时怎么处理。', children=[
   n('查询与短期状态', '产品、网点、字典、客户非敏感摘要缓存；登录状态和验证码要 TTL 与原子消费。下单时重新校验权威价格、额度、适当性和可售状态。'),
   n('限流与交易幂等', '限流计数和过期原子执行；Redis NX 标记仅快速拦截。资金请求由数据库唯一请求号、状态机与账务约束保证，超时先查询原结果再决定重试。'),
   n('异步任务与通知', 'Pub/Sub 适合可丢实时通知；Stream 需 ACK、恢复和幂等。简单 List 不单独承担关键交易任务；跨库事件可使用可靠任务或 Outbox。'),
  ]),
  n('用途隔离与内存策略', '可淘汰缓存与重要状态/消息避免混在同一实例统一淘汰；逻辑 database 不提供独立资源策略。', children=[
   n('可重建缓存', '评估 allkeys-lfu 或 allkeys-lru；过期打散、空值短存、热 key 与大 key 治理。'),
   n('重要状态与容量', '评估 noeviction 并明确 OOM 写入失败处理。maxmemory 外还需为复制、AOF、fork/COW、操作系统预留内存。'),
  ]),
  n('高可用与持久化目标', '先定允许丢失量 RPO、允许恢复时间 RTO，再选拓扑、复制与持久化。', children=[
   n('拓扑与客户端', '容量足够可先主从 + Sentinel；容量/吞吐超出单主再评估 Cluster。节点跨故障域，客户端能发现切换并控制重连。'),
   n('写入保护的代价', 'min-replicas-to-write/min-replicas-max-lag 限制副本健康不足时写入，但不是逐条同步确认，也不保证零丢失；会以可用性换取部分保护。', ['min-replicas-to-write 1','min-replicas-max-lag 5']),
  ]),
  n('安全、监控与故障预案', '配置按实际负载和业务目标验证，不能直接照抄学习参数。', children=[
   n('访问与连接', '私网隔离、ACL 最小权限、TLS、凭据管理；连接池上限、连接与命令超时、有限重试和退避。'),
   n('关键指标', '延迟分位数、内存/淘汰、命中率、复制延迟、持久化失败、连接、Stream 待确认、Outbox 积压与最老任务年龄。'),
   n('故障演练', '缓存失效/不可用、数据库回源风暴、主节点切换、消息重复、锁过期、恢复备份。明确哪些请求可降级，哪些必须失败，不能获取锁失败还继续关键业务。'),
  ]),
 ]),
], refs=[19], quiz='先选数据模型，再想并发、数据丢失、故障恢复与业务一致性。')

files = sorted(ROOT.glob('*.md'), key=lambda p: (int(p.name.split('.')[0]) if p.name.split('.')[0].isdigit() else 99, p.name))
sources = []
for i, p in enumerate(files, 1):
    text = p.read_text(encoding='utf-8-sig')
    sources.append(dict(id=i, name=p.name, path='../../'+p.name, text=text,
                        sha256=hashlib.sha256(p.read_bytes()).hexdigest()))
assert len(sources) == 19, 'Review source IDs if notes have changed.'
assert sources[17]['name'] == 'HOT_CACHE_LAB_REFERENCE.md'
assert sources[18]['name'] == 'Redis.md'

nodes = []
def assign(node, path, inherited):
    node['id'] = path
    node['refs'] = node['refs'] or inherited
    node['depth'] = path.count('-')
    nodes.append(node)
    for i, child in enumerate(node['children'], 1):
        assign(child, f'{path}-{i}', node['refs'])
assign(data, 'r', [19])
assert len({x['id'] for x in nodes}) == len(nodes)
assert set(range(1,20)) <= {r for x in nodes for r in x['refs']}
payload = dict(title=data['title'], date='2026-11-25', root=data, sources=sources,
               stats=dict(nodes=len(nodes), branches=8, documents=len(sources)))
OUT.mkdir(parents=True, exist_ok=True)
(OUT/'redis-map.json').write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding='utf-8')

# Full, editable text mind map. Keep commands/details in Markdown and node notes.
mermaid=['mindmap', '  root((Redis 学习地图))']
def mm_lines(node, depth):
    title=node['title'].replace('"', "'").replace('\n',' ')
    mermaid.append('  '*(depth+1)+node['id'].replace('-','_')+f'["{title}"]')
    for child in node['children']: mm_lines(child, depth+1)
for branch in data['children']: mm_lines(branch, 1)
(OUT/'redis-map.mmd').write_text('\n'.join(mermaid)+'\n', encoding='utf-8')

free=ET.Element('map', version='1.0.1')
def freemind(node, parent, color=None):
    attrs={'TEXT':node['title'], 'ID':node['id']}
    if color: attrs['COLOR']=color
    el=ET.SubElement(parent,'node',attrs)
    if node['depth']==1:
        el.set('POSITION', 'left' if int(node['id'].split('-')[1])<=4 else 'right')
    if node['depth']>=2 and node['children']: el.set('FOLDED','true')
    note=ET.SubElement(el,'richcontent',TYPE='NOTE')
    body=ET.SubElement(ET.SubElement(note,'html'),'body')
    ET.SubElement(body,'p').text=node['detail']
    for command in node['commands']: ET.SubElement(body,'p').text=command
    ET.SubElement(body,'p').text='原文：'+'；'.join(sources[r-1]['name'] for r in node['refs'])
    if node['quiz']: ET.SubElement(body,'p').text='自测：'+node['quiz']
    for child in node['children']: freemind(child,el,color)
freemind(data,free)
ET.indent(free)
ET.ElementTree(free).write(OUT/'redis-map.mm',encoding='utf-8',xml_declaration=True)

md=['# Redis 学习思维导图', '', '基于原有 19 份笔记整理。原文不修改；重复内容合并为 8 条学习主线。', '',
    '- [打开交互导图](index.html)：逐层展开、聚焦分支、搜索命令、阅读详情与原文。',
    '- [总览 SVG](redis-overview.svg) / [总览 PNG](redis-overview.png)：快速回忆知识结构。',
    '- [FreeMind 文件](redis-map.mm)：可编辑；也可用支持 FreeMind 导入的思维导图软件打开。',
    '- [Mermaid 源文件](redis-map.mmd)：完整层级；内容较多，建议按主题拆开渲染。',
    '- [JSON 数据](redis-map.json)：完整结构、说明、命令与来源；修改后运行 build_map.py 需先同步修改作者数据。', '',
    '## 层级与学习顺序', '',
    'L1 Redis → L2 学习主线 → L3 主题 → L4 操作/机制/边界 → L5 深入辨析。', '',
    '建议顺序：数据模型 → 消息/原子执行 → 持久化 → 复制/高可用/分片 → Java/锁 → 缓存/Bloom → 实验闭环 → 银行业务取舍。', '',
    '## 全量知识大纲', '']
def outline(node, depth):
    md.append('  '*depth+'- **'+node['title']+'**：'+node['detail'])
    if node['commands']: md.append('  '*(depth+1)+'- 命令/API：'+'；'.join('`'+c+'`' for c in node['commands']))
    if node['depth'] in (1,2):
        md.append('  '*(depth+1)+'- 原文：'+'、'.join(f'[{sources[r-1]["name"]}](<../../{sources[r-1]["name"]}>)' for r in node['refs']))
    if node['quiz']: md.append('  '*(depth+1)+'- 自测：'+node['quiz'])
    for child in node['children']: outline(child,depth+1)
for branch in data['children']: outline(branch,0)
md += ['', '## 易混概念速查', '',
       '| 概念 | 区别 |','|---|---|',
       '| 原子执行 / 回滚 | Redis 事务与 Lua 可避免其他命令插入，但执行出错不自动撤销此前写入 |',
       '| 锁 / 幂等 / 事务 | 锁协调并发；幂等控制重复效果；数据库事务控制提交与回滚 |',
       '| 持久化 / 复制 / 哨兵 / 分片 | 落盘恢复 / 相同副本 / 自动切换 / 不同数据分布 |',
       '| 相同节点 / 相同槽 | 同一个节点可负责很多槽，多 key 操作仍受同槽约束 |',
       '| Pub/Sub / Stream | 在线广播 / 可保留日志与组内待确认消费 |',
       '| 穿透 / 击穿 / 雪崩 | 不存在数据 / 单个热点失效 / 大量缓存同时失效 |',
       '| WATCH / 看门狗 | 乐观并发变更检测 / 锁续期 |',
       '| WAIT / fsync | 副本复制确认 / 磁盘同步，不是同一个保证 |',
       '| Bloom 否定 / 数据库不存在 | 只有过滤器完整且同步时才能将否定用于拦截 |',
       '| 回源 UUID / 数据版本 | UUID 校验本次权限，不能拿来比较版本先后 |',
       '| 实验记录 / 当前代码 | 实验参数、历史审查提醒需核对当前实现后再应用 |', '',
       '## 原始笔记索引', '']
for s in sources: md.append(f'- [{s["name"]}](<../../{s["name"]}>)')
md += ['', '## 使用说明', '',
       'HTML 双击后在浏览器离线打开，无 CDN、无外部脚本、无网络请求。左侧选主题；圆形加减号控制展开；单击节点看右侧详情。搜索会自动展开匹配路径，清空后恢复之前视图。', '',
       '若交互画布异常：按 Ctrl+Shift+R 重新加载。页面内置静态 SVG 总览，不依赖 JavaScript；初始化失败时会显示错误原因。也可直接打开 redis-overview.svg 或查看本大纲。', '',
       '导图默认先展示主线；“1–4 级”表示当前聚焦根节点以下展开的层数。总览图包含主线与主题，完整细节请查交互版或本大纲。', '',
       '页面内原文是生成时快照；原文件链接指向目录里的原始 Markdown。build_map.py 可重新读取原文并生成文件，原文增删后需同步调整来源编号和整理内容。', '',
       '本图整理已有学习材料，没有重新运行 SpringDemo、Redis 或数据库实验。版本敏感 API 和实验值沿用笔记边界，不代表当前最新版本或生产配置。', '']
(OUT/'README.md').write_text('\n'.join(md),encoding='utf-8')

# Balanced overview with explicit parent/child connectors, not a wall of text.
COLORS=['#2563a6','#1c7b79','#7452a0','#ba6c26','#bd4760','#4e7d38','#5661ab','#9a7042']
E=html.escape
svg=['<svg xmlns="http://www.w3.org/2000/svg" width="1840" height="1400" viewBox="0 0 1840 1400">',
     '<rect width="1840" height="1400" fill="#f6f5f1"/>',
     '<style>text{font-family:"Microsoft YaHei","Noto Sans CJK SC",sans-serif} .topic{font-size:16px;fill:#344354}.branch{font-size:20px;font-weight:700}.muted{fill:#667384;font-size:16px}</style>',
     '<text x="65" y="66" fill="#293649" font-size="31" font-weight="700">Redis 学习地图</text>',
     '<text x="65" y="98" class="muted">19 份笔记 · 8 条主线 · 概念 → 操作 → 机制 → 边界 → 实验</text>',
     '<text x="1775" y="66" text-anchor="end" class="muted">学习总览 / 2026.11.25</text>']
rootbox=(780,674,280,90)
svg+=['<rect x="780" y="674" width="280" height="90" rx="22" fill="#22364a"/>',
      '<text x="920" y="714" text-anchor="middle" fill="white" font-size="25" font-weight="700">Redis</text>',
      '<text x="920" y="743" text-anchor="middle" fill="#d3dfe8" font-size="16">从基础到工程实践</text>']
scene=[]
def rect(x,y,w,h,text,color,bg='#ffffff',fs=18):
    scene.append(dict(type='box',x=x,y=y,w=w,h=h,text=text,color=color,bg=bg,fs=fs))
def edge(x1,y1,x2,y2,color): scene.append(dict(type='edge',x1=x1,y1=y1,x2=x2,y2=y2,color=color))
rect(780,674,280,90,'Redis\n从基础到工程实践','#ffffff','#22364a',24)
for idx,b in enumerate(data['children']):
    left=idx<4
    row=idx if left else idx-4
    cy=275+row*300
    bx=470 if left else 1090
    tx=65 if left else 1390
    tw=350 if left else 385
    bw=280
    color=COLORS[idx]
    rx=780 if left else 1060
    join=bx+bw if left else bx
    svg.append(f'<path d="M {rx} 719 C {rx+(-12 if left else 12)} 719 {join+(15 if left else -15)} {cy} {join} {cy}" fill="none" stroke="{color}" stroke-width="3" opacity=".65"/>')
    edge(rx,719,join,cy,color)
    svg.append(f'<rect x="{bx}" y="{cy-32}" width="{bw}" height="64" rx="13" fill="white" stroke="{color}" stroke-width="2"/>')
    svg.append(f'<text x="{bx+17}" y="{cy+7}" class="branch" fill="{color}">{E(b["title"])}</text>')
    rect(bx,cy-32,bw,64,b['title'],color)
    topics=b['children']
    for j,t in enumerate(topics):
        y=cy-(len(topics)-1)*19+j*38
        start=bx if left else bx+bw
        end=tx+tw if left else tx
        svg.append(f'<path d="M {start} {cy} C {(start+end)/2} {cy} {(start+end)/2} {y} {end} {y}" fill="none" stroke="{color}" stroke-width="1.4" opacity=".55"/>')
        svg.append(f'<rect x="{tx}" y="{y-15}" width="{tw}" height="30" rx="6" fill="#ffffff"/>')
        svg.append(f'<text x="{tx+12}" y="{y+6}" class="topic">{E(t["title"])}</text>')
        edge(start,cy,end,y,color)
        rect(tx,y-15,tw,30,t['title'],'#344354',fs=16)
svg+=['<line x1="65" y1="1300" x2="1775" y2="1300" stroke="#d4d8da"/>',
      f'<text x="65" y="1337" class="muted">完整交互版：{len(nodes)} 个知识节点 · 逐层展开 · 命令搜索 · 原文回溯</text>',
      '<text x="65" y="1368" class="muted">记忆边界：复制 ≠ 分片；原子执行 ≠ 回滚；加锁 ≠ 幂等；缓存 ≠ 核心账务事实。</text>','</svg>']
(OUT/'redis-overview.svg').write_text('\n'.join(svg),encoding='utf-8')

# Editable Excalidraw overview. Use ordinary native shapes/text, no raster embed.
elements=[]
def base(kind,idx,x,y,w,h,color,bg):
    return dict(id=f'e{idx}',type=kind,x=x,y=y,width=w,height=h,angle=0,
                strokeColor=color,backgroundColor=bg,fillStyle='solid',strokeWidth=1,
                strokeStyle='solid',roughness=0,opacity=100,groupIds=[],frameId=None,
                roundness={'type':3} if kind=='rectangle' else None,seed=idx+1,version=1,
                versionNonce=idx+11,isDeleted=False,boundElements=None,updated=0,link=None,locked=False)
for item in scene:
    i=len(elements)
    if item['type']=='edge':
        x,y=item['x1'],item['y1']; dx=item['x2']-x;dy=item['y2']-y
        el=base('line',i,x,y,abs(dx),abs(dy),item['color'],'transparent')
        el.update(points=[[0,0],[dx*.5,0],[dx*.5,dy],[dx,dy]],startBinding=None,endBinding=None,startArrowhead=None,endArrowhead=None,lastCommittedPoint=None)
        elements.append(el)
    else:
        el=base('rectangle',i,item['x'],item['y'],item['w'],item['h'],item['color'],item['bg'])
        gid=f'g{i}';el['groupIds']=[gid];elements.append(el)
        fs=item['fs']; lines=item['text'].splitlines(); h=fs*1.25*len(lines)
        el=base('text',i+1,item['x']+12,item['y']+(item['h']-h)/2,item['w']-24,h,item['color'],'transparent')
        el.update(text=item['text'],originalText=item['text'],fontSize=fs,fontFamily=2,textAlign='center',verticalAlign='middle',containerId=None,autoResize=False,lineHeight=1.25,baseline=fs,groupIds=[gid])
        elements.append(el)
(OUT/'redis-overview.excalidraw').write_text(json.dumps(dict(type='excalidraw',version=2,source='local-redis-study-map',elements=elements,appState={'viewBackgroundColor':'#f6f5f1','gridSize':None},files={}),ensure_ascii=False),encoding='utf-8')

template=(OUT/'template.html').read_text(encoding='utf-8')
# Prevent embedded source text from closing a script tag.
embedded=json.dumps(payload,ensure_ascii=False).replace('<','\\u003c').replace('>','\\u003e').replace('&','\\u0026')
# The overview is real inline SVG, visible even if scripts cannot initialize.
static_map='\n'.join(svg).replace('width="1840" height="1400"', 'width="100%" height="100%" role="img" aria-label="Redis 学习静态总览"', 1)
(OUT/'index.html').write_text(template.replace('__PAYLOAD__',embedded).replace('__STATIC_MAP__',static_map),encoding='utf-8')
print(json.dumps({'nodes':len(nodes),'sources':len(sources),'max_depth':max(x['depth'] for x in nodes),'output':str(OUT)},ensure_ascii=False))
