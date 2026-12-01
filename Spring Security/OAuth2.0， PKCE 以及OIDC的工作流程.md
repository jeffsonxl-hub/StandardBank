沿用同一个故事：**你让照片打印店读取云相册里的照片，并用云相册账号登录打印店。**

**① OAuth 2.0：打印店怎样获得读取照片的权限？**

下面画的是常见的“授权码流程”。PKCE 的细节放在第二张图。


```mermaid
sequenceDiagram
    actor U as 你 / 浏览器
    participant C as 照片打印店
    participant A as 云相册授权服务器
    participant R as 照片资源服务器

    U->>C: 点击“连接云相册”
    C-->>U: 引导浏览器跳到云相册授权页
    U->>A: 登录，并同意“允许读取照片”
    A-->>U: 跳回打印店，带上授权码 code
    U->>C: 浏览器将 code 带给打印店
    C->>A: 用 code 兑换 Access Token
    A-->>C: 返回 Access Token
    C->>R: 携带 Access Token 请求照片
    R->>R: 检查令牌有效性与读取权限
    R-->>C: 检查通过，返回照片
```


**授权码是“兑换小票”，Access Token 是“访问通行证”。** 打印店得到的是批准范围内的权限，你的云相册密码留在云相册。

---

**② PKCE：怎样防止别人捡到授权码后冒领通行证？**

PKCE 是加在上面流程中的保护机制，重点保护“兑换授权码”这一步。

```mermaid
sequenceDiagram
    participant C as 照片打印店
    participant A as 云相册授权服务器
    participant X as 截获授权码的人

    C->>C: 生成随机秘密 verifier，自己保管
    C->>C: 计算 challenge = BASE64URL(SHA256(verifier))
    C->>A: 授权请求中发送 challenge
    Note over C,A: 用户登录并同意授权
    A->>A: 将授权码 code 与 challenge 绑定
    A-->>C: 经浏览器返回 code

    X->>A: 拿截获的 code + 错误 verifier 来兑换
    A->>A: 重新计算摘要，与 challenge 比较
    A-->>X: 不匹配，拒绝兑换

    C->>A: 提交 code + 原来的 verifier
    A->>A: 摘要匹配，且 code 有效、未使用
    A-->>C: 返回 Access Token，授权码作废
```


可以理解成：**申请时先留下一个“秘密的指纹”，兑换时再拿出秘密，让服务器核对指纹。**

别人拿到授权码和指纹，通常也无法反推出随机秘密。PKCE 保护授权码兑换；已经偷到有效 Access Token 后的冒用，需要其他保护。

---

**③ OIDC：打印店怎样确认登录的是哪个用户？**

OIDC 在 OAuth 2.0 上增加身份认证规则。下面沿用授权码 + PKCE 流程。

```mermaid
sequenceDiagram
    actor U as 你 / 浏览器
    participant C as 照片打印店
    participant A as 云相册身份提供方

    U->>C: 点击“使用云相册账号登录”
    C-->>U: 跳转到云相册，申请包含 openid
    U->>A: 完成账号认证
    A-->>U: 跳回打印店，带上授权码 code
    U->>C: 浏览器传递 code

    C->>A: 提交 code + PKCE verifier
    A-->>C: 返回 ID Token + Access Token

    C->>C: 验证 ID Token 的签名
    C->>C: 检查 iss、aud、exp，以及请求中使用的 nonce
    C->>C: 用 iss + sub 识别并关联本站用户
    C-->>U: 建立打印店自己的登录会话
```


**ID Token 是给打印店的“身份介绍信”，使用 JWT 格式。** 验证失败就不能据此完成登录；访问照片接口仍要使用具有相应权限的 Access Token。

|概念|记住它负责哪件事|
|---|---|
|**OAuth 2.0**|申请并获得访问权限|
|**PKCE**|让授权码的兑换与原申请绑定|
|**OIDC**|让客户端确认登录用户的账号身份|