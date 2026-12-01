# JWT（RS256）签名与验证流程

```mermaid
flowchart TD
  subgraph AUTH[认证服务器 Auth Server：签发 JWT]
    A[准备 Header JSON 和 Payload JSON] --> B[分别进行 Base64URL 编码]
    B --> C[拼接签名输入<br/>base64url(header) + "." + base64url(payload)]
    C --> D[SHA-256 计算签名输入的哈希]
    D --> E[使用 RSA 私钥执行 RS256 签名<br/>包含规范的签名编码与填充]
    E --> F[对签名字节进行 Base64URL 编码]
    C --> G[JWT = 前两段 + "." + 编码后的 Signature]
    F --> G
  end

  subgraph CLIENT[客户端 Client]
    H[接收并保存 JWT] --> I[请求 API 时携带 JWT<br/>Authorization: Bearer token]
  end

  subgraph API[API Server：验证 JWT]
    J[收到 JWT，拆分成三段] --> K[取原样的前两段编码文本<br/>用点号连接形成签名输入]
    J --> L[将第三段 Base64URL 解码<br/>还原签名字节]
    K --> M[对签名输入计算 SHA-256 哈希]
    L --> N[使用可信的对应 RSA 公钥<br/>执行 RS256 验签]
    M --> N
    N --> O{签名是否有效?}
    O -->|否| P[拒绝：401 Unauthorized]
    O -->|是| Q[解码 Header/Payload 并校验<br/>算法、iss、aud、exp、nbf 等适用约束]
    Q --> R{令牌与权限校验通过?}
    R -->|否| S[拒绝请求：依具体原因返回 401 或 403]
    R -->|是| T[允许继续处理 API 请求]
  end

  G --> H
  I --> J

  subgraph SECURITY[风险与防护：签名有效 ≠ 持有人可信]
    U[风险：攻击者盗取未过期的 Bearer JWT] --> V[可能直接重放令牌访问 API]
    W[传输防护：全程 HTTPS] --> X[降低传输中窃听风险]
    Y[令牌防护：短有效期、安全存储、撤销与刷新令牌轮换] --> Z[缩小失窃后的滥用窗口]
    AA[高安全场景：DPoP 或 mTLS 发送方约束] --> AB[降低仅凭被盗令牌重放的风险]
  end
  I -.令牌泄露风险.-> U
```
[[Spring Security/images/mermaid-diagram.png]]
## 要点

1. **典型角色**：认证服务器持有私钥并签发 JWT；客户端通常只负责携带 JWT；API Server 使用可信公钥验证。
2. **签名输入**：`Base64URL(header) + "." + Base64URL(payload)`；验签时对收到的这段**原始编码文本**进行验证，不是先解码 JSON 再重新编码。
3. **哈希与编码不同**：SHA-256 是单向哈希；Base64URL 是可逆编码，**不提供保密性**。
4. **公钥做什么**：RS256 验签算法使用公钥检查签名与收到的签名输入是否匹配；实现中还会校验规定的填充/摘要编码，不是简单把签名“解密回原始 JSON”。
5. **签名验证成功不等于授权成功**：还需验证令牌的签发方、目标受众、有效期，以及业务权限。
6. **注意**：此前“65 → 588 → 65”是教科书级原始 RSA 运算的数字演示，不是标准 RS256 的完整实现。

## 风险与防护（补充）

| 风险或问题 | 关键结论 | 建议措施 |
|---|---|---|
| 拿到公开的 Public Key | 可以验证签名，但不能据此伪造有效签名 | 从可信渠道获取公钥，并限制允许的验签算法 |
| JWT 在网络中被窃听 | 未加密的 Payload 可被读取，Bearer JWT 也可能被直接重放 | 全程 HTTPS，不在 URL 或日志中暴露令牌 |
| JWT 被盗后未被修改 | 签名仍然有效；验签**不能**识别是否由原持有人发送 | 短有效期、安全存储、服务端撤销机制；严格保护并轮换 Refresh Token |
| 需要防止仅凭被盗令牌调用 API | 普通 Bearer Token 本身不证明当前请求方持有专用密钥 | 高安全场景使用 DPoP 或 mTLS 发送方约束 |

**一句话记忆：签名防篡改，不防盗用；HTTPS 防传输窃听，令牌保护与发送方约束降低盗用风险。**
