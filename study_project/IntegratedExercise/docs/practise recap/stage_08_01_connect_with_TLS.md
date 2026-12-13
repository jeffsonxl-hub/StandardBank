**They do not need to be in the same cluster. Your application connects to them over the network, using their DNS names.**

The main changes are **addresses, credentials, TLS settings, and network access**.

```
Application Pod
    │
    ├── private network + TLS ──→ PostgreSQL
    │                            pg-write.bank.internal:5432
    │
    └── private network + TLS ──→ RabbitMQ
                                 mq.bank.internal:5671
```

The names below are examples, not real endpoints.

### 1. Make the network reachable first

The infrastructure team must provide:

|Requirement|Meaning|
|---|---|
|**DNS**|Pods can resolve the external server’s name|
|**Routing**|The cluster can reach the server’s private network|
|**Firewall access**|The database/MQ permits connections from the cluster’s actual outbound addresses|
|**NetworkPolicy access**|If egress is restricted, allow DNS and the required destination ports|

**Changing YAML cannot create network connectivity by itself.** Kong and Ingress are not involved in these outbound database/MQ connections.

### 2. Change the application’s connection settings

In our project, these settings belong in the application's **Helm `values.yaml`**, which generates its ConfigMap.

**Example: transfer-service configuration changes**

```
config:
  SPRING_DATASOURCE_URL: "jdbc:postgresql://pg-write.bank.internal:5432/transfer_db?sslmode=verify-full&sslrootcert=/etc/banking-tls/postgres-ca.crt"

  SPRING_RABBITMQ_HOST: "mq.bank.internal"
  SPRING_RABBITMQ_PORT: "5671"
  SPRING_RABBITMQ_SSL_ENABLED: "true"
  SPRING_RABBITMQ_SSL_TRUSTSTORE: "file:/etc/banking-tls/rabbitmq-truststore.p12"
  SPRING_RABBITMQ_SSL_TRUSTSTORETYPE: "PKCS12"
```

These are additions/replacements within the existing configuration—not a complete replacement file.

For PostgreSQL, **`verify-full` checks both the certificate’s trusted issuer and the server’s hostname**. The CA file must exist at the configured path. [PostgreSQL JDBC TLS documentation](https://jdbc.postgresql.org/documentation/ssl/)

Spring Boot supports RabbitMQ TLS and truststore settings. **5671 is the conventional RabbitMQ TLS port; use the port supplied by the messaging team.** [Spring Boot properties](https://docs.spring.io/spring-boot/appendix/application-properties/index.html)

### 3. Supply the certificates and passwords

**TLS trust and login credentials serve different purposes:**

|Item|Purpose|
|---|---|
|**CA certificate / truststore**|Verify that we are connecting to the trusted server|
|**Username/password**|Authenticate the application to the database or broker|
|**Client certificate/private key**|Authenticate the application using **mutual TLS**, if required|

For our example, assume a Kubernetes Secret named `external-service-tls` already contains the CA file, RabbitMQ truststore, and truststore password.

**Add this mount to the application's Deployment template:**

```
# Under the application container:
volumeMounts:
  - name: external-service-tls
    mountPath: /etc/banking-tls
    readOnly: true

# Under spec.template.spec:
volumes:
  - name: external-service-tls
    secret:
      secretName: external-service-tls
```

**Add the truststore password to the container’s existing `env` list:**

```
- name: SPRING_RABBITMQ_SSL_TRUSTSTOREPASSWORD
  valueFrom:
    secretKeyRef:
      name: external-service-tls
      key: rabbitmq-truststore-password
```

Database and RabbitMQ login credentials remain in Secrets, using our existing references.

**Our current charts do not template arbitrary volume settings.** We would need to modify the Deployment templates to add these mounts; putting extra fields into `values.yaml` alone would not create them.

### 4. Deploy and verify

After updating the chart:

1. **Render** it and inspect the generated configuration.
2. **Upgrade** the application release.
3. Check startup logs and connectivity.
4. Run one transfer and confirm notification consumption.

Apply RabbitMQ TLS configuration to **both transfer-service and notification-service**. MySQL needs its own driver-specific TLS configuration.

**The external database and broker must also be prepared:** databases, users, permissions, exchanges, queues, and server-side TLS configuration. Changing endpoints does not migrate existing data or messages.

The key idea is:

> **Kubernetes runs the application. The application’s database/MQ client establishes the secure connection to the external platform.**

星期六22:47