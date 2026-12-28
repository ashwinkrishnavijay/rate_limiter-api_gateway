# Rate Limiter + API Gateway — API documentation

## Submission links
- Backend: https://rate-limiter-api-gateway-dg8n.onrender.com/api
- Swagger/OpenAPI: https://rate-limiter-api-gateway-dg8n.onrender.com/swagger-ui/index.html
- Raw OpenAPI JSON: https://rate-limiter-api-gateway-dg8n.onrender.com/v3/api-docs
- Source: https://github.com/ashwinkrishnavijay/rate_limiter-api_gateway

## Endpoints
| Method | Path | Authentication / purpose |
|---|---|---|
| GET | /api | Public landing |
| GET | /api/health | Public MongoDB readiness |
| GET | /api/routes | Public allowlisted route discovery |
| POST | /auth/register | Public; username/email + password |
| POST | /auth/login | Public; expiring signed JWT |
| GET | /api/usage | Client; current window quota |
| GET | /monitoring/usage | Client; alias for usage |
| GET | /gateway/catalog | Client; route to catalog |
| GET | /gateway/products | Client; route to products |
| GET | /gateway/orders | Client; route to orders |
| GET | /gateway/users | Client; route to synthetic users |
| GET | /gateway/echo | Client; echo GET |
| POST | /gateway/echo | Client; echo JSON POST (maximum 64 KiB forwarded) |
| GET | /monitor/logs | Client's logs; admin global logs (page, size) |
| GET | /monitor/logs/violations | Client's 429 violations; admin global violations |
| GET | /monitor/stats | Total, successful, unauthorized, rate-limited counts |
| POST | /api/admin/keys | Admin; create private API key and policy |
| GET | /api/admin/keys | Admin; metadata only, first 200 |
| PATCH | /api/admin/keys/{id}/policy | Admin; update limit and window seconds |
| DELETE | /api/admin/keys/{id} | Admin; revoke private client's access |

Clients use `Authorization: Bearer <JWT>` or `X-API-Key: <key>`. Admin operations use `X-Admin-Key`. Secrets are not included in log records or API key listings.

## Evaluation walkthrough

Use Swagger UI, or curl against the local service. Register a unique username, login with the same credentials, and authorize using the returned JWT. A private account has an independent five-request, 60-second quota; do not share the token.

1. GET /api/health → 200, status UP, database UP.
2. POST /auth/register with `{"username":"unique-reviewer","password":"example-password-123"}` → 201.
3. POST /auth/login with the same details → 200, token and expiry.
4. GET /gateway/products without credentials → 401.
5. GET /api/usage with JWT → limit 5, remaining 5 in a fresh window.
6. Make five GET requests to /gateway/products, /gateway/orders, /gateway/users, /gateway/catalog or /gateway/echo within the same window → 200. A sixth yields 429 and Retry-After. All five routes share the quota.
7. GET /monitor/logs and /monitor/logs/violations with JWT → paginated request audit and 429 violation.
8. GET /monitor/stats → totals reflect the same requests; unauthenticated activities are visible only to the admin.
9. Wait until X-RateLimit-Reset then GET /gateway/catalog → 200 again.
10. POST /gateway/echo with JSON in a fresh window → forwarded JSON body.
11. GET /internal/demo/products without internal token → 403.
12. Admin (with deployment secret) may create a private key using `{"name":"reviewer","limit":3,"windowSeconds":30}`, change its policy and revoke it. The returned API key is shown once.

## Data model
- `gateway_accounts`: account ID, normalized username, BCrypt password hash, createdAt.
- `gateway_keys`: client ID (hash for private API keys), name, active, role, quota and window duration.
- `gateway_counters`: client ID, window start, count, expiry and unique compound-derived _id.
- `gateway_api_logs`: unique ID, client ID (if authenticated), path, method, status, durationMs, timestamp. TTL 30 days.

## Status codes
200/201/204 success; 400 invalid input; 401 missing, invalid or expired client credentials; 403 invalid admin/internal access; 404 unknown route or client; 409 duplicate registration; 413 oversized payload; 429 exhausted rate limit; 502 upstream failure; 503 MongoDB/quota unavailable.

## Requirement coverage
The official ZenClass assignment Google Doc returns “file deleted.” The following mapping is based on the original repository's archived controller, security configuration and DTO skeleton, not a recovered official grading rubric.

| Recovered design requirement | Implementation |
|---|---|
| JWT authentication, role protection | JwtService, AuthService, JwtAuthenticationFilter, SecurityConfig |
| Spring Boot API gateway routes | GatewayController, GatewayRoutingService, protected InternalController |
| Rate limit filter | RateLimitingFilter, RateLimitService and MongoDB QuotaRepository |
| Register/login | AuthController, AuthRequest, AuthResponse, BCrypt and client repository |
| Persistent logs, violations, stats | ApiLoggingFilter, ApiLogService, ApiLogRepository, MonitoringController |
| MongoDB and layered implementation | Independent repository/service/domain/controller packages, validated DTOs, exception advice |
| Swagger | OpenApiConfig and security schemes |
| Deployment | Dockerfile, MongoDB URI, health route; check live deployment and end-to-end results before submission |
| Other official criteria (algorithm, service topology, specific policy/analytics expectations) | Pending access to the original brief; do not claim full rubric compliance |

## Testing
The automated unit suite checks fixed window boundaries, key hashing, isolated and concurrent quota decisions (in-memory repository double), token signature/expiry, registration/login, unauthorized request short-circuit, 429 headers, unknown route rejection and audit logging. Real MongoDB concurrency and externally hosted deployment must be validated separately.

The HTTP integration test starts the real embedded Tomcat server and Spring Security chain with in-memory repository doubles, registers and logs in a client, forwards five requests through actual loopback HTTP, confirms the sixth returns 429, checks persisted-in-double audit statistics, and verifies unauthorized and direct internal access are blocked. Local Maven result: **11 tests, 0 failures, 0 errors**. This does not claim an actual MongoDB integration pass.
