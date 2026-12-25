# Rate Limiter + API Gateway — GUVI Final Project 1

Spring Boot 3.2 / Java 17 / MongoDB / OpenAPI 3.0. An API gateway that authenticates clients with API keys, enforces a persistent fixed-window quota, and forwards requests to allowlisted downstream demo services.

## Submission links

- Source: https://github.com/ashwinkrishnavijay/rate_limiter-api_gateway
- Backend: https://rate-limiter-api-gateway-dg8n.onrender.com/api
- Health: https://rate-limiter-api-gateway-dg8n.onrender.com/api/health
- Swagger: https://rate-limiter-api-gateway-dg8n.onrender.com/swagger-ui/index.html

## Quick evaluation

Open Swagger UI at `/swagger-ui/index.html`. Use `gateway-demo-key` as the `X-API-Key` header. The demo key permits **5 requests per 60-second window**, across all gateway routes. In a fresh window, send five requests and observe `200`, then a sixth request returns `429 Too Many Requests` with `Retry-After`. Wait until the reset timestamp to retry. The shared public demo key may already have used some of its quota. `/api/usage` reports its remaining quota without consuming a request.

| Method | Endpoint | Access / function |
|---|---|---|
| GET | `/api` | Public landing and demo instructions |
| GET | `/api/health` | Public application and database readiness |
| GET | `/api/routes` | Public route catalog |
| GET | `/api/usage` | API key; current window usage |
| GET | `/gateway/catalog` | API key; proxy to catalog service |
| GET | `/gateway/products` | Authenticated; proxy to product demo service |
| GET | `/gateway/orders` | Authenticated; proxy to order demo service |
| GET | `/gateway/users` | Authenticated; proxy to synthetic user demo service |
| GET | `/gateway/echo` | API key; proxy to echo service |
| POST | `/gateway/echo` | API key; proxy JSON up to 64 KB |
| POST | `/auth/register` | Public; register username/email and password |
| POST | `/auth/login` | Public; obtain expiring bearer token |
| GET | `/monitoring/usage` | Authenticated; current usage |
| POST | `/api/admin/keys` | Admin key; create a client with name and limit |
| GET | `/api/admin/keys` | Admin key; list hashed key metadata |
| DELETE | `/api/admin/keys/{id}` | Admin key; revoke a client key |

### curl demo (local)

```sh
curl -i http://localhost:8080/api/health
curl -i -H 'X-API-Key: gateway-demo-key' http://localhost:8080/api/usage
for i in $(seq 1 6); do curl -i -H 'X-API-Key: gateway-demo-key' http://localhost:8080/gateway/catalog; done
curl -i -X POST -H 'X-API-Key: gateway-demo-key' -H 'Content-Type: application/json' -d '{"message":"hello"}' http://localhost:8080/gateway/echo
```

Client registration: `POST /auth/register` with `{"username":"student-demo","password":"your-long-password"}`, then `POST /auth/login` with the same values. Send the returned one-hour session token using `Authorization: Bearer <token>` or Swagger’s `X-API-Key` header. Registered users have independent quotas; new login sessions share the same account quota. Passwords are BCrypt-hashed and session token hashes expire in MongoDB.

For private clients, set a strong `GATEWAY_ADMIN_KEY` environment secret and send it as `X-Admin-Key` to `POST /api/admin/keys` with `{"name":"test client","limit":10}`. Copy the returned API key immediately; only its SHA-256 hash is stored. Keep admin and private client secrets out of source control. Revoke with the returned ID.

## Architecture

Client → API gateway → API key validation in MongoDB → atomic rate-limit counter → allowlisted internal HTTP service → response.

- Fixed 60-second UTC windows; per-key counters are shared among gateway routes, database-backed and concurrency-safe through MongoDB atomic increments and unique `_id` values.
- TTL index expires old counter records automatically. Reset timestamp, remaining quota and retry duration are exposed via response headers.
- No arbitrary user-provided proxy target. The demo upstreams are protected by an internal process token and use a loopback HTTP connection. Only documented paths and HTTP methods are forwarded. Redirects are disabled; upstream calls time out.
- `401` for invalid/missing keys; `429` for exceeded quota; `403` for direct internal service access; `503` if MongoDB is unavailable; `502` if the downstream service fails.

## Build and run

Java 17+, Maven 3.9+, and MongoDB 6+ (local or Atlas).

```sh
export MONGODB_URI='mongodb://localhost:27017/rate_gateway'
export GATEWAY_ADMIN_KEY='replace-with-a-long-random-secret'
mvn clean test
mvn spring-boot:run
```

Docker: `docker build -t rate-gateway .` then `docker run --rm -p 8080:8080 --env-file .env rate-gateway` (set `MONGODB_URI` to a reachable MongoDB and `GATEWAY_ADMIN_KEY` in a local, ignored `.env` file).

Render: create a Docker web service tied to this repo's main branch, set `MONGODB_URI` and `GATEWAY_ADMIN_KEY` as secrets, and set health check path `/api/health`. `PORT` is assigned by the platform; defaults to 8080 locally. Use a dedicated database and database-scoped `readWrite` service account.

## Scope and limitations

The official linked assignment document was unavailable (deleted), so this implementation follows the project title, tags, and ZenClass submission fields. It implements a fixed-window algorithm, not token bucket/sliding window, and includes embedded HTTP demo upstreams (catalog, echo, products, orders, and synthetic users) so evaluators do not depend on external APIs. Public demo quota is shared. The historical repository had a malformed nested `config/src` subtree; it is retained for reference but excluded from Maven compilation. The gateway does not claim to be a complete multi-tenant production service; consider per-plan policies, separate downstream deployments, load tests and metrics before production use.
