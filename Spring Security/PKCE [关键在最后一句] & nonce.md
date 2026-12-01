可以把 PKCE 理解成：

> **领“兑换小票”之前，先约定一个秘密。兑换时，除了交小票，还必须证明你知道那个秘密。**

我们继续用“照片打印店连接云相册”的故事。这里的**打印店应用是申请者**。

**① 打印店先生成一个随机秘密，自己留着**

用户点击“连接云相册”时，打印店生成一串足够长、难以猜测的随机字符：

```
code_verifier = 一串随机秘密
```

它叫 **code_verifier，验证码校验值**。你可以暂时叫它“兑换暗号”。

这个暗号由应用自动生成，**用户不用输入，也不是短信验证码**。

**② 打印店把暗号变成“指纹”**

打印店对暗号执行 SHA-256 摘要运算，再用 Base64url 编码：

```
code_challenge = BASE64URL(SHA256(code_verifier))
```

这个结果叫 **code_challenge，挑战值**。

你可以理解为：

> 暗号经过机器，产生一个指纹。拿着指纹，很难反推出原来的暗号；但拿到暗号，就能重新计算指纹进行核对。

**③ 跳转到云相册，把“指纹”交过去**

打印店让浏览器打开云相册的授权页面，请求大致是：

```
GET https://auth.cloud-album.example/authorize
    ?response_type=code
    &client_id=print-shop
    &redirect_uri=https://print-shop.example/callback
    &scope=photos.read
    &code_challenge=刚才算出的指纹
    &code_challenge_method=S256
    &state=用于关联本次请求的随机值
```

先关注三个信息：

|参数|相当于说|
|---|---|
|`client_id`|我是照片打印店|
|`code_challenge`|兑换小票时，请按这个指纹核对暗号|
|`code_challenge_method=S256`|指纹是用 SHA-256 算出来的|

**原始暗号 `code_verifier` 此时留在打印店这一侧，没有放进这个浏览器跳转请求。**

**④ 你登录云相册，并同意读取照片**

云相册验证你的账号，询问你是否同意授权。

同意后，云相册生成授权码，并在后台记住这些关联：

```
授权码 code_ABC
    ├─ 申请的客户端：print-shop
    ├─ 回调地址：打印店的指定地址
    ├─ 已批准权限：photos.read
    └─ 本次约定的指纹：code_challenge
```

然后让浏览器回到打印店：

```
https://print-shop.example/callback?code=code_ABC&state=原来的值
```

打印店也会检查返回的 `state` 是否与这次请求匹配。

**⑤ 打印店拿“小票＋原始暗号”兑换令牌**

打印店向云相册的令牌接口发起 HTTPS 请求：

```
POST https://auth.cloud-album.example/token
Content-Type: application/x-www-form-urlencoded

grant_type=authorization_code
&client_id=print-shop
&code=code_ABC
&redirect_uri=https://print-shop.example/callback
&code_verifier=最开始生成的随机秘密
```

注意：这里交的是**原始暗号**，不是之前的指纹。

**⑥ 云相册重新计算指纹，检查是否一致**

云相册拿收到的 `code_verifier` 再算一次：

```
收到的暗号
    ↓ SHA-256 + Base64url
算出的指纹
    ↓
是否等于授权时保存的 code_challenge？
```

同时检查授权码是否过期、是否已经用过、客户端和回调地址是否匹配等。

全部通过，才签发 Access Token。

```
小票有效 ＋ 暗号正确 → 兑换成功
小票有效 ＋ 暗号错误 → 兑换失败
```

这就是 PKCE 的关键机制。[官方规范 RFC 7636](https://www.rfc-editor.org/rfc/rfc7636.html)

**那么，攻击者截到了小票，会发生什么？**

假设攻击者偷到了：

```
code=code_ABC
```

他抢先去兑换，但不知道打印店最初生成的 `code_verifier`。

如果他随便编一个：

```
code_verifier=我是攻击者随便编的暗号
```

云相册计算出的指纹对不上，就会拒绝。

即使攻击者也看到了授权请求里的 `code_challenge`，通常也无法从摘要反推出那个高强度随机暗号。

```
打印店：小票 + 正确暗号 → 成功
攻击者：偷来的小票 + 猜的暗号 → 失败
```

最后，补充一个容易混淆的地方：**PKCE 证明的是“兑换者持有这次申请对应的秘密”，不能单独证明“这一定是正版打印店应用”。** `client_id` 本身也不是密码。对于能够安全保存凭据的服务器端客户端，兑换时还可能需要使用客户端密钥等方式认证自己。

你可以记住这一对：

> **申请时交指纹，兑换时交原件；服务器重新算指纹，确认是同一次申请。**


## nonce

**`nonce` 是客户端为一次登录请求生成的随机值，用来确认：“这个 ID Token 对应的，确实是我这次发起的登录。”**

可以把它想成：**本次登录专属的“对号标签”。**

继续用打印店和云相册的故事。

**① 打印店发起登录，先生成一个随机标签**

```
nonce = random-ABC123
```

这是简化示例，实际应使用足够长、难以猜测的随机值。

打印店把它保存在当前这次登录的记录中，然后在跳转到云相册时带上：

```
GET /authorize
    ?client_id=print-shop
    &scope=openid
    &response_type=code
    &nonce=random-ABC123
    ...
```

相当于说：

> “请帮我认证用户。你之后给我的身份凭证里，请写上本次标签 `random-ABC123`。”

**② 云相册把这个标签写进 ID Token**

你登录成功后，在后续兑换得到的 ID Token 中，云相册放入：

```
{
  "iss": "https://auth.cloud-album.example",
  "sub": "user-123",
  "aud": "print-shop",
  "nonce": "random-ABC123"
}
```

**这个 `nonce` 也受到 ID Token 签名的保护**，不能被偷偷修改。

**③ 打印店收到 ID Token，检查标签**

除了验证签名、签发者、接收对象和有效期，还会比较：

```
我为这次登录保存的 nonce：random-ABC123
ID Token 里面的 nonce： random-ABC123
                         ↓
                       匹配 ✓
```

如果请求中发送了 `nonce`，返回的 ID Token 必须包含同样的值，客户端必须校验。[OIDC 官方规范](https://openid.net/specs/openid-connect-core-1_0.html#IDToken)

**它防的是什么？**

假设有人试图把**另一次登录得到的旧 ID Token**塞进当前流程：

```
旧 ID Token：
签名有效 ✓
还没过期 ✓
nonce = random-OLD999

当前登录期待：
nonce = random-ABC123
```

虽然令牌本身是真的，但标签不匹配：

> “这份身份证明，不属于我正在处理的这次登录。”

打印店因此拒绝接受。客户端还应在成功处理后结束该次登录记录，避免同一结果被反复接受。

**和 PKCE 有什么区别？**

|机制|检查什么|谁检查|
|---|---|---|
|**PKCE**|兑换者是否持有申请时对应的秘密|云相册的授权服务器|
|**nonce**|返回的 ID Token 是否对应这次登录请求|打印店客户端|

注意，**nonce 会随请求发送，它不像 PKCE 的 `code_verifier` 那样需要留到兑换时才提交。** 它依靠“本次请求保存的预期值”与“受签名保护的返回值”相匹配来发挥作用。

你可以这样记：

> **PKCE：来兑换的人，拿得出申请时的秘密吗？**  
> **nonce：收到的身份凭证，属于这次登录吗？**