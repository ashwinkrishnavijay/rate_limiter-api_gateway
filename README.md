# Rate Limiter + API Gateway — GUVI Final Project 1

Java 17, Spring Boot 3.2, Spring Security, JWT, Spring Data MongoDB, OpenAPI/Swagger, Docker.

## Links

- Repository: https://github.com/ashwinkrishnavijay/rate_limiter-api_gateway
- Deployment: https://rate-limiter-api-gateway-dg8n.onrender.com/api
- Interactive API documentation: https://rate-limiter-api-gateway-dg8n.onrender.com/swagger-ui/index.html
- [Detailed API documentation and evaluation workflow](API_DOCUMENTATION.md)

## Architecture

```mermaid
flowchart TD
  A[Client] --> F[Spring Security filter chain]
  F --> L[Audit filter]
  L --> J[JWT / API key filter]
  J --> Q[Rate limiting filter]
  Q -->|Within quota| C[Gateway controller]
  Q -->|Exceeded| R[HTTP 429 with Retry-After]
  C --> S[Gateway routing service]
  S --> U[Allowlisted HTTP upstreams]
  J --> CS[Auth service]
  CS --> CR[Client repository]
  Q --> QS[Rate limit service]
  QS --> QR[Quota repository]
  L --> LS[Audit log service]
  LS --> LR[API log repository]
  CR --> M[(MongoDB)]
  QR --> M
  LR --> M
  A --> MC[Monitoring controller]
  MC --> LS
```

| Layer | Responsibility |
|---|---|
| controller | REST endpoints for auth, routing, health, key administration, monitoring, internal demo services |
| dto | Request and response contracts, Jakarta Bean Validation |
| entity | Client, quota and audit-log domain records |
| repository | MongoDB persistence for credentials, client policy, atomic quota and audit records |
| service | Authentication, quota rules, policy administration, routing, activity statistics |
| security | BCrypt credentials, signed HS256 JWTs, constant-time secret comparison and hashing |
| filter | Audit, authentication and request rate limiting before controllers |
| config | Stateless Spring Security, dependency wiring, index initialization and OpenAPI |
| exception | Consistent validation, authorization and database error responses |

### Rate limiter

A fixed window starts at floor(epochSeconds / windowSeconds) * windowSeconds. Each client's counter uses a unique MongoDB document ID that includes client ID, window length and window start. Atomic find-and-modify increments with upsert and duplicate-key retry ensure independent concurrent counters. Requests beyond the configured limit return 429 without gateway forwarding. Counters expire via TTL. Quota inspection does not consume requests. The administrator can configure a per-client limit (1–1000) and window (1–3600 seconds); changing window length begins a new window.

### Authentication, routing and monitoring

- Public registration produces a USER account; BCrypt password hashes are stored in MongoDB.
- Login issues a signed JWT valid for one hour. Every protected request validates signature, expiry, issuer and active client status. API keys are supported and stored only as hashes.
- Administrative key creation, revocation and quota changes require the private `X-Admin-Key`; users cannot self-assign admin authority.
- Five explicit routes forward actual HTTP requests to allowlisted loopback services; arbitrary proxy targets, redirects and direct upstream access are blocked. Connect and response timeouts are defined.
- The filter records route, HTTP method, client ID (if authenticated), response status, elapsed time and timestamp. MongoDB TTL retains logs for 30 days. Monitoring includes paginated logs, 429 violations and request counters. Clients see only their own logs; administrators can inspect global logs, including unauthenticated requests.
- The public demo key intentionally shares a quota of five requests per 60 seconds across visitors. Register a private test account for isolated evaluation.

## Run locally

```sh
docker compose up -d mongo
export MONGODB_URI='mongodb://localhost:27017/rate_gateway'
export GATEWAY_ADMIN_KEY='replace-with-long-random-secret'
export GATEWAY_JWT_SECRET='replace-with-independent-long-random-secret'
mvn clean test
mvn spring-boot:run
```

Open http://localhost:8080/swagger-ui/index.html. Alternatively build the Dockerfile and pass secrets as environment variables. On Render, set `MONGODB_URI`, `GATEWAY_ADMIN_KEY`, and preferably an independent strong `GATEWAY_JWT_SECRET`; the existing admin secret can be used as a derivation source when migrating. With neither configured, the JWT signing key is ephemeral and tokens expire on restart. Use HTTPS and a database-scoped account. Do not commit secrets.

## Scope and evidence

This rework restores the intended layers from the original repository's excluded source skeleton. ZenClass's official requirement document reports that it has been deleted. Therefore the full evaluator rubric cannot yet be confirmed. The requirement coverage matrix in the API document distinguishes implemented features from items needing confirmation. The upstream demo services run within the same process, not three separately deployed microservices; the rate limit strategy is fixed-window, not a claim that every algorithm is implemented. No production SLA or load capacity is claimed.
