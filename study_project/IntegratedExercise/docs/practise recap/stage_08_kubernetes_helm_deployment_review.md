# Stage 8: Kubernetes and Helm — a practical recap

Updated: 2026-12-12. Based on this repository and our learning session.

**The goal: run our existing banking system in Kubernetes, expose it through Kong, and manage the applications with Helm.**

Read one section at a time. Each section answers: **what did we do, why did we do it, and which files matter?** The command tables are at the end.

## 1. The overall picture

```mermaid
flowchart TB
    P[Postman] -->|Access token and request| K
    P -->|Login and obtain token| KC
    subgraph Kubernetes
        subgraph kong namespace
            K[Kong Gateway]
            C[Kong Ingress Controller]
        end
        subgraph banking-lab namespace
            I[Ingress and Kong configuration] -. Watched by .-> C
            T[Transfer service] -->|Service DNS| R[Risk service]
            T -->|Transfer and Outbox| PG[(PostgreSQL)]
            T -->|Publish Outbox event| MQ[RabbitMQ]
            MQ --> N[Notification service]
            N --> MY[(MySQL)]
            KC[Keycloak]
        end
        C -. Configures .-> K
        K -->|Route to transfer backend| T
    end
```

**The banking logic stayed in Java. Kubernetes changed how we run and connect the components.**

| Tool | Its job in this project |
| --- | --- |
| Docker | Build an application image |
| Kubernetes | Run containers and maintain the requested state |
| kubectl | Send instructions to Kubernetes and inspect the result |
| Helm | Generate Kubernetes resources from templates and manage releases |
| Kong Gateway | Handle incoming API traffic |
| Kong Ingress Controller (KIC) | Read Kubernetes routing/plugin resources and configure Kong |

**KIC configures traffic rules. Kong Gateway handles the traffic itself.**

## 2. Choose the cluster and group the project

We used the local cluster provided by Docker Desktop.

| Term | Simple meaning | Our value |
| --- | --- | --- |
| Context | Which cluster and credentials kubectl uses | `docker-desktop` |
| Node | A machine that runs Pods | `desktop-control-plane` |
| Namespace | A named group of resources | `banking-lab`; Kong uses `kong` |
| Pod | The smallest deployable unit; ours usually contains one application container | A running risk-service instance |

File: `infra/k8s/01_namespace.yaml`.

**A namespace groups resources. It does not automatically isolate their network traffic.** Our local cluster has one node, so two Pods do not provide protection against that node failing.

## 3. Deploy the infrastructure and keep its data

We created infrastructure first because the applications depend on it.

| Component | Why we need it | File group |
| --- | --- | --- |
| PostgreSQL | Accounts, transfers, Outbox | `02`–`05` |
| MySQL | Notification records | `06`–`08` |
| RabbitMQ | Transfer events and dead letters | `09`–`12` |
| Keycloak | Users, login, user/service tokens | `13`–`15` |

All numbered files are under `infra/k8s/`. The numbers show our learning/dependency order; **Kubernetes does not start everything in filename order or wait for readiness just because files are numbered**.

### The four pieces we connected

| Resource | Purpose |
| --- | --- |
| Secret | Supply credentials |
| PVC | Request persistent storage |
| StatefulSet | Run the component with a stable Pod identity |
| Service | Provide its network name and port |

```text
StatefulSet → Pod → mounted PVC → persistent storage
                 ↑
          Secret supplies credentials
```

**PVC means PersistentVolumeClaim: a request for storage.** A PV represents the storage allocated to satisfy it. Our default `standard` StorageClass provisions local storage, and the claims became `Bound`.

**Replacing a Pod can preserve its PVC data. A PVC is not a backup.** Deleting storage, losing the host, or corrupting the database is a different problem.

**Important storage configuration — simplified from the StatefulSets:**

```yaml
volumeMounts:
  - name: data
    mountPath: /opt/keycloak/data
volumes:
  - name: data
    persistentVolumeClaim:
      claimName: keycloak-data
```

This mounts the existing claim into the container. Each infrastructure component has its own data claim.

### Infrastructure details worth remembering

- **PostgreSQL initialization scripts run when the data directory is first initialized.** Updating the script does not recreate users or databases on an existing PVC.
- RabbitMQ definitions describe the exchanges, queues, bindings, and dead-letter policy. We imported the definitions into RabbitMQ; **creating a ConfigMap alone does not apply broker configuration**.
- The normal event route is `banking.events` → `transfer.completed.v1` → notification queue. Failed messages use `banking.events.dlx` and `transfer.completed.v1.failed` → DLQ.
- Keycloak imports the realm from `keycloak-realm-import`, a Secret mounted as files. Existing realm data is not overwritten automatically on every restart.
- Keycloak uses **`start-dev` and `dev-file`** in this exercise. This is a local learning setup.
- Redis was not added to this Kubernetes deployment; account caching remains a separate learning item.

## 4. Make application images available to the node

We reused the three application images built in Stage 7:

```text
banking-lab/risk-service:local
banking-lab/transfer-service:local
banking-lab/notification-service:local
```

**An image visible to Docker Desktop is not necessarily available inside the Kubernetes node's container runtime.** In our environment, the node was itself a container with a separate containerd image store.

The Pods used **`imagePullPolicy: Never`**. Kubernetes therefore required the image to already exist on the node.

We solved `ErrImageNeverPull` by importing the image into the node's **`k8s.io` containerd namespace**, then checking `crictl images`.

The successful import command is in the command tables. We used `cmd.exe` for the binary pipe rather than passing an image archive through a PowerShell text pipeline.

**For later code changes:** build a new image, make it available to the node, then deploy it. Prefer a new image tag. Rebuilding `:local` alone does not replace an already running Pod.

## 5. Run each microservice

We first wrote plain Kubernetes YAML to understand each piece.

| Service | Original files | Current Helm chart |
| --- | --- | --- |
| Risk | `16_risk-service-configMap.yaml`, `17_risk-service.yaml` | `infra/helm/risk-service/` |
| Transfer | `19_transfer-service-configMap.yaml`, `20_transfer-service.yaml` | `infra/helm/transfer-service/` |
| Notification | `21_notification-service-configMap.yaml`, `22_notification-service.yaml` | `infra/helm/notification-service/` |

Each application uses three main resources:

| Resource | Question it answers |
| --- | --- |
| Deployment | Which image, how many copies, which settings, how to update? |
| Service | How do other applications reach those copies? |
| ConfigMap | Which non-secret settings does this environment need? |

**A Deployment maintains the desired number of Pods through a ReplicaSet.** We normally manage the Deployment, rather than creating individual application Pods ourselves.

**Important Deployment configuration — risk-service example:**

```yaml
replicas: 2
selector:
  matchLabels:
    app: risk-service
template:
  metadata:
    labels:
      app: risk-service
```

The selector matches the Pod labels. A Service uses a matching selector to find the application's Pods too.

### Configuration: where do the values come from?

**Start with what the application reads**, such as `application.yaml`, Spring Boot properties, and custom configuration classes. Kubernetes does not invent application settings.

| Setting | Where we put it |
| --- | --- |
| Database URL, RabbitMQ host, JWT audience | ConfigMap |
| Database password, RabbitMQ password, OAuth client secret | Secret |
| Image, replicas, resource budget | Deployment, now generated by Helm |

**Important configuration injection:**

```yaml
envFrom:
  - configMapRef:
      name: transfer-service-config
env:
  - name: TRANSFER_DB_PASSWORD
    valueFrom:
      secretKeyRef:
        name: postgres-secret
        key: transfer-password
```

This turns ConfigMap/Secret entries into container environment variables. The application reads those variables.

**Editing a ConfigMap or Secret does not update environment variables in existing containers.** Our charts do not yet include a checksum annotation to trigger a rollout for config-only changes. Restart the relevant Deployment when needed.

**A Kubernetes Secret is not automatically encrypted just because it is base64 encoded.** Our `*.local.yaml` secret files and Keycloak imports are ignored by Git. The Helm values contain Secret names and keys, rather than their passwords.

### Resources and probes

**Requests** help Kubernetes schedule a Pod. **Limits** cap resource use: CPU can be throttled; exceeding the memory limit can lead to an OOM kill.

Our app defaults are CPU request `100m`, memory request `256Mi`, CPU limit `1`, memory limit `512Mi`.

| Probe | Purpose | Our application charts |
| --- | --- | --- |
| Startup | Allow the application time to start | HTTP health for risk; TCP for transfer/notification |
| Readiness | Decide whether the Pod should receive normal Service traffic | `/actuator/health` |
| Liveness | Restart a stuck container | Not configured in these charts |

**Readiness failure alone does not restart a container.** Probe failure experiments were skipped; configuration presence is not proof of tested failure behavior.

### Why transfer-service uses Recreate

Risk and notification use **RollingUpdate**: replace instances gradually. Their charts allow one extra Pod and zero unavailable Pods during the update, subject to the probes and available resources.

Transfer uses **Recreate** to avoid deliberate old/new publisher overlap during a controlled Deployment update. Its current Outbox publisher has no distributed task-claim mechanism.

**Important transfer update configuration:**

```yaml
strategy:
  type: Recreate
  rollingUpdate: null
```

The explicit `null` clears the old rolling-update configuration during adoption. Recreate causes downtime and **is not a distributed lock or a complete multi-replica solution**.

## 6. Connect microservices through Services

Transfer calls risk using:

**Important internal address:**

```yaml
RISK_BASE_URL: "http://risk-service:8082"
```

**Use the Service name, not a Pod IP.** Inside the same namespace, DNS resolves the short name. The full name is `risk-service.banking-lab.svc.cluster.local` in the default cluster DNS domain.

```mermaid
flowchart LR
    T[Transfer service] --> D[DNS: risk-service]
    D --> S[Service: stable ClusterIP]
    S --> A[Ready risk Pod A]
    S --> B[Ready risk Pod B]
    E[EndpointSlice: current backend addresses] -. Supplies endpoint information .-> S
```

This is a logical picture: **the Service object is not a separate proxy process**. Cluster networking implements forwarding using the Service and endpoint information.

We actually observed:

| Item | Observed value |
| --- | --- |
| Service | `risk-service:8082` |
| ClusterIP | `10.96.133.176` |
| Ready Pod addresses after scaling | `10.244.0.16`, `10.244.0.20` |
| EndpointSlice | Both addresses ready and serving |
| Node | Both Pods on `desktop-control-plane` |

These IPs are historical observations, not values to hard-code.

**EndpointSlices track the Service's backends.** Kubernetes updates them as matching Pods become ready, terminate, or are replaced. Normal Service traffic uses ready endpoints. See the [Kubernetes Service documentation](https://kubernetes.io/docs/concepts/services-networking/service/).

**Load balancing is generally per connection, not guaranteed alternating HTTP requests.** Connection reuse can keep many requests on one Pod. Identical health responses cannot prove which Pod answered.

Our PostgreSQL, MySQL, RabbitMQ, and Keycloak Services are **headless** (`clusterIP: None`). Their DNS resolves backend addresses rather than a normal Service virtual IP. Each currently has one replica.

**Internal transfer-to-risk calls do not go through external Kong.** The risk service still checks the service token and role itself.

## 7. Keep authentication working across the network change

We separated the browser-facing Keycloak address from its internal address.

| Purpose | Address |
| --- | --- |
| Token issuer and local browser login | `http://localhost:18080/realms/banking-lab` |
| Backend obtains service token | `http://keycloak:8080/realms/banking-lab/protocol/openid-connect/token` |
| Backend obtains verification keys | `http://keycloak:8080/realms/banking-lab/protocol/openid-connect/certs` |

**`localhost` inside an application Pod means that Pod, not Windows or the Keycloak Pod.** Internal HTTP calls therefore use `keycloak:8080`.

The issuer setting remains the public issuer because it must match the token's `iss`. A separate internal JWKS URL lets the backend fetch verification keys.

We also updated seeded account ownership to the actual Alice/Bob Keycloak user IDs. **A valid Alice token still cannot access an account owned by a different `sub`.**

## 8. Add Kong as the external entry point

We used the official `kong/ingress` Helm chart, version **`0.24.0`**, with images pinned in `23_kong-values.yaml`:

- KIC: **`3.5.14`**.
- Kong Gateway: **`3.9.5`**.

The chart's `appVersion` is informational; **rendered `image:` fields show which images the configuration actually selects**.

We found an existing `kong` release and upgraded it. Old resources in the `default` namespace belonged to earlier exercises; we did not delete them as part of this migration.

| File | Purpose |
| --- | --- |
| `23_kong-values.yaml` | Configure the Kong Helm chart |
| `24_transfer-service-ingress.yaml` | Route account/transfer requests |
| `25_kong-jwt-credential.local.yaml` | Store issuer/public-key credential |
| `26_kong-consumer.yaml` | Associate that credential with a Kong Consumer |
| `27_kong-jwt-plugin.yaml` | Enable JWT signature/expiration verification |
| `28_kong-rate-limit-plugin.yaml` | Limit incoming requests |

**Important routing configuration:**

```yaml
spec:
  ingressClassName: kong
  rules:
    - host: banking-lab.local
```

The rules route `/api/accounts` and `/api/transfers` to `transfer-service:8081`. `strip-path: "false"` preserves the original API path.

**Ingress is the routing instruction. The IngressClass identifies the controller responsible for it.** The Kong installation provides the controller/class setup; inspect the class with `kubectl get ingressclass kong`.

### How we reached Kong locally

```text
Postman localhost:28000
  → port-forward
  → kong-gateway-proxy Service port 80
  → Kong Gateway
  → transfer backend
```

We inspected the Service to learn its port; **`28000:80` means local port 28000 forwards to Service port 80**. It is not a claim that the container itself listens on 80.

**Important Postman settings:**

```text
URL: http://localhost:28000/api/accounts/00000000-0000-0000-0000-000000000001
Host: banking-lab.local
Authorization: Bearer <fresh Alice access token>
```

The **Host header** matches the Ingress rule. Without it, Kong can return `no Route matched with those values`.

Port-forward is local development access. It is not production exposure, and **port-forwarding a Service selects a Pod; it is not a test of Service traffic distribution**.

### JWT and Consumer association

```text
JWT iss
  → matches credential key
  → credential belongs to KongConsumer
  → Kong verifies signature and configured claims
  → backend verifies its own audience, identity and permissions
```

**Our Consumer represents the trusted issuer, not an individual Alice/Bob user.** It does not replace backend account ownership checks.

The JWT plugin uses `iss`, verifies `exp`, and accepts tokens through the Authorization header. Its RSA public key was configured manually. **This setup does not automatically track Keycloak JWKS key rotation.** See the [Kong JWT plugin documentation](https://developer.konghq.com/plugins/jwt/).

The current rate-limit file specifies **30 requests/minute, by IP, with local counters**. Local counters are per Gateway instance; they are not a shared global limit across multiple replicas.

## 9. Replace repeated application YAML with Helm charts

**Helm does not replace Kubernetes. It generates and manages Kubernetes resources.**

```mermaid
flowchart LR
    V[values.yaml: settings] --> R[Render]
    T[templates: resource structure] --> R
    R --> Y[Ordinary Kubernetes YAML]
    Y --> K[Kubernetes API]
    K --> P[Running resources]
```

Each application chart contains:

```text
Chart.yaml
values.yaml
templates/
  configmap.yaml
  deployment.yaml
  service.yaml
```

| File | Meaning |
| --- | --- |
| `Chart.yaml` | Chart name/version and application metadata |
| `values.yaml` | Settings the templates allow us to change |
| `templates/*.yaml` | Resource definitions using those settings |

**Important values example — current risk chart:**

```yaml
replicaCount: 2
image:
  repository: banking-lab/risk-service
  tag: local
  pullPolicy: Never
service:
  port: 8082
```

**Important template example:**

```yaml
replicas: {{ .Values.replicaCount }}
```

Rendering turns that expression into `replicas: 2`. Adding a value only has an effect if a template uses it.

### Why create ConfigMaps again in the chart?

We described the **same named ConfigMap through a Helm template**, then transferred management to Helm. We did not need a second ConfigMap with a different name.

**One resource should have one management path.** After adoption, use the application chart; do not continue applying the old `16/17`, `19/20`, or `21/22` files.

The charts manage **Deployment + Service + ConfigMap**. Existing Secrets, databases, PVCs, Keycloak, RabbitMQ, and Kong remain outside those application releases.

### The Helm workflow we practiced

1. **Lint:** check the chart structure.
2. **Template:** inspect generated YAML without deploying.
3. **Inspect ownership:** confirm the existing resources are not owned by another release.
4. **Install with adoption:** let the release manage those existing resources.
5. **Upgrade:** apply changed chart/values.
6. **History and rollback:** inspect releases and return to an earlier deployed revision.

We used **Helm 4.3.0** and **`--server-side=false`** for our application adoption/update commands. `--take-ownership` bypasses Helm's existing ownership checks, so we checked ownership first. These flags are documented in [Helm install](https://helm.sh/docs/helm/helm_install/).

**Adoption is a one-time migration step.** Do not repeat `helm install` for a release that already exists; use `helm upgrade`.

**Rollback creates a new release revision. It does not change local chart files, undo database changes, or restore database backups.** Our risk rollback produced release revision 3. Its local chart currently remains version `0.1.1`; release revision and chart version are different numbers.

**Uninstalling an adopted application release deletes its managed resources.** It is not a harmless way to detach Helm ownership.

## 10. Verify the banking flow and troubleshoot

We checked the business flow after deployment and after Helm adoption:

```text
Fresh Alice token
  → Kong POST transfer, new Idempotency-Key
  → transfer checks ownership and calls risk with service token
  → database transaction saves balances, transfer and Outbox
  → publisher sends event to RabbitMQ
  → notification consumer saves one MySQL record
```

Repeated requests with the same key and body returned the existing transfer. The duplicate event exercise checked that the notification table still contained one row for the event.

**A Running Pod is not enough to prove the whole business flow works.** We checked the API result and the stored notification too.

### Problems we solved

| Symptom | Actual issue | What we learned |
| --- | --- | --- |
| `ErrImageNeverPull` | Image missing in the node runtime | Check node images, not just `docker image ls` |
| Rollout deadline exceeded | Transfer repeatedly failed during startup | Read logs; rollout failure is a symptom |
| Flyway non-empty schema/no history | `learning_storage_probe` already occupied `public` | Inspect the schema before changing migration settings |
| Seed account ownership mismatch | Placeholder owner IDs differed from Keycloak users | Match ownership to real token `sub` values |
| Kong says no Route matched | Request Host/path did not match the Ingress | Send `Host: banking-lab.local` |
| Helm list rejects `--all` | That flag was unsupported in our Helm version | Use plain `helm list` |

For Flyway, we moved the learning-only table into a separate `learning` schema, preserving it and leaving `public` empty for migrations. **We did not blindly enable baseline-on-migrate**, which could skip an initial migration we needed.

Useful troubleshooting order:

**Pod status → describe/events → current logs → previous container logs → configuration/network/database checks.**

## 11. The workflow to remember next time

| What changed? | What should I do? |
| --- | --- |
| Java code | Build an image, make it available to the node, update image tag, Helm upgrade |
| Replicas or image settings | Edit values, render, Helm upgrade, inspect Pods |
| ConfigMap/Secret environment values | Apply through the owner, then replace/restart affected Pods if the template did not change |
| Kong routing/plugins | Update the relevant numbered resource, apply it, check KIC and API behavior |
| An application does not start | Inspect events and logs before changing configuration |

**For new code, prefer a new image tag.** Our local `:local`/Never setup was a learning shortcut. Helm upgrade alone does not restart Pods if the Pod template is unchanged.

### Completion and remaining topics

**Stage 8 is complete for the agreed local learning scope.** Full business-flow success is based on user reports; two risk replicas and their ready EndpointSlice entries were shown in actual output.

Temporary DNS/health checks, Pod replacement, probe failure experiments, and some earlier recovery/persistence checks have no explicit results recorded. They are **unverified or skipped**, not claimed as passed.

**Two follow-up topics remain on the learning plan:** production multi-replica prerequisites and production database deployment options. We also retain the Kong Manager exposure review. These are separate from this recap.

## 12. Command reference — grouped by step

**Use from the project root in PowerShell unless marked otherwise.** These are reference commands, not a script to run from top to bottom. `<pod-name>`, `<revision>`, and `<transfer-id>` are placeholders. Keep each long command on one line.

### A. Check the environment and locate resources

| Purpose | Command |
| --- | --- |
| Docker client/server | `docker version` |
| Docker context | `docker context show` |
| kubectl client | `kubectl version --client` |
| Helm version | `helm version --short` |
| Kubernetes contexts | `kubectl config get-contexts` |
| Node status | `kubectl --context docker-desktop get nodes -o wide` |
| System Pods | `kubectl --context docker-desktop -n kube-system get pods` |
| Storage classes | `kubectl --context docker-desktop get storageclass` |
| Project overview | `kubectl --context docker-desktop -n banking-lab get pods,svc,pvc` |

### B. Apply infrastructure and inspect storage

**Apply specific files as needed. Do not apply the whole folder after the application resources have moved to Helm.**

| Purpose | Command |
| --- | --- |
| Create project namespace | `kubectl --context docker-desktop apply -f .\infra\k8s\01_namespace.yaml` |
| Apply a selected infrastructure file | `kubectl --context docker-desktop apply -f .\infra\k8s\<filename>.yaml` |
| Wait for PostgreSQL | `kubectl --context docker-desktop -n banking-lab rollout status statefulset/postgres --timeout=300s` |
| Wait for MySQL | `kubectl --context docker-desktop -n banking-lab rollout status statefulset/mysql --timeout=300s` |
| Wait for RabbitMQ | `kubectl --context docker-desktop -n banking-lab rollout status statefulset/rabbitmq --timeout=300s` |
| Wait for Keycloak | `kubectl --context docker-desktop -n banking-lab rollout status statefulset/keycloak --timeout=300s` |
| Check claims | `kubectl --context docker-desktop -n banking-lab get pvc` |
| Inspect a claim | `kubectl --context docker-desktop -n banking-lab describe pvc postgres-data` |
| Create realm-import Secret on initial setup | `kubectl --context docker-desktop -n banking-lab create secret generic keycloak-realm-import --from-file=banking-lab-realm.json=.\infra\k8s\keycloak-import\banking-lab-realm.json` |
| Inspect RabbitMQ queues | `kubectl --context docker-desktop -n banking-lab exec rabbitmq-0 -- rabbitmqctl list_queues -p banking-lab name messages_ready messages_unacknowledged` |

Order guide: namespace → component Secret/PVC/init configuration → component StatefulSet/Service → wait and inspect. Keycloak also needs its realm-import Secret. File 12 defines broker topology; import it separately using the procedure below.

| RabbitMQ definitions import | Command |
| --- | --- |
| Apply definition ConfigMap | `kubectl --context docker-desktop apply -f .\infra\k8s\12_rabbitmq-definitions-configMap.yaml` |
| Open management UI tunnel | `kubectl --context docker-desktop -n banking-lab port-forward svc/rabbitmq 15672:15672` |

In the RabbitMQ UI at `http://localhost:15672`, use **Overview → Import definitions** with the `definitions.json` content from that ConfigMap. Use the configured credentials; no passwords are included here.

### C. Make local images available

| Purpose | Command |
| --- | --- |
| Package Java applications (skips tests) | `mvn -DskipTests package` |
| Build risk image | `docker build -t banking-lab/risk-service:local ./services/risk-service` |
| Build transfer image | `docker build -t banking-lab/transfer-service:local ./services/transfer-service` |
| Build notification image | `docker build -t banking-lab/notification-service:local ./services/notification-service` |
| List app images in Docker | `docker image ls --filter reference=banking-lab/*` |
| Find the node container | `docker --context desktop-linux ps --format "table {{.Names}}\t{{.Image}}"` |
| Import risk image into node | `cmd.exe /d /c "docker --context desktop-linux image save --platform linux/amd64 banking-lab/risk-service:local \| docker --context desktop-linux exec -i desktop-control-plane ctr --namespace k8s.io images import --platform linux/amd64 -"` |
| Check image inside node | `docker --context desktop-linux exec desktop-control-plane crictl images` |

Repeat the import for `transfer-service` and `notification-service`. This command is specific to our Docker Desktop node-container setup. A production deployment normally pulls versioned images from a registry.

### D. Inspect and troubleshoot applications

| Purpose | Command |
| --- | --- |
| Application Pods and IPs | `kubectl --context docker-desktop -n banking-lab get pods -o wide` |
| Describe failing Pod | `kubectl --context docker-desktop -n banking-lab describe pod <pod-name>` |
| Current logs | `kubectl --context docker-desktop -n banking-lab logs deployment/transfer-service --tail=100` |
| Previous crashed container logs | `kubectl --context docker-desktop -n banking-lab logs <pod-name> --previous --tail=100` |
| Watch logs | `kubectl --context docker-desktop -n banking-lab logs deployment/transfer-service -f` |
| Recent events | `kubectl --context docker-desktop -n banking-lab get events --sort-by=.metadata.creationTimestamp` |
| Wait for application rollout | `kubectl --context docker-desktop -n banking-lab rollout status deployment/transfer-service --timeout=300s` |
| Restart after env configuration change | `kubectl --context docker-desktop -n banking-lab rollout restart deployment/transfer-service` |
| Open PostgreSQL container shell | `kubectl --context docker-desktop -n banking-lab exec -it postgres-0 -- sh` |
| Open notification database | `kubectl --context docker-desktop -n banking-lab exec -it mysql-0 -- mysql -u notification_app -p notification_db` |

**Inside the PostgreSQL container shell:**

```sh
PGPASSWORD="$TRANSFER_DB_PASSWORD" psql -h postgres -U transfer_app -d transfer_db
```

**Inside psql — inspect before changing anything:**

```sql
SELECT schemaname, tablename
FROM pg_tables WHERE schemaname = 'public' ORDER BY tablename;

SELECT id, display_name, owner_sub, balance FROM public.account ORDER BY id;
```

**Inside MySQL — verify a particular transfer's notification:**

```sql
SELECT event_id, transfer_id, amount, currency
FROM notification WHERE transfer_id = '<transfer-id>';
```

### E. Inspect service discovery and replicas

| Purpose | Command |
| --- | --- |
| Service address/selector | `kubectl --context docker-desktop -n banking-lab get service risk-service -o wide` |
| Risk Pod addresses | `kubectl --context docker-desktop -n banking-lab get pods -l app=risk-service -o wide` |
| Current backend endpoints | `kubectl --context docker-desktop -n banking-lab get endpointslices -l kubernetes.io/service-name=risk-service -o yaml` |
| Temporary diagnostic Pod | `kubectl --context docker-desktop -n banking-lab run service-check --image=busybox:1.37.0 --restart=Never --rm -it -- sh` |

**Inside the diagnostic Pod's Linux shell:**

```sh
nslookup risk-service
wget -qO- -T 3 http://risk-service:8082/actuator/health
exit
```

To change the desired replica count, edit the application's **Helm values** and upgrade its release. Avoid leaving an imperative `kubectl scale` change that disagrees with the chart.

Optional Pod-replacement exercise, **not recorded as passed**: delete only one selected risk Pod, then watch the Deployment replace it. `kubectl ... delete pod <pod-name>` interrupts that instance; it is not needed for routine deployment.

### F. Kong installation, routing and access

| Purpose | Command |
| --- | --- |
| Add official chart repository | `helm repo add kong https://charts.konghq.com` |
| Refresh repository index | `helm repo update` |
| Find chart versions | `helm search repo kong/ingress --versions` |
| Inspect pinned chart | `helm show chart kong/ingress --version 0.24.0` |
| Inspect default values | `helm show values kong/ingress --version 0.24.0` |
| Preview selected images | `helm template kong kong/ingress --version 0.24.0 --namespace kong --kube-version 1.36.1 -f .\infra\k8s\23_kong-values.yaml \| Select-String '^\s*image:'` |
| Install or upgrade Kong | `helm upgrade --install kong kong/ingress --version 0.24.0 --kube-context docker-desktop --namespace kong --create-namespace -f .\infra\k8s\23_kong-values.yaml --wait --timeout 5m` |
| Inspect Kong | `kubectl --context docker-desktop -n kong get pods,svc` |
| Inspect class | `kubectl --context docker-desktop get ingressclass kong -o yaml` |
| Apply routing/plugins | `kubectl --context docker-desktop apply -f .\infra\k8s\<selected-file>.yaml` |
| Inspect Ingress routes | `kubectl --context docker-desktop get ingress -A` |
| Inspect Consumers/plugins | `kubectl --context docker-desktop get kongconsumers,kongplugins -A` |
| Inspect KIC logs | `kubectl --context docker-desktop -n kong logs deployment/kong-controller --tail=100` |
| Inspect proxy Service ports | `kubectl --context docker-desktop -n kong get service kong-gateway-proxy -o yaml` |
| Open gateway tunnel | `kubectl --context docker-desktop -n kong port-forward svc/kong-gateway-proxy 28000:80` |
| Open Keycloak tunnel | `kubectl --context docker-desktop -n banking-lab port-forward svc/keycloak 18080:8080` |

Apply the credential, Consumer, and plugins (`25`–`28`) before relying on the Ingress annotations in `24`. Keep port-forward commands running in separate terminals; **Ctrl+C closes the tunnel**. A tunnel may need restarting after its selected Pod is replaced.

`helm template` only renders; it does not deploy. `--version` selects the **chart** version, `--kube-version` supplies simulated Kubernetes capabilities for rendering, `-f` supplies values, and the PowerShell pipe filters output. `--namespace` during rendering does not create that namespace.

### G. Helm adoption, upgrades and rollback

Use `risk-service` as the example below. Substitute `transfer-service` or `notification-service` and their chart paths where appropriate.

| Purpose | Command |
| --- | --- |
| Check chart | `helm lint .\infra\helm\risk-service` |
| Preview application YAML | `helm template risk-service .\infra\helm\risk-service --namespace banking-lab --kube-version 1.36.1` |
| List installed releases | `helm list --kube-context docker-desktop -n banking-lab` |
| Inspect existing ownership | `kubectl --context docker-desktop -n banking-lab get deployment/risk-service service/risk-service configmap/risk-service-config -o yaml` |
| One-time adoption, already completed | `helm install risk-service .\infra\helm\risk-service --kube-context docker-desktop --namespace banking-lab --take-ownership --server-side=false --wait --timeout 5m` |
| Apply chart/values changes | `helm upgrade risk-service .\infra\helm\risk-service --kube-context docker-desktop --namespace banking-lab --server-side=false --wait --timeout 5m` |
| Inspect release status | `helm status risk-service --kube-context docker-desktop -n banking-lab` |
| Inspect release history | `helm history risk-service --kube-context docker-desktop -n banking-lab` |
| Inspect supplied release values | `helm get values risk-service --kube-context docker-desktop -n banking-lab` |
| Include computed/default values | `helm get values risk-service --all --kube-context docker-desktop -n banking-lab` |
| Inspect deployed YAML | `helm get manifest risk-service --kube-context docker-desktop -n banking-lab` |
| Roll back to chosen revision | `helm rollback risk-service <revision> --kube-context docker-desktop --namespace banking-lab --server-side=false --wait --timeout 5m` |
| Confirm resulting Pods | `kubectl --context docker-desktop -n banking-lab get pods -l app=risk-service -o wide` |

For ownership, check `app.kubernetes.io/managed-by`, `meta.helm.sh/release-name`, and `meta.helm.sh/release-namespace`. **Do not adopt resources belonging to an unrelated release.**

`helm get values --all` is valid; it is **`helm list --all`** that failed in our installed version. Inspection commands can expose rendered secrets if future charts contain them; our current application charts only reference existing Secrets.

**The shortest workflow to remember: inspect → edit the right source → preview → deploy → verify.**
