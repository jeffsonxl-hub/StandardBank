# 在 Kong 上启用 HTTPS：完整流程图

下面是我们这次 **在 Docker Compose 中为 Kong 启用 HTTPS** 的完整流程。虚线连接的是每一步的 **comment／备注节点**。

```mermaid
flowchart TD
    A["① 准备证书工具"] --> B["② 创建本地 CA"]
    B --> C["③ 创建 Kong 私钥和证书请求"]
    C --> D["④ 定义服务器证书扩展"]
    D --> E["⑤ 使用 CA 签发 Kong 证书"]
    E --> F["⑥ 验证证书"]
    F --> G["⑦ 将运行所需文件复制到 Windows"]
    G --> H["⑧ 配置 Docker Compose"]
    H --> I["⑨ 启动 Kong HTTPS"]
    I --> J["⑩ 配置域名解析和客户端信任"]
    J --> K["⑪ 验证 HTTPS 与 API 访问"]

    A -.- AN["💬 Ubuntu WSL<br/>工具：OpenSSL"]

    B -.- BN["💬 lab-ca.key：CA 私钥，口令保护<br/>lab-ca.crt：公开 CA 证书<br/>CA:TRUE；pathlen:0<br/>CA 私钥留在 WSL"]

    C -.- CN["💬 kong.key：服务器私钥<br/>kong.csr：证书签名请求<br/>Kong 启动时需要读取私钥"]

    D -.- DN["💬 文件：kong.ext<br/>CA:FALSE<br/>extendedKeyUsage=serverAuth<br/>subjectAltName=DNS:banking-lab.local"]

    E -.- EN["💬 使用 lab-ca.key 签名<br/>生成 kong.crt<br/>有效期：90 天<br/>输入 CA 私钥口令"]

    F -.- FN["💬 openssl verify<br/>验证 CA 信任链、serverAuth 用途<br/>以及 banking-lab.local 主机名<br/>结果：kong.crt: OK"]

    G -.- GN["💬 Windows 目录：<br/>C:/Users/Administrator/.banking-lab/tls<br/>复制 kong.crt、kong.key、lab-ca.crt<br/>不复制 lab-ca.key"]

    H -.- HN["💬 文件：infra/compose/.env<br/>BANKING_TLS_DIR 指向证书目录<br/><br/>文件：infra/compose/compose.yaml<br/>只读挂载证书目录到 /kong/tls<br/>配置证书路径及 HTTPS 监听<br/>映射 18443 → 8443"]

    I -.- IN["💬 先执行 Compose config --quiet<br/>再 up -d --no-deps --wait kong<br/>确认 Kong healthy<br/>保留原 HTTP 端口 18000"]

    J -.- JN["💬 Windows hosts：<br/>127.0.0.1 banking-lab.local<br/><br/>Postman CA certificates：lab-ca.crt<br/>SSL certificate verification 保持开启"]

    K -.- KN["💬 正确域名 + 可信 CA：TLS 通过<br/>localhost：主机名不匹配，拒绝<br/>无 JWT：401<br/>有效 JWT + 本人账户：返回账户数据"]

    classDef comment fill:#fff8dc,stroke:#b7950b,stroke-dasharray:5 5,color:#333;
    class AN,BN,CN,DN,EN,FN,GN,HN,IN,JN,KN comment;
```

其中，Compose 的关键配置对应第 **⑧** 步：

```yaml
environment:
  KONG_PROXY_LISTEN: "0.0.0.0:8000, 0.0.0.0:8443 ssl"
  KONG_SSL_CERT: /kong/tls/kong.crt
  KONG_SSL_CERT_KEY: /kong/tls/kong.key

ports:
  - "127.0.0.1:18000:8000"
  - "127.0.0.1:18443:8443"

volumes:
  - ../kong/kong.yaml:/kong/declarative/kong.yaml:ro
  - "${BANKING_TLS_DIR:?Set BANKING_TLS_DIR}:/kong/tls:ro"
```

最终请求链路是：

```mermaid
flowchart LR
    P["Postman<br/>信任 lab-ca.crt"] -->|"HTTPS :18443<br/>验证 CA 签名和服务器主机名"| K["Kong<br/>kong.crt + kong.key<br/>TLS 在这里终止"]
    K -->|"HTTP :8081"| T["transfer-service"]

    C["💬 HTTPS URL 必须使用<br/>banking-lab.local"] -.- P
    N["💬 当前加密范围：Postman → Kong<br/>Kong → 微服务仍使用 HTTP"] -.- K
```

**尚未明确确认的验证项：**关闭 Postman 的自定义 CA 信任、保持 SSL 验证开启后，请求是否因证书不受信任而失败。

## 每一步为什么需要、如何工作、用什么验证

本节按上方①—⑪对应展开。生成文件、检查文件内容、验证证书和实际建立HTTPS连接是不同的检查，不能互相替代。

### ① 准备证书工具

**为什么要做？** HTTPS服务器需要一对非对称密钥和一张证明服务器身份的证书。Kong负责使用它们提供TLS服务，不负责替我们建立受客户端信任的本地CA，所以先用OpenSSL生成这些材料。

**为什么在WSL操作？** 只是因为Ubuntu已有OpenSSL，便于运行本练习命令，不是TLS要求。Windows原生OpenSSL或企业证书平台也能完成签发；证书格式和后续验证原理相同。

- **使用**：Ubuntu WSL中的OpenSSL。
- **操作**：在PowerShell执行 `wsl -d Ubuntu -- openssl version`。
- **检查什么**：确认生成和检查证书的工具可用；不检查任何服务器连接。
- **本次结果**：OpenSSL 3.5.5可用。

### ② 创建本地CA

**为什么要做？** 客户端第一次连接Kong时，不能因为服务器自称“我是banking-lab.local”就相信它。我们需要一个客户端事先信任的签发者，由它为服务器的名称和公钥背书。本地实验没有使用公共CA，因此自己建立一个学习用CA。

**背后的关系是什么？** `lab-ca.crt`中包含CA公钥；`lab-ca.key`是配套私钥。CA用私钥签署服务器证书，客户端之后用CA公钥验证签名。客户端不需要、也绝不能获得CA私钥。CA的名字不限制它只能给本项目签发证书；能否信任它，取决于客户端明确选择的信任锚。

- **输入**：CA名称 `Banking Lab Local CA`、密钥算法及长度、有效期、CA扩展和自行设置的私钥口令。
- **输出**：`lab-ca.key`（加密私钥）和 `lab-ca.crt`（公开证书，包含CA公钥）。
- **签名关系**：CA用自己的私钥签署自己的证书，因此是自签名根证书。
- **检查什么**：查看subject、issuer、有效期和CA扩展；名称相同说明其为自颁发，不能仅凭名称相同证明签名有效或客户端信任。

```bash
openssl x509 -in lab-ca.crt -noout -subject -issuer -dates
openssl x509 -in lab-ca.crt -noout -ext basicConstraints,keyUsage
```

应包含 `CA:TRUE, pathlen:0` 和证书签名/CRL签名用途。`pathlen:0`限制下级CA层级，不限制可签发服务器证书的数量或项目范围。

**信任来源**：客户端主动配置 `lab-ca.crt` 为信任锚；自签名本身并不会让浏览器或Postman自动信任它。CA私钥不交给客户端或Kong。

### ③ 创建Kong私钥和CSR

**为什么CA有密钥了，Kong还需要自己的密钥？** CA密钥负责签发身份凭证；Kong密钥负责在TLS握手中证明“我持有证书中公钥对应的私钥”。这两个职责不同，共享CA私钥会让服务器获得伪造其他证书的能力。

**为什么要CSR？** CSR把Kong的公钥和申请信息提交给签发者，同时让Kong私钥保留在申请方。公开证书可以被任何人复制，但复制者没有Kong私钥，就无法正常完成对应身份的握手证明。证书本身不包含私钥。

- **输入**：服务器名称 `banking-lab.local` 和密钥生成参数。
- **输出**：`kong.key` 与 `kong.csr`。
- **CSR包含什么**：服务器公钥、申请的主体信息及使用服务器私钥生成的签名；不包含私钥。
- **检查什么**：CSR的自签名可用于检查请求完整性和申请者持有对应私钥；不证明域名所有权，也不是CA批准。

```bash
openssl req -in kong.csr -noout -verify -subject
```

本练习的服务器私钥不设口令，以便Kong自动启动；它仍需受文件权限保护。CSR签名检查属于补充复习命令，未记录为本次已执行结果。

### ④ 定义服务器证书扩展

**为什么只有名称和公钥还不够？** 客户端还要知道这张证书允许做什么、代表哪些服务器名称。SAN列出它能代表的主机名；serverAuth声明它用于TLS服务器认证；CA:FALSE防止把它当成下级签发者。

**客户端到底比较什么？** 如果URL是 `https://banking-lab.local:18443`，客户端拿URL中的 `banking-lab.local` 与证书SAN比较。不是拿CA名称比较，也不是拿解析后的127.0.0.1与DNS SAN比较。端口不属于SAN名称。这样，即使证书由可信CA签发，但属于另一个网站，客户端也会拒绝。

- **输入/文件**：`kong.ext`，由我们明确指定证书用途和主机名。
- **检查什么**：此时只是声明签发内容，还没有验证实际服务器。

```ini
basicConstraints=critical,CA:FALSE
keyUsage=critical,digitalSignature,keyEncipherment
extendedKeyUsage=serverAuth
subjectAltName=DNS:banking-lab.local
```

| 字段 | 之后由谁使用 | 用来判断什么 |
| --- | --- | --- |
| `CA:FALSE` | 证书链验证器 | 不能作为签发其他证书的CA |
| `keyUsage` | TLS/证书验证器 | 公钥允许用于哪些密码学操作 |
| `serverAuth` | TLS客户端 | 证书允许用于TLS服务器认证 |
| `subjectAltName`（SAN） | TLS客户端 | URL主机名是否对应这台服务器 |

现代主机名验证应使用SAN，不能只依赖CN。SAN中的名称是身份声明，不负责DNS解析。

### ⑤ 使用CA签发Kong证书

**为什么还要签发？** CSR只是申请，尚未得到受信任签发者的背书。签发把服务器名称、公钥、用途和有效期绑定在同一份受签名保护的证书内容中。

**签名如何发挥作用？** CA私钥为证书的待签名内容生成数字签名；客户端用CA公钥和相应签名算法验证。如果有人替换服务器公钥、修改SAN或有效期，原签名就无法通过验证。不是把公钥和证书“比一下”，也不是用CA公钥解密整个证书。证书内容本来就是公开的。

- **输入**：`kong.csr`、`kong.ext`、`lab-ca.crt`、`lab-ca.key`及CA私钥口令。
- **输出**：`kong.crt`；使用 `-CAcreateserial` 时还生成CA序列号状态文件，通常为 `lab-ca.srl`。
- **操作**：CA私钥对证书内容签名，内容包括服务器公钥、主体、颁发者、有效期及SAN等扩展。
- **之后如何检查**：客户端使用受信任CA的公钥验证这个签名，确认受签名保护的内容未被篡改。

```bash
openssl x509 -req -in kong.csr \
  -CA lab-ca.crt -CAkey lab-ca.key -CAcreateserial \
  -out kong.crt -days 90 -sha256 -extfile kong.ext
```

这是学习用的本地签发：OpenSSL不会替我们验证真实世界的域名所有权。`Issuer`名称只是查找签发者的线索，不能代替密码学签名验证。

### ⑥ 验证签发出的证书

**为什么先离线验证？** 在加入Docker挂载、端口和DNS之前，先排除证书签名、用途、有效期、名称方面的错误。这样后续失败时，可以区分“证书本身有问题”与“部署或网络有问题”。

**这条命令如何建立信任？** `-CAfile lab-ca.crt`明确告诉验证器把本地CA当作信任锚。验证器从该证书取得CA公钥，检查Kong证书签名及链，再检查用途、时间和指定主机名。这里根CA直接签发服务器证书；存在中间CA时则需沿链逐级验证到已信任的根。离线通过并不能证明线上Kong正在使用这张证书。

```bash
openssl verify -CAfile lab-ca.crt \
  -purpose sslserver \
  -verify_hostname banking-lab.local kong.crt
```

| 输入 | 验证用途 |
| --- | --- |
| `kong.crt` | 被检查的服务器证书，提供公钥、签名、有效期与扩展 |
| `lab-ca.crt` | 作为信任锚，使用其中CA公钥验证证书签名和信任链 |
| `-purpose sslserver` | 检查证书链是否允许TLS服务器认证用途 |
| `-verify_hostname banking-lab.local` | 检查指定主机名是否匹配服务器证书身份 |
| 当前系统时间 | 判断证书链是否处于有效期内 |

**本次结果**：`kong.crt: OK`，并且实际查看SAN确认包含 `DNS:banking-lab.local`。

**检查边界**：这是离线文件验证，不会连接Kong，也不证明Kong已经加载证书或持有对应私钥；该命令没有额外配置吊销查询。

### ⑦ 将运行所需文件复制到Windows

**为什么要复制？** 本练习由Windows项目中的Compose启动Docker Desktop，选择Windows用户目录作为明确的bind mount来源，方便Kong读取证书，也方便Windows Postman选择CA文件。这是本地工具组织方式，不是TLS协议要求；也可以使用合适的WSL挂载、Docker Secret等交付方式。

**为什么复制不同文件给不同角色？** 服务器要持有 `kong.crt + kong.key`，客户端要预先信任 `lab-ca.crt`。客户端拿服务器证书只能看到它声称的身份，不能因此自动相信它。CA私钥只用于签发，运行服务器与验证服务器都不需要它，所以留在WSL。

| 文件 | 存放/使用方 | 作用 |
| --- | --- | --- |
| `lab-ca.key` | 留在WSL | 后续签发证书；不能挂载给Kong |
| `lab-ca.crt` | Windows/Postman | 客户端的公开信任锚 |
| `kong.key` | Windows目录，挂载给Kong | 服务器在TLS握手中证明持有对应私钥 |
| `kong.crt` | Windows目录，挂载给Kong | 服务器向客户端提供身份、公钥及CA签名 |
| `kong.csr`、`kong.ext` | WSL | 签发输入；运行Kong不需要它们 |

**本次Windows目录**：`C:/Users/Administrator/.banking-lab/tls`。

**检查边界**：目录清单只证明文件存在，不证明内容正确、密钥匹配或连接可用。当前为方便练习挂载整个目录，其中包括公开CA证书；Kong实际的入站TLS配置只使用服务器证书和服务器私钥。

### ⑧ 配置Docker Compose

**为什么文件生成后还不能访问HTTPS？** 文件只存在宿主机上，容器不会自动看到它们；Kong也不知道该使用哪张证书，更不会仅因文件存在就开启TLS端口。因此需要挂载文件、指定证书及私钥路径、启用SSL监听，再发布端口。

**各层如何串起来？** 客户端连接Windows的18443，Docker转发到容器8443，Kong的TLS监听器读取服务器证书和私钥完成握手。这些配置让服务器能提供TLS，但不会替客户端建立CA信任。只读挂载保护文件不被容器修改，并不等于私钥已加密或自动获得正确访问权限。

沿用上方Compose配置，在 `infra/compose/.env` 添加：

```dotenv
BANKING_TLS_DIR=C:/Users/Administrator/.banking-lab/tls
```

| 配置 | 使用的数据 | 作用 |
| --- | --- | --- |
| `BANKING_TLS_DIR` | Windows目录路径 | 供Compose解析挂载源路径，不是证书信任配置 |
| volume挂载 | Windows文件 → `/kong/tls` | 让容器能读取文件；`:ro`禁止从容器修改挂载内容 |
| `KONG_SSL_CERT` | `/kong/tls/kong.crt` | Kong向客户端呈现服务器证书 |
| `KONG_SSL_CERT_KEY` | `/kong/tls/kong.key` | Kong使用对应私钥完成TLS握手 |
| `KONG_PROXY_LISTEN` | `8443 ssl` | 在容器内启用HTTPS监听 |
| `127.0.0.1:18443:8443` | 宿主机和容器端口 | 仅将宿主机回环地址的18443转发到容器8443 |

本次为单向TLS，Kong不需要使用 `lab-ca.crt` 验证Postman身份。JWT公钥与这里的TLS证书公钥分别配置、承担不同职责。

### ⑨ 校验配置并启动Kong

**为什么要重新创建Kong？** 已运行容器不会自动应用Compose中新增的环境变量、端口映射和挂载定义。重新创建后，Kong才按新配置启动并读取证书。只改配置文件而不更新容器，访问的仍可能是旧监听器。

**为什么healthy还不算完成？** 健康检查确认进程满足所配置的检查条件，不会替外部客户端验证CA信任、URL主机名、实际端口连通或API路由。因此还需要真实HTTPS请求作为后续证据。

在项目根目录的PowerShell执行：

```powershell
docker compose --env-file .\infra\compose\.env -f .\infra\compose\compose.yaml config --quiet
docker compose --env-file .\infra\compose\.env -f .\infra\compose\compose.yaml up -d --no-deps --wait kong
docker compose --env-file .\infra\compose\.env -f .\infra\compose\compose.yaml ps kong
```

- **config检查**：Compose结构及变量插值；不会验证服务器证书是否被客户端信任。
- **healthy检查**：容器健康检查通过；不能单凭它确认外部TLS握手及主机名验证成功。
- **本次结果**：Kong healthy，18000/18443端口已发布；后续HTTPS请求才验证实际连接。

### ⑩ 配置解析与信任

**为什么需要这一步？** 客户端必须分别回答两个问题：①我应该连接哪个IP？②这个IP上的服务器，是否可信地证明自己就是URL指定的主机？域名解析解决第一个问题，证书验证解决第二个问题，缺一都不能完成预期的HTTPS访问。

**为什么在Windows配置hosts？** 这次Postman桌面程序运行在Windows，它使用所在环境的名称解析机制。`banking-lab.local`是我们为实验起的名字，没有配置相应DNS记录，所以在Windows hosts中加入本地映射。只修改WSL里的 `/etc/hosts` 不等于Windows Postman也能解析。真实部署通常通过DNS解析，不要求每台客户端手改hosts。hosts本身不参与证书签名验证。

**为什么还要在Postman导入CA？** Kong会发送服务器证书，其中虽有服务器公钥和CA签名，但攻击者同样能发送自己伪造的证书。因此“服务器发来了什么”不能直接决定“客户端信任谁”。客户端必须从事先认可的信任源取得可信CA公钥。本练习的CA是自己创建的，不在Postman默认信任范围内，所以把 `lab-ca.crt` 配入Postman的CA信任配置。

**有了CA之后怎么检查？** 客户端使用可信 `lab-ca.crt` 中的CA公钥，验证 `kong.crt` 的签名和链；再检查有效期、用途及URL主机名是否匹配SAN；随后使用服务器证书中的Kong公钥验证握手证明，确认对端持有配套私钥。CA公钥用于验证证书签名，Kong公钥用于验证服务器握手证明，二者不是同一把钥匙。

**必须手动安装到Windows系统吗？** 不必须。需要的是客户端能从自身认可的信任机制获得可信CA，而不是必须使用某个Windows目录。这里直接把CA导入Postman，并没有将它安装到Windows系统根证书库。公共网站的根CA通常已经由系统或应用的信任库预置，所以用户一般不需要手动导入。curl的 `--cacert` 则是为单次调用显式指定信任锚。

**省略时分别会怎样？** 缺少解析映射时先报DNS错误，尚未建立TLS；域名可解析但没有可信CA时，证书信任验证失败；改用localhost虽然能连接IP，却会因名称不在SAN而失败。三种错误处于不同环节，不能用关闭SSL验证来混在一起绕过。

**Windows hosts**：`C:/Windows/System32/drivers/etc/hosts`。

```text
127.0.0.1 banking-lab.local
```

**解析检查（PowerShell）**：

```powershell
[System.Net.Dns]::GetHostAddresses("banking-lab.local") |
    Select-Object IPAddressToString
```

应返回 `127.0.0.1`。hosts只解决“连接哪个IP”，不赋予证书信任。

**Postman**：Settings → Certificates → CA certificates，选择 `lab-ca.crt`，同时保持全局及请求的SSL证书验证开启。这里不是Client certificates：我们没有配置mTLS。

- **URL中的名称** `banking-lab.local`：用于服务器名称指示（SNI）及主机名验证。
- **hosts中的IP** `127.0.0.1`：实际连接地址。
- **证书SAN中的名称** `banking-lab.local`：客户端用来与URL主机名比较的身份。
- **Postman中的CA公钥**：用于证书签名及信任链验证。

只修改HTTP Host请求头不能修复HTTPS URL与证书的主机名不匹配，因为TLS验证先于HTTP请求。

### ⑪ 验证HTTPS和业务访问

**为什么既测成功也测失败？** 只看到请求成功，不足以证明客户端真的检查了服务器身份，因为关闭SSL验证也可能成功。正确CA和名称应通过、错误名称应被拒绝、没有其他信任来源时不可信CA应被拒绝，这些结果一起证明验证机制实际生效。

**为什么401也能证明TLS成功？** HTTP请求发生在TLS握手成功之后。收到Kong的401说明已经进入应用层，问题是用户认证，而非服务器证书验证。加上有效JWT并获得本人账户数据，才进一步验证网关到后端的业务链路。TLS不会替JWT验证调用用户，也不会自动赋予账户访问权限。

**curl正向检查（PowerShell）**：

```powershell
curl.exe --verbose `
  --noproxy "*" `
  --ssl-revoke-best-effort `
  --cacert "$env:USERPROFILE\.banking-lab\tls\lab-ca.crt" `
  --resolve "banking-lab.local:18443:127.0.0.1" `
  "https://banking-lab.local:18443/api/accounts"
```

`--resolve`只为本次curl请求提供解析映射；不需要hosts即可验证正确主机名。`--cacert`只为该请求指定CA，不会把CA安装到Windows信任库。`--noproxy`避免请求走代理。

Windows Schannel曾返回吊销状态未知，因为本地CA没有提供可用的吊销查询服务。本次使用 `--ssl-revoke-best-effort`允许缺失/离线的吊销信息，仍检查信任链、有效期及主机名；没有使用 `--insecure`。这不是完整的生产证书吊销方案。

| 场景/使用数据 | 检查什么 | 本次状态 |
| --- | --- | --- |
| 正确CA + 正确域名 | 证书链受信任、有效、主机名匹配，TLS握手成功 | curl和Postman通过 |
| 正确CA + URL为localhost | URL主机名不在SAN中应拒绝 | curl已正确拒绝 |
| Postman禁用自定义CA，SSL验证仍开启 | 缺少受信任签发链应拒绝；前提是没有从其他信任源信任该CA | 尚未明确反馈 |
| HTTPS无JWT | TLS后，Kong JWT插件拒绝匿名调用 | Postman返回401 |
| HTTPS有效JWT + 本人账户ID | 网关JWT校验、后端认证授权及业务访问 | 用户提供Alice账户JSON；未提供原始状态码 |

首次curl访问 `/api/notifications` 返回Kong 404：证明收到TLS内的HTTP响应，但本地Compose没有该路由；它与Kubernetes的Ingress独立。业务验证改用已有 `/api/accounts/<account-id>`。

业务请求曾返回503，启动Compose transfer-service及依赖后成功。后端此前未运行是合理解释，尚未以日志独立确认；不能因此将503认定为证书错误。

## 一张图理解：究竟拿什么验证什么

```mermaid
sequenceDiagram
    participant C as Postman / curl
    participant K as Kong
    participant T as transfer-service
    Note over C: 本地信任锚：lab-ca.crt<br/>预期服务器名称来自HTTPS URL
    C->>K: 建立TLS连接，SNI为banking-lab.local
    K-->>C: 提供kong.crt，并在握手中证明持有kong.key
    Note over C: ① CA公钥验证服务器证书签名及链<br/>② 检查有效期与用途<br/>③ URL主机名与SAN比较<br/>④ 使用证书公钥验证服务器的握手证明
    Note over C,K: 握手协商会话密钥，随后加密HTTP数据<br/>服务器私钥不会传给客户端<br/>应用数据不直接用CA公钥或证书公钥逐条加密
    C->>K: 加密的HTTP请求，包含Bearer JWT
    Note over K: 用独立配置的JWT验证公钥<br/>检查JWT签名及配置的声明
    K->>T: HTTP转发原请求及Bearer JWT
    Note over T: 验证JWT、audience及账户归属<br/>按现有应用安全配置处理
    T-->>K: 账户数据
    K-->>C: HTTPS加密响应
```

**三条边界**：CA信任检查“谁为这张服务器证书背书”；SAN检查“证书是否属于我要访问的主机”；JWT与业务授权检查“谁在调用、能访问谁的账户”。本次TLS仅覆盖客户端到Kong，后端HTTP、Keycloak、数据库及其他组件的TLS并未因此自动启用。

## 参考资料

- [OpenSSL req：创建CSR和自签名证书](https://docs.openssl.org/3.5/man1/openssl-req/)
- [OpenSSL x509：签发和查看证书](https://docs.openssl.org/3.5/man1/openssl-x509/)
- [Kong 3.9配置参考](https://docs.konghq.com/gateway/3.9.x/reference/configuration/)
- [curl选项参考](https://curl.se/docs/manpage.html)
- [Postman CA与客户端证书配置](https://learning.postman.com/docs/use/send-requests/authorization/certificates/)


## HTTPS握手详解：每一步拿什么验证什么

以下以本练习的完整、首次、单向认证 **TLS 1.3握手** 为例，不包含会话恢复、PSK、0-RTT和mTLS。我们提供的curl日志没有明确显示协商的TLS版本，因此这是一份TLS 1.3原理说明，不是对该次网络抓包的逐条还原。TLS 1.2的消息顺序和密钥派生不同，不能直接套用全部消息名称。

### 先分清：磁盘文件与网络消息

| 材料 | 由谁持有 | 是否通过握手发送 | 用途 |
| --- | --- | --- | --- |
| `lab-ca.key` | 签发者，位于WSL | 不发送，在线握手不需要 | 在签发阶段生成服务器证书签名 |
| `lab-ca.crt` | 客户端预先信任的CA配置 | 不需要从Kong下载根CA；服务器发来的根也不能自动建立信任 | 提供可信CA公钥及信任锚 |
| `kong.crt` | Kong磁盘文件 | 发送证书内容，不是发送本地文件路径 | 提供服务器公钥、SAN、有效期、用途和签发者签名 |
| `kong.key` | Kong磁盘文件 | 私钥绝不发送 | 为本次握手生成CertificateVerify签名 |
| `kong.csr`、`kong.ext` | 签发时使用 | 不发送，在线握手不需要 | 已用于申请和签发证书 |
| 双方临时密钥对 | TLS库在内存生成 | 只发送临时公钥，临时私钥不发送 | 使用ECDHE等方式计算共享秘密 |
| 握手流量密钥、应用流量密钥 | 双方分别在内存派生 | 不直接发送 | 加密并校验握手记录和HTTP记录 |

本地文件名只是我们的组织方式。协议中传递的是证书、签名、公钥参数等编码数据，不存在要求客户端读取名叫 `kong.crt` 的文件的规定。

### 第0步：从URL确定身份和连接位置

访问：`https://banking-lab.local:18443/api/accounts/<account-id>`。

- **客户端读取的数据**：URL主机名、端口、Windows名称解析结果。
- **使用的文件**：本次由Windows `hosts` 提供 `banking-lab.local → 127.0.0.1`；正常环境也可以来自DNS，不一定有本地文件。
- **执行过程**：客户端连接127.0.0.1的18443端口，Docker将其转给Kong8443。
- **验证边界**：此时只建立TCP连接，尚未验证证书。URL中的主机名保留下来，作为后续SAN检查的预期身份；IP能连通不代表服务器可信。
- **失败表现**：解析错误、连接拒绝或超时；这些发生在TLS证书验证之前。

### 第1步：客户端发送ClientHello

客户端发送支持的TLS版本、密码套件、签名算法、密钥交换组、客户端随机数，以及临时密钥交换公钥（key_share）。本例还发送SNI `banking-lab.local`；ALPN可以声明支持HTTP/1.1等应用协议。

- **数据来源**：客户端TLS库配置、URL主机名和运行时随机数/临时密钥。
- **谁检查**：Kong检查提议是否有可接受的版本、算法和密钥交换参数。
- **使用哪些证书文件**：ClientHello本身不携带 `lab-ca.crt` 或JWT，也不使用CA私钥。
- **目的**：提出双方如何通信，并告诉Kong本次希望访问的服务器名称。SNI用于服务器选证书，不等于客户端已经验证了服务器身份。
- **失败表现**：没有共同版本、算法或参数无效时握手无法继续；必要时服务端可要求更合适的key_share，此处省略重试分支。

### 第2步：Kong返回ServerHello，双方派生握手密钥

Kong选择客户端支持的TLS版本、密码套件和密钥交换参数，返回服务器随机数及服务器临时公钥。

- **客户端检查的数据**：选择的版本和套件是否属于自己提供的可接受选项，服务器key_share是否满足所选密钥交换组的要求。
- **双方用于计算的数据**：自己的临时私钥、对方临时公钥，以及握手消息摘要等上下文。
- **计算结果**：双方各自得到同一个ECDHE共享秘密，并使用TLS 1.3密钥派生机制（HKDF）得到握手流量密钥。
- **没有使用什么**：不是用CA公钥或 `kong.key` 直接产生ECDHE共享秘密；服务器证书公钥和临时密钥交换公钥是两种不同角色的公钥。

从ServerHello之后，TLS 1.3的EncryptedExtensions、Certificate、CertificateVerify和Finished受到握手密钥保护。不过此时客户端还未完成服务器身份验证：能够解开握手数据，不等于已经知道对方是谁。

### 第3步：Kong发送服务器参数和证书

Kong发送EncryptedExtensions，其中可包括选择的ALPN；之后通过Certificate消息发送从 `kong.crt` 加载的证书内容。若使用中间CA，通常还需发送中间证书；本例是根CA直接签发服务器证书。

**客户端得到的关键内容**：

```text
服务器公钥：从kong.crt取得
主体：CN=banking-lab.local
签发者：CN=Banking Lab Local CA
SAN：DNS:banking-lab.local
用途：serverAuth，CA:FALSE
有效期：notBefore / notAfter
CA签名：覆盖证书的待签名内容
```

客户端还检查扩展协商是否合法，例如服务器选择的ALPN应在客户端提议范围内。网络上传来的证书目前是“待验证材料”，不能因为看到熟悉的Issuer字符串就信任它。

### 第4步：客户端建立信任链并验证证书签名

**核心问题：这张证书是否由我信任的签发者签发，而且没有被修改？**

| 使用的数据 | 从哪里来 | 具体用途 |
| --- | --- | --- |
| Kong证书的待签名内容和CA签名 | 服务器Certificate消息，源自 `kong.crt` | 被验证的内容与签名 |
| CA公钥 | 客户端已信任的 `lab-ca.crt` | 使用对应算法验证上述签名 |
| CA标识、CA约束等 | 服务器证书及签发者证书 | 构造并验证合法签发链 |
| 可信根配置 | Postman导入的CA或curl的 `--cacert` | 决定链最终是否到达客户端认可的信任锚 |

**本例的链**：`kong.crt → lab-ca.crt（本地信任锚）`。

如果存在中间CA，则逐级检查签名和CA约束直到受信任的根。服务器即使发送了一张自签名根证书，也不能替客户端决定信任它。根CA的自签名不是信任来源，信任来自客户端事先的配置。

**失败表现**：不可信签发者、链不完整、签名不合法或CA约束不满足等。TLS库具体执行各项检查的先后顺序可能不同，本节按理解顺序拆分。

### 第5步：客户端检查时间、用途和服务器名称

链验证还不够。即使证书确实来自可信CA，也可能已经过期、用途不符或属于其他网站。

| 检查 | 用哪些数据 | 本次如何判断 |
| --- | --- | --- |
| 有效期 | 证书链中需要检查的证书有效期、本机当前时间及验证策略 | 证书不能尚未生效或已过期 |
| 服务器用途 | `extendedKeyUsage`、`keyUsage`、基本约束及协商的算法 | 本例证书明确允许serverAuth及需要的密钥用途 |
| 主机名 | URL中的 `banking-lab.local` 与服务器证书SAN | `DNS:banking-lab.local`匹配；localhost不匹配 |
| 不支持的关键扩展等 | 证书扩展及验证器能力 | 不能忽略不理解且被标为关键的扩展 |

**名称检查不读取Windows hosts来“证明身份”**：hosts只给出连接地址。攻击者即使让某域名解析到自己的IP，如果不能提供该域名对应的可信证书及握手证明，客户端仍应拒绝。

**本次证据**：用正确域名请求成功；将URL改成localhost后，Schannel明确报告证书名称不匹配并终止连接。

### 第6步：按客户端策略检查吊销信息

**核心问题：证书虽然尚未过期，是否已因私钥泄漏等原因被撤销？**

- **可能使用的数据**：证书序列号、签发者信息、CRL列表、OCSP响应及缓存，具体取决于客户端和环境；这些信息可能由网络获取，不一定是本地文件。
- **验证原理**：验证吊销信息的签名、适用证书与新鲜度，再按策略决定继续或拒绝。是否执行、信息不可得时是否拒绝，并非所有TLS客户端都相同。
- **本次遇到的情况**：Windows Schannel报 `CERT_TRUST_REVOCATION_STATUS_UNKNOWN`；本地实验没有配置可用的吊销服务。
- **本次处理**：curl添加 `--ssl-revoke-best-effort`，允许缺失或离线的吊销分发信息，不关闭CA签名、有效期和主机名验证。

这一步是证书验证策略的一部分，可能与第4、5步交错执行，并不是TLS规定的一条独立握手消息。不要把“吊销状态未知”理解为“已被吊销”。

### 第7步：验证CertificateVerify——对端真的持有服务器私钥吗？

**核心问题：拿到公开kong.crt的人很多，为什么别人不能复制它冒充Kong？**

1. Kong用 `kong.key` 对TLS 1.3规定的上下文字符串及握手消息摘要等数据生成签名，放入CertificateVerify消息。
2. 客户端从已经验证过的 `kong.crt` 中提取**Kong公钥**。
3. 客户端根据协商的签名算法，验证这份签名是否与本次握手数据对应。

| 材料 | 角色 |
| --- | --- |
| `kong.key` | Kong生成握手证明，私钥不传输 |
| `kong.crt`中的服务器公钥 | 客户端验证握手证明 |
| 已收发握手消息的摘要及TLS规定的上下文 | 把签名绑定到本次握手，不能简单复用旧签名 |
| CertificateVerify里的签名 | 本次待验证的证明 |

**与第4步的区别**：第4步用 **CA公钥** 验证“这张证书”；本步骤用 **Kong公钥** 验证“本次连接的对端”。前者由CA在签发时签名，后者由Kong在每次完整握手时签名。

如果只有复制来的证书而没有对应私钥，签名检查无法正常通过。对端的临时密钥交换参数也通过握手摘要绑定到这个经过认证的握手中。

### 第8步：验证服务端Finished——双方是否得到一致的握手状态和秘密？

Kong发送Finished。它不是另一张证书，也不是用CA私钥签出来的。

- **Kong使用**：由服务端握手流量秘密派生的finished_key，以及截至CertificateVerify等消息的握手摘要，计算HMAC校验值。
- **客户端使用**：自己独立派生出的相同服务端finished_key、自己记录的握手摘要和收到的Finished校验值。
- **检查**：按协议重新计算并核对校验值，确认握手消息和密钥状态一致；失败则中止。
- **与证书的关系**：Finished本身不再读取CA公钥或服务器私钥。其身份保证依赖于前面证书及CertificateVerify等检查都已通过。

握手记录本身还有AEAD完整性校验。Finished额外确认整个握手摘要和派生密钥状态，不能把两者混为同一个检查。

### 第9步：客户端发送Finished，Kong验证

客户端用客户端方向的finished_key和相应握手摘要生成Finished；Kong使用自己派生的对应密钥及握手摘要进行验证。

- **数据来自哪里**：握手期间内存中派生的密钥和消息摘要，不来自新的证书文件。
- **证明什么**：客户端得到对应的握手秘密，双方握手状态一致。
- **不证明什么**：本例没有客户端证书，因此这不证明客户端是Alice。能完成单向TLS握手的客户端仍可能是匿名用户。

mTLS才会增加客户端Certificate及CertificateVerify等认证过程；本练习没有启用。Alice的身份由后续JWT证明。

### 第10步：使用应用流量密钥发送HTTPS请求和响应

双方通过HKDF等TLS 1.3密钥派生步骤，根据共享秘密及对应握手摘要生成应用流量秘密，再派生各方向的记录加密密钥和IV。应用密钥的派生节点与使用时机由协议规定，并非一定等到双方Finished都收完才开始派生。

**每条TLS记录的保护使用**：应用流量密钥、由IV和记录序列号形成的nonce、记录头等附加认证数据、密文与认证标签。接收方使用对应材料进行AEAD解密和完整性验证；不通过时不会把记录当作合法HTTP数据交给应用。

**不是怎么做的**：不会用CA公钥逐条加密HTTP，也不会把应用会话密钥通过网络明文发给对方。服务器长期证书私钥负责认证；临时密钥交换及派生出的对称密钥负责这次连接的数据保护。

随后Kong才能处理HTTP路径、JWT、限流及转发。JWT验证使用另外配置的JWT签名验证公钥，与 `lab-ca.crt` 和 `kong.crt` 的公钥不是同一职责；后端再按现有配置验证令牌和账户归属。

### 按消息顺序回看完整过程

```mermaid
sequenceDiagram
    participant P as Postman / curl
    participant K as Kong
    Note over P: 本地预置信任lab-ca.crt<br/>URL指定预期名称banking-lab.local
    P->>K: ClientHello：SNI、版本、算法、客户端临时公钥
    K-->>P: ServerHello：所选参数、服务器临时公钥
    Note over P,K: 双方各自计算ECDHE共享秘密<br/>派生握手流量密钥
    K-->>P: EncryptedExtensions
    K-->>P: Certificate：kong.crt内容
    Note over P: CA公钥验证证书签名和信任链<br/>检查有效期、用途、SAN与吊销策略
    K-->>P: CertificateVerify：kong.key生成的握手签名
    Note over P: 使用kong.crt里的Kong公钥<br/>验证签名及本次握手摘要
    K-->>P: 服务端Finished
    Note over P: 使用派生密钥和握手摘要验证Finished
    P->>K: 客户端Finished
    Note over K: 使用对应派生密钥和握手摘要验证
    Note over P,K: 应用数据使用应用流量密钥加密及完整性保护
    P->>K: HTTPS：GET账户 + Bearer JWT
    Note over K: 验证JWT并向后端转发HTTP
    K-->>P: HTTPS：账户响应
```

### 快速对照：六种容易混淆的校验

| 问题 | 使用的验证材料 | 不是使用什么 |
| --- | --- | --- |
| 去哪个IP？ | hosts/DNS解析结果 | CA证书签名 |
| 证书是谁签的、可信吗？ | 可信CA公钥、证书签名和链 | 只看Issuer名称 |
| 证书属于我要访问的主机吗？ | URL主机名、SAN | CA的名称或主机名 |
| 对端持有服务器私钥吗？ | Kong公钥、CertificateVerify签名、握手摘要 | CA私钥 |
| 握手数据与密钥状态是否一致？ | Finished派生密钥、握手摘要、HMAC | 服务器证书有效期 |
| 谁在调用、能访问谁的账户？ | JWT签名和声明、业务账户归属 | TLS服务器证书 |

**参考**：[RFC 8446第2节协议概览、第4.4节认证消息、第5节记录协议及第7节密钥计算](https://www.rfc-editor.org/rfc/rfc8446.html)。以上消息、CertificateVerify、Finished及派生密钥职责按TLS 1.3说明；主机名、信任库和吊销检查还取决于客户端的证书验证策略。
