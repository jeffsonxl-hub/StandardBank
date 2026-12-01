**Bearer 的意思是“持有者”。** 在这里表示：

> **拿着这张有效通行证的人，就可以使用它对应的权限，不需要再证明自己持有某个密码学密钥。**

像一张“不记名门票”：工作人员检查票是否有效，但不要求持票者证明“我就是最初买票的人”。[Bearer 官方规范](https://www.rfc-editor.org/rfc/rfc6750.html)

把这一行拆开看：

```
Authorization: Bearer abc123
│              │      │
认证信息的请求头 认证方案  实际的访问令牌
```

打印店相当于对云相册说：

> “我使用 Bearer 方式访问，这是我的通行证 `abc123`，请检查。”

云相册仍然需要检查令牌是否有效、是否过期、权限是否足够。**Bearer 不代表不检查，而是使用者不需要额外证明自己持有绑定的密钥。**

因此，别人如果偷到这个有效令牌，也可能原样使用它。

**有其他选项，但要看服务器支持什么**

`Authorization` 后面的词叫 **认证方案（Authentication Scheme）**，不能由客户端随意替换。

|方案|请求示例|生动理解|
|---|---|---|
|**Bearer**|`Authorization: Bearer <token>`|出示有效门票|
|**Basic**|`Authorization: Basic <编码后的账号密码>`|每次出示账号和密码|
|**DPoP**|`Authorization: DPoP <token>`，并附带额外的证明请求头|出示门票，还要证明你持有与票绑定的私钥|

**Basic：提交账号密码**

例如教学账号密码：

```
alice:123456
    ↓ Base64 编码
YWxpY2U6MTIzNDU2
```

请求就是：

```
Authorization: Basic YWxpY2U6MTIzNDU2
```

注意，**Base64 是编码，不是加密**，可以还原，因此也需要 HTTPS 保护传输。[Basic 官方规范](https://www.rfc-editor.org/rfc/rfc7617.html)

**DPoP：令牌之外，还要证明“我有钥匙”**

请求大致是：

```
Authorization: DPoP <Access Token>
DPoP: <用客户端私钥签名的本次请求证明>
```

服务器既检查令牌，也检查证明是否与令牌绑定的密钥、本次请求等信息匹配。这样，攻击者**仅偷走 Access Token**，通常还不足以使用它。[DPoP 官方规范](https://www.rfc-editor.org/rfc/rfc9449.html)

最后，把它和前面的概念连接起来：

```
JWT    → 令牌采用什么格式？
Bearer → 拿着令牌，按什么方式使用？
PKCE   → 兑换令牌时，怎样防止授权码被冒领？
```

**一个 JWT 可以作为 Bearer Token 使用，一串随机字符也可以。PKCE 保护的是兑换过程，不会自动让兑换出来的 Bearer Token 具备防盗用能力。**