package com.example.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.domain.Sort;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.bson.Document;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;

@SpringBootApplication
@OpenAPIDefinition(info=@Info(title="Rate Limiter + API Gateway",version="1.0",description="MongoDB-backed API keys, fixed-window rate limiting, allowlisted upstream routing and API statistics."))
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(ApiGatewayApplication.class);
        app.setDefaultProperties(Map.of(
            "server.port",System.getenv().getOrDefault("PORT","8080"),
            "spring.data.mongodb.uri",System.getenv().getOrDefault("MONGODB_URI","mongodb://localhost:27017/rate_gateway"),
            "spring.jackson.default-property-inclusion","non_null",
            "server.error.include-message","always",
            "springdoc.swagger-ui.try-it-out-enabled","true",
            "spring.data.mongodb.auto-index-creation","false"
        ));
        app.run(args);
    }
}

@RestController
@Tag(name="Gateway",description="API gateway demo, rate-limited routes and API key management")
class GatewayController {
    static final String KEYS="gateway_keys", COUNTERS="gateway_counters", ACCOUNTS="gateway_accounts", SESSIONS="gateway_sessions";
    static final String DEMO_KEY="gateway-demo-key";
    static final int WINDOW_SECONDS=60, DEMO_LIMIT=5, MAX_BODY=65536;
    private final MongoTemplate mongo;
    private final String admin;
    private final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder();
    private final String internalToken=UUID.randomUUID().toString();
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
          .followRedirects(HttpClient.Redirect.NEVER).build();
    GatewayController(MongoTemplate mongo,@Value("${GATEWAY_ADMIN_KEY:}") String admin) {this.mongo=mongo;this.admin=admin;}

    @EventListener(ApplicationReadyEvent.class)
    void initialize() {
        mongo.indexOps(COUNTERS).ensureIndex(new Index().on("expiresAt",Sort.Direction.ASC).expire(Duration.ZERO));
        mongo.indexOps(SESSIONS).ensureIndex(new Index().on("expiresAt",Sort.Direction.ASC).expire(Duration.ZERO));
        mongo.upsert(Query.query(Criteria.where("_id").is(hash(DEMO_KEY))),new Update()
            .setOnInsert("name","Evaluation demo").setOnInsert("limit",DEMO_LIMIT).setOnInsert("active",true)
            .setOnInsert("createdAt",Date.from(Instant.now())),KEYS);
    }

    @GetMapping(value={"/","/api","/api/"},produces=MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary="Gateway entrypoint and evaluation instructions")
    Map<String,Object> home() {return Map.of("application","Rate Limiter + API Gateway","version","1.0", "health","/api/health", "swagger","/swagger-ui/index.html", "demoApiKey",DEMO_KEY,"demoLimitPerMinute",DEMO_LIMIT,"tryRoute","GET /gateway/catalog with X-API-Key header");}

    @GetMapping(value="/api/health",produces=MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary="Database readiness check")
    ResponseEntity<Map<String,Object>> health(){
        try{mongo.getDb().runCommand(new Document("ping",1));return ResponseEntity.ok(Map.of("status","UP","database","UP"));}
        catch(RuntimeException e){return ResponseEntity.status(503).body(Map.of("status","DOWN","database","DOWN"));}
    }
    @GetMapping("/api/routes")
    @Operation(summary="Return the allowlisted routes and supported methods")
    Map<String,Object> routes(){return Map.of("routes",List.of(Map.of("path","/gateway/catalog","methods",List.of("GET")),Map.of("path","/gateway/products","methods",List.of("GET")),Map.of("path","/gateway/orders","methods",List.of("GET")),Map.of("path","/gateway/users","methods",List.of("GET")),Map.of("path","/gateway/echo","methods",List.of("GET","POST"))),"policy","Fixed window, per API key, shared across routes", "windowSeconds",WINDOW_SECONDS);}

    record AuthRequest(String username,String email,String password) {}
    static String identity(AuthRequest req){
        String id=req.username()!=null&&!req.username().isBlank()?req.username():req.email();
        if(id==null||id.isBlank()||id.length()>120)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Username or email is required (maximum 120 characters)");
        return id.trim().toLowerCase(Locale.ROOT);
    }
    @PostMapping(value="/auth/register",consumes=MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary="Register a rate-limited client account")
    ResponseEntity<Map<String,Object>> register(@RequestBody AuthRequest req){
        String name=identity(req);String password=req.password();
        if(password==null||password.length()<8||password.getBytes(StandardCharsets.UTF_8).length>72)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Password must be at least 8 characters and at most 72 UTF-8 bytes");
        String id="account_"+hash(name);
        try{mongo.insert(new Document("_id",id).append("name",name).append("passwordHash",encoder.encode(password)).append("createdAt",Date.from(Instant.now())),ACCOUNTS);}
        catch(DuplicateKeyException e){throw new ResponseStatusException(HttpStatus.CONFLICT,"Account already exists");}
        mongo.upsert(Query.query(Criteria.where("_id").is(id)),new Update().setOnInsert("name",name).setOnInsert("limit",DEMO_LIMIT).setOnInsert("active",true).setOnInsert("createdAt",Date.from(Instant.now())),KEYS);
        return ResponseEntity.status(201).body(Map.of("message","Registered","username",name,"limit",DEMO_LIMIT));
    }
    @PostMapping(value="/auth/login",consumes=MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary="Login and receive a time-limited bearer token")
    Map<String,Object> login(@RequestBody AuthRequest req){
        String name=identity(req);String id="account_"+hash(name);Document account=mongo.findById(id,Document.class,ACCOUNTS);
        if(account==null||req.password()==null||req.password().getBytes(StandardCharsets.UTF_8).length>72||!encoder.matches(req.password(),account.getString("passwordHash")))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid credentials");
        Document client=mongo.findById(id,Document.class,KEYS);if(client==null||!Boolean.TRUE.equals(client.getBoolean("active")))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Inactive client");
        String token="session_"+UUID.randomUUID()+UUID.randomUUID();Instant expires=Instant.now().plus(Duration.ofHours(1));
        mongo.insert(new Document("_id",hash(token)).append("clientId",id).append("expiresAt",Date.from(expires)),SESSIONS);
        return Map.of("token",token,"tokenType","Bearer","expiresAt",expires.toString(),"limit",client.getInteger("limit"));
    }
    static String credential(String key,HttpServletRequest request){String authorization=request.getHeader("Authorization");return key!=null&&!key.isBlank()?key:authorization!=null&&authorization.startsWith("Bearer ")?authorization.substring(7):null;}
    record KeyRequest(String name,Integer limit) {}
    @PostMapping(value="/api/admin/keys",consumes=MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary="Create a client API key (administrator only)")
    ResponseEntity<Map<String,Object>> create(@RequestHeader(value="X-Admin-Key",required=false) String supplied,@RequestBody KeyRequest req){
        requireAdmin(supplied);
        if(req.name()==null||req.name().isBlank()||req.name().length()>80||req.limit()==null||req.limit()<1||req.limit()>1000)throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Name required; limit must be 1–1000");
        String token="gw_"+UUID.randomUUID()+UUID.randomUUID();String id=hash(token);
        mongo.insert(new Document("_id",id).append("name",req.name().trim()).append("limit",req.limit()).append("active",true).append("createdAt",Date.from(Instant.now())),KEYS);
        return ResponseEntity.status(201).body(Map.of("id",id,"apiKey",token,"limit",req.limit(),"windowSeconds",WINDOW_SECONDS));
    }
    @GetMapping("/api/admin/keys")
    @Operation(summary="List client key metadata (secrets are never returned)")
    List<Document> keys(@RequestHeader(value="X-Admin-Key",required=false)String supplied){requireAdmin(supplied);return mongo.findAll(Document.class,KEYS);}
    @DeleteMapping("/api/admin/keys/{id}")
    @Operation(summary="Revoke a client key (administrator only)")
    ResponseEntity<Void> revoke(@RequestHeader(value="X-Admin-Key",required=false)String supplied,@PathVariable String id){requireAdmin(supplied);if(id.equals(hash(DEMO_KEY)))throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"The evaluation demo key cannot be revoked");var result=mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),new Update().set("active",false),KEYS);if(result.getMatchedCount()==0)throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Key not found");return ResponseEntity.noContent().build();}

    @GetMapping({"/api/usage","/monitoring/usage"})
    @Operation(summary="Inspect current window usage without consuming quota")
    Map<String,Object> usage(@RequestHeader(value="X-API-Key",required=false)String key,HttpServletRequest request){Document client=client(credential(key,request));int limit=client.getInteger("limit");long now=Instant.now().getEpochSecond();long window=windowStart(now);Document count=mongo.findById(client.getString("_id")+":"+window,Document.class,COUNTERS);int used=count==null?0:count.getInteger("count",0);return Map.of("limit",limit,"used",used,"remaining",Math.max(0,limit-used),"resetEpochSeconds",window+WINDOW_SECONDS);}
    @GetMapping(value="/gateway/catalog")
    @Operation(summary="Proxy a rate-limited GET request to the catalog service")
    ResponseEntity<byte[]> catalog(@RequestHeader(value="X-API-Key",required=false)String key,HttpServletRequest request){return proxy(credential(key,request),"catalog","GET",null,request.getLocalPort());}
    @GetMapping(value="/gateway/products")
    @Operation(summary="Proxy a rate-limited product service request")
    ResponseEntity<byte[]> products(@RequestHeader(value="X-API-Key",required=false)String key,HttpServletRequest request){return proxy(credential(key,request),"products","GET",null,request.getLocalPort());}
    @GetMapping(value="/gateway/orders")
    @Operation(summary="Proxy a rate-limited order service request")
    ResponseEntity<byte[]> orders(@RequestHeader(value="X-API-Key",required=false)String key,HttpServletRequest request){return proxy(credential(key,request),"orders","GET",null,request.getLocalPort());}
    @GetMapping(value="/gateway/users")
    @Operation(summary="Proxy a rate-limited synthetic user service request")
    ResponseEntity<byte[]> users(@RequestHeader(value="X-API-Key",required=false)String key,HttpServletRequest request){return proxy(credential(key,request),"users","GET",null,request.getLocalPort());}
    @GetMapping(value="/gateway/echo")
    @Operation(summary="Proxy a rate-limited GET request to the echo service")
    ResponseEntity<byte[]> echoGet(@RequestHeader(value="X-API-Key",required=false)String key,HttpServletRequest request){return proxy(credential(key,request),"echo","GET",null,request.getLocalPort());}
    @PostMapping(value="/gateway/echo",consumes=MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary="Proxy a rate-limited JSON POST request to the echo service")
    ResponseEntity<byte[]> echoPost(@RequestHeader(value="X-API-Key",required=false)String key,@RequestBody byte[] body,HttpServletRequest request){if(body.length>MAX_BODY)throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,"Maximum payload is 64 KB");return proxy(credential(key,request),"echo","POST",body,request.getLocalPort());}

    ResponseEntity<byte[]> proxy(String key,String route,String method,byte[] body,int localPort){
        Document client=client(key);int limit=client.getInteger("limit");long now=Instant.now().getEpochSecond();long window=windowStart(now);String counterId=client.getString("_id")+":"+window;
        Query q=Query.query(Criteria.where("_id").is(counterId));
        Update u=new Update().inc("count",1).setOnInsert("clientId",client.getString("_id")).setOnInsert("windowStart",window).setOnInsert("expiresAt",Date.from(Instant.ofEpochSecond(window+WINDOW_SECONDS+120)));
        Document counted;
        try{counted=mongo.findAndModify(q,u,FindAndModifyOptions.options().upsert(true).returnNew(true),Document.class,COUNTERS);}
        catch(DuplicateKeyException e){counted=mongo.findAndModify(q,u,FindAndModifyOptions.options().returnNew(true),Document.class,COUNTERS);}
        if(counted==null)throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Counter unavailable");
        int used=counted.getInteger("count");HttpHeaders headers=new HttpHeaders();headers.set("X-RateLimit-Limit",String.valueOf(limit));headers.set("X-RateLimit-Remaining",String.valueOf(Math.max(0,limit-used)));headers.set("X-RateLimit-Reset",String.valueOf(window+WINDOW_SECONDS));headers.setCacheControl(CacheControl.noStore());
        if(used>limit){headers.set("Retry-After",String.valueOf(Math.max(1,window+WINDOW_SECONDS-now)));headers.setContentType(MediaType.APPLICATION_JSON);return ResponseEntity.status(429).headers(headers).body("{\"error\":\"rate_limit_exceeded\",\"message\":\"Quota exhausted; retry after reset\"}".getBytes(StandardCharsets.UTF_8));}
        try{
            HttpRequest.Builder out=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+localPort+"/internal/demo/"+route)).timeout(Duration.ofSeconds(5)).header("X-Internal-Token",internalToken);
            if(body!=null)out.header("Content-Type","application/json");
            HttpResponse<byte[]> response=http.send(out.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofByteArray(body)).build(),HttpResponse.BodyHandlers.ofByteArray());
            headers.setContentType(MediaType.APPLICATION_JSON);headers.set("X-Gateway-Route",route);
            return ResponseEntity.status(response.statusCode()).headers(headers).body(response.body());
        }catch(InterruptedException e){Thread.currentThread().interrupt();throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Proxy interrupted");}
        catch(Exception e){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Upstream unavailable");}
    }
    @Hidden @GetMapping("/internal/demo/catalog")
    Map<String,Object> upstreamCatalog(@RequestHeader(value="X-Internal-Token",required=false)String token){requireInternal(token);return Map.of("service","catalog-service","items",List.of(Map.of("id",1,"name","Notebook"),Map.of("id",2,"name","Pen")));}
    @Hidden @GetMapping("/internal/demo/products")
    List<Map<String,Object>> upstreamProducts(@RequestHeader(value="X-Internal-Token",required=false)String token){requireInternal(token);return List.of(Map.of("id",1,"name","Notebook","price",150),Map.of("id",2,"name","Pen","price",20));}
    @Hidden @GetMapping("/internal/demo/orders")
    List<Map<String,Object>> upstreamOrders(@RequestHeader(value="X-Internal-Token",required=false)String token){requireInternal(token);return List.of(Map.of("id",1001,"productId",1,"quantity",2,"status","CONFIRMED"));}
    @Hidden @GetMapping("/internal/demo/users")
    List<Map<String,Object>> upstreamUsers(@RequestHeader(value="X-Internal-Token",required=false)String token){requireInternal(token);return List.of(Map.of("id",1,"name","Sample User","role","DEMO"));}
    @Hidden @GetMapping("/internal/demo/echo")
    Map<String,Object> upstreamEcho(@RequestHeader(value="X-Internal-Token",required=false)String token){requireInternal(token);return Map.of("service","echo-service","method","GET");}
    @Hidden @PostMapping(value="/internal/demo/echo",consumes=MediaType.APPLICATION_JSON_VALUE)
    Map<String,Object> upstreamPost(@RequestHeader(value="X-Internal-Token",required=false)String token,@RequestBody Object body){requireInternal(token);return Map.of("service","echo-service","method","POST","body",body);}
    Document client(String key){if(key==null||key.isBlank()||key.length()>200)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Valid X-API-Key required");Document client=mongo.findById(hash(key),Document.class,KEYS);if(client==null&&key.startsWith("session_")){Document session=mongo.findById(hash(key),Document.class,SESSIONS);if(session!=null&&session.getDate("expiresAt").after(Date.from(Instant.now())))client=mongo.findById(session.getString("clientId"),Document.class,KEYS);}if(client==null||!Boolean.TRUE.equals(client.getBoolean("active")))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Invalid or revoked API key");return client;}
    void requireAdmin(String supplied){if(admin.isBlank()||!equal(admin,supplied))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Valid X-Admin-Key required");}
    void requireInternal(String supplied){if(!equal(internalToken,supplied))throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Internal service only");}
    static boolean equal(String a,String b){return b!=null&&MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),b.getBytes(StandardCharsets.UTF_8));}
    static long windowStart(long epoch){return Math.floorDiv(epoch,WINDOW_SECONDS)*WINDOW_SECONDS;}
    static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
}

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String,Object>> error(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("status",e.getStatusCode().value(),"error",e.getReason()==null?"Request failed":e.getReason()));}
    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    ResponseEntity<Map<String,Object>> database(){return ResponseEntity.status(503).body(Map.of("status",503,"error","Database unavailable"));}
}
