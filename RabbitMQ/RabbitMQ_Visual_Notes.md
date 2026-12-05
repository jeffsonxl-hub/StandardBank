# RabbitMQ 学习笔记（15 章详解 · Java 原生客户端图解版）

课程：[1小时学会RabbitMQ！快速掌握RabbitMQ的使用与原理实战](https://www.bilibili.com/video/BV1Am4y1z7Tu/)（2023-03-29）。

**来源与限制**：已读取原视频的全部 15 节标题及时间，但无法播放或转录各节音视频，页面没有可读取的字幕或课程总结。因此，下文是按原目录编写的技术参考笔记，不是逐节观看后得到的讲稿。命令、代码和银行案例均为补充示例，未实际执行测试，也不能保证与讲师演示完全一致。第 14 节另附版本更新说明。

**本次新增来源**：用户提供的第 7 节代码截图，确认讲师使用 `channel.exchangeDeclare`、`channel.queueDeclare` 及逐参数中文注释；其余章节仍只有目录可核实。以下扩写与图示属于教学参考，不冒充原视频内容。

**图解增强说明**：新增图示均为基于课程目录和原有参考笔记的解释性补充，并非从视频截取。本版使用真实 PNG 配图，不需要 Mermaid 插件。请将 Markdown 与 images 文件夹放在同一目录。橙色代表交换机，绿色代表消息路径或队列，蓝色代表客户端或服务，灰色虚线代表未匹配路径或反馈（按图中标签理解）。

## 01 大纲介绍（02:07）

学习路线：消息队列概念 → RabbitMQ 安装 → AMQP 工作模型 → 生产与消费 → 四类交换机 → 集群 → 镜像队列 → HAProxy。

学习目标：能描述消息流向；能够独立创建交换机、绑定和队列；能编写 Java 生产者与消费者；理解节点故障和队列副本的区别。

### 学习地图
![图 01：机制示意图](images/fig_01.png)
自测：能够不看代码说明消息从发布到消费的完整路径。


## 02 什么是消息队列（01:08）

MQ 是应用间传递消息的中间件。生产者提交消息，消费者独立处理，双方不必同时在线或进行同步调用（前提是消息正确入队并被保留）。

- Producer：消息生产者。
- Broker：接收、路由、管理消息的服务端。
- Consumer：消费消息的应用。
- Queue：保存待处理消息的队列。

同步 HTTP 调用通常要求请求方等待响应；异步 MQ 将任务提交与任务处理分离，但仍须设计结果查询、失败处理及最终一致性。

### 同步与异步对照
![图 02：机制示意图](images/fig_02.png)
发布确认不等于业务结果。队列为空时消费者可以等待；消费者暂时离线时消息可在符合保留策略的队列中等待。自测：异步调用如何向用户返回最终结果？


## 03 消息队列有哪些作用和应用场景（04:28）

| 作用 | 说明 | 示例 |
|---|---|---|
| 异步处理 | 非即时任务交由后台处理 | 转账后发送通知 |
| 服务解耦 | 生产者不直接依赖每一个消费者 | 交易事件分发给审计和通知服务 |
| 削峰填谷 | 将突发流量暂存，按处理能力消费 | 批量通知 |

代价：系统复杂性增加、消息积压、重复投递、顺序问题、数据一致性和监控问题。削峰不是无限缓存，应设置容量限制与过载策略。

### 三类典型架构
![图 03：机制示意图](images/fig_03.png)
- 异步：非核心通知不阻塞转账响应，但核心扣款不能仅凭消息发送成功就认定完成。
- 解耦：新增审计消费者时，可新增绑定队列，而不必让生产者直接调用审计 API。
- 削峰：假设每秒流入 1000 条、消费 600 条，持续 10 秒会积压 4000 条（简化计算）。应监控积压年龄、容量和恢复时间。

自测：消费者不可用时如何保证恢复后继续处理？


## 04 认识 RabbitMQ（01:54）

RabbitMQ 是使用 Erlang 实现的消息代理，支持 AMQP 0-9-1 等协议。它使用交换机和绑定实现灵活路由，并提供消费者确认、持久化等机制。

RabbitMQ 与 Kafka：RabbitMQ 通常用于任务队列及灵活路由，Kafka 通常用于持久事件日志、按分区顺序处理以及历史事件回放。不能简单认为某一种适用于所有场景。

### RabbitMQ 与 Kafka 技术选型
| 维度 | RabbitMQ 普通队列 | Kafka |
|---|---|---|
| 路由 | Exchange + Binding | Topic + Partition |
| 消费进度 | ACK 后移除已确认消息 | 消费组 Offset |
| 历史重放 | 普通队列不是历史日志 | 在保留期内可以重放 |
| 常见用途 | 任务分发、灵活路由 | 事件流、日志、数据管道 |
| 并行机制 | 多消费者竞争消费 | 同组消费者分配分区 |

RabbitMQ Streams 与普通队列语义不同，表格不覆盖 Streams。自测：为什么审计历史事件回放可能更适合 Kafka？


### 两种消息模型的区别（补充图解）

![图 04：机制示意图](images/fig_04.png)

普通 RabbitMQ 队列的已确认消息通常不再供其他消费者读取；Kafka 的消费进度与日志保留相互独立，可在保留期内重新读取。RabbitMQ Streams 不属于上图的普通队列模型。


## 05 安装 RabbitMQ（07:25）

以下为 Docker Desktop 本地实验示例；若已有 RabbitMQ 实例，请不要重复占用端口。

```powershell
docker run -d --name rabbitmq-study -p 127.0.0.1:5672:5672 -p 127.0.0.1:15672:15672 -e RABBITMQ_DEFAULT_USER=lab -e RABBITMQ_DEFAULT_PASS=labpass rabbitmq:4-management
docker logs rabbitmq-study
docker exec rabbitmq-study rabbitmq-diagnostics ping
```

- 5672：默认 AMQP 非 TLS 端口；15672：启用管理插件后的 HTTP 管理端口。
- 打开 http://localhost:15672，使用 lab / labpass（仅本地实验）。
- 管理界面观察 Connections、Channels、Exchanges、Queues and Streams、Admin。
- Virtual Host 隔离资源；用户需要相应的 configure/write/read 权限。
- 生产环境应固定镜像版本、配置数据卷、独立凭证和 TLS，不使用上述实验密码。

验收：诊断返回成功，管理界面可登录，能够创建测试队列。

### 管理界面操作步骤
1. 在 Admin 检查用户、Virtual Host 和权限。
2. 在 Exchanges 创建 direct exchange `xc_exchange_name`，Durable 选 Yes，Auto delete 选 No。
3. 在 Queues 创建 `xc_queue_name`，Durable 选 Yes。
4. 在 Exchange 的 Bindings 中绑定目标队列，Routing key 填 `xc_routing_key`。
5. 使用 Publish message 发送测试消息，在 Queue 中查看 Ready；Get messages 可用于调试，注意所选确认模式会影响消息是否删除。

若本地已有银行实验环境，使用独立 vhost 或独立命名，避免污染已有队列。


### 本地 Docker 部署与端口映射（补充图解）

![图 05：机制示意图](images/fig_05.png)

端口映射负责主机与容器间的访问；数据卷是另一回事。前文的临时容器命令并未显式配置命名数据卷。


## 06 RabbitMQ 工作原理（03:13）

![图 06：机制示意图](images/fig_06.png)

- Connection：TCP 连接；Channel：在连接上复用的逻辑通道。
- Exchange：根据绑定规则决定消息进入哪些队列；通常不负责保存待消费消息。
- Queue：暂存消息。Binding 关联交换机与队列；Routing Key 由生产者提供。
- 默认交换机名称为空字符串，它按队列名称进行路由。
- 同一队列的多个消费者通常竞争消费；不同队列可以分别收到同一事件的副本。

流程：连接 → 声明拓扑 → 发布 → 路由 → 入队 → 投递 → 业务处理 → ACK。没有匹配绑定时需考虑 mandatory 返回等机制，不能假设消息必然入队。

### 连接层和资源层
![图 07：机制示意图](images/fig_07.png)
一个 Connection 可以复用多个 Channel；避免多个线程无协调地共享同一个 Channel。声明拓扑时同名资源属性必须一致，否则可能触发 PRECONDITION_FAILED 并关闭 Channel。

| 指标 | 含义 |
|---|---|
| Ready | 等待投递的消息 |
| Unacked | 已投递但尚未确认 |
| Total | Ready + Unacked |

自测：Exchange 是否存储业务消息？为什么同一个队列有两个消费者时不是广播？


### 竞争消费与独立订阅（补充图解）

![图 08：机制示意图](images/fig_08.png)

竞争消费图中的消息分配只是示意，实际取决于消费者状态、prefetch 等因素，不承诺严格交替。


## 07 生产者代码（14:20）

### 截图确认的代码风格与参数
截图中使用 `channel.exchangeDeclare("xc_exchange_name", BuiltinExchangeType.DIRECT, true, false, null)`，并对五个参数逐项注释。`queueDeclare` 截图只显示四个已输入参数，调用尚未完成；下面补齐第五个参数 `null`。Routing Key 和消息内容是自编实验值。

Maven 添加 `com.rabbitmq:amqp-client` 依赖，版本请选项目兼容的受支持 5.x 版本。两个类分别放在 Producer.java 和 ConsumerApp.java 中。

```java
import com.rabbitmq.client.*;
import java.nio.charset.StandardCharsets;

public class Producer {
    public static void main(String[] args) throws Exception {
        // 1. 创建连接工厂，配置 Broker 地址、AMQP 端口、虚拟主机和凭据。
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);
        factory.setVirtualHost("/");
        factory.setUsername("lab");
        factory.setPassword("labpass"); // 仅本地实验

        // 2. 创建 TCP Connection，在连接中建立逻辑 Channel。
        // try-with-resources 在发送完成后自动释放资源。
        try (Connection connection = factory.newConnection();
             Channel channel = connection.createChannel()) {
            /**
             * 3. 创建交换机
             * 参数1：exchange —— 交换机名称。
             * 参数2：type —— direct、fanout、topic 或 headers。
             * 参数3：durable —— true 表示交换机元数据持久化。
             * 参数4：autoDelete —— false 表示不因绑定被移除而自动删除。
             * 参数5：arguments —— 额外参数，例如 alternate-exchange。
             *         此处无额外参数，传 null。
             */
            channel.exchangeDeclare("xc_exchange_name",
                BuiltinExchangeType.DIRECT, true, false, null);

            /**
             * 4. 创建队列
             * 参数1：queue —— 队列名称。
             * 参数2：durable —— true 表示队列声明可跨重启保留。
             *         注意：不等于队列中所有消息都自动持久化。
             * 参数3：exclusive —— false 表示不限于声明它的连接使用。
             *         true 时由声明连接独占，连接关闭后队列删除。
             * 参数4：autoDelete —— false 表示不因最后一个消费者离开而自动删除。
             * 参数5：arguments —— TTL、死信交换机、队列类型等额外配置。
             */
            channel.queueDeclare("xc_queue_name", true, false, false, null);

            /**
             * 5. 绑定队列与交换机
             * 参数1：目标 Queue；参数2：源 Exchange；
             * 参数3：Binding Key，direct 模式要求与消息 Routing Key 精确匹配。
             */
            channel.queueBind("xc_queue_name", "xc_exchange_name", "xc_routing_key");

            // 6. 开启发布确认（可靠性补充，不代表视频已讲授）。
            channel.confirmSelect();
            // mandatory=true 时，不可路由消息通过 Return 回调返回。
            channel.addReturnListener(returned ->
                System.err.println("Unroutable: " + returned.getReplyText()));

            /**
             * 7. 发布消息
             * 参数1：Exchange 名称。
             * 参数2：Routing Key，由 Exchange 用于路由。
             * 参数3：mandatory —— true 时无匹配队列会触发 Return。
             * 参数4：props —— 消息属性，PERSISTENT_TEXT_PLAIN 表示持久文本消息。
             * 参数5：body —— 消息体，使用 UTF-8 编码为字节数组。
             */
            channel.basicPublish("xc_exchange_name", "xc_routing_key", true,
                MessageProperties.PERSISTENT_TEXT_PLAIN,
                "Hello RabbitMQ".getBytes(StandardCharsets.UTF_8));
            // 等待 Broker 发布确认；不等于消费者已处理，也不等于一定成功路由。
            channel.waitForConfirmsOrDie(5000);
        }
    }
}
```

### 执行顺序
![图 09：机制示意图](images/fig_09.png)
验收：没有消费者时，每成功路由一条消息，Ready 增加 1。把 key 改为 `wrong_key`，预期触发 Return，Ready 不增加。生产代码需将 Return 与对应发布关联，不能只打印错误。

### 发布确认、路由与消费确认的边界（补充图解）

![图 10：机制示意图](images/fig_10.png)

发布确认不能代替不可路由返回检查，也不能证明消费者业务成功。具体确认时间取决于队列类型和持久化设置。


## 08 消费者代码（04:51）

```java
import com.rabbitmq.client.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;

public class ConsumerApp {
    public static void main(String[] args) throws Exception {
        // 1. 连接同一个 Broker 与 Virtual Host。
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost("localhost");
        factory.setPort(5672);
        factory.setVirtualHost("/");
        factory.setUsername("lab");
        factory.setPassword("labpass");
        try (Connection connection = factory.newConnection();
             Channel channel = connection.createChannel()) {
            // 2. 声明相同队列；参数必须与生产者保持一致。
            channel.queueDeclare("xc_queue_name", true, false, false, null);
            // 3. 限制每个消费者未确认的消息数量为 1。
            channel.basicQos(1);

            // 4. 定义消息回调：每次收到投递时执行。
            DeliverCallback deliverCallback = (consumerTag, delivery) -> {
                // consumerTag 标识订阅；deliveryTag 标识当前 Channel 中的投递。
                long deliveryTag = delivery.getEnvelope().getDeliveryTag();
                String message = new String(delivery.getBody(), StandardCharsets.UTF_8);
                // 此处仅打印；真实银行业务应先完成幂等业务事务。
                System.out.println("Received: " + message);
                /** basicAck 参数：
                 * 1. deliveryTag：当前投递编号，必须在对应 Channel 确认。
                 * 2. multiple：false 只确认当前消息；true 批量确认截至该编号的投递。
                 */
                channel.basicAck(deliveryTag, false);
            };
            // Broker 取消订阅时的回调。
            CancelCallback cancelCallback = tag -> System.out.println("Cancelled: " + tag);
            /** basicConsume 参数：
             * 1. queue：消费队列名称。
             * 2. autoAck：false 表示业务完成后手动确认。
             * 3. deliverCallback：收到消息的处理函数。
             * 4. cancelCallback：订阅被取消时的处理函数。
             */
            channel.basicConsume("xc_queue_name", false, deliverCallback, cancelCallback);
            // 保持主线程存活，否则 try 块结束就会关闭连接。
            new CountDownLatch(1).await();
        }
    }
}
```

![图 11：机制示意图](images/fig_11.png)
- `basicNack(tag, false, true)`：拒绝并请求重新入队，持续失败会形成循环，不能无限重试。
- `basicNack(tag, false, false)`：不重新入队，配置了 DLX 时可进行死信路由，否则可能被丢弃。
- 消费失败处理属于可靠性补充；本例只演示正常消费。

验收：先运行 Producer，再运行 ConsumerApp，控制台输出 Hello RabbitMQ，Ready 与 Unacked 最终归零。

### 消息生命周期与故障分支（补充图解）

![图 12：机制示意图](images/fig_12.png)

### Prefetch 与背压（补充图解）

![图 13：机制示意图](images/fig_13.png)

prefetch 控制未确认投递数量，不代表业务接口限流，也不是整个队列的容量上限。


## 09 交换机 direct（07:04）

以下四节的 Java 片段均放在第 7 节建立 Connection 和 Channel 的 try 块内执行，替换原拓扑及发布代码；不是单独的完整类。建议先停止消费者以观察 Ready 数量。

Direct Exchange 按 Routing Key 与 Binding Key 的完全匹配进行路由。相同 key 的多个绑定队列均可收到消息。

```java
// 创建 Direct 交换机：名称、类型、持久化、自动删除、额外参数。
channel.exchangeDeclare("study.direct", BuiltinExchangeType.DIRECT, true, false, null);
// 声明队列：名称、durable、exclusive、autoDelete、arguments。
channel.queueDeclare("study.pay", true, false, false, null);
// 建立绑定：队列、交换机、绑定 key（可另传 arguments）。
channel.queueBind("study.pay", "study.direct", "pay");
// 发布：交换机、routing key、消息属性、字节数组。
channel.basicPublish("study.direct", "pay", null, "payment".getBytes(java.nio.charset.StandardCharsets.UTF_8));
```

实验：发布 pay 和 refund，只有 pay 匹配当前绑定。适合按明确事件类别分发任务。

### 路由示意图
![图 14：机制示意图](images/fig_14.png)
| 发布 key | 绑定 pay | 绑定 refund |
|---|---|---|
| pay | 收到 | 不收到 |
| refund | 不收到 | 收到 |
| pay.success | 不收到 | 不收到 |



## 10 交换机 fanout（05:11）

Fanout Exchange 忽略 Routing Key，向所有绑定队列发送消息。

```java
// 声明交换机：名称、类型、durable、autoDelete、arguments。
channel.exchangeDeclare("study.fanout", BuiltinExchangeType.FANOUT, true, false, null);
// 声明队列：名称、durable、exclusive、autoDelete、arguments。
channel.queueDeclare("study.audit", true, false, false, null);
// 声明队列：名称、durable、exclusive、autoDelete、arguments。
channel.queueDeclare("study.notice", true, false, false, null);
// 建立绑定：队列、交换机、绑定 key（可另传 arguments）。
channel.queueBind("study.audit", "study.fanout", "");
// 建立绑定：队列、交换机、绑定 key（可另传 arguments）。
channel.queueBind("study.notice", "study.fanout", "");
// 发布：交换机、routing key、消息属性、字节数组。
channel.basicPublish("study.fanout", "", null, "completed".getBytes(java.nio.charset.StandardCharsets.UTF_8));
```

验收：两条队列各收到一份消息。银行示例：交易完成后分别触发审计和通知。

### 路由示意图
![图 15：机制示意图](images/fig_15.png)
每个绑定队列独立收到一份消息；若通知队列中有两个消费者，则两者竞争处理，而不是各收到一份。发送任意 routing key 后结果不变。


## 11 交换机 topic（06:41）

Routing Key 由点分隔的单词组成，Binding Key 可使用 `*`（恰好一个单词）和 `#`（零个或多个单词）。

| Binding Key | Routing Key | 匹配 |
|---|---|---|
| transfer.* | transfer.completed | 是 |
| transfer.* | transfer.completed.sms | 否 |
| transfer.# | transfer.completed.sms | 是 |
| transfer.# | transfer | 是 |

```java
// 声明交换机：名称、类型、durable、autoDelete、arguments。
channel.exchangeDeclare("study.topic", BuiltinExchangeType.TOPIC, true, false, null);
// 声明队列：名称、durable、exclusive、autoDelete、arguments。
channel.queueDeclare("study.transfer", true, false, false, null);
// 建立绑定：队列、交换机、绑定 key（可另传 arguments）。
channel.queueBind("study.transfer", "study.topic", "transfer.#");
// 发布：交换机、routing key、消息属性、字节数组。
channel.basicPublish("study.topic", "transfer.completed", null, new byte[]{1});
```

应用：按业务域和事件类型订阅消息。命名应稳定并避免把敏感数据放在 routing key 中。

### 路由示意图
![图 16：机制示意图](images/fig_16.png)
| Binding key | transfer.completed | transfer.completed.sms | transfer |
|---|---|---|---|
| transfer.* | 是 | 否 | 否 |
| transfer.# | 是 | 是 | 是 |
| #.sms | 否 | 是 | 否 |



## 12 交换机 headers（11:00）

Headers Exchange 根据消息属性中的 headers 进行匹配，不依赖 Routing Key。`x-match=all` 要求全部指定条件匹配，`any` 要求至少一个条件匹配。

```java
// 声明交换机：名称、类型、durable、autoDelete、arguments。
channel.exchangeDeclare("study.headers", BuiltinExchangeType.HEADERS, true, false, null);
// 声明队列：名称、durable、exclusive、autoDelete、arguments。
channel.queueDeclare("study.high", true, false, false, null);
// 建立绑定：队列、交换机、绑定 key（可另传 arguments）。
channel.queueBind("study.high", "study.headers", "",
    java.util.Map.of("x-match", "all", "region", "CN", "level", "high"));
AMQP.BasicProperties props = new AMQP.BasicProperties.Builder()
    .headers(java.util.Map.of("region", "CN", "level", "high"))
    .build();
// 发布：交换机、routing key、消息属性、字节数组。
channel.basicPublish("study.headers", "", props, new byte[]{1});
```

实验：改变 region 或 level；比较 all/any 的路由差异。注意属性的数据类型也需要匹配。

### 路由示意图
![图 17：机制示意图](images/fig_17.png)
| 消息属性 | all | any |
|---|---|---|
| CN / high | 是 | 是 |
| CN / low | 否 | 是 |
| US / high | 否 | 是 |
| US / low | 否 | 否 |

### 四类交换机速查

![四种 Exchange 简洁对照图](images/exchange_comparison.png)

| 类型 | 匹配规则 | 典型用途 |
|---|---|---|
| direct | 精确 key | 明确类别的任务 |
| fanout | 全部绑定队列 | 广播事件 |
| topic | 通配符 | 按业务域订阅 |
| headers | 消息头条件 | 多属性路由 |



### 交换机选型决策树（补充图解）

![图 18：机制示意图](images/fig_18.png)

这是常见需求下的选型思路，不是强制规则；最终取决于业务拓扑、路由规则及维护成本。


## 13 RabbitMQ 集群搭建（14:07）

多个 RabbitMQ 节点组成集群，可共享拓扑及相关元数据。节点间需要可解析的名称、网络连通、兼容版本和一致的 Erlang cookie。集群本身不等于所有队列的消息都具有副本。

传统手工组集群的基本流程（示意，在新建且无业务数据的节点执行，具体命令依版本及部署方式核实）：

```bash
rabbitmqctl stop_app
rabbitmqctl reset
rabbitmqctl join_cluster rabbit@rabbit1
rabbitmqctl start_app
rabbitmqctl cluster_status
```

警告：reset 会清除节点本地数据和集群信息，不可在生产环境随意执行。现代版本和 Kubernetes 部署建议参考官方 Cluster Operator 与对应版本的组集群文档。

验收：节点列表正确；确认节点之间可见同一拓扑；另外验证队列类型和副本分布。

### 集群结构
![图 19：机制示意图](images/fig_19.png)
节点加入集群前检查 hostname、Erlang cookie、版本、节点间通信。常见端口包括 4369（epmd）、25672（默认节点间分布式通信）；按实际配置及网络策略核实。客户端连接任意健康节点不代表队列有消息副本。自测：普通队列所在节点失效，其他节点是否一定能提供该队列的消息？


### 集群元数据与队列副本不是一回事（补充图解）

![图 20：机制示意图](images/fig_20.png)

即使其他节点健康，也不能凭集群节点数推断任意队列都有三份消息数据。


## 14 镜像队列（04:44）

课程标题对应旧版 Classic Mirrored Queue：通过镜像副本提供队列层的故障恢复能力。它与普通集群共享元数据是两件事。

**版本更新：RabbitMQ 4.0 已移除 Classic Queue Mirroring；现在应学习 Quorum Queue。** Quorum Queue 基于 Raft，通过多数派复制与选举实现一致性及故障容忍。三副本且多数派正常时通常可以容忍一个副本节点故障。

```java
// 声明队列：名称、durable、exclusive、autoDelete、arguments。
channel.queueDeclare("study.quorum", true, false, false,
    java.util.Map.of("x-queue-type", "quorum"));
```

应使用新队列名称，不能靠重复声明改变现有队列类型。单节点实验不具备真正的多节点容错能力。高可用实验：三节点建队列，验证副本数、发布确认、停止一个节点后的恢复及多数派失效表现。

参考：https://www.rabbitmq.com/docs/quorum-queues

### Quorum Queue 多数派复制示意
![图 21：机制示意图](images/fig_21.png)
三副本时多数派为 2；只剩一个副本可用时无法继续保证多数派写入。传统镜像队列与 Quorum Queue 不要混用旧版策略。自测：三节点集群只有一个队列副本时是否具备同样的容错能力？


### Quorum Queue 故障与多数派（补充图解）

![图 22：机制示意图](images/fig_22.png)

两副本可通信是三副本组继续取得多数派的必要条件；选举和恢复期间可能出现短暂不可用，不能假定无中断。


## 15 搭建 HAProxy（06:26）

HAProxy 位于客户端与多个 RabbitMQ 节点之间，为 AMQP TCP 连接提供统一入口及健康检查。它不负责消息复制，也不能自动恢复已经断开的客户端连接。

示例配置（后端主机名应能解析）：

```haproxy
defaults
    mode tcp
    timeout connect 5s
    timeout client 1h
    timeout server 1h

frontend rabbitmq_front
    bind *:5672
    default_backend rabbitmq_nodes

backend rabbitmq_nodes
    balance roundrobin
    server rabbit1 rabbit1:5672 check
    server rabbit2 rabbit2:5672 check
    server rabbit3 rabbit3:5672 check
```

验证：通过代理建立多条连接，停止一个后端节点，检查新连接是否避开故障节点，验证应用重新连接及未确认消息处理。TCP 健康检查不等于业务健康；生产环境还须避免代理自身的单点故障，配置 TLS 及监控。

### 统一入口架构
![图 23：机制示意图](images/fig_23.png)
负载均衡单位通常是 TCP 连接，不是单条消息。客户端应具备重连、恢复拓扑和处理未确认发布的能力。自测：HAProxy 是否能代替 Quorum Queue？


---

# 附录：银行 Senior Technical Lead 面试补充（非原视频已验证内容）

| 主题 | 核心要求 |
|---|---|
| Publisher Confirm | 区分发送确认、不可路由返回和消费确认；失败后重发可能重复 |
| 消息持久化 | durable 队列与持久消息配合确认机制；不能承诺所有故障下零丢失 |
| 幂等性 | 使用业务事件 ID 与数据库唯一约束，在同一事务中完成去重和业务更新 |
| Retry / DLQ | 区分暂时故障与永久失败，有限退避重试、告警和人工处理 |
| Transactional Outbox | 业务更新与 outbox 记录同一数据库事务提交，后台可靠发布 |
| 顺序 | 多消费者、重投递等可能改变实际完成顺序；按业务键设计 |
| 可观测性 | Ready、Unacked、publish/ack rate、连接数、磁盘内存告警、重试和死信 |

## 综合练习：转账完成事件

1. Transfer Service 在同一数据库事务提交转账结果与 outbox 事件。
2. Worker 将事件发布到 topic exchange，routing key 为 `transfer.completed`。
3. 审计、通知服务各有独立队列，分别消费。
4. 消费者根据 eventId 幂等处理，业务事务提交后 ACK。
5. 模拟 Broker 不可用、消费者处理后 ACK 前退出、重复投递、无匹配路由、消息积压等异常。

## 消息可靠性与银行业务（补充图解）

### Transactional Outbox 与幂等消费

![图 24：机制示意图](images/fig_24.png)

Worker 可能在发布成功后、标记已发送前崩溃，因此仍可能重复发布；消费者必须按 eventId 幂等。审计库唯一约束应与业务写入处于同一事务。这里展示的是转账完成后的事件传递，不是使用 MQ 直接保证跨账户扣款原子性。

### 有限重试与死信处理

![图 25：机制示意图](images/fig_25.png)

重试转交应确认成功后再确认原投递，或采用满足可靠性要求的死信机制；不能先 ACK 再不可靠地发送重试消息。重试次数、退避时间和人工处理流程按业务要求设计。

### HAProxy 与队列复制的职责区别

![图 26：机制示意图](images/fig_26.png)

示意中 Broker 1 为某个 Quorum Queue 的 Leader；它不一定是客户端连接的节点。HAProxy 负责连接分流，RabbitMQ 负责队列复制，应用负责重连和未确认消息处理。


## 官方补充阅读入口

- Java 教程：https://www.rabbitmq.com/tutorials
- Exchange：https://www.rabbitmq.com/docs/exchanges
- Confirm 与 ACK：https://www.rabbitmq.com/docs/confirms
- 集群：https://www.rabbitmq.com/docs/clustering
- Quorum Queue：https://www.rabbitmq.com/docs/quorum-queues
- 旧镜像队列迁移：https://blog.rabbitmq.com/blog/2023/03/02/quorum-queues-migration

除 Quorum Queue 版本更新已查询官方资料外，以上其他链接作为后续阅读入口；代码均为独立教学示例，并非视频原始代码。
