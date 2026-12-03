| 状态码     | 名称                     | 常见含义                   |
| ------- | ---------------------- | ---------------------- |
| **200** | OK                     | 请求成功，可以返回响应体           |
| **201** | Created                | 成功创建资源，例如创建一笔转账        |
| **202** | Accepted               | 已接受请求，但处理尚未完成          |
| **204** | No Content             | 请求成功，没有响应体             |
| **301** | Moved Permanently      | 资源永久迁移到新地址             |
| **302** | Found                  | 临时重定向                  |
| **303** | See Other              | 去另一个地址获取结果，通常使用 GET    |
| **304** | Not Modified           | 缓存仍有效，不返回资源正文          |
| **307** | Temporary Redirect     | 临时重定向，保持原请求方法和请求体      |
| **308** | Permanent Redirect     | 永久重定向，保持原请求方法和请求体      |
| **400** | Bad Request            | 请求格式或参数有问题             |
| **401** | Unauthorized           | 缺少有效认证，例如未提供令牌或令牌过期    |
| **403** | Forbidden              | 服务器拒绝访问，例如无权操作他人账户     |
| **404** | Not Found              | 资源或接口不存在               |
| **405** | Method Not Allowed     | 地址存在，但不支持该 HTTP 方法     |
| **409** | Conflict               | 请求与资源当前状态冲突            |
| **413** | Content Too Large      | 请求体超过允许大小              |
| **415** | Unsupported Media Type | 不支持请求的媒体类型，例如接口要求 JSON |
| **422** | Unprocessable Content  | 请求格式正确，但内容无法按业务规则处理    |
| **429** | Too Many Requests      | 请求过于频繁，触发限流            |
| **500** | Internal Server Error  | 服务端发生未预期错误             |
| **502** | Bad Gateway            | 网关从上游收到无效响应            |
| **503** | Service Unavailable    | 服务暂时无法处理请求，例如过载或维护     |
| **504** | Gateway Timeout        | 网关等待上游响应超时             |