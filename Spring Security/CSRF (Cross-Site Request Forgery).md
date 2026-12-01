CSRF means **Cross-Site Request Forgery**. In Spring Security, CSRF protection prevents another website from making unwanted requests using a user’s logged-in session.

Imagine this situation:

1. You log in to `bank.com`.
2. The browser stores the bank’s session cookie.
3. You visit a malicious website.
4. That website secretly submits this request:

```
POST https://bank.com/transfer
amount=1000&to=hacker
```

The browser may automatically send the bank session cookie. Without CSRF protection, the bank could think the request came from you.

### How a CSRF token protects the request

The server generates a random token:

```
csrf-token = abc123xyz
```

A legitimate form sends both the session cookie and the CSRF token:

```
<form method="post" action="/transfer">
    <input type="hidden"
           name="_csrf"
           value="abc123xyz">
</form>
```

Spring Security checks:

```
Valid session cookie?
        +
Valid CSRF token?
        ↓
Allow request
```

The malicious website cannot normally read the token because browsers prevent one website from reading another website’s content.

### Spring Security behavior

Spring Security enables CSRF protection by default. It mainly checks methods that change data:

```
POST
PUT
PATCH
DELETE
```

Read-only methods such as `GET` normally do not require a CSRF token. This is one reason `GET` requests should not modify data.

With Thymeleaf and Spring Security integration, the token is usually added to forms automatically.

For JavaScript requests, the token is normally sent in a header:

```
fetch("/users/10", {
    method: "DELETE",
    headers: {
        "X-CSRF-TOKEN": csrfToken
    }
});
```

### When can CSRF protection be disabled?

For a stateless REST API that uses a token in the `Authorization` header:

```
Authorization: Bearer eyJ...
```

CSRF protection is often disabled because browsers do not automatically add this header to requests from malicious websites:

```
@Bean
SecurityFilterChain securityFilterChain(HttpSecurity http)
        throws Exception {

    return http
            .csrf(csrf -> csrf.disable())
            .build();
}
```

But if authentication uses a cookie, including a JWT stored in a cookie, CSRF can still be a risk because the browser sends cookies automatically.

A simple rule is:

|Authentication method|CSRF protection|
|---|---|
|Session cookie|Usually required|
|JWT stored in a cookie|Usually required|
|Bearer token manually sent in `Authorization`|Often unnecessary|
|Basic authentication in a browser|May still be required|

CSRF protects against **forged requests using existing login credentials**. It does not protect against XSS, stolen passwords or stolen access tokens.