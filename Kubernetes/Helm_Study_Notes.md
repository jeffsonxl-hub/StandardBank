# Kubernetes Helm — Key Takeaways and Essential Commands

**Video:** [新手快速入门 K8S Helm，看这个视频就够了](https://www.bilibili.com/video/BV1Taq2BBED3/)

**Duration:** 31 minutes 35 seconds  
**Topic:** Kubernetes Helm fundamentals and application deployment.

**Source limitation:** The video page was accessible, but its transcript, subtitles and course summary were unavailable. These notes are a structured study guide on the confirmed topic, not a verified chapter-by-chapter transcription. Commands are illustrative and have not been executed in your environment. Examples target Windows PowerShell and Docker Desktop Kubernetes.

## 1. What is Helm?

Helm is a package manager for Kubernetes. It simplifies application deployment, configuration, upgrades and rollback. Without Helm, developers maintain and deploy multiple Kubernetes YAML files individually.

```text
Without Helm                    With Helm
Deployment.yaml                 Helm Chart
Service.yaml                    ├── Chart.yaml
ConfigMap.yaml                  ├── values.yaml
Ingress.yaml                    └── templates/
       │                               │
 kubectl apply                    helm install
       ▼                               ▼
 Kubernetes                       Kubernetes
```

Helm packages resources together, reuses templates across environments, manages versions and dependencies, supports release lifecycle operations, and simplifies CI/CD deployment.

## 2. Core concepts

| Concept | Description |
|---|---|
| Chart | Reusable package of Kubernetes resource templates and configuration |
| Release | Installed instance of a chart |
| Repository | Location where charts are stored and distributed |
| Values | Configuration parameters supplied to templates |
| Template | Dynamic Kubernetes YAML definition |
| Revision | Historical version of a release |

```text
Helm Repository → Chart: order-service
                         ├── Development release (values-dev.yaml)
                         ├── Testing release (values-test.yaml)
                         └── Production release (values-prod.yaml)
```

One chart can be installed multiple times with different configurations.

## 3. Install Helm and verify the environment

```powershell
winget install Helm.Helm
```

| Command | Purpose |
|---|---|
| `helm version` | Check Helm version |
| `helm env` | Display Helm environment configuration |
| `kubectl config current-context` | Check current Kubernetes context |
| `kubectl get nodes` | Verify cluster availability |
| `helm list -A` | List releases across namespaces |

Helm 3 and 4 communicate with the Kubernetes API server without requiring a separate server-side Tiller component.

## 4. Helm repository management

A Helm repository is similar to a Maven repository, except it distributes Kubernetes application packages rather than Java libraries.

| Maven repository | Helm repository |
|---|---|
| Spring Boot, MyBatis, Kafka Client | Kong Gateway, Prometheus, Grafana |
| Java packages | Kubernetes packages |

```powershell
# Add a Helm repository
helm repo add kong https://charts.konghq.com
# List registered repositories
helm repo list
# Refresh repository indexes
helm repo update
# Search for Kong charts
helm search repo kong
# Display available chart versions
helm search repo kong/kong --versions
# Inspect default configuration
helm show values kong/kong
# Download and extract the chart locally
helm pull kong/kong --untar
# Remove a repository
helm repo remove kong
# Discover publicly available charts
helm search hub kong
```

See [Artifact Hub](https://artifacthub.io/). Before installing a third-party chart, inspect its default values, documentation and version.

## 5. Helm Chart directory structure

```powershell
helm create order-service
```

```text
order-service/
├── Chart.yaml          # Chart metadata and version information
├── values.yaml         # Default configuration parameters
├── charts/             # Dependencies
├── templates/
│   ├── deployment.yaml # Application deployment
│   ├── service.yaml    # Network access
│   ├── ingress.yaml    # External routing
│   ├── hpa.yaml        # Horizontal autoscaling
│   ├── serviceaccount.yaml # Service identity
│   ├── _helpers.tpl    # Reusable template definitions
│   └── NOTES.txt       # Post-installation instructions
└── .helmignore
```

Generated files may vary by Helm version.

### Chart.yaml

```yaml
apiVersion: v2
name: order-service
description: Spring Boot order microservice
type: application
# Version of the Helm package
version: 0.1.0
# Version of the application
appVersion: "1.0.0"
```

| Property | Meaning |
|---|---|
| version | Helm chart package version |
| appVersion | Application version metadata |

Changing `appVersion` does not automatically change the container image unless the template explicitly uses it.

## 6. Helm templates and values

### Step 1: Define values.yaml

```yaml
replicaCount: 2
image:
  repository: order-service
  tag: "1.0.0"
  pullPolicy: IfNotPresent
service:
  type: ClusterIP
  port: 8080
```

### Step 2: Reference values in deployment.yaml

Simplified illustrative template (not a complete replacement for all generated chart files):

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: {{ .Release.Name }}
spec:
  replicas: {{ .Values.replicaCount }}
  selector:
    matchLabels:
      app: {{ .Release.Name }}
  template:
    metadata:
      labels:
        app: {{ .Release.Name }}
    spec:
      containers:
        - name: order-service
          image: "{{ .Values.image.repository }}:{{ .Values.image.tag }}"
          imagePullPolicy: {{ .Values.image.pullPolicy }}
          ports:
            - containerPort: 8080
```

### Step 3: Helm renders the template

```text
Template: replicas: {{ .Values.replicaCount }}
                       +
Values:   replicaCount: 2
                       │
             Helm template engine
                       ▼
Generated YAML: replicas: 2
```

```powershell
# Validate chart structure
helm lint ./order-service
# Render YAML without deploying
helm template order-service ./order-service
# Render using custom configuration
helm template order-service ./order-service -f values-dev.yaml
```

### Common template syntax

| Syntax | Purpose |
|---|---|
| `.Values` | Access configuration parameters |
| `.Release.Name` | Access release name |
| `.Release.Namespace` | Access release namespace |
| `.Chart.Name` | Access chart name |
| `.Chart.AppVersion` | Access application version |
| `if` | Conditional rendering |
| `range` | Iterate through a collection |
| `with` | Change template context |
| `include` | Reuse named templates |
| `default` | Provide a default value |
| `toYaml` | Convert an object to YAML |
| `nindent` | Add newline and indentation |
| `quote` | Quote a value as a string |

Reading and modifying these expressions matters more than mastering advanced Go template programming at this stage.

## 7. Install a Helm Chart

```powershell
# Basic syntax
helm install RELEASE_NAME CHART
# Create a practice chart using default generated templates
helm create demo-service
# Install into a dedicated namespace
helm install demo ./demo-service -n helm-demo --create-namespace
# Check release
helm list -n helm-demo
# Check Kubernetes resources
kubectl get all -n helm-demo
# Check release status
helm status demo -n helm-demo
```

```text
Helm CLI → Merge configuration → Render templates
   → Kubernetes API Server → Kubernetes Controllers
   → Running application (Pods, Services, etc.)
```

Helm generates and submits resource definitions. Kubernetes schedules Pods, restarts containers and maintains desired workload state.

## 8. Configuration management across environments

One chart can be deployed to multiple environments with different parameters.

| Setting | DEV | TEST | PROD |
|---|---|---|---|
| File | values-dev.yaml | values-test.yaml | values-prod.yaml |
| Replicas | 1 | 2 | 4 |
| CPU request | 250m | 500m | 1000m |
| Memory request | 256Mi | 512Mi | 1Gi |

Illustrative configurations, not production sizing recommendations.

### values-dev.yaml

```yaml
replicaCount: 1
resources:
  requests:
    cpu: "250m"
    memory: "256Mi"
```

### values-prod.yaml

```yaml
replicaCount: 4
resources:
  requests:
    cpu: "1000m"
    memory: "1Gi"
```

```powershell
# Deploy to development
helm upgrade --install order-service ./order-service -f values-dev.yaml -n dev --create-namespace
# Deploy to production (illustrative; use approved cluster and pipeline)
helm upgrade --install order-service ./order-service -f values-prod.yaml -n prod --create-namespace
# Override an individual parameter
helm upgrade --install order-service ./order-service -f values-dev.yaml --set replicaCount=3 -n dev
```

### Configuration priority

```text
Lowest  : Chart default values.yaml
          ↓
Higher  : Custom values files (-f)
          ↓
Highest : Command-line overrides (--set)
```

When multiple `-f` files are provided, later files override earlier ones for overlapping values.

## 9. Upgrade, rollback and uninstall

```text
Revision 1          Revision 2           Revision 3
Install v1.0   →    Upgrade v2.0    →    Rollback to v1.0
     ▲                                         │
     └──────── Restore revision 1 ─────────────┘
```

Rollback creates a new revision rather than deleting history.

```powershell
# Upgrade an existing release
helm upgrade demo ./demo-service -n helm-demo --set replicaCount=3
# Display release history
helm history demo -n helm-demo
# Roll back to revision 1
helm rollback demo 1 -n helm-demo
# Uninstall the release (perform after completing the lab)
helm uninstall demo -n helm-demo
```

Common CI/CD command:

```powershell
helm upgrade --install demo ./demo-service -n helm-demo --create-namespace --wait --timeout 5m
```

| Parameter | Purpose |
|---|---|
| `--install` | Install if release does not exist |
| `--wait` | Wait for supported resources to become ready |
| `--timeout` | Set operation timeout |
| `--create-namespace` | Create namespace if necessary |

Helm 3 supports `--atomic` for automatic failure recovery; Helm 4 provides `--rollback-on-failure`. Check the installed version and help before using these flags.

```powershell
helm upgrade --help
```

**Banking systems:** Rolling back Helm resources does not necessarily roll back database schema changes, business transactions, Kafka messages or external system state. Application rollback and data recovery must be designed separately.

## 10. Helm Chart dependencies

```text
Banking Application Chart (parent)
    ├── Application templates
    ├── Redis dependency chart
    └── PostgreSQL dependency chart
```

Dependencies are declared in `Chart.yaml`.

```powershell
# Download or update declared dependencies
helm dependency update ./order-service
# Rebuild dependencies using Chart.lock (when present)
helm dependency build ./order-service
# Inspect dependency status
helm dependency list ./order-service
```

Bundling dependencies is convenient for local development. Production databases, Kafka and Redis are often managed separately because availability, security, backup and upgrade requirements differ from application workloads.

## 11. Chart validation and troubleshooting

| Command | Purpose |
|---|---|
| `helm lint ./demo-service` | Detect chart issues |
| `helm template demo ./demo-service` | Preview generated manifests |
| `helm install demo ./demo-service --dry-run --debug` | Simulate installation |
| `helm status demo -n helm-demo` | Check release status |
| `helm get values demo -n helm-demo` | Inspect supplied configuration |
| `helm get values demo -n helm-demo --all` | Inspect computed values |
| `helm get manifest demo -n helm-demo` | Inspect deployed manifests |
| `helm history demo -n helm-demo` | Check revision history |
| `helm test demo -n helm-demo` | Execute chart-defined tests |

If Helm succeeds but the application does not work, troubleshoot with Kubernetes commands:

```powershell
# Check Pod status
kubectl get pods -n helm-demo
# Inspect a problematic Pod
kubectl describe pod POD_NAME -n helm-demo
# Check application logs
kubectl logs POD_NAME -n helm-demo
# Check events
kubectl get events -n helm-demo --sort-by=.metadata.creationTimestamp
# Check rollout (verify deployment name first)
kubectl get deployments -n helm-demo
kubectl rollout status deployment/demo-demo-service -n helm-demo
```

Avoid exposing dry-run output or rendered manifests containing Secrets in public CI/CD logs.

## 12. Package and distribute Helm Charts

```powershell
# Validate chart
helm lint ./order-service
# Package chart
helm package ./order-service
```

Expected output for chart version 0.1.0: `order-service-0.1.0.tgz`.

```powershell
# Install packaged chart directly
helm install order-service ./order-service-0.1.0.tgz
# Authenticate with OCI registry
helm registry login registry.example.com
# Publish chart
helm push order-service-0.1.0.tgz oci://registry.example.com/charts
# Download a specific version
helm pull oci://registry.example.com/charts/order-service --version 0.1.0
```

Registry address is a placeholder.

## 13. Helm in a microservice CI/CD pipeline

```text
Java / Spring Boot source code (Git)
                ↓
Build and test (Maven, unit/integration tests)
                ↓
Build container image (Docker)
                ↓
Publish versioned image (container registry)
                ↓
Helm chart validation (lint, render, security checks)
                ↓
CI/CD deployment (approval + helm upgrade --install)
                ↓
Kubernetes (Deployments, Pods, Services, HPA)
                ↓
Kong API Gateway (routing, authentication, rate limiting)
```

```powershell
helm upgrade --install order-service ./order-service -f values-prod.yaml --set image.tag=1.2.0 -n prod --wait --timeout 5m
```

Helm is responsible for packaging and deployment. Kong handles API traffic after microservices are deployed.

## 14. Helm vs. Kustomize

The video belongs to a series that also includes Kustomize and a comparison of the two tools.

```text
Helm                       Kustomize
YAML templates             Base YAML
      +                         +
values.yaml                Overlays / Patches
      ↓                         ↓
Rendered YAML              Customized YAML
```

| Capability | Helm | Kustomize |
|---|---|---|
| Configuration approach | Templates and values | Base and overlays |
| Package management | Yes | Not primary purpose |
| Release history | Yes | No native release history |
| Built-in rollback | Yes | No |
| Environment customization | Yes | Yes |
| Third-party installation | Very suitable | Possible |
| Dependency management | Yes | More limited |
| Template programming | Go templates | Normally not required |

They are not mutually exclusive: Helm can package applications and Kustomize can customize manifests.

## 15. Recommended hands-on exercise

Use the default generated demo chart for this lab. Run installation, upgrade and rollback before uninstalling.

- [ ] Verify Helm and Kubernetes installation
- [ ] Create a Helm chart using `helm create`
- [ ] Understand Chart.yaml, values.yaml and templates
- [ ] Render the chart using `helm template`
- [ ] Validate the chart using `helm lint`
- [ ] Install into a dedicated namespace
- [ ] Verify Pods and Services using kubectl
- [ ] Upgrade replica count from 1 to 3
- [ ] Inspect release history
- [ ] Roll back to revision 1
- [ ] Verify replica count is restored
- [ ] Package and uninstall chart

## 16. Essential Helm command cheat sheet

| Category | Command |
|---|---|
| Environment | `helm version` |
| Repository | `helm repo add` |
| Repository | `helm repo update` |
| Repository | `helm search repo` |
| Inspection | `helm show values` |
| Inspection | `helm pull` |
| Development | `helm create` |
| Development | `helm lint` |
| Development | `helm template` |
| Deployment | `helm install` |
| Deployment | `helm upgrade --install` |
| Deployment | `helm rollback` |
| Deployment | `helm uninstall` |
| Troubleshooting | `helm list` |
| Troubleshooting | `helm status` |
| Troubleshooting | `helm history` |
| Troubleshooting | `helm get values` |
| Troubleshooting | `helm get manifest` |
| Packaging | `helm package` |
| Dependencies | `helm dependency update` |

## 17. What you need to master as a Technical Lead

| Knowledge area | Required depth |
|---|---|
| Chart, Release, Repository | Must master |
| Chart directory structure | Must master |
| Values and templates | Must master |
| Installation and upgrade | Must master |
| Rollback and troubleshooting | Must master |
| Multi-environment configuration | Must master |
| CI/CD integration | Must master |
| Secrets and deployment security | Must master |
| Chart dependencies | Understand and practice |
| Helm vs. Kustomize | Understand and explain |
| Chart packaging and OCI | Understand and practice |
| Helm hooks | Understand use cases |
| Advanced Go templates | Learn when needed |
| Helm plugin development | Low priority |
| Helm internal source code | Low priority |

**Recommendation:** Complete the lab, then create your own Helm chart for a Spring Boot microservice. Deploy it to Kubernetes, expose it through Kong, change its configuration, upgrade its image version and practice rolling it back. This connects Java, Kubernetes, Redis, Kafka and Kong knowledge into a practical microservice delivery architecture. You do not need to become a Helm specialist at this stage.

## Official references

- [Helm User Guide](https://helm.sh/docs/intro/using_helm/)
- [Helm Command Cheat Sheet](https://docs.helm.sh/docs/intro/cheatsheet/)
- [Helm Chart Template Guide](https://helm.sh/docs/chart_template_guide/)

The exact commands demonstrated by the instructor could not be verified because the video transcript was unavailable.
