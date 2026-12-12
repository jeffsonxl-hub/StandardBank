# Kong Deployment in Kubernetes: Authentication and Configuration Relationships

This reference explains the relationships between Keycloak, Kubernetes, Kong Gateway, Kong Ingress Controller (KIC), Kong Consumers, JWTs, and JWT credentials in our learning project. It describes the intended configuration and request flow; it is not a deployment verification report.

## 1. Login, Token, and API Request Flow

```mermaid
sequenceDiagram
    actor User as Alice / Postman
    participant KC as Keycloak
    participant Kong as Kong Gateway
    participant Credential as Kong JWT credential
    participant App as Transfer service

    User->>KC: Login using Authorization Code + PKCE
    KC-->>User: Access Token: signed JWT
    Note over KC: Signs with its private key<br/>Private key stays in Keycloak

    User->>Kong: API request<br/>Authorization: Bearer JWT
    Kong->>Credential: Find credential whose key matches JWT iss
    Credential-->>Kong: RS256 public key + associated Consumer
    Note over Kong: Verify signature and configured claims<br/>Associate request with Consumer

    Kong->>App: Forward request with JWT
    Note over App: Validate signature, issuer, audience, expiry<br/>Use sub to identify Alice<br/>Check account ownership
    App-->>User: Response through Kong
```

The credential lookup is internal to Kong. It is not a network request to Keycloak. The credential participant in the diagram represents Kong's configured credential data, not another deployed service.

### Step 1: Keycloak signs the Access Token

Alice authenticates through Keycloak using Authorization Code + PKCE. Keycloak issues an RS256-signed JWT Access Token.

- Keycloak signs the JWT using its private key.
- The private key remains in Keycloak; it is not copied into Kong.
- The corresponding public key allows Kong and backend services to verify the signature.

Relevant JWT claims include:

| Claim | Purpose |
| --- | --- |
| `iss` | Identifies the token issuer, our Keycloak Realm |
| `sub` | Identifies the individual user or service account |
| `aud` | Identifies the intended resource server or servers |
| `exp` | Specifies the token expiry time |

### Step 2: The caller sends the JWT to Kong

The caller includes the Access Token in the request:

```http
Authorization: Bearer <access-token>
```

Kong matches the request to a configured route and runs the JWT plugin associated with that route or service.

### Step 3: Kong selects a JWT credential

In our configuration, the JWT plugin uses `iss` to select a credential:

```text
JWT iss == Kong JWT credential key
```

The JWT credential's `key` is a lookup identifier, not a cryptographic key. Its `rsa_public_key` is the cryptographic public key used to verify the signature.

Matching `iss` only selects a candidate credential. The request must still pass signature and configured claim checks.

For this project, the credential contains:

```yaml
key: http://localhost:18080/realms/banking-lab
algorithm: RS256
rsa_public_key: |
  -----BEGIN PUBLIC KEY-----
  ...Keycloak signing public key...
  -----END PUBLIC KEY-----
```

This is an illustrative fragment, not a complete Kubernetes Secret manifest. If the declarative credential requires a `secret` field for RS256, that value is a placeholder rather than the signing key or the Keycloak Client Secret.

### Step 4: Kong validates and associates the Consumer

Kong verifies the JWT signature with the selected public key and checks configured claims, such as `exp` in our setup. The credential belongs to a Kong Consumer, so the authenticated request is associated with that Consumer.

Our standard JWT plugin configuration does not provide the backend's complete audience and business authorization checks. A valid signature alone does not establish permission to operate a particular account.

### Step 5: The backend validates and authorizes the request

Kong forwards the request with the JWT to the transfer service. The transfer service independently validates signature, issuer, audience, and expiry. It then uses `sub` to identify the caller and enforce account ownership.

For example, Alice and Bob can share a trusted issuer while still having different account permissions.

## 2. Kubernetes, KIC, and Kong Configuration

```mermaid
flowchart TB
    Helm["Helm chart + values<br/>Installs Kong and KIC"]

    subgraph K8s["Kubernetes cluster"]
        API["Kubernetes API server"]

        Resources["Configuration resources<br/>Ingress: routing rules<br/>KongPlugin: JWT settings<br/>KongConsumer: Consumer identity<br/>Secret: JWT credential fields<br/>Service / EndpointSlices: backend discovery"]

        KIC["KIC<br/>Watches resources and translates configuration"]

        subgraph Gateway["Kong Gateway"]
            Route["Route + JWT plugin"]
            Consumer["Consumer<br/>Our trusted Realm identity"]
            Cred["JWT credential<br/>key = expected issuer<br/>algorithm = RS256<br/>rsa_public_key = Keycloak public key"]
            Cred -->|"Belongs to"| Consumer
            Route -->|"Uses matching credential"| Cred
        end

        App["Transfer service Pods"]

        Resources -->|"Stored and exposed by"| API
        API -->|"Change notifications"| KIC
        KIC -->|"Updates configuration"| Gateway
        Route -->|"Accepted API traffic"| App
    end

    Helm -.->|"Installs"| KIC
    Helm -.->|"Installs"| Gateway

    KC["Keycloak"]
    KC -.->|"Public key copied into credential<br/>in our current setup"| Resources
```

The dotted Keycloak-to-configuration arrow represents our public-key configuration step. It does not mean that KIC automatically retrieves or rotates Keycloak signing keys.

### Responsibilities

| Component | Responsibility |
| --- | --- |
| Helm | Packages, renders, installs, and upgrades Kubernetes resources |
| Kubernetes | Stores configuration resources and manages workloads and backend endpoints |
| Ingress | Declares HTTP hostname/path routing to a backend Service |
| KIC | Watches relevant Kubernetes resources and translates them into Kong configuration |
| Kong Gateway | Processes API traffic, executes plugins, and proxies accepted requests |
| KongPlugin | Declares a Kong plugin's configuration; it must also be associated with the appropriate resources |
| KongConsumer | Declares a Consumer identity in Kubernetes for KIC to configure in Kong |
| Kubernetes Secret for JWT credentials | Holds the credential fields and is referenced by the KongConsumer configuration |
| Service / EndpointSlices | Identify the backend application and its available Pod endpoints |
| Keycloak | Authenticates users and clients, and issues signed Tokens |
| Transfer service | Validates the Token and enforces business authorization |

### Configuration flow versus traffic flow

```text
Configuration:
Kubernetes resources -> API server -> KIC -> Kong configuration

API traffic:
Caller -> Kong Gateway -> Transfer service Pod -> Response through Kong
```

KIC does not process API traffic. Kong uses the configuration KIC has already supplied; the API server and KIC are not contacted for each request.

KIC also watches backend changes. When Pods become ready or unavailable, Kubernetes updates endpoint information, and KIC updates Kong's upstream targets. This reconciliation is asynchronous. In the normal KIC configuration, Kong can forward directly to Pod endpoints discovered through the Service, rather than passing through the Service's ClusterIP.

Kubernetes is the execution environment for these workloads; Keycloak can also run within the same cluster. Its separate box above emphasizes its identity-provider role, not a requirement that it run outside Kubernetes.

## 3. Consumer, User, and Credential Are Different Concepts

| Item | Meaning in our setup |
| --- | --- |
| Keycloak user | Alice or Bob |
| JWT `sub` | The individual user ID |
| JWT `iss` | The Realm's issuer identity |
| Kong Consumer | A Kong identity representing our trusted Realm in this particular configuration |
| JWT credential `key` | The issuer string used to locate the credential |
| JWT credential `rsa_public_key` | The public key used to verify the signature |
| Keycloak Client Secret | A separate credential used by transfer-service to obtain service Tokens |

Consumer does not mean that Kong consumes Keycloak. It represents a caller identity inside Kong. In our issuer-based configuration, we deliberately use one Consumer for the trusted Realm rather than one Consumer per Keycloak user.

```text
Alice JWT -- same iss --+
                       +-> same JWT credential -> same Kong Consumer
Bob JWT ---- same iss -+

Alice sub -> Alice's account permissions
Bob sub   -> Bob's account permissions
```

Alice and Bob therefore map to the same Kong Consumer but remain different users through their JWT `sub` values. Per-user business authorization belongs in the backend; the shared Consumer does not distinguish Alice from Bob.

The transfer service's Keycloak Client Secret is unrelated to the Kong JWT verification credential. It authenticates transfer-service when obtaining a service Token for internal risk-service calls. That internal call continues through the Kubernetes Service and does not need to pass through external Kong.

## 4. Why the Issuer Uses localhost:18080 Rather Than keycloak:8080

Our Keycloak hostname configuration is:

```yaml
KC_HOSTNAME: http://localhost:18080
```

It consequently issues Tokens with this issuer:

```text
http://localhost:18080/realms/banking-lab
```

| Purpose | Address |
| --- | --- |
| Browser/Postman access through port forwarding | `http://localhost:18080` |
| Pod-to-Keycloak communication inside the cluster | `http://keycloak:8080` |
| Expected JWT `iss` and Kong credential lookup `key` | `http://localhost:18080/realms/banking-lab` |

Kong matches the issuer string; it does not connect to `localhost:18080` during this local JWT verification. Inside a Pod, `localhost` refers to that Pod's network namespace.

Backend services obtain public keys through the internal JWKS endpoint:

```text
http://keycloak:8080/realms/banking-lab/protocol/openid-connect/certs
```

The transfer service obtains service Tokens through:

```text
http://keycloak:8080/realms/banking-lab/protocol/openid-connect/token
```

The issuer identity and the network address used to reach Keycloak serve different purposes. Changing only Kong's credential lookup key to `keycloak:8080` would break matching with the current Tokens.

In production, a stable issuer would typically use a real HTTPS hostname, for example:

```text
https://auth.bank.example/realms/banking-lab
```

## 5. Signing-Key Rotation

Our current Kong JWT credential contains a manually configured public key. If Keycloak starts signing Tokens with a different key, the Kong credential must be updated through the Kubernetes configuration and KIC.

Do not assume the JWT header's `kid` triggers automatic Keycloak JWKS discovery in this standard JWT plugin setup. Backend Spring Security JWKS handling and Kong's explicitly configured public-key credential are separate mechanisms.

## References

- [Kong JWT plugin: credential lookup, RS256 keys, and claim checks](https://developer.konghq.com/plugins/jwt/)
- [Kong Ingress Controller architecture](https://developer.konghq.com/kubernetes-ingress-controller/architecture/)
- [Kubernetes Ingress](https://kubernetes.io/docs/concepts/services-networking/ingress/)
