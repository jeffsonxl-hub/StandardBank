# Kubernetes 学习指南：Java 后端全栈开发与 Senior Technical Lead

> 课程来源：[B站《全200集完整版 Kubernetes 系统精讲教程》](https://www.bilibili.com/video/BV1VJKZ6TEKz/)。依据当前页面可读取的第1～16章课程目录筛选，并非逐一观看全部视频。本文的 Mermaid 图示可在支持 Mermaid 的 Markdown 编辑器中渲染。

这套课程除了讲解 Kubernetes 本身，还花费大量篇幅使用 Golang + Vue 开发 Kubernetes 可视化管理平台。作为 Java 后端全栈开发人员，没有必要从头到尾学习所有视频。

结合银行 Senior Technical Lead 面试目标，以及已经学习过的 Spring Boot、Redis、Kafka、RabbitMQ、Kong 等技术，建议将 Kubernetes 学习定位为：

- 能够独立完成微服务的容器化、部署与发布。
- 理解 Kubernetes 各个核心组件的工作原理。
- 能够设计高可用、安全、可扩展的微服务部署方案。
- 能够定位生产环境中的常见故障。
- 能够指导团队完成应用开发、部署与持续交付。

而不是成为 Kubernetes 平台开发专家或专业运维工程师。

## 一、整套视频课程学习优先级

| 章节 | 主要内容 | 学习建议 |
|---|---|---|
| 第1章 | Docker、Dockerfile、Docker Compose | 必须掌握 |
| 第2章 | K8s 架构、集群搭建 | 必须掌握核心原理 |
| 第3章 | Golang、Vue、CI/CD 项目 | 选择性学习 |
| 第4章 | Pod 定义、健康检查、卷挂载 | 必须掌握 |
| 第5章 | Pod 管理平台接口开发 | 跳过 |
| 第6章 | Kubernetes 调度机制 | 必须掌握核心原理 |
| 第7章 | Node 调度接口开发 | 跳过 |
| 第8章 | ConfigMap、Secret | 必须掌握 |
| 第9章 | ConfigMap、Secret 接口开发 | 跳过 |
| 第10章 | Volume、PV、PVC、StorageClass | 必须掌握核心内容 |
| 第11章 | 存储管理平台开发 | 跳过 |
| 第12章 | Service、Ingress、服务发现 | 必须重点掌握 |
| 第13章 | Service、Ingress 接口开发 | 跳过 |
| 第14章 | Deployment、StatefulSet、Job 等 | 必须重点掌握 |
| 第15章 | Workload 管理平台开发 | 跳过 |
| 第16章 | 认证、授权、X509 证书 | 必须掌握核心原理 |

**第5、7、9、11、13、15章基本可以整体跳过。** 这些章节主要讲如何通过代码调用 Kubernetes API 并开发可视化管理平台，而不是如何将业务微服务部署到 Kubernetes。

## 二、具体哪些视频必须看？

### 1. Docker 基础（第1章）

| 视频编号 | 内容 | 建议 |
|---|---|---|
| 1-3 | Docker 与虚拟机 | 理解区别 |
| 1-4 | Docker 安装与配置 | 已安装可跳过 |
| 1-5～1-7 | Docker 常用命令 | 必须 |
| 1-8～1-10 | Dockerfile 编写 | 必须 |
| 1-11 | Docker Compose | 必须 |

**掌握标准：** 能够将自己开发的 Spring Boot 应用打包成 Docker Image，并通过容器运行。

```mermaid
flowchart TD
    A[Spring Boot Application / Java / Maven] --> B[JAR + Dockerfile]
    B -->|docker build| C[Docker Image]
    C -->|docker run| D[Container：应用运行实例]
    C -->|docker push| E[Registry]
```

还需要知道 Image、Container、Registry、Volume、Network 之间的关系。

### 2. Kubernetes 架构（第2章）

| 视频编号 | 内容 | 建议 |
|---|---|---|
| 2-2 | K8s 适用场景 | 必须 |
| 2-3 | K8s 架构设计 | 重点 |
| 2-4 | Docker 与 K8s 的区别与联系 | 必须 |
| 2-5 | Kind 初始化集群 | 可选 |
| 2-6～2-8 | Kubeadm 集群搭建 | 了解即可 |
| 2-9 | Kubernetes 冒烟测试 | 必须 |

你已经在 Windows 上使用 Docker Desktop Kubernetes，因此没有必要花费大量时间重新搭建集群。但是下面的架构必须理解。

```mermaid
flowchart TD
    U[kubectl / CI/CD] --> API
    subgraph CP[Control Plane]
        API[API Server] <--> ETCD[etcd]
        S[Scheduler] <--> API
        C[Controller Manager] <--> API
    end
    API <--> K1
    API <--> K2
    subgraph N1[Worker Node 1]
        K1[Kubelet] --> R1[Container Runtime]
        R1 --> P1[Pod 1]
        R1 --> P2[Pod 2]
        V1[Service 网络组件]
    end
    subgraph N2[Worker Node 2]
        K2[Kubelet] --> R2[Container Runtime]
        R2 --> P3[Pod 3]
        R2 --> P4[Pod 4]
        V2[Service 网络组件]
    end
```

| 组件 | 必须理解的职责 |
|---|---|
| API Server | Kubernetes 统一 API 入口 |
| etcd | 保存集群状态和资源信息 |
| Scheduler | 决定 Pod 被调度到哪个 Node |
| Controller Manager | 协调实际状态与期望状态 |
| Kubelet | 管理 Node 上的 Pod 和容器 |
| Container Runtime | 实际运行容器 |
| CoreDNS | 提供集群内部 DNS 解析 |

重点理解：当执行 `kubectl apply -f deployment.yaml` 时，Kubernetes 如何创建并运行应用。

### 3. 项目开发与 CI/CD（第3章）

这一章不要全部学习。

| 视频编号 | 内容 | 建议 |
|---|---|---|
| 3-2～3-3 | Harbor 环境搭建 | 了解 |
| 3-4～3-11 | Golang、Vue、K8s API 集成 | 跳过 |
| 3-12～3-14 | 项目打包发布 | 必须 |
| 3-15 | 持续集成流程梳理 | 重点 |
| 3-16～3-17 | Gogs、Drone 环境搭建 | 跳过 |
| 3-18～3-20 | 流水线及自动发布 | 选择性学习 |

不需要掌握课程使用的每一种 CI/CD 工具，但是必须理解完整的交付过程。

```mermaid
flowchart TD
    A[Git Push：提交代码] --> B[CI Build：编译打包]
    B --> C[Test：自动化测试]
    C --> D[Docker Build：构建镜像]
    D --> E[Registry：上传镜像]
    E --> F[CD Pipeline：部署发布]
    F --> G[Kubernetes：滚动更新]
    G --> H[Validation：健康验证]
    H --> I[Monitoring：持续监控]
```

### 4. Pod（第4章）—— 全部必须掌握

| 视频编号 | 内容 | 重要性 |
|---|---|---|
| 4-2 | Docker Container 与 Pod 区别 | ★★★★★ |
| 4-3～4-5 | Pod 容器定义参数 | ★★★★★ |
| 4-6～4-7 | Pod 健康检查 | ★★★★★ |
| 4-8 | 作用于整个 Pod 的参数 | ★★★★★ |
| 4-9 | Pod 卷挂载 | ★★★★ |

健康检查是后端开发人员特别需要关注的内容。

| Probe | 检查目的 | 失败后的行为 |
|---|---|---|
| Startup Probe | 应用是否完成启动？ | 持续失败：容器被终止，并按重启策略处理 |
| Liveness Probe | 应用是否仍然正常存活？ | 持续失败：触发容器重启（常规 Deployment） |
| Readiness Probe | 应用是否可以接收业务请求？ | 从常规 Service 流量分发中移除，不直接重启容器 |

```mermaid
flowchart TD
    A[Container 启动] --> B{Startup Probe}
    B -->|成功| C[开始 Liveness 和 Readiness 检查]
    B -->|达到失败阈值| D[终止容器并按策略重启]
    C --> E{Liveness Probe}
    C --> F{Readiness Probe}
    E -->|达到失败阈值| D
    E -->|成功| G[继续运行]
    F -->|失败| H[停止向该 Pod 分发常规 Service 流量]
    F -->|成功| I[接收业务请求]
```

另外还要掌握：

- Pod 生命周期、重启策略。
- CPU、Memory 的 Requests 与 Limits。
- Init Container 和 Sidecar 模式。
- 环境变量、端口和 Volume Mount。
- Spring Boot Actuator 与 Kubernetes Probe 的集成。

### 5. 调度机制（第6章）

| 视频编号 | 内容 | 建议 |
|---|---|---|
| 6-2 | 调度器原理 | 必须 |
| 6-3 | nodeName | 了解 |
| 6-4 | nodeSelector | 必须 |
| 6-5～6-7 | Taints & Tolerations | 必须理解 |
| 6-8～6-9 | Node Affinity | 必须理解 |
| 6-10 | Pod Affinity | 了解 |
| 6-11 | Pod Anti-Affinity | 重点 |

对于银行系统，Pod Anti-Affinity 尤其重要，因为同一个微服务的多个副本不应在没有必要的情况下全部集中在一台服务器上。

```mermaid
flowchart LR
    subgraph Risk[存在单点风险]
        subgraph R1[Node 1]
            A1[Payment Pod 1]
            A2[Payment Pod 2]
            A3[Payment Pod 3]
        end
        R2[Node 2：无副本]
    end
    subgraph HA[跨节点部署]
        subgraph H1[Node 1]
            B1[Payment Pod 1]
            B2[Payment Pod 2]
        end
        subgraph H2[Node 2]
            B3[Payment Pod 3]
        end
    end
    style R1 fill:#fce8e6,stroke:#b91c1c,color:#222
    style H1 fill:#e5f5e9,stroke:#15803d,color:#222
    style H2 fill:#e5f5e9,stroke:#15803d,color:#222
```

左侧 Node 1 故障可能导致整个服务不可用；右侧单个 Node 故障后仍有可用副本。可以通过软反亲和性或 Topology Spread Constraints 实现副本分散。理解这些机制即可，不需要深入 Scheduler 源代码。

### 6. ConfigMap 和 Secret（第8章）

**8-2、8-3、8-4 全部必须掌握。**

| ConfigMap | Secret |
|---|---|
| 数据库地址 | 数据库密码 |
| Redis 地址 | API Key |
| Kafka Broker | TLS 私钥 |
| 日志级别 | 认证凭据 |
| 应用配置 | Access Token |

```mermaid
flowchart LR
    C[ConfigMap：非敏感配置] --> P[Spring Boot Pod]
    S[Secret：敏感配置] --> P
    P --> E[环境变量或挂载配置文件]
```

对于 Spring Boot，必须知道怎样通过环境变量或者挂载配置文件，将这些信息注入应用。

银行系统还要特别注意，Secret 的 Base64 编码并不是加密，需要结合访问权限、静态数据加密和外部密钥管理系统。

### 7. 存储机制（第10章）

| 视频编号 | 内容 | 建议 |
|---|---|---|
| 10-2 | EmptyDir | 必须 |
| 10-3 | HostPath | 了解 |
| 10-4 | Downward API | 了解 |
| 10-5～10-6 | ConfigMap、Secret 挂载 | 必须 |
| 10-7 | NFS 环境搭建 | 跳过 |
| 10-8～10-9 | PV、PVC | 重点 |
| 10-10 | NFS Provisioner 安装 | 跳过 |
| 10-11 | StorageClass | 必须理解 |

```mermaid
flowchart TD
    A[Pod：Spring Boot / MySQL / Kafka] --> B[PVC：应用提出存储需求]
    B --> C[PV：实际分配的存储卷]
    C --> D[Physical Storage：Cloud Disk / NFS / Local Disk]
    B -.指定.-> E[StorageClass：动态供应策略]
    E -.通过 Provisioner 创建.-> C
```

核心问题是：当 Pod 被删除、重建或者迁移到其他 Node 时，业务数据如何保留，以及存储类型是否支持跨节点访问。

### 8. Service、Ingress 和服务发现（第12章）

**这一章与你目前学习的 Kong 联系最紧密，优先级非常高。**

| 视频编号 | 内容 | 建议 |
|---|---|---|
| 12-2 | 服务发现原理 | 重点 |
| 12-3 | 端口映射 | 必须 |
| 12-4 | NodePort | 必须 |
| 12-5 | MetalLB、LoadBalancer | 理解原理 |
| 12-6 | Ingress Controller | 必须 |
| 12-7 | Ingress 编排 | 重点 |
| 12-8 | Traefik IngressRoute | 可选 |
| 12-9 | Traefik Middleware | 可选 |
| 12-10 | TLS 证书配置 | 必须理解 |

#### 四种访问方式的区别

```mermaid
flowchart TB
    subgraph A[ClusterIP：集群内部访问]
        A1[Internal Service] --> A2[ClusterIP] --> A3[Pod]
    end
    subgraph B[NodePort：节点 IP 和端口访问]
        B1[External Client] --> B2[Node IP:Port] --> B3[Service] --> B4[Pod]
    end
    subgraph C[LoadBalancer：负载均衡器访问]
        C1[External Client] --> C2[Load Balancer] --> C3[Service] --> C4[Pod]
    end
    subgraph D[Ingress：HTTP/HTTPS 七层路由]
        D1[External Client] --> D2[Ingress Controller] --> D3[Service] --> D4[Pod]
    end
```

| 访问方式 | 典型用途 |
|---|---|
| ClusterIP | 集群内部访问 |
| NodePort | 通过节点 IP 和端口访问 |
| LoadBalancer | 通过负载均衡器访问 |
| Ingress | HTTP/HTTPS 七层路由 |

注意：Ingress 并不是一种 Service Type，而是独立的 HTTP 路由资源；ClusterIP、NodePort 和 LoadBalancer 才是 Service 的类型。图中表示逻辑转发关系，具体数据路径取决于控制器和网络实现。

由于你已经学习 Kong，不需要再深入研究 Traefik 专属配置，可以用 Kong Ingress Controller 完成对应实践。

还必须理解 Kubernetes DNS 服务发现，例如：

```text
http://payment-service:8080
```

同一个 Namespace 中的微服务可以通过 Service 名称进行调用，不需要写死 Pod IP，也不一定需要 Eureka 或其他独立服务注册中心。

### 9. Workloads 工作负载（第14章）

**14-2～14-7 全部建议学习。** 这是整个 Kubernetes 学习过程中最重要的章节之一。

| 视频编号 | 内容 | 典型应用 |
|---|---|---|
| 14-2 | Deployment 编排详解 | Spring Boot、REST API、Web 应用 |
| 14-3～14-4 | StatefulSet 原理及编排 | Kafka、数据库集群等 |
| 14-5 | DaemonSet 编排详解 | 日志采集、节点监控 Agent |
| 14-6 | Job 编排详解 | 一次性批处理、数据迁移 |
| 14-7 | CronJob 编排详解 | 定时报表、对账、清理任务 |

```mermaid
flowchart TD
    subgraph D[Deployment：无状态服务]
        DP[Deployment] --> RS[ReplicaSet]
        RS --> P1[Pod A]
        RS --> P2[Pod B]
        RS --> P3[Pod C]
    end
    subgraph S[StatefulSet：有状态服务]
        ST[StatefulSet] --> S0[Pod-0]
        ST --> S1[Pod-1]
        ST --> S2[Pod-2]
        S0 --> V0[PVC-0]
        S1 --> V1[PVC-1]
        S2 --> V2[PVC-2]
    end
    subgraph DS[DaemonSet：每个符合条件的节点一个副本]
        DA[DaemonSet] --> N1[Node 1 / Pod]
        DA --> N2[Node 2 / Pod]
        DA --> N3[Node 3 / Pod]
    end
    subgraph J[Job：运行至完成]
        JB[Job] --> JP[Task Pod] --> DONE[完成]
    end
    subgraph CJ[CronJob：定时任务]
        CR[CronJob] -->|按计划触发| JJ[Job] --> PP[Task Pod]
    end
```

其中 Deployment 需要达到熟练操作的程度，必须会：

- 创建和更新 Deployment。
- ReplicaSet 与 Pod 的关系。
- Rolling Update（滚动更新）。
- Rollback（版本回滚）。
- Scaling（扩缩容）。
- maxSurge 与 maxUnavailable。
- 应用无损发布的条件。

### 10. 认证与授权（第16章）

目前页面目录中可以读取到：

| 视频编号 | 内容 | 建议 |
|---|---|---|
| 16-1 | 认证与授权流程 | 必须 |
| 16-2 | X509 证书双向认证 | 必须理解 |

除此之外，建议补充学习 RBAC、ServiceAccount、Role、ClusterRole、RoleBinding 和 ClusterRoleBinding。

注意区分 Kubernetes 集群的认证授权与业务系统通过 Kong、Spring Security 实现的用户认证授权。这是两套不同的安全机制。

## 三、课程中还需要额外补充的知识

根据目前可见的课程目录，有一些对于后端开发和 Technical Lead 非常重要的内容没有被单独列出。

| 知识点 | 重要性 | 应掌握的内容 |
|---|---|---|
| HPA | ★★★★★ | 根据指标自动扩缩容 |
| kubectl | ★★★★★ | 部署、查看、修改、排障 |
| Helm | ★★★★★ | 应用安装及多环境配置管理 |
| Troubleshooting | ★★★★★ | 生产环境故障定位 |
| Resource Management | ★★★★★ | CPU、内存限制、OOM |
| Graceful Shutdown | ★★★★★ | 优雅停机、在途请求处理 |
| NetworkPolicy | ★★★★ | 微服务之间的网络访问控制 |
| Observability | ★★★★ | Prometheus、Grafana、日志、Tracing |
| Namespace | ★★★★ | 环境及资源逻辑隔离 |
| PDB | ★★★★ | 自愿中断期间的可用性保障 |
| Gateway API | ★★★★ | 新一代服务流量管理接口 |
| Canary Deployment | ★★★★ | 灰度发布 |
| GitOps / Argo CD | ★★★ | 声明式持续交付 |

官方参考：[Kubernetes 文档](https://kubernetes.io/docs/)、[Helm 文档](https://helm.sh/docs/)、[Kong Kubernetes Ingress Controller 文档](https://developer.konghq.com/kubernetes-ingress-controller/)。

## 四、最终你应该能够搭建的微服务系统

不要把 Kubernetes 作为一门孤立的技术来学习，而是把之前所学的技术全部串联起来。

```mermaid
flowchart TD
    Client[Web / Mobile Client] --> Kong
    Client -.获取 Token.-> Auth
    subgraph K8S[Kubernetes Cluster]
        Kong[Kong Gateway：JWT / Routing / Rate Limit]
        Auth[Auth Server：OAuth2 / OIDC] -.验证所需公钥等信息.-> Kong
        Kong --> AS[Account Service]
        Kong --> PS[Payment Service]
        Kong --> RS[Risk Service]
        subgraph AD[Account Deployment]
            A1[Account Pod 1]
            A2[Account Pod 2]
        end
        subgraph PD[Payment Deployment]
            P1[Payment Pod 1]
            P2[Payment Pod 2]
        end
        subgraph RD[Risk Deployment]
            R1[Risk Pod 1]
            R2[Risk Pod 2]
        end
        AS --> A1 & A2
        PS --> P1 & P2
        RS --> R1 & R2
        AD --> Data
        PD --> Data
        RD --> Data
        subgraph Data[数据与消息基础设施]
            DB[MySQL]
            Cache[Redis]
            MQ[Kafka / RabbitMQ]
        end
        CM[ConfigMap：配置管理]
        SEC[Secret / RBAC：安全控制]
        MON[Monitoring：可观测性]
    end
```

这是银行转账微服务学习实验的示意架构，实际各微服务按业务需求访问相应的数据和消息基础设施。生产环境中的数据库、Redis 和 Kafka 也可以由独立基础设施提供，不一定部署在同一 Kubernetes 集群中。

这个实验可以继续使用之前开发的账户、转账和风控服务，不需要使用 Spring Cloud，也不需要重新开发一套完全不同的业务系统。

## 五、建议的7天学习计划

考虑每天大约4小时的技术学习时间，建议先安排28小时完成核心学习与实践。这是第一轮学习目标，而不是精通 Kubernetes 的时间承诺。

| 时间 | 学习主题 | 视频 | 实战任务 |
|---|---|---|---|
| Day 1 | Docker + K8s 架构 | 第1、2章核心内容 | 将 Spring Boot 打包为镜像 |
| Day 2 | Pod + Deployment | 第4章、14-2 | 部署三个应用副本，测试健康检查 |
| Day 3 | Service + Kong | 第12章 | 完成服务发现及外部 API 访问 |
| Day 4 | 配置管理 + 存储 | 第8、10章 | 配置环境变量、Secret、PVC |
| Day 5 | 调度 + 安全 + 扩缩容 | 第6、16章及 HPA | 验证调度配置、RBAC、自动扩容 |
| Day 6 | CI/CD + Helm | 第3章核心内容及补充学习 | 滚动发布、回滚、Helm 部署 |
| Day 7 | 综合实践 + 故障排查 | 整合所有核心内容 | 完成银行转账微服务部署实验 |

### 学习进度跟踪

- [ ] Day 1：Docker + K8s 架构
- [ ] Day 2：Pod + Deployment
- [ ] Day 3：Service + Kong
- [ ] Day 4：配置管理 + 存储
- [ ] Day 5：调度 + 安全 + 扩缩容
- [ ] Day 6：CI/CD + Helm
- [ ] Day 7：综合实践 + 故障排查

> 实验环境说明：Docker Desktop 如果只有一个 Node，可以验证调度配置及 Pod 行为，但无法完整验证跨节点高可用；HPA 实验还需要可用的指标来源（例如 Metrics Server）。

## 六、最终掌握程度的验收标准

### 必备技能自测清单（15项）

- [ ] 1. 能够独立编写 Spring Boot 应用的 Dockerfile。
- [ ] 2. 能够独立编写 Deployment YAML。
- [ ] 3. 能够配置 Liveness、Readiness、Startup Probe。
- [ ] 4. 能够解释 Pod、Deployment、ReplicaSet 的关系。
- [ ] 5. 能够通过 Service 实现微服务之间的调用。
- [ ] 6. 能够通过 Kong 将微服务 API 暴露给外部。
- [ ] 7. 能够通过 ConfigMap 和 Secret 管理配置。
- [ ] 8. 能够解释 PV、PVC 和 StorageClass 的关系。
- [ ] 9. 能够完成应用滚动升级和版本回滚。
- [ ] 10. 能够配置资源限制和自动扩缩容。
- [ ] 11. 能够排查 Pending、CrashLoopBackOff、OOMKilled、ImagePullBackOff 等问题。
- [ ] 12. 能够理解 RBAC、ServiceAccount 和网络访问控制。
- [ ] 13. 能够使用 Helm 部署应用。
- [ ] 14. 能够解释完整的 CI/CD 发布过程。
- [ ] 15. 能够设计高可用的银行微服务部署方案。

## 七、总结：推荐学习顺序

看完第4章之后，**直接跳到第14章 Deployment，然后学习第12章 Service 和 Ingress**，再回头学习其他内容。

先建立这条核心知识主线：

```mermaid
flowchart TD
    A[Docker] --> B[Pod]
    B --> C[Deployment]
    C --> D[Service]
    D --> E[Kong]
    E --> F[ConfigMap / Secret]
    F --> G[Storage]
    G --> H[Scaling]
    H --> I[CI/CD]
```

**Docker → Pod → Deployment → Service → Kong → ConfigMap / Secret → Storage → Scaling → CI/CD**

只要能够真正理解这条主线，结合已经学习的 Java、Redis、Kafka、RabbitMQ 和 Spring Security，就能够形成一个相对完整的后端微服务技术体系。

对于 Senior Technical Lead 面试而言，能够讲清楚这些技术如何协同工作、为什么这样设计、出现故障如何处理，比学习如何用 Golang 开发 Kubernetes 管理平台更有价值。
