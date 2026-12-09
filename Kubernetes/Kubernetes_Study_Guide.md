# Kubernetes 一小时教程：学习重点与全栈开发进阶指南

- **课程名称**：[Kubernetes 一小时轻松入门](https://www.bilibili.com/video/BV1Se411r7vY/)
- **课程时长**：1 小时 01 分 18 秒
- **发布时间**：2023 年 12 月 24 日
- **课程定位**：基础概念、核心架构、环境搭建及基本部署实践。
- **适用对象**：Java 全栈开发人员、银行 Senior Technical Lead 面试准备。
- **实验环境**：Windows + Docker Desktop Kubernetes。

> 来源说明：当前视频页面可读取完整章节目录，但没有可读取的字幕和课程总结，无法核实每一句讲解和原始图表。本文按实际章节组织，以 Kubernetes 通用知识扩展，图表为重新绘制的 Mermaid 或文本示意图，不是视频截图。第二部分是目录未明确体现或值得深化的知识，并非断言视频一定没有讲过。示例为教学配置，需结合实际集群验证；未在用户环境执行。Mermaid 图需要支持 Mermaid 的 Markdown 阅读器。

**学习目标：** 能够独立完成微服务的容器化、部署、配置、服务发布、扩缩容、版本升级、故障排查，并理解生产环境的高可用性和安全性设计，无需现阶段成为 Kubernetes 运维专家。

---

# 第一部分：视频课程学习重点

## 1. 课程目录及学习优先级

| 章节 | 学习内容 | 重要程度 |
|---|---|---|
| 01 | Kubernetes 简介 | ★★★★ |
| 02 | Kubernetes 核心组件 | ★★★★★ |
| 03 | Kubernetes 架构 | ★★★★★ |
| 04 | 搭建 Minikube 环境 | ★★ |
| 05 | 搭建 K3s 环境 | ★★ |
| 06 | 在线环境 | ★ |
| 07 | kubectl 常用命令 | ★★★★★ |
| 08 | 配置文件 | ★★★★★ |
| 09 | 配置和公开服务 | ★★★★★ |
| 10 | Portainer | ★★ |

已有 Docker Desktop Kubernetes，因此第 4、5、6 章快速浏览即可。主要精力放在核心组件、架构、YAML 与服务部署。

## 2. Kubernetes 简介（Introduction）

Kubernetes（K8s）是开源容器编排平台（Container Orchestration Platform），负责容器化应用部署、管理、调度和扩缩容。

### 2.1 Docker 与 Kubernetes 的区别

```mermaid
flowchart LR
 subgraph Docker[Docker：容器化]
  A[App Container] --> E[Docker Engine]
  B[App Container] --> E
  E --> OS[Operating System]
 end
 subgraph K8s[Kubernetes：容器编排]
  CP[Control Plane] --> N1[Node 1]
  CP --> N2[Node 2]
  CP --> N3[Node 3]
  N1 --> P1[Pods]
  N2 --> P2[Pods]
  N3 --> P3[Pods]
 end
```

| 功能 | Docker | Kubernetes |
|---|---|---|
| 构建镜像 | 支持 | 不负责 |
| 运行容器 | 支持 | 通过容器运行时 |
| 集群调度 | 非普通 Docker 的主要功能 | 支持 |
| 自动故障恢复 | 基础重启策略 | 控制器自动协调 |
| 服务发现 | 基础网络能力 | 支持 |
| 自动扩缩容 | 非原生核心能力 | 支持 |
| 滚动升级 | 非普通 Docker 的核心功能 | 支持 |

Kubernetes 不依赖 Docker Engine，可通过 containerd、CRI-O 等运行时运行容器。

### 2.2 Kubernetes 解决什么问题？

假设 Spring Boot Order Service 需要三个实例。传统方式需要手动启动、监控、重启与配置负载均衡；Kubernetes 持续维护期望状态。

```mermaid
flowchart TB
 A[Desired State: replicas = 3] --> B[Pod 1 正常 / Pod 2 丢失 / Pod 3 正常]
 B --> C[Controller 持续协调]
 C --> D[Pod 1 正常 / Pod 4 新建 / Pod 3 正常]
```

当 Deployment 管理的 Pod 被删除或丢失时，控制器尝试补充 Pod。容器自身崩溃通常先由 kubelet 按重启策略处理。

- Declarative Configuration：声明式配置。
- Desired State：期望状态。
- Actual State：实际状态。
- Reconciliation Loop：持续协调实际状态和期望状态。

## 3. Kubernetes 核心组件（Core Components）

### 3.1 核心对象关系

```mermaid
flowchart TB
 subgraph Cluster[Kubernetes Cluster]
  subgraph NS[Namespace: banking]
   D[Deployment] --> R[ReplicaSet]
   R --> P1[Pod 1: Spring Boot]
   R --> P2[Pod 2: Spring Boot]
   R --> P3[Pod 3: Spring Boot]
   S[Service: Label Selector] -. 流量 .-> P1
   S -. 流量 .-> P2
   S -. 流量 .-> P3
  end
 end
```

实线为管理关系，虚线为流量关系。这是最重要的关系图之一。

### 3.2 Node

物理服务器或虚拟机，提供 CPU、内存、网络和存储资源，一个工作节点可以运行多个 Pod。

### 3.3 Pod

Kubernetes 最小的可部署及调度单元。

```mermaid
flowchart TB
 subgraph Node[Worker Node]
  subgraph Pod[Pod: IP 10.244.0.5]
   A[App Container: Spring Boot 8080]
   B[Sidecar: Log Agent]
   A --- N[Shared Network / localhost]
   B --- N
   A --- V[Optional Shared Volume]
   B --- V
  end
 end
```

- 一个 Pod 可以包含一个或多个容器。
- 同 Pod 容器共享网络命名空间和 IP，可以通过 localhost 访问。
- 可通过挂载同一 Volume 共享文件。
- Pod 被替换后 IP 可能变化。
- 通常使用 Deployment 管理业务 Pod，而不是直接维护独立 Pod。

### 3.4 Deployment

主要负责无状态应用生命周期管理：副本管理、滚动更新、版本回退和扩缩容。

### 3.5 ReplicaSet

维护指定数量的 Pod 副本，通常由 Deployment 自动创建与管理。

### 3.6 Service

提供稳定的网络访问入口，不应在代码中写死 Pod IP。例如 Order Service 调用 `http://payment-service:80`，流量被转发到可用的 Payment Pod。

### 3.7 其他核心资源

| 资源 | 主要作用 | 应用场景 |
|---|---|---|
| Namespace | 逻辑划分 | Dev、Test、Prod |
| ConfigMap | 非敏感配置 | Spring Boot 配置 |
| Secret | 敏感配置 | 数据库密码 |
| Ingress | HTTP/HTTPS 路由规则 | 对外发布接口 |
| Volume | 存储与共享 | 文件、日志 |
| PV / PVC | 持久化存储 | MySQL、Kafka |
| StatefulSet | 有状态应用管理 | 数据库、消息中间件 |
| DaemonSet | 符合条件的节点上运行 Pod | 日志采集 |
| Job | 一次性任务 | 数据处理 |
| CronJob | 周期性任务 | 定时对账 |

## 4. Kubernetes 架构（Architecture）

```mermaid
flowchart TB
 K[kubectl / CI/CD] --> API
 subgraph CP[Control Plane]
  API[API Server] <--> ETCD[etcd]
  SCH[Scheduler] <--> API
  CM[Controller Manager] <--> API
 end
 API <--> L1
 API <--> L2
 subgraph W1[Worker Node 1]
  L1[kubelet] --> RT1[Container Runtime]
  RT1 --> P1[Pods]
  KP1[kube-proxy / Network implementation]
 end
 subgraph W2[Worker Node 2]
  L2[kubelet] --> RT2[Container Runtime]
  RT2 --> P2[Pods]
  KP2[kube-proxy / Network implementation]
 end
```

实际集群还有 DNS、CNI 等组件，部分网络实现可替代 kube-proxy。参考：[官方集群架构](https://kubernetes.io/docs/concepts/architecture/)。

### 4.1 Control Plane

| 组件 | 职责 |
|---|---|
| API Server | Kubernetes API 请求入口 |
| etcd | 保存集群状态与配置 |
| Scheduler | 为未调度 Pod 选择 Node |
| Controller Manager | 控制循环维护期望状态 |
| Cloud Controller Manager | 对接云基础设施 |

### 4.2 Worker Node

| 组件 | 职责 |
|---|---|
| kubelet | 管理本节点 Pod 和容器 |
| kube-proxy | 实现部分 Service 网络转发功能 |
| Container Runtime | 运行容器，例如 containerd |
| CNI Plugin | 提供 Pod 网络连接 |
| Pod | 承载业务应用 |

### 4.3 kubectl apply 后发生什么？

```mermaid
flowchart TD
 A[kubectl apply -f deployment.yaml] --> B[API Server: 认证、授权、准入、持久化]
 B --> C[Deployment / ReplicaSet Controller: 创建 Pod 对象]
 C --> D[Scheduler: 选择 Node]
 D --> E[kubelet: 获取分配的 Pod]
 E --> F[Runtime: 拉取镜像并运行容器]
 F --> G[Pod Ready: 加入 Service 可用后端]
```

这是需要重点准备的面试题。

## 5. Kubernetes 环境搭建

| 环境 | 特点 | 适用场景 |
|---|---|---|
| Minikube | 本地集群 | 开发、实验 |
| K3s | 轻量级发行版 | 边缘、轻量集群 |
| Docker Desktop | 集成 Docker 和 Kubernetes | Windows、Mac |
| Kind | 使用容器作为集群节点 | 本地测试、CI |
| kubeadm | 集群引导工具 | 自建集群 |
| EKS / AKS / GKE | 云托管 Kubernetes | 企业生产 |

继续使用 Docker Desktop 即可，不必花大量时间研究多节点安装。

```powershell
# 检查版本和当前集群
kubectl version
kubectl config current-context
kubectl cluster-info
kubectl get nodes -o wide
kubectl get pods -A
```

## 6. kubectl 常用命令

### 6.1 查询资源

```bash
kubectl get pods
kubectl get pods -o wide
kubectl get deployments
kubectl get rs
kubectl get svc
kubectl get ns
kubectl get all # 常见资源，并非全部资源
kubectl get pods -n banking
```

### 6.2 创建和删除资源

```bash
kubectl apply -f deployment.yaml
kubectl delete -f deployment.yaml
kubectl delete pod my-pod
kubectl create namespace banking
```

### 6.3 故障排查

```bash
kubectl describe pod my-pod
kubectl logs my-pod
kubectl logs -f my-pod
kubectl logs my-pod --previous
kubectl exec -it my-pod -- sh # 镜像需包含 sh
kubectl get events --sort-by=.metadata.creationTimestamp
kubectl top pods # 需要 Metrics API
kubectl top nodes
```

### 6.4 扩缩容和版本管理

```bash
kubectl scale deployment order-service --replicas=3
kubectl set image deployment/order-service order-service=myregistry/order-service:v2
kubectl rollout status deployment/order-service
kubectl rollout history deployment/order-service
kubectl rollout undo deployment/order-service
kubectl rollout restart deployment/order-service
```

重点掌握 get、describe、logs、exec、apply、rollout。执行变更前确认 context 和 namespace。

## 7. Kubernetes YAML 配置文件

### 7.1 基本结构

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: order-service
spec:
  # 声明期望状态（此处仅为结构示意）
```

| 字段 | 作用 |
|---|---|
| apiVersion | API 版本 |
| kind | 资源类型 |
| metadata | 名称、标签、命名空间 |
| spec | 期望状态 |
| status | 系统维护的当前状态 |

### 7.2 Spring Boot Deployment 示例

假设应用已经构建为可访问的镜像。

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: order-service
spec:
  replicas: 3 # 期望运行三个 Pod
  selector:
    matchLabels:
      app: order-service
  template:
    metadata:
      labels:
        app: order-service
    spec:
      containers:
        - name: order-service
          image: myregistry/order-service:v1 # 替换为实际镜像
          ports:
            - containerPort: 8080
          env:
            - name: SPRING_PROFILES_ACTIVE
              value: "dev"
          resources:
            requests:
              cpu: "200m"
              memory: "256Mi"
            limits:
              cpu: "1000m"
              memory: "512Mi"
```

```bash
kubectl apply -f deployment.yaml
kubectl get deployment
kubectl get pods -o wide
```

### 7.3 Labels 与 Selector

```mermaid
flowchart TD
 S[Service: selector app=order] --> P1[Order Pod 1: app=order]
 S --> P2[Order Pod 2: app=order]
 S -. 不匹配 .-> P3[Payment Pod: app=payment]
```

Service 根据标签匹配 Pod，而不是 Pod 名称。Pod 替换后，只要标签匹配且处于可用状态，Service 就可以继续转发流量。

## 8. 配置和公开服务（Service Exposure）

### 8.1 Service 四种类型

```mermaid
flowchart TB
 subgraph A[ClusterIP：集群内部]
  A1[Internal App] --> A2[ClusterIP] --> A3[Pods]
 end
 subgraph B[NodePort：节点端口]
  B1[External Client] --> B2[Node IP:30080] --> B3[Service] --> B4[Pods]
 end
 subgraph C[LoadBalancer：外部负载均衡]
  C1[External Client] --> C2[Load Balancer] --> C3[Service] --> C4[Pods]
 end
 subgraph D[ExternalName：DNS 别名]
  D1[App Pod] --> D2[ExternalName] -. CNAME .-> D3[db.example.com]
 end
```

| 类型 | 访问方式 | 场景 |
|---|---|---|
| ClusterIP | 集群内部 IP / DNS | 微服务内部调用，默认类型 |
| NodePort | NodeIP:NodePort | 本地测试 |
| LoadBalancer | 外部负载均衡地址 | 云环境入口 |
| ExternalName | DNS CNAME | 引用外部服务，不代理流量 |

### 8.2 Service YAML

```yaml
apiVersion: v1
kind: Service
metadata:
  name: order-service
spec:
  type: ClusterIP
  selector:
    app: order-service
  ports:
    - protocol: TCP
      port: 80 # Service 提供的端口
      targetPort: 8080 # Pod 应用监听端口
```

### 8.3 port、targetPort、nodePort

```mermaid
flowchart TD
 A[External Client: NodeIP:30080] --> B[NodePort: 30080]
 B --> C[Service port: 80]
 C --> D[Pod targetPort: 8080 / Spring Boot]
```

containerPort 主要用于声明，不会让 Spring Boot 自动监听该端口。NodePort 转发图为逻辑示意，不代表数据包一定经过 ClusterIP。

### 8.4 Port Forward

```bash
kubectl port-forward svc/order-service 8081:80
```

Postman 访问 `http://localhost:8081/api/orders`。

## 9. Portainer

可视化容器及 Kubernetes 管理工具，可查看 Pod、Deployment、Service、应用日志、容器状态与配置。了解即可；企业环境优先掌握 kubectl。

---

# 第二部分：全栈开发人员必须补充的 Kubernetes 知识

## 10. 补充知识总体清单

| 知识点 | 重要程度 | 掌握要求 |
|---|---|---|
| ConfigMap / Secret | ★★★★★ | 熟练配置 |
| Ingress / Gateway API / Kong | ★★★★★ | 熟练部署 |
| Health Probe | ★★★★★ | 熟练配置 |
| Requests / Limits | ★★★★★ | 理解并实践 |
| Rolling Update / Rollback | ★★★★★ | 熟练操作 |
| Service Discovery / DNS | ★★★★★ | 理解并验证 |
| Troubleshooting | ★★★★★ | 独立排查 |
| HPA | ★★★★★ | 理解并实践 |
| PV / PVC / StorageClass | ★★★★ | 理解并实践 |
| StatefulSet | ★★★★ | 理解并实践 |
| Helm / Kustomize | ★★★★ | 基本使用 |
| CI/CD / GitOps | ★★★★★ | 掌握整体流程 |
| RBAC / ServiceAccount | ★★★★★ | 理解权限模型 |
| NetworkPolicy | ★★★★ | 基本配置 |
| Namespace / ResourceQuota | ★★★★ | 理解资源隔离 |
| Monitoring / Logging / Tracing | ★★★★★ | 理解并实践 |
| 高可用与优雅停机 | ★★★★★ | 掌握设计原则 |
| Job / CronJob | ★★★ | 基本使用 |
| Node 调度策略 | ★★★ | 理解原理 |
| CRD / Operator | ★★★ | 了解 |
| Kubernetes 源代码 | ★ | 暂不学习 |

## 11. ConfigMap 与 Secret

企业应用需要针对不同环境使用不同数据库、Kafka、Redis 地址和凭证，避免每次修改配置都重新编译。

```mermaid
flowchart TD
 C[ConfigMap: DB_HOST / REDIS_HOST] --> E[Environment variables]
 S[Secret: DB_PASSWORD / API_KEY] --> E
 C --> F[Mounted files]
 S --> F
 E --> P[Spring Boot Pod]
 F --> P
```

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: order-config
data:
  SPRING_PROFILES_ACTIVE: "dev"
  SPRING_DATA_REDIS_HOST: "redis"
  SPRING_KAFKA_BOOTSTRAP_SERVERS: "kafka:9092"
```

```yaml
apiVersion: v1
kind: Secret
metadata:
  name: order-secret
type: Opaque
stringData:
  SPRING_DATASOURCE_USERNAME: "order_user"
  SPRING_DATASOURCE_PASSWORD: "demo-password" # 仅演示，不用于生产
```

在 Deployment 容器配置中引用：

```yaml
envFrom:
  - configMapRef:
      name: order-config
  - secretRef:
      name: order-secret
```

- Base64 不等于加密，不应将真实密码提交 Git。
- 环境变量注入的配置不会自动刷新。
- 文件挂载通常可以更新文件（subPath 等情况除外），应用是否重新加载取决于实现。
- 银行环境考虑 Vault、密钥轮换、访问权限、静态数据加密。

## 12. Ingress、Gateway API 与 Kong

### 12.1 为什么需要统一入口？

每个微服务独立使用 LoadBalancer 会增加入口管理复杂度。可以通过 Kong 统一管理 API。

```mermaid
flowchart TD
 U[Web / Mobile Client] --> LB[External Load Balancer]
 LB --> K[Kong Gateway: JWT / Rate Limit / Routing / Logging]
 K -->|/orders| O[Order Service]
 K -->|/payments| P[Payment Service]
 K -->|/accounts| A[Account Service]
 O --> OP[Order Pods]
 P --> PP[Payment Pods]
 A --> AP[Account Pods]
```

### 12.2 概念区别

| 组件 | 定位 |
|---|---|
| Kubernetes Service | 稳定网络入口 |
| Ingress | 声明 HTTP/HTTPS 路由 |
| Ingress Controller | 实现 Ingress 规则 |
| Gateway API | 更灵活的 Kubernetes 路由 API |
| Kong Gateway | 实际处理 API 流量和策略 |
| Kong Ingress Controller | 将 Kubernetes 路由和插件配置同步给 Kong |

Ingress 与 Gateway API 都需要实现组件。新场景可考虑 Gateway API，现有 Ingress 仍受支持。Kong 具体插件能力取决于版本和发行版。

### 12.3 Ingress YAML

假设已安装 Kong Ingress Controller，并配置 kong IngressClass。

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: banking-ingress
spec:
  ingressClassName: kong
  rules:
    - host: banking.example.com
      http:
        paths:
          - path: /orders
            pathType: Prefix
            backend:
              service:
                name: order-service
                port:
                  number: 80
```

测试时配置域名解析或 HTTP Host，并确认 Kong 是否保留请求路径。

## 13. Health Probe：健康检查

```mermaid
flowchart LR
 subgraph S[Startup Probe]
  S1[Starting] --> S2{启动成功?}
  S2 -->|是| S3[启用其他探针]
  S2 -->|持续失败| S4[重启容器]
 end
 subgraph R[Readiness Probe]
  R1{可接收请求?} -->|是| R2[Service 可用后端]
  R1 -->|否| R3[停止转发新流量]
 end
 subgraph L[Liveness Probe]
  L1{应用存活?} -->|是| L2[继续运行]
  L1 -->|持续失败| L3[重启容器]
 end
```

| 探针 | 判断 | 失败后果 |
|---|---|---|
| Startup | 是否启动成功 | 达到阈值重启；成功前不执行其他探针 |
| Readiness | 是否可接收业务请求 | 通常移出可用后端，不直接重启 |
| Liveness | 是否需要重启 | 达到阈值后 kubelet 重启容器 |

### Spring Boot Actuator

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-actuator</artifactId>
</dependency>
```

```yaml
management:
  endpoint:
    health:
      probes:
        enabled: true
  endpoints:
    web:
      exposure:
        include: health
```

Deployment 容器配置中增加：

```yaml
startupProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  periodSeconds: 5
  failureThreshold: 30
livenessProbe:
  httpGet:
    path: /actuator/health/liveness
    port: 8080
  periodSeconds: 10
  failureThreshold: 3
readinessProbe:
  httpGet:
    path: /actuator/health/readiness
    port: 8080
  periodSeconds: 5
  failureThreshold: 3
```

Spring Security 应允许 kubelet 访问相应健康检查接口，但避免无必要的外部暴露。不要简单把所有数据库、Redis 等外部依赖加入 Liveness，以免依赖故障造成全体实例反复重启。

## 14. CPU 和内存资源管理

```text
CPU     Request 200m   |████░░░░░░░░░░░░░░░░| Limit 1000m (1 core)
Memory  Request 256Mi  |██████████░░░░░░░░░░| Limit 512Mi
```

| 参数 | 含义 |
|---|---|
| CPU Request | 调度时考虑的 CPU 需求 |
| CPU Limit | CPU 使用上限 |
| Memory Request | 调度时考虑的内存需求 |
| Memory Limit | 容器内存使用限制 |

CPU 超限通常被节流（Throttling）；内存超限可能出现 OOMKilled。

Java 内存不仅包含 Heap，也包含 Metaspace、线程栈、Direct Memory 及其他 Native Memory。不要将 `-Xmx` 设置成与容器 Memory Limit 完全相同，应为非堆内存留出空间。示例资源参数不是生产 sizing 建议，需负载测试。

## 15. HPA：自动扩缩容

根据 CPU、内存或自定义指标调整 Pod 数量。

```mermaid
flowchart LR
 M[Metrics API] --> H[HPA: 目标 CPU 60%]
 H --> D[Deployment]
 D --> P[Pod replicas: 2 to 10]
 P -. 指标 .-> M
```

简化计算公式：`desiredReplicas = ceil(currentReplicas × currentMetric / targetMetric)`。

| 当前副本数 | 当前 CPU 利用率 | 目标 | 计算后副本数（2–10 限制） |
|---|---|---|---|
| 3 | 20% | 60% | 2 |
| 3 | 60% | 60% | 3 |
| 3 | 85% | 60% | 5 |
| 3 | 120% | 60% | 6 |
| 3 | 200% | 60% | 10 |

实际 HPA 还考虑容差、指标缺失、稳定窗口及扩缩容策略等。

```yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: order-service-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: order-service
  minReplicas: 2
  maxReplicas: 10
  metrics:
    - type: Resource
      resource:
        name: cpu
        target:
          type: Utilization
          averageUtilization: 60
```

CPU 利用率相对于 CPU Request 计算，需要 Metrics API 和 CPU Request。

| 扩容方式 | 含义 |
|---|---|
| HPA | 调整 Pod 数量 |
| VPA | 调整 Pod 资源配置 |
| Cluster Autoscaler | 调整节点数量 |

Kafka Consumer 数量与 Partition 数量有关，增加消费者 Pod 不意味着消费能力无限提升。

## 16. Rolling Update 和 Rollback

如何尽量不中断服务地升级 Spring Boot 应用？先增加新版本可用副本，再逐步移除旧版本。

```mermaid
flowchart TD
 A[初始: v1 v1 v1] --> B[步骤 1: v1 v1 v1 v2]
 B --> C[步骤 2: v1 v1 v2 v2]
 C --> D[完成: v2 v2 v2]
```

图中省略了部分中间步骤。

```yaml
strategy:
  type: RollingUpdate
  rollingUpdate:
    maxUnavailable: 0 # 更新时允许不可用副本数
    maxSurge: 1 # 更新时允许额外创建的副本数
```

| 发布方式 | 特点 |
|---|---|
| Recreate | 删除旧版本再创建新版本 |
| Rolling Update | 逐步替换旧版本 |
| Blue-Green | 两套环境之间切换流量 |
| Canary | 少量流量先进入新版本 |

Deployment 原生支持 Recreate 和 RollingUpdate。蓝绿及金丝雀通常结合网关、流量管理或其他发布控制器。银行系统必须考虑新旧版本的数据库 Schema 兼容性；应用回退不代表数据库修改可以自动回退。滚动更新也不自动保证零中断，还需要就绪检查、容量、连接排空和优雅停机。

## 17. 持久化存储：PV、PVC、StorageClass

Pod 生命周期是临时的，但数据库、消息中间件的数据需要持久保存。

```mermaid
flowchart TD
 P[MySQL Pod] --> C[PVC: 申请 10Gi 存储]
 C -->|Binding| V[PV: Persistent Volume]
 V --> D[实际存储: Disk / NFS / Cloud Storage]
 S[StorageClass] -. 动态供应策略 .-> V
```

| 资源 | 含义 |
|---|---|
| Volume | Pod 使用的存储卷 |
| PV | 集群中可用的持久化存储资源 |
| PVC | 应用的存储申请 |
| StorageClass | 存储类型及供应策略 |

```yaml
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: mysql-data
spec:
  accessModes:
    - ReadWriteOnce
  resources:
    requests:
      storage: 10Gi
```

假设集群有合适的默认 StorageClass 或匹配的 PV。StorageClass 可结合存储驱动实现动态供应。持久化卷不自动提供数据库备份、跨节点复制或灾难恢复能力。

## 18. StatefulSet、Deployment、DaemonSet 的区别

```mermaid
flowchart TB
 subgraph D[Deployment: 无状态应用]
  D1[app-x7d] --- D2[app-b8k] --- D3[app-m9q]
 end
 subgraph S[StatefulSet: 有状态应用]
  S1[kafka-0] --> V1[PVC-0]
  S2[kafka-1] --> V2[PVC-1]
  S3[kafka-2] --> V3[PVC-2]
 end
 subgraph DS[DaemonSet: 节点级应用]
  N1[Node 1] --> L1[Log Agent]
  N2[Node 2] --> L2[Log Agent]
  N3[Node 3] --> L3[Log Agent]
 end
```

| 特性 | Deployment | StatefulSet | DaemonSet |
|---|---|---|---|
| Pod 身份 | 可替换 | 稳定 | 与节点关联 |
| 独立持久化卷 | 非主要特性 | 支持 | 按需求 |
| 副本数量 | 指定 | 指定 | 符合条件的节点数 |
| 常见应用 | Spring Boot、Web Server | Kafka、数据库 | 日志、网络组件 |

StatefulSet 提供稳定身份、存储等特性，但不会自动实现 MySQL 主从复制或 Kafka 数据复制等应用层高可用。

## 19. Service Discovery 与 CoreDNS

不使用 Spring Cloud Eureka 或 Nacos 时，Kubernetes 本身提供基础服务发现能力。

```mermaid
flowchart TD
 O[Order Service: Java HTTP Client] -->|DNS 查询| C[CoreDNS]
 C -->|返回 Service 地址| O
 O -->|HTTP Request| S[payment-service: ClusterIP 80]
 S --> P1[Payment Pod 1]
 S --> P2[Payment Pod 2]
```

Spring Boot 可直接调用：

```java
String url = "http://payment-service/api/payments";
```

跨 Namespace 可使用完整 DNS 名称：

```text
payment-service.banking.svc.cluster.local
```

cluster.local 是常见集群域名，并非固定要求。DNS 负责解析地址，实际 Service 流量转发由集群网络实现负责。

## 20. Helm 与 Kustomize

实际项目有大量 YAML，不同环境需要不同配置。Helm 和 Kustomize 帮助管理这些差异。

```mermaid
flowchart TD
 H[Helm Chart: YAML Templates] --> D[values-dev.yaml: 1 replica]
 H --> T[values-test.yaml: 2 replicas]
 H --> P[values-prod.yaml: 5 replicas]
 D --> DD[Dev Deployment]
 T --> TD[Test Deployment]
 P --> PD[Prod Deployment]
```

```bash
# 查看 Release
helm list -A
# 安装或更新应用
helm upgrade --install order-service ./order-chart -f values-dev.yaml
# 查看渲染后的 YAML
helm template order-service ./order-chart -f values-dev.yaml
# 查看历史版本
helm history order-service
# 回退 Release
helm rollback order-service 1
```

| 工具 | 特点 |
|---|---|
| Helm | 模板化、应用打包、Release 管理 |
| Kustomize | 基础 YAML + Overlay 差异化配置 |

先掌握原生 YAML，再学习 Helm。

## 21. CI/CD 与 Kubernetes 的集成

```mermaid
flowchart TD
 A[Developer: 提交 Spring Boot 代码] --> B[Git Repository: PR / 版本控制]
 B --> C[CI Pipeline: Maven Build / JUnit / 代码扫描]
 C --> D[Docker Build: 镜像构建 / 漏洞扫描]
 D --> E[Container Registry: 版本化镜像]
 E --> F[CD Pipeline / GitOps: 配置更新 / 审批]
 F --> G[Kubernetes: 滚动更新 / 健康检查]
 G --> H[Verification: Smoke Test / 监控 / 回退]
```

| 环节 | 工具 |
|---|---|
| 代码管理 | Git、GitLab |
| CI | Jenkins、GitLab CI、GitHub Actions |
| Java 构建 | Maven |
| 镜像构建 | Docker、BuildKit |
| 镜像仓库 | Harbor、云厂商 Registry |
| 部署配置 | Helm、Kustomize |
| GitOps | Argo CD、Flux |
| 容器编排 | Kubernetes |

银行生产环境重点关注审批机制、制品版本、变更审计、职责分离及发布回退。

## 22. Kubernetes 安全性

### 22.1 RBAC

Role-Based Access Control，基于角色的访问控制。

```mermaid
flowchart TD
 U[User: Developer] --> B[RoleBinding]
 S[ServiceAccount: CI/CD] --> B
 B --> R[Role: get / list / watch Pods]
```

| 对象 | 作用 |
|---|---|
| Role | Namespace 范围权限定义 |
| ClusterRole | 集群级或跨命名空间权限定义，可被 RoleBinding 引用 |
| RoleBinding | 在指定 Namespace 中绑定权限 |
| ClusterRoleBinding | 在集群范围绑定权限 |
| ServiceAccount | 应用或自动化任务的 Kubernetes 身份 |

Kubernetes RBAC 管理 Kubernetes API 权限，与 Spring Security 的业务用户权限不是同一概念。

### 22.2 NetworkPolicy

```mermaid
flowchart TD
 A[Order Service: Authorized] -->|Allow| M[MySQL TCP 3306]
 B[Other Service: Unauthorized] -. Deny .-> M
```

控制哪些 Pod 可以访问其他 Pod，需要支持 NetworkPolicy 的网络插件，否则创建策略不代表实际生效。图中假定已配置相应的隔离和允许规则。

### 22.3 银行环境中的其他安全要求

| 安全措施 | 需要理解的内容 |
|---|---|
| TLS / mTLS | 传输安全、服务身份 |
| Secret Management | 凭证管理与轮换 |
| Image Scanning | 容器镜像漏洞扫描 |
| Least Privilege | 最小权限原则 |
| SecurityContext | 非 root 用户、Linux capabilities |
| Pod Security Standards | 工作负载安全约束 |
| Audit Logging | Kubernetes API 操作审计 |
| NetworkPolicy | 微服务网络访问控制 |

参考：[Kubernetes 官方安全检查清单](https://kubernetes.io/docs/concepts/security/security-checklist/)。

## 23. Monitoring、Logging 和 Distributed Tracing

部署后需要知道系统是否正常、请求为什么失败、性能瓶颈在哪里。

```mermaid
flowchart LR
 A[Observability] --> M[Metrics: Prometheus / Grafana]
 A --> L[Logs: Loki / ELK / EFK]
 A --> T[Traces: OpenTelemetry / Jaeger / Tempo]
 T --> G[Gateway → Order → Payment → DB]
```

| 类型 | 解决的问题 |
|---|---|
| Metrics | CPU、内存、请求量、错误率、延迟 |
| Logs | 发生了什么错误 |
| Traces | 请求经过哪些服务、耗时在哪里 |

掌握 Spring Boot Actuator、Micrometer、Prometheus、Grafana 与 Trace ID 的关系。日志和调用链应避免记录密码、令牌和敏感客户数据。

## 24. Kubernetes 故障排查

| 问题 | 常见原因 | 排查命令 |
|---|---|---|
| Pending | 资源不足、调度约束、PVC 未绑定 | describe pod |
| ImagePullBackOff | 镜像不存在、仓库认证失败 | describe pod |
| CrashLoopBackOff | 应用反复退出 | logs --previous |
| OOMKilled | 容器内存超限等内存问题 | describe pod |
| Running 但 Not Ready | Readiness 检查失败 | describe pod |
| Service 无法访问 | Selector、端口、网络策略 | get svc / endpointslice |
| DNS 解析失败 | DNS 或网络问题 | exec / DNS 查询 |
| Gateway 502/503 | 上游连接或可用后端异常 | Kong 日志、Service 检查 |
| 发布无法完成 | 新 Pod 未就绪、镜像异常 | rollout status |

### 故障排查流程图

```mermaid
flowchart TD
 A[应用无法访问] --> B[kubectl get pods]
 B --> C{Pod Ready?}
 C -->|No| D[describe pod / logs / events]
 C -->|Yes| E[检查 Service / EndpointSlice / Selector / Port]
 E --> F{内部可访问?}
 F -->|No| G[检查端口 / DNS / NetworkPolicy / Pod 网络]
 F -->|Yes| H[检查 Ingress / Kong / Route / Plugin / TLS / LB / DNS]
```

由应用内部向外部访问链路逐层定位。

## 25. 其他需要了解的高级知识

| 知识点 | 核心作用 |
|---|---|
| NodeSelector | 根据节点标签选择部署位置 |
| Node Affinity | 更灵活的节点调度约束 |
| Pod Anti-Affinity | 尽量或强制将副本分散 |
| Taints / Tolerations | 控制哪些 Pod 可调度到特定节点 |
| Topology Spread Constraints | 控制 Pod 在节点或可用区的分布 |
| PodDisruptionBudget | 约束自愿中断时的可用副本数量 |
| Graceful Shutdown | 优雅停止，减少请求中断 |
| Init Container | 业务容器启动前执行初始化任务 |
| Sidecar | 在 Pod 内提供辅助功能 |
| ResourceQuota | 限制 Namespace 资源消耗 |
| LimitRange | 约束默认资源请求与限制 |
| CRD | 定义自定义 Kubernetes 资源 |
| Operator | 使用控制器自动管理复杂应用 |

银行应用重点理解 Graceful Shutdown、PodDisruptionBudget、Pod Anti-Affinity 和 Topology Spread Constraints。PDB 不保证非自愿故障时的可用性，也不替代 Deployment 的滚动更新策略。

---

# 第三部分：整合之前学习的微服务知识

## 26. 完整的银行微服务 Kubernetes 参考架构

将 Spring Boot、Spring Security、Kong、Redis、Kafka、RabbitMQ、MySQL 串联起来。

```mermaid
flowchart TD
 U[Web / Mobile Banking] --> L[Load Balancer / TLS]
 subgraph K8s[Kubernetes Cluster]
  K[Kong Gateway: JWT / OIDC / Rate Limit / Routing]
  I[Identity Provider: OAuth2 / OIDC / JWKS]
  K -. 验证或获取密钥 .-> I
  K --> A[Account Service]
  K --> T[Transfer Service]
  K --> R[Risk Service]
  A --> AP[Account Deployment: Spring Boot / Security Pods]
  T --> TP[Transfer Deployment: Spring Boot / Security Pods]
  R --> RP[Risk Deployment: Spring Boot / Security Pods]
  AP --> DATA[Data and Messaging Services]
  TP --> DATA
  RP --> DATA
  DATA --> M[MySQL]
  DATA --> RE[Redis]
  DATA --> KF[Kafka]
  DATA --> RM[RabbitMQ]
  CFG[ConfigMap / Secrets / RBAC / NetworkPolicy]
  OBS[Prometheus / Grafana / Logging / Tracing]
 end
 L --> K
```

这是综合学习参考架构，不是特定银行实际生产架构；数据库、中间件、身份认证服务也可位于集群之外或使用托管服务。Kafka 和 RabbitMQ 按业务需求选用，不要求同时使用。图中依赖关系为简化示意，实际应按服务的数据所有权和访问权限配置。

| 技术 | 职责 |
|---|---|
| Spring Boot | 微服务业务逻辑 |
| Spring Security | 业务服务认证与授权 |
| Kong | 统一 API 入口及策略管理 |
| OAuth2 / OIDC | 授权及身份认证体系 |
| Redis | 缓存、部分分布式协调场景 |
| Kafka | 事件驱动、异步处理 |
| RabbitMQ | 消息路由、异步任务 |
| MySQL | 持久化业务数据及事务 |
| Docker | 应用镜像构建与容器化 |
| Kubernetes | 部署、调度、运行和管理应用 |
| Helm | 部署配置打包与管理 |
| Jenkins / Argo CD | 自动化构建与交付 |
| Prometheus / Grafana | 系统监控 |

建议将此架构图作为整个微服务学习的总参考图。每学习一个模块，就回到该图思考它的位置、职责和与其他组件的交互方式。

---

# 第四部分：建议的学习计划

## 27. Kubernetes 七天学习路线

每天约四小时，第一轮目标是建立整体能力并完成基础实验，而不是七天内精通全部技术。

| 日期 | 学习主题 | 内容 | 验收标准 |
|---|---|---|---|
| Day 1 | Kubernetes 基础 | 当前视频、核心组件、架构、kubectl、YAML | 独立部署 Nginx 或 Spring Boot |
| Day 2 | 应用部署与网络 | Deployment、Service、Labels、CoreDNS、Ingress | 实现两个微服务 HTTP 调用 |
| Day 3 | 配置与存储 | ConfigMap、Secret、Volume、PVC、StatefulSet | Spring Boot 连接 MySQL、Redis |
| Day 4 | 生产运行机制 | Probe、Requests、Limits、HPA、Rolling Update | 扩缩容、健康检查、版本回退 |
| Day 5 | Kong 与安全 | Kong Ingress Controller、JWT、RBAC、NetworkPolicy | 通过 Kong 发布并保护 API |
| Day 6 | 交付与可观测性 | Helm、CI/CD、Prometheus、日志、排查 | Helm 部署及查看指标 |
| Day 7 | 综合项目与面试 | Spring Boot、Kong、Redis、Kafka、MySQL | 部署模拟银行微服务系统 |

## 28. 建议完成的综合实战

继续使用之前的 Spring Boot Product Service 或 Purchase Order Service，不必重新开发无关应用。

### 基础部署

- [ ] 构建 Spring Boot Docker 镜像
- [ ] 通过 Deployment 启动三个 Pod
- [ ] 创建 ClusterIP Service
- [ ] 验证 Pod 删除后的自动恢复

### 应用配置

- [ ] 配置 ConfigMap 和 Secret
- [ ] 连接 MySQL 和 Redis
- [ ] 实现 Kafka 或 RabbitMQ 消息收发

### 生产运行

- [ ] 配置三种 Health Probe
- [ ] 设置 CPU / Memory Requests 和 Limits
- [ ] 完成 HPA 扩缩容测试
- [ ] 执行滚动升级和版本回退
- [ ] 验证应用优雅停机

### 网关与安全

- [ ] 安装并配置 Kong
- [ ] 配置 API 路由及 JWT 验证
- [ ] 实践 RBAC 和 NetworkPolicy

### 交付与排查

- [ ] 使用 Helm 管理部署
- [ ] 配置应用监控和日志
- [ ] 模拟故障并独立排查

---

# 第五部分：Technical Lead 面试重点

## 29. 必须能够回答的 20 个问题

| 序号 | 面试问题 |
|---|---|
| 1 | Docker 和 Kubernetes 有什么区别？ |
| 2 | Kubernetes 的核心架构是什么？ |
| 3 | 执行 kubectl apply 后发生了什么？ |
| 4 | Pod、Deployment 和 ReplicaSet 有什么关系？ |
| 5 | Service 为什么能够提供稳定的访问入口？ |
| 6 | ClusterIP、NodePort、LoadBalancer 有什么区别？ |
| 7 | Kubernetes 如何实现微服务的服务发现？ |
| 8 | Ingress、Gateway API 和 Kong 有什么区别？ |
| 9 | ConfigMap 和 Secret 有什么区别？ |
| 10 | 三种 Health Probe 有什么区别？ |
| 11 | CPU 和 Memory 的 Requests、Limits 有什么作用？ |
| 12 | 如何实现自动扩缩容？ |
| 13 | 如何实现尽量不中断业务的版本更新？ |
| 14 | Deployment 和 StatefulSet 有什么区别？ |
| 15 | PV、PVC、StorageClass 有什么关系？ |
| 16 | 如何排查 CrashLoopBackOff？ |
| 17 | 如何实现 Kubernetes 安全和权限控制？ |
| 18 | 如何将 CI/CD 与 Kubernetes 集成？ |
| 19 | 如何保证银行微服务的高可用性？ |
| 20 | 如何监控和排查微服务之间的调用问题？ |

## 30. 最终建议：哪些需要精通，哪些只需要了解？

```text
第一层：应用开发与部署       ████████████░░░░░░░░ 60%
第二层：生产环境及架构设计   ██████░░░░░░░░░░░░░░ 30%
第三层：底层实现及集群运维   ██░░░░░░░░░░░░░░░░░░ 10%
```

| 层级 | 建议学习时间 | 重点 |
|---|---|---|
| 应用开发与部署 | 60% | Pod、Deployment、Service、YAML、kubectl、ConfigMap、Secret、Kong、Probe、故障排查 |
| 生产环境及架构设计 | 30% | HPA、资源管理、高可用、安全、存储、CI/CD、Helm、可观测性 |
| 底层实现及集群运维 | 10% | etcd 内部原理、CNI 实现、Scheduler 算法、Operator 开发、集群安装升级 |

该时间分配是面向目标岗位的学习建议，不是行业统计。

没有必要再从头到尾学习一套四十多个小时的 Kubernetes 教程。先完成当前一小时视频，有针对性地补充知识，再通过完整的 Spring Boot 微服务项目把知识串联起来。

最终目标不是记住所有 Kubernetes 命令，而是能够设计微服务部署方案，理解每个组件为什么存在，知道如何配置、如何验证，以及故障时如何定位和解决。这才是高级全栈开发人员和 Technical Lead 应具备的 Kubernetes 能力。

---

## 官方参考资料

- [Kubernetes Concepts](https://kubernetes.io/docs/concepts/)
- [Cluster Architecture](https://kubernetes.io/docs/concepts/architecture/)
- [Workloads](https://kubernetes.io/docs/concepts/workloads/)
- [Services, Load Balancing, and Networking](https://kubernetes.io/docs/concepts/services-networking/)
- [Configuration](https://kubernetes.io/docs/concepts/configuration/)
- [Storage](https://kubernetes.io/docs/concepts/storage/)
- [Security Checklist](https://kubernetes.io/docs/concepts/security/security-checklist/)
- [Kubernetes Gateway API](https://gateway-api.sigs.k8s.io/)
- [Helm Documentation](https://helm.sh/docs/)
